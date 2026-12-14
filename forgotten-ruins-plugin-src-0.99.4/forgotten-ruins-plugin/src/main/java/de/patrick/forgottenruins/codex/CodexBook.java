package de.patrick.forgottenruins.codex;

import de.patrick.forgottenruins.item.CustomItems;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.DamageResistant;
import io.papermc.paper.datacomponent.item.ItemLore;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.keys.tags.DamageTypeTagKeys;
import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Das Codex-Item und der Inhalt, der beim Oeffnen gezeigt wird (Phase 6.1, Kapitel nach CO4).
 * <p>
 * Das Item ist Papier mit eigenem Modell (wie Glocke und Trophaee), damit es weder in Buecherregale, Zaubertische
 * noch Pulte passt. Im Item stehen nur Besitzer und Kennung; der Inhalt kommt aus {@link CodexStore}.
 */
public final class CodexBook {

    /** Seiten im fertigen Codex (CO4: 55 Eintraege, Friedhoefe seit 0.48.6 in 7 Kapiteln, siehe {@link CodexPages}). */
    public static final int TOTAL_PAGES = CodexPages.total();

    private static final TextColor INK = TextColor.color(0x2B2118);
    private static final TextColor BLOOD = TextColor.color(0x6B1A1A);
    private static final TextColor GILT = TextColor.color(0x8A6A1E);
    private static final TextColor FADED = TextColor.color(0x6E6255);

    private final CustomItems items;
    public final NamespacedKey keyOwner;
    /** CO5 (0.45): Bilder zu den Seiten; null = nur Text. */
    private CodexImages images;

    /**
     * 0.95: Vorgeschichte (Prolog) direkt nach der Titelseite. Je Seite {@code codex.forgotten_ruins.prologue.<n>.text}
     * und optional {@code .title}; die Anzahl wird beim Start aus der deutschen Sprachdatei im Ressourcenpaket gezaehlt
     * (lueckenlos ab 1). Keine Texte = keine Seiten.
     */
    private final List<Boolean> prologue = new ArrayList<>();

    public CodexBook(JavaPlugin plugin, CustomItems items) {
        this.items = items;
        this.keyOwner = new NamespacedKey(plugin, "codex_owner");
        loadPrologue(plugin);
    }

