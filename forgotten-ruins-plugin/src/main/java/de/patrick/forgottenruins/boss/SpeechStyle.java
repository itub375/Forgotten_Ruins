package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.BalanceFile;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Map;

/**
 * 0.82.1: Stil der Boss-Reden aus dem Intro-Editor (FR-Intro-Schrift.json), in der balance.yml je Rede unter
 * {@code style} (Grundstil fuer {@code top}/{@code bottom}) und {@code line-styles} (je Zeile nur die Abweichungen,
 * gleiche Reihenfolge wie {@code lines}; {@code shake: true} laesst die Zeile zittern).
 * <p>
 * Unterstuetzt: {@code size} (Prozent; ueber skalierte Schriften {@code forgotten_ruins:intro_<px>}, 5..20 px, 8 = normal),
 * {@code color}, {@code bold}, {@code italic}, {@code underline}, {@code shadow}, {@code dx} (GUI-Pixel, grob ueber
 * Leerzeichen-Schrift). Nicht unterstuetzt: andere Schriftarten als „mc“, {@code color2}, {@code dy}, {@code spacing}.
 */
final class SpeechStyle {

    record Part(int px, TextColor color, boolean bold, boolean italic, boolean underline, boolean shadow, int dx) {}

    record Line(Part top, Part bottom, boolean shake, int fadeInMs, int fadeOutMs) {}

    private SpeechStyle() {}

    /**
     * Stil fuer Zeile {@code index} der Rede unter {@code path} (z. B. {@code bosses.satan.intro}); {@code lineKey} =
     * Liste der Zeilenstile ({@code line-styles}) bzw. ein einzelner Abschnitt ({@code command-style}).
     * null, wenn kein Stil eingetragen ist (dann bleibt alles wie frueher).
     */
    static Line of(String path, String lineKey, int index, TextColor defColor) {
        var bf = BalanceFile.root();
        ConfigurationSection base = bf.getConfigurationSection(path + ".style");
        Map<?, ?> over = null;
        if (lineKey != null) {
            if (index < 0) {
                ConfigurationSection sec = bf.getConfigurationSection(path + "." + lineKey);
                if (sec != null) over = sec.getValues(false);
            } else {
                List<Map<?, ?>> list = bf.getMapList(path + "." + lineKey);
                if (index < list.size()) over = list.get(index);
            }
        }
        if (base == null && over == null) return null;
        Map<?, ?> baseTop = base == null ? null : sectionMap(base.getConfigurationSection("top"));
        Map<?, ?> baseBottom = base == null ? null : sectionMap(base.getConfigurationSection("bottom"));
        Part top = part(baseTop, sub(over, "top"), defColor, false, 4);
        Part bottom = part(baseBottom, sub(over, "bottom"), defColor, true, 2);
        boolean shake = over != null && Boolean.TRUE.equals(over.get("shake"));
        int in = base == null ? 300 : base.getInt("fade-in-ms", 300);
        int out = base == null ? 400 : base.getInt("fade-out-ms", 400);
        return new Line(top, bottom, shake, in, out);
    }

    private static Map<?, ?> sectionMap(ConfigurationSection s) {
        return s == null ? null : s.getValues(false);
    }

    private static Map<?, ?> sub(Map<?, ?> m, String key) {
        if (m == null) return null;
        Object o = m.get(key);
        if (o instanceof Map<?, ?> mm) return mm;
        if (o instanceof ConfigurationSection cs) return cs.getValues(false);
        return null;
    }

    private static Object get(Map<?, ?> over, Map<?, ?> base, String key) {
        if (over != null && over.containsKey(key)) return over.get(key);
        return base == null ? null : base.get(key);
    }

    private static boolean bool(Object o, boolean def) {
        return o instanceof Boolean b ? b : def;
    }

    private static double num(Object o, double def) {
        return o instanceof Number n ? n.doubleValue() : def;
    }

    /** @param guiScale Titel 4, Untertitel 2 (Schriftpixel -> GUI-Pixel) */
    private static Part part(Map<?, ?> base, Map<?, ?> over, TextColor defColor, boolean defBold, int guiScale) {
        double size = num(get(over, base, "size"), 100);
        int px = (int) Math.max(5, Math.min(20, Math.round(8 * size / 100.0)));
        TextColor color = defColor;
        Object c = get(over, base, "color");
        if (c instanceof String s && !s.isBlank()) {
            TextColor parsed = TextColor.fromHexString(s.trim().startsWith("#") ? s.trim() : "#" + s.trim());
            if (parsed != null) color = parsed;
        }
        int dx = (int) Math.round(num(get(over, base, "dx"), 0) / guiScale);
        return new Part(px, color, bool(get(over, base, "bold"), defBold), bool(get(over, base, "italic"), false),
                bool(get(over, base, "underline"), false), bool(get(over, base, "shadow"), true), dx);
    }

    /**
     * Text mit Stil. {@code jitter}: -1/0/+1 = Schrift 1 px tiefer/normal/hoeher, {@code jx} = zusaetzlicher
     * waagrechter Versatz in Schriftpixeln (beides fuers Zittern).
     */
    static Component render(String text, Part p, int jitter, int jx) {
        if (text == null || text.isEmpty()) return Component.empty();
        Component t = Component.text(text, p.color());
        if (p.px() != 8 || jitter != 0) {
            String suffix = jitter > 0 ? "_u" : jitter < 0 ? "_d" : "";
            t = t.font(Key.key("forgotten_ruins", "intro_" + p.px() + suffix));
        }
        if (p.bold()) t = t.decoration(TextDecoration.BOLD, true);
        if (p.italic()) t = t.decoration(TextDecoration.ITALIC, true);
        if (p.underline()) t = t.decoration(TextDecoration.UNDERLINED, true);
        if (!p.shadow()) t = t.shadowColor(ShadowColor.none());
        int dx = p.dx() + jx;
        if (dx == 0) return t;
        // Versatz: Leerzeichen-Schrift vorne (Titel sind zentriert, also halb so viel wirkt doppelt – daher *2)
        int shift = Math.max(-32, Math.min(32, dx * 2));
        Component pad = Component.text(String.valueOf((char) (0xE000 + 32 + shift)))
                .font(Key.key("forgotten_ruins", "intro_space"));
        return Component.empty().append(pad).append(t);
    }
}
