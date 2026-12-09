package de.patrick.forgottenruins.codex;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Bilder fuer die Codex-Seiten (CO5, Prototyp 0.45).
 * <p>
 * Ein Buch kann keine Bilder zeigen, wohl aber Zeichen aus eigenen Schriften. Jedes Bild ist im Ressourcenpaket
 * ein einzelnes Zeichen (Bitmap-Glyphe, 112 x 104 GUI-Pixel) in der Schrift {@code forgotten_ruins:codex_<stil>}.
 * Welche Seite in welchem Stil ein Bild hat, steht in {@code codex_images.json} (erzeugt von
 * {@code tools/codex_art/build.py}). Fehlt das Bild einer Seite, bleibt sie wie bisher nur Text.
 * <p>
 * Ohne Ressourcenpaket sieht man statt des Bildes ein leeres Kaestchen.
 */
public final class CodexImages {

    /** Die drei Bildstile. Der Name ist zugleich Ordner und Schriftname im Ressourcenpaket. */
    public enum Style {
        TINTE("tinte"), HOLZSCHNITT("holzschnitt"), PIXEL("pixel");

        public final String id;

        Style(String id) {
            this.id = id;
        }

        public Key font() {
            return Key.key("forgotten_ruins", "codex_" + this.id);
        }

        /** Aus balance.yml oder einem Befehl; unbekannt = null. */
        public static Style parse(String s) {
            if (s == null) return null;
            String v = s.trim().toLowerCase(Locale.ROOT);
            for (Style st : values()) if (st.id.equals(v)) return st;
            return switch (v) {
                case "ink", "feder", "federzeichnung" -> TINTE;
                case "woodcut", "holz" -> HOLZSCHNITT;
                case "pixelart" -> PIXEL;
                default -> null;
            };
        }
    }

    private final Map<Style, Map<String, String>> chars = new EnumMap<>(Style.class);
    /** Stil aus balance.yml ({@code codex.images.style}). */
    private final Supplier<String> configured;
    /** Zum Ausprobieren per Befehl gesetzt, gilt bis zum Neustart; null = Wert aus balance.yml. */
    private Style override;

    public CodexImages(Supplier<String> configured) {
        this.configured = configured;
        for (Style s : Style.values()) this.chars.put(s, new HashMap<>());
    }

    /** Liest die Liste aus dem Plugin-Jar. Fehlt sie, gibt es eben keine Bilder. */
    public CodexImages load(InputStream in) {
        if (in == null) return this;
        try (InputStreamReader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
            JsonObject styles = root.getAsJsonObject("styles");
            for (Style s : Style.values()) {
                JsonObject o = styles == null ? null : styles.getAsJsonObject(s.id);
                if (o == null) continue;
                for (Map.Entry<String, JsonElement> e : o.entrySet()) this.chars.get(s).put(e.getKey(), e.getValue().getAsString());
            }
        } catch (Exception e) {
            // kaputte Liste: ohne Bilder weiter
        }
        return this;
    }

    public Style style() {
        if (this.override != null) return this.override;
        Style s = Style.parse(this.configured == null ? null : this.configured.get());
        return s == null ? Style.TINTE : s;
    }

    public void setOverride(Style s) {
        this.override = s;
    }

    public Style override() {
        return this.override;
    }

    public boolean has(String pageId) {
        return has(pageId, style());
    }

    public boolean has(String pageId, Style s) {
        return this.chars.get(s).containsKey(pageId);
    }

    /** Seiten-Ids mit Bild im Stil, in Codex-Reihenfolge. */
    public List<String> pagesWithImage(Style s) {
        List<String> out = new ArrayList<>();
        for (CodexPages.Page p : CodexPages.ALL) if (has(p.id(), s)) out.add(p.id());
        return out;
    }

    public int count(Style s) {
        return this.chars.get(s).size();
    }

    /**
     * Das Bild als Text: ein Zeichen in der Bildschrift, weiss (Schriftfarbe faerbt Glyphen ein, im Buch ist sie
     * sonst schwarz). Das Bild reicht von der ersten bis in die zwoelfte Zeile; danach zwoelf Umbrueche.
     */
    public Component image(String pageId, Style s) {
        String ch = this.chars.get(s).get(pageId);
        if (ch == null) return null;
        return Component.text(ch).font(s.font()).color(NamedTextColor.WHITE);
    }
}