    private void loadPrologue(JavaPlugin plugin) {
        this.prologue.clear();
        try (java.io.InputStream in = plugin.getResource(de.patrick.forgottenruins.pack.ResourcePackService.FILE_NAME)) {
            if (in == null) return;
            java.util.zip.ZipInputStream zip = new java.util.zip.ZipInputStream(in);
            for (java.util.zip.ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                if (!e.getName().equals("assets/forgotten_ruins/lang/de_de.json")) continue;
                String json = new String(zip.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
                for (int n = 1; n < 100; n++) {
                    var t = o.get("codex.forgotten_ruins.prologue." + n + ".text");
                    if (t == null || t.getAsString().isBlank()) break;
                    var ti = o.get("codex.forgotten_ruins.prologue." + n + ".title");
                    this.prologue.add(ti != null && !ti.getAsString().isBlank());
                }
                break;
            }
        } catch (Exception ex) {
            plugin.getLogger().warning("Codex: Vorgeschichte nicht lesbar: " + ex.getMessage());
        }
        if (!this.prologue.isEmpty()) plugin.getLogger().info("Codex: Vorgeschichte mit " + this.prologue.size() + " Seiten");
    }

    /** Seiten der Vorgeschichte (0.95). */
    public int prologuePages() {
        return this.prologue.size();
    }

    private Component prologuePage(int n, boolean titled) {
        TextComponent.Builder b = Component.text();
        if (titled) b.append(t("codex.forgotten_ruins.prologue." + n + ".title").color(BLOOD).decorate(TextDecoration.BOLD))
                .append(Component.newline()).append(Component.text("─────────", GILT)).append(Component.newline());
        return b.append(t("codex.forgotten_ruins.prologue." + n + ".text").color(INK)).build();
    }

    // =====================================================================
    // Item
    // =====================================================================

    public void setImages(CodexImages images) {
        this.images = images;
    }

    public CodexImages images() {
        return this.images;
    }

    public boolean isCodex(ItemStack s) {
        return this.items.is(s, CustomItems.Type.CODEX);
    }

    /** Besitzer des Buchs oder null. */
    public UUID ownerOf(ItemStack s) {
        if (!isCodex(s)) return null;
        String o = s.getPersistentDataContainer().get(this.keyOwner, PersistentDataType.STRING);
        if (o == null) return null;
        try {
            return UUID.fromString(o);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public String idOf(ItemStack s) {
        if (!isCodex(s)) return null;
        return s.getPersistentDataContainer().get(this.items.keyId, PersistentDataType.STRING);
    }

    /** Neues Exemplar fuer den Besitzer mit der gegebenen Kennung. */
    public ItemStack create(UUID owner, String ownerName, String id) {
        return create(owner, ownerName, id, null);
    }

    /** TP1b (0.77): mit Einband ("kreuzritter", "satanist"; null = normaler Codex). */
    public ItemStack create(UUID owner, String ownerName, String id, String skin) {
        ItemStack s = ItemStack.of(Material.PAPER);
        s.setData(DataComponentTypes.ITEM_MODEL, model(skin));
        s.setData(DataComponentTypes.ITEM_NAME, Component.translatable("item.forgotten_ruins.codex"));
        s.setData(DataComponentTypes.RARITY, ItemRarity.EPIC);
        s.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        // schwimmt auf Lava wie Netherit und brennt nicht; zurueck zum Besitzer kommt es trotzdem (CodexManager)
        var fire = RegistryAccess.registryAccess().getRegistry(RegistryKey.DAMAGE_TYPE).getTag(DamageTypeTagKeys.IS_FIRE);
        s.setData(DataComponentTypes.DAMAGE_RESISTANT, DamageResistant.damageResistant(fire));
        s.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(
                Component.translatable("lore.forgotten_ruins.codex.owner", Component.text(ownerName))
                        .color(NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.translatable("lore.forgotten_ruins.codex.use")
                        .color(NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, true))));
        this.items.mark(s, CustomItems.Type.CODEX);
        s.editPersistentDataContainer(pdc -> {
            pdc.set(this.keyOwner, PersistentDataType.STRING, owner.toString());
            pdc.set(this.items.keyId, PersistentDataType.STRING, id);
        });
        return s;
    }

    /** Item-Modell des Codex mit Einband. */
    public static Key model(String skin) {
        return Key.key("forgotten_ruins", skin == null || skin.isEmpty() ? "codex" : "codex_" + skin);
    }

    // =====================================================================
    // Inhalt
    // =====================================================================

    /** Grosse Schrift fuer Kapitelseiten (Vanilla-Glyphen in 1,5-facher Groesse, {@code font/title.json}). */
    private static final Key TITLE_FONT = Key.key("forgotten_ruins", "title");

    /**
     * Was der Besitzer beim Oeffnen sieht: Titel, Aufgaben, Inhalt, dann je Kapitel eine Titelseite und dahinter die
     * gefundenen Eintraege. Kapiteltitel bleiben verdeckt („Kapitel 3“), bis man einen Eintrag daraus hat.
     * Die Kapitel im Inhalt sind anklickbar.
     */
    public Book content(String ownerName, CodexStore.Entry entry) {
        return content(ownerName, entry, null);
    }

    /** Wie oben; {@code taskPages} (CO3) ersetzen die feste Aufgabenseite, null = nur „Finde eine Ruine“. */
    public Book content(String ownerName, CodexStore.Entry entry, List<Component> taskPages) {
        List<Component> tasks = taskPages == null || taskPages.isEmpty() ? List.of(tasksPage()) : taskPages;
        Set<String> found = new HashSet<>();
        if (entry != null) for (String id : entry.pages) if (CodexPages.byId(id) != null) found.add(id);

        // 1. Durchgang: Seitenzahlen festlegen (1 Titel, dann Aufgaben, dann Inhalt). Eintraege mit Bild (0.45)
        // belegen zwei Seiten: erst das Bild, dann der Text.
        CodexImages.Style style = this.images == null ? null : this.images.style();
        Map<Integer, Integer> chapterAt = new HashMap<>();
        int next = 3 + tasks.size() + this.prologue.size();
        for (CodexPages.Chapter c : CodexPages.CHAPTERS) {
            chapterAt.put(c.number(), next++);
            for (CodexPages.Page p : CodexPages.of(c)) if (found.contains(p.id())) next += hasImage(p, style) ? 2 : 1;
        }

        // 2. Durchgang: Seiten bauen
        List<Component> pages = new ArrayList<>();
        pages.add(titlePage(ownerName));
        for (int i = 0; i < this.prologue.size(); i++) pages.add(prologuePage(i + 1, this.prologue.get(i)));
        pages.addAll(tasks);
        pages.add(contentsPage(found, chapterAt));
        for (CodexPages.Chapter c : CodexPages.CHAPTERS) {
            List<CodexPages.Page> all = CodexPages.of(c);
            boolean open = all.stream().anyMatch(p -> found.contains(p.id()));
            pages.add(chapterPage(c, open));
            for (CodexPages.Page p : all) {
                if (!found.contains(p.id())) continue;
                if (hasImage(p, style)) pages.add(imagePage(p, style));
                pages.add(entryPage(p, chapterAt.get(c.number())));
            }
        }
        return Book.book(Component.translatable("item.forgotten_ruins.codex"), Component.text(ownerName), pages);
    }

    private boolean hasImage(CodexPages.Page p, CodexImages.Style style) {
        return style != null && this.images.has(p.id(), style);
    }

    /**
     * Probebuch fuer /fr codex bilder: alle Seiten mit Bild im Stil, je Bild- und Textseite, unabhaengig davon, was
     * der Spieler gefunden hat. Die Zurueck-Verweise zeigen auf die erste Seite.
     */
    public Book imagePreview(CodexImages.Style style) {
        List<Component> pages = new ArrayList<>();
        pages.add(Component.text()
                .append(Component.text("Bildprobe", BLOOD).decorate(TextDecoration.BOLD)).append(Component.newline())
                .append(Component.text("─────────", GILT)).append(Component.newline())
                .append(Component.text("Stil: " + style.id, INK)).append(Component.newline())
                .append(Component.text(this.images.count(style) + " Bild(er)", FADED)).append(Component.newline())
                .append(Component.newline())
                .append(Component.text("Ohne Ressourcenpaket stehen hier nur Kästchen.", FADED))
                .build());
        for (String id : this.images.pagesWithImage(style)) {
            CodexPages.Page p = CodexPages.byId(id);
            pages.add(imagePage(p, style));
            pages.add(entryPage(p, 1));
        }
        return Book.book(Component.text("Bildprobe"), Component.text("Forgotten Ruins"), pages);
    }

    /**
     * Bildseite (0.45): Bild ueber die Zeilen 1–12 (ein Zeichen der Bildschrift), darunter in Zeile 13 der Titel.
     * Im Spiel liegt sie vor der Textseite; man blaettert vom Bild zum Text.
     */
    private Component imagePage(CodexPages.Page p, CodexImages.Style style) {
        Component img = this.images.image(p.id(), style);
        return Component.text()
                .append(img)
                .append(Component.text("\n".repeat(12)))
                .append(Component.text("✠ ", GILT))
                .append(p.title().get().color(BLOOD).decorate(TextDecoration.BOLD))
                .build();
    }

    private static Component titlePage(String ownerName) {
        return Component.text()
                .append(Component.newline())
                .append(t("codex.forgotten_ruins.title.1").color(BLOOD).decorate(TextDecoration.BOLD)).append(Component.newline())
                .append(Component.text("✠", GILT)).append(Component.newline())
                .append(Component.newline())
                .append(t("codex.forgotten_ruins.title.owner", Component.text(ownerName).color(INK).decorate(TextDecoration.ITALIC)).color(FADED))
                .append(Component.newline()).append(Component.newline())
                .append(t("codex.forgotten_ruins.title.verse.1").color(INK).decorate(TextDecoration.ITALIC)).append(Component.newline())
                .append(t("codex.forgotten_ruins.title.verse.2").color(INK).decorate(TextDecoration.ITALIC)).append(Component.newline())
                .append(t("codex.forgotten_ruins.title.verse.3").color(INK).decorate(TextDecoration.ITALIC)).append(Component.newline())
                .append(t("codex.forgotten_ruins.title.verse.4").color(INK).decorate(TextDecoration.ITALIC))
                .build();
    }

    /** Schritt 3 macht daraus die echte Aufgabenliste; bis dahin steht die erste Aufgabe fest. */
    private static Component tasksPage() {
        return Component.text()
                .append(t("codex.forgotten_ruins.tasks.heading").color(BLOOD).decorate(TextDecoration.BOLD)).append(Component.newline())
                .append(Component.text("─────────", GILT)).append(Component.newline())
                .append(Component.newline())
                .append(Component.text("○ ", GILT)).append(t("codex.forgotten_ruins.task.find_ruin").color(INK))
                .build();
    }

    private static Component contentsPage(Set<String> found, Map<Integer, Integer> chapterAt) {
        TextComponent.Builder b = Component.text()
                .append(t("codex.forgotten_ruins.contents.heading").color(BLOOD).decorate(TextDecoration.BOLD)).append(Component.newline())
                .append(Component.text("─────────", GILT)).append(Component.newline())
                .append(t("codex.forgotten_ruins.contents.found", Component.text(found.size()), Component.text(CodexPages.total())).color(FADED))
                .append(Component.newline()).append(Component.newline());
        for (CodexPages.Chapter c : CodexPages.CHAPTERS) {
            boolean open = CodexPages.of(c).stream().anyMatch(p -> found.contains(p.id()));
            Component line = open
                    ? Component.text(c.number() + ". ", GILT).append(c.title().color(INK))
                    : t("codex.forgotten_ruins.chapter.number", Component.text(c.number())).color(FADED);
            b.append(line.clickEvent(ClickEvent.changePage(chapterAt.get(c.number())))).append(Component.newline());
        }
        return b.build();
    }

    /**
     * Kapitelseite: nur der Titel, gross und mittig. Verdeckt „Kapitel 3“, offen der echte Titel. Die Umbrueche
     * und Einrueckungen stehen in den Texten ({@code codex.forgotten_ruins.chapter.big.*}), weil grosse Zeilen sich
     * sonst beim automatischen Umbruch ueberlappen.
     */
    private static Component chapterPage(CodexPages.Chapter c, boolean open) {
        Component title = open
                ? t("codex.forgotten_ruins.chapter.big." + c.key())
                : t("codex.forgotten_ruins.chapter.big.number", Component.text(c.number()));
        return Component.text()
                .append(Component.text("\n\n\n\n\n"))
                .append(title.font(TITLE_FONT).color(BLOOD))
                .build();
    }

    private static Component entryPage(CodexPages.Page p, int chapterPage) {
        return Component.text()
                .append(p.title().get().color(BLOOD).decorate(TextDecoration.BOLD)).append(Component.newline())
                .append(Component.text("─────────", GILT)).append(Component.newline())
                .append(t(p.textKey()).color(INK)).append(Component.newline())
                .append(t("codex.forgotten_ruins.back", Component.text(p.chapter().number())).color(FADED)
                        .clickEvent(ClickEvent.changePage(chapterPage)))
                .build();
    }

    private static Component t(String key, Component... args) {
        return Component.translatable(key, args);
    }
}
