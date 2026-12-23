package de.patrick.forgottenruins.site;

import de.patrick.forgottenruins.Balance;
import de.patrick.forgottenruins.item.CustomItems;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.MapDecorations;
import io.papermc.paper.datacomponent.item.MapId;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.map.MapCursor;
import org.bukkit.map.MapView;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Beute, die das Datapack nicht selbst wuerfeln kann. Wird beim ersten Oeffnen einer Truhe nach dem Nachfuellen
 * ergaenzt (LootGenerateEvent):
 * <ul>
 *   <li>Wurftrank des Zerfalls: Chance je Truhe und Obergrenze je Ort (0.99.6: {@code loot.places}).</li>
 *   <li>Heilige Glocke: 5 % in der guten Truhe.</li>
 *   <li>KL3 Kartenkette (0.20): 50 % je Ort auf eine Karte, die immer zum naechstgroesseren Ort zeigt:
 *       Altar → Friedhof → Kirche → Kloster (0.22: Kirche → Kloster, KL5 Teil 1). Gewuerfelt wird einmal je Ort und
 *       Nachfuellen, beim ersten Oeffnen einer Truhe; die Karte liegt dann in dieser Truhe. Ein angebauter Friedhof
 *       zeigt nie auf die eigene Kirche. Gesucht wird nur in der Welt der Truhe (GR3).</li>
 *   <li>Torkarte (Phase 6.1): seit 0.22 in den Klostertruhen (10 %) statt in der Kirche, bis Michael sie mit MB3
 *       fallen laesst. Hoechstens eine Karte pro Ort (L1).</li>
 * </ul>
 * Alle Chancen stehen in balance.yml unter {@code loot}.
 */
public final class RuinLoot {

    /** Suchradius fuer Karten in Chunks. */
    public static final int MAP_SEARCH_RADIUS = 64;

    private final SiteManager sites;
    private final CustomItems items;
    private final Balance balance;
    /** Phase 6.1: Karten zum Himmels- bzw. Hoellentor (null, solange die Tore nicht bereit sind). */
    private de.patrick.forgottenruins.gate.GateManager gates;

    /** CO2 (0.44): Codex-Seiten in den Truhen und in den Truhen von Michael und Behemoth. */
    private de.patrick.forgottenruins.codex.CodexLoot codex;

    public void setCodex(de.patrick.forgottenruins.codex.CodexLoot codex) {
        this.codex = codex;
    }

    public void setGates(de.patrick.forgottenruins.gate.GateManager gates) {
        this.gates = gates;
    }

    public RuinLoot(SiteManager sites, CustomItems items, Balance balance) {
        this.sites = sites;
        this.items = items;
        this.balance = balance;
    }

    void onGenerate(LootGenerateEvent event, Location at, Site site) {
        String table = event.getLootTable().getKey().asString();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (!table.startsWith("forgotten_ruins:")) return;
        event.getLoot().removeIf(s -> s != null && s.getType() == Material.ECHO_SHARD);   // aeltere Truhen: Echoscherben raus
        if (table.equals(NetherVillage.LOOT)) return;                      // 0.54 (SH20): Dorftruhen nur mit wenig Beute, ohne Extras
        if (table.equals(Site.BARREL_LOOT)) return;                         // 0.99: Faesser im Nether, ohne Extras
        if (table.equals(Site.MONASTERY_BARREL_LOOT) || table.equals(Site.MONASTERY_ROOM_LOOT)) return;   // 0.99.2: Alltagskram im Kloster
        if (site != null) {
            site.data.lootChests++;
            this.sites.markDirty();
            applyCaps(event, table, site);
            maybeHolyBook(event, site, r);
        }
        decay(event, site, table, r);
        netherite(event, site, table, r);
        extras(event, at, site, table, r);
        gateMap(event, site, table, r);
        if (this.codex != null) this.codex.onChest(event, site);
        painting(event, site, r);
    }

    /** TP2 (0.73): sehr seltenes Gemaelde in den Truhen der Orte – Himmelstor in der Oberwelt, Hoellentor im Nether
     *  (Altar, Kirche, Friedhof, Obstgarten, Kloster, Nether-Festung). Chance {@code loot.places.<ort>.painting-chance}. */
    private void painting(LootGenerateEvent event, Site site, ThreadLocalRandom r) {
        if (site == null) return;
        if (r.nextDouble() >= de.patrick.forgottenruins.BalanceFile.d(site.lootPath() + ".painting-chance", 0.03)) return;
        String name = site.realm() == Realm.NETHER ? "hoellentor" : "himmelstor";
        ItemStack it = de.patrick.forgottenruins.codex.Paintings.item(name);
        if (it != null) event.getLoot().add(it);
    }

    /** 0.99.6: Wurftrank des Zerfalls in jeder Beutetruhe, Chance und Obergrenze je Ort ({@code loot.places.<ort>}). */
    private void decay(LootGenerateEvent event, Site site, String table, ThreadLocalRandom r) {
        String path = site != null ? site.lootPath() : "loot.places." + (table.contains("shrine") ? "shrine"
                : table.contains("graveyard") ? "graveyard" : table.contains("monastery") ? "monastery" : "church");
        if (r.nextDouble() >= de.patrick.forgottenruins.BalanceFile.d(path + ".decay-potion-chance", 0.3)) return;
        if (site != null) {
            if (site.data.decayPotions >= de.patrick.forgottenruins.BalanceFile.i(path + ".decay-potion-max", 2)) return;
            site.data.decayPotions++;
            this.sites.markDirty();
        }
        event.getLoot().add(this.items.decayPotion());
    }

    /**
     * 0.99.7: Netheritbarren und Netherit-Upgrade-Vorlage, Chance je Ort ({@code loot.places.<ort>.netherite-*-chance}).
     * Gewuerfelt wird je Truhe an Altar und Friedhof, sonst nur in den guten Truhen (Katakomben, Labyrinth, Schatztruhen).
     */
    private void netherite(LootGenerateEvent event, Site site, String table, ThreadLocalRandom r) {
        if (site == null) return;
        boolean plain = site.type == SiteType.SHRINE || site.type == SiteType.GRAVEYARD;
        if (!plain && !table.endsWith("_maze") && !table.endsWith("_treasure") && !table.endsWith("_catacombs")) return;
        String path = site.lootPath();
        if (r.nextDouble() < de.patrick.forgottenruins.BalanceFile.d(path + ".netherite-ingot-chance", 0))
            event.getLoot().add(ItemStack.of(Material.NETHERITE_INGOT));
        if (r.nextDouble() < de.patrick.forgottenruins.BalanceFile.d(path + ".netherite-upgrade-chance", 0))
            event.getLoot().add(ItemStack.of(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
    }

    /** L1: Darf dieser Ort noch eine Karte vergeben? (Truhen ohne Ort: immer) */
    private boolean mapAllowed(Site site) {
        return site == null || site.data.maps < this.balance.mapsPerSite;
    }

    private void countMap(Site site) {
        if (site == null) return;
        site.data.maps++;
        this.sites.markDirty();
    }

    /**
     * MB3 (0.27): Belohnungstruhe nach dem Sieg ueber Michael: Engelsschwert, Statue des Michael (Trophaee Engel v10),
     * Karte zum Himmelstor und Bonusbeute der Mini-Bosse. Liefert false, wenn die Torkarte fehlt (kein Himmelstor).
     */
    public boolean michaelRewards(org.bukkit.inventory.Inventory inv) {
        inv.addItem(this.items.angelSword());
        inv.addItem(this.items.trophy(de.patrick.forgottenruins.statue.StatueKind.ENGEL, de.patrick.forgottenruins.statue.Figures.MINI_BOSS, false));
        ItemStack map = this.gates == null ? null : this.gates.map(de.patrick.forgottenruins.dimension.DimensionKind.HEAVEN);
        if (map != null) inv.addItem(map);
        de.patrick.forgottenruins.boss.BonusLoot.fill(de.patrick.forgottenruins.boss.BonusLoot.Tier.MINI, inv);
        if (this.codex != null) this.codex.bossChest(de.patrick.forgottenruins.codex.CodexPages.Gate.MICHAEL_CHEST, inv);
        // TP1b (0.77): wer Michael besiegt, steht auf der Seite der Teufel -> Einband des Satanisten
        if (ThreadLocalRandom.current().nextDouble() < de.patrick.forgottenruins.BalanceFile.d("anhaenger.skin-chest-chance", 1.0)) {
            inv.addItem(de.patrick.forgottenruins.follower.CodexSkins.item(de.patrick.forgottenruins.follower.FollowerKind.SATANIST));
        }
        return map != null;
    }

    /**
     * MB5 (0.40): Belohnungstruhe nach dem Sieg ueber Behemoth: Teufelsaxt, Statue des Behemoth (Trophaee Teufel v10),
     * Karte zum Hoellentor, Bonusbeute der Mini-Bosse. Liefert, ob die Karte dabei ist.
     */
    public boolean behemothRewards(org.bukkit.inventory.Inventory inv) {
        inv.addItem(this.items.devilAxe());
        inv.addItem(this.items.trophy(de.patrick.forgottenruins.statue.StatueKind.TEUFEL, de.patrick.forgottenruins.statue.Figures.MINI_BOSS, false));
        ItemStack map = this.gates == null ? null : this.gates.map(de.patrick.forgottenruins.dimension.DimensionKind.HELL);
        if (map != null) inv.addItem(map);
        de.patrick.forgottenruins.boss.BonusLoot.fill(de.patrick.forgottenruins.boss.BonusLoot.Tier.MINI, inv);
        if (this.codex != null) this.codex.bossChest(de.patrick.forgottenruins.codex.CodexPages.Gate.BEHEMOTH_CHEST, inv);
        // TP1b (0.77): wer Behemoth besiegt, steht auf der Seite der Engel -> Einband des Kreuzritters
        if (ThreadLocalRandom.current().nextDouble() < de.patrick.forgottenruins.BalanceFile.d("anhaenger.skin-chest-chance", 1.0)) {
            inv.addItem(de.patrick.forgottenruins.follower.CodexSkins.item(de.patrick.forgottenruins.follower.FollowerKind.KREUZRITTER));
        }
        return map != null;
    }

    /** Torkarte mit {@code loot.maps.gate-chance} (10 %): Nether-Kloster → Hoellentor (ohne Kloester: Kirche → zufaellig). */
    private void gateMap(LootGenerateEvent event, Site site, String table, ThreadLocalRandom r) {
        // 0.22 (KL5): Die Kette laeuft jetzt Kirche → Kloster → Tor. Bis Michael die Torkarte bringt (MB3), liegt sie in
        // den Truhen des Klosters (oben und im Labyrinth, nicht in der Bosshalle).
        // Solange Kloester nicht von selbst entstehen (Phase 3 im Aufbau), bleibt die Torkarte in der Kirche.
        boolean monasteries = this.sites.locator() != null && this.sites.locator().natural(SiteType.MONASTERY);
        boolean source = monasteries
                ? table.equals("forgotten_ruins:chests/forgotten_monastery") || table.equals("forgotten_ruins:chests/forgotten_monastery_maze")
                : table.startsWith("forgotten_ruins:chests/ruined_chapel");
        if (this.gates == null || !source) return;
        if (!mapAllowed(site) || r.nextDouble() >= this.balance.gateMapChance) return;
        // MB3 (0.27): Die Karte zum Himmelstor bringt jetzt Michael. 0.37: Die Karte zum Hoellentor liegt nur noch in den
        // Truhen der Nether-Kloester (das Tor steht im Nether), bis Behemoth sie bringt (Phase 5).
        // MB5 (0.40): Die Karte zum Hoellentor bringt jetzt Behemoth. Kloester geben keine Torkarte mehr; nur ohne Kloester
        // (Kette Kirche -> Tor) bleibt sie in den Kirchentruhen.
        if (monasteries) return;
        ItemStack map = monasteries ? this.gates.map(de.patrick.forgottenruins.dimension.DimensionKind.HELL) : this.gates.randomMap();
        if (map == null) return;
        event.getLoot().add(map);
        countMap(site);
    }

    /**
     * Obergrenzen je Ebene: hoechstens so viele goldene Aepfel und Diamanten liegen in allen Truhen dieser
     * Loot-Tabelle eines Ortes zusammen, bis zum naechsten Nachfuellen.
     */
    private void applyCaps(LootGenerateEvent event, String table, Site site) {
        int[] cap = this.balance.lootCaps.get(table);
        if (cap == null) return;
        if (site.data.lootApples == null) site.data.lootApples = new java.util.HashMap<>();
        if (site.data.lootDiamonds == null) site.data.lootDiamonds = new java.util.HashMap<>();
        capItem(event, Material.GOLDEN_APPLE, cap[0], site.data.lootApples, table);
        capItem(event, Material.DIAMOND, cap[1], site.data.lootDiamonds, table);
        this.sites.markDirty();
    }

    private static void capItem(LootGenerateEvent event, Material m, int cap, java.util.Map<String, Integer> used, String table) {
        if (cap < 0) return;
        int left = Math.max(0, cap - used.getOrDefault(table, 0));
        java.util.Iterator<ItemStack> it = event.getLoot().iterator();
        while (it.hasNext()) {
            ItemStack s = it.next();
            if (s == null || s.getType() != m) continue;
            if (left <= 0) {
                it.remove();
                continue;
            }
            int take = Math.min(left, s.getAmount());
            s.setAmount(take);
            left -= take;
            used.merge(table, take, Integer::sum);
        }
    }

    /**
     * Schutz Gabriels oder Beelzebubs Fliegen: je 10 % pro Ort und Nachfuellen, aber hoechstens ein Buch pro Ort.
     * Gewuerfelt wird beim ersten Oeffnen einer Truhe des Ortes, das Buch liegt dann in dieser Truhe.
     */
    private void maybeHolyBook(LootGenerateEvent event, Site site, ThreadLocalRandom r) {
        if (site.data.holyBookRolled) return;
        site.data.holyBookRolled = true;
        this.sites.markDirty();
        boolean g = r.nextDouble() < this.balance.holyBookChance, b = r.nextDouble() < this.balance.holyBookChance;
        if (!g && !b) return;
        if (g && b) {
            if (r.nextBoolean()) g = false; else b = false;
        }
        ItemStack book = holyBook(g ? de.patrick.forgottenruins.item.HolyEnchantments.GABRIEL
                : de.patrick.forgottenruins.item.HolyEnchantments.BEELZEBUB);
        if (book != null) event.getLoot().add(book);
    }

    /** Verzaubertes Buch mit einer der beiden Verzauberungen (Stufe I). Null, wenn das Datapack fehlt. */
    public ItemStack holyBook(net.kyori.adventure.key.Key key) {
        org.bukkit.enchantments.Enchantment e = io.papermc.paper.registry.RegistryAccess.registryAccess()
                .getRegistry(io.papermc.paper.registry.RegistryKey.ENCHANTMENT).get(key);
        if (e == null) return null;
        ItemStack book = ItemStack.of(Material.ENCHANTED_BOOK);
        book.editMeta(org.bukkit.inventory.meta.EnchantmentStorageMeta.class, m -> m.addStoredEnchant(e, 1, true));
        return book;
    }

    private void extras(LootGenerateEvent event, Location at, Site site, String table, ThreadLocalRandom r) {
        // KL5 / NE7 (0.42): Kirche -> Kloster, in der Welt der Truhe (Nether-Kirche -> Nether-Kloster)
        if (table.startsWith("forgotten_ruins:chests/ruined_chapel") && this.sites.locator() != null
                && this.sites.locator().natural(at.getWorld(), SiteType.MONASTERY)) chainMap(event, at, site, SiteType.MONASTERY, r);
        switch (table) {
            case "forgotten_ruins:chests/ruined_chapel_treasure", "forgotten_ruins:chests/forgotten_monastery_treasure" -> {
                if (r.nextDouble() < this.balance.holyBellChance) event.getLoot().add(this.items.holyBell());
            }
            case "forgotten_ruins:chests/forgotten_shrine" -> {
                // NE7 (0.42): Im Nether gibt es keine Friedhoefe, die Kette springt dort vom Altar direkt zur Kirche.
                chainMap(event, at, site, Realm.of(at.getWorld()) == Realm.NETHER ? SiteType.CHURCH : SiteType.GRAVEYARD, r);
            }
            case "forgotten_ruins:chests/forgotten_graveyard" -> {
                chainMap(event, at, site, SiteType.CHURCH, r);
            }
            default -> { }
        }
    }

    /** KL3: Name der Karte je Ziel (Rueckfall-Text, falls das Ressourcenpaket den Schluessel noch nicht kennt). */
    public static String mapKey(SiteType target) {
        return switch (target) {
            case CHURCH -> "item.forgotten_ruins.chapel_map";
            case GRAVEYARD -> "item.forgotten_ruins.graveyard_map";
            case MONASTERY -> "item.forgotten_ruins.monastery_map";
            default -> "item.forgotten_ruins.shrine_map";
        };
    }

    private static String mapFallback(String nameKey) {
        return switch (nameKey) {
            case "item.forgotten_ruins.chapel_map" -> "Karte zur vergessenen Kirche";
            case "item.forgotten_ruins.graveyard_map" -> "Karte zum vergessenen Friedhof";
            case "item.forgotten_ruins.shrine_map" -> "Karte zum vergessenen Altar";
            case "item.forgotten_ruins.monastery_map" -> "Karte zum vergessenen Kloster";
            default -> "Karte";
        };
    }

    /**
     * KL3: einmal je Ort und Nachfuellen mit {@code loot.maps.chain-chance} eine Karte zum naechstgroesseren Ort.
     * Truhen ohne Ort wuerfeln je Truhe.
     */
    private void chainMap(LootGenerateEvent event, Location from, Site site, SiteType target, ThreadLocalRandom r) {
        if (site != null) {
            if (site.data.chainMapRolled) return;
            site.data.chainMapRolled = true;
            this.sites.markDirty();
        }
        if (r.nextDouble() >= this.balance.chainMapChance || !mapAllowed(site)) return;
        Site exclude = site == null ? null : this.sites.churchOf(site);       // angebauter Friedhof: nicht die eigene Kirche
        ItemStack map = explorerMap(from, target, mapKey(target), exclude);
        if (map == null) return;
        event.getLoot().add(map);
        countMap(site);
    }

    /**
     * Erkundungskarte wie in Vanilla: Massstab 1:2, Ausschnitt so ausgerichtet wie bei Vanilla-Karten,
     * rotes X ueber dem naechsten Ort dieses Typs. Null, wenn im Umkreis keiner liegt.
     */
    public ItemStack explorerMap(Location from, SiteType target, String nameKey) {
        return explorerMap(from, target, nameKey, null);
    }

    /** Wie oben, ohne den Ort {@code exclude} (KL3). Gesucht wird nur in der Welt von {@code from} (GR3). */
    public ItemStack explorerMap(Location from, SiteType target, String nameKey, Site exclude) {
        World w = from.getWorld();
        if (w == null || this.sites.locator() == null) return null;
        // 0.12.0-d: eigene Ortssuche (aus dem Welt-Seed, ohne Chunks) statt locateNearestStructure, das im Hauptthread
        // Chunkdaten liest und beim Oeffnen einer Truhe den Server sekundenlang anhalten kann. Gebaute Orte zeigen auf
        // die tatsaechliche Stelle, verworfene Vorschlaege werden uebersprungen.
        int radius = MAP_SEARCH_RADIUS * 16 * (target == SiteType.MONASTERY ? 2 : 1);   // Kloster: seltener, doppelter Suchradius
        SiteLocator.Hit hit = this.sites.locator().nearest(w, from.getBlockX(), from.getBlockZ(), target, radius, exclude);
        if (hit == null) return null;
        // NE7 (0.42): Im Nether zeigt die Karte nur Fels; die Hoehe des Ziels steht deshalb auf der Karte.
        return mapTo(new Location(w, hit.x(), hit.y(), hit.z()), Component.translatable(nameKey, mapFallback(nameKey)),
                Realm.of(w) == Realm.NETHER ? java.util.List.of("Im Nether, etwa auf Höhe y " + hit.y()) : java.util.List.of());
    }

    /** Karte (Massstab 1:2, ausgerichtet wie Vanilla-Karten) mit rotem X auf {@code t}, Name und Textzeilen. */
    public static ItemStack mapTo(Location t, Component name, java.util.List<String> lines) {
        int size = 128 << 1;
        MapView view = Bukkit.createMap(t.getWorld());
        view.setScale(MapView.Scale.CLOSE);
        view.setCenterX(Math.floorDiv(t.getBlockX() + 64, size) * size + size / 2 - 64);
        view.setCenterZ(Math.floorDiv(t.getBlockZ() + 64, size) * size + size / 2 - 64);
        view.setTrackingPosition(true);
        view.setUnlimitedTracking(true);
        ItemStack map = ItemStack.of(Material.FILLED_MAP);
        map.setData(DataComponentTypes.MAP_ID, MapId.mapId(view.getId()));
        map.setData(DataComponentTypes.MAP_DECORATIONS, MapDecorations.mapDecorations(Map.of("+",
                MapDecorations.decorationEntry(MapCursor.Type.RED_X, t.getX(), t.getZ(), 180f))));
        map.setData(DataComponentTypes.ITEM_NAME, name);
        if (!lines.isEmpty()) {
            java.util.List<Component> lore = new java.util.ArrayList<>();
            for (String l : lines) lore.add(Component.text(l, net.kyori.adventure.text.format.NamedTextColor.GRAY)
                    .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
            map.setData(DataComponentTypes.LORE, io.papermc.paper.datacomponent.item.ItemLore.lore(lore));
        }
        return map;
    }
}
