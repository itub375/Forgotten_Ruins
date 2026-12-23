package de.patrick.forgottenruins.follower;

import de.patrick.forgottenruins.BalanceFile;
import de.patrick.forgottenruins.codex.CodexManager;
import de.patrick.forgottenruins.item.CustomItems;
import de.patrick.forgottenruins.servant.ServantManager;
import de.patrick.forgottenruins.site.Realm;
import de.patrick.forgottenruins.site.RuinLoot;
import de.patrick.forgottenruins.site.SiteManager;
import de.patrick.forgottenruins.site.SiteType;
import de.patrick.forgottenruins.statue.StatueKind;
import de.patrick.forgottenruins.statue.StatueManager;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.Keyed;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.type.Bed;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.generator.structure.GeneratedStructure;
import org.bukkit.generator.structure.StructurePiece;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * TP1 (0.76): die Anhaenger – Kreuzritter (Engel-Seite) und Satanisten (Teufel-Seite) als neue Dorfbewohner-Berufe.
 * <ul>
 *   <li><b>Koerper:</b> ein unsichtbarer Dorfbewohner (Beruf Nitwit, damit er keine Vanilla-Arbeitsplaetze nimmt), darueber
 *       ein Item-Display mit der Figur (Haltungen bereit / Schritt A / Schritt B, liegend im Bett).</li>
 *   <li><b>Handel</b> mit eigenen Angeboten und Stufen 1–5 (Stufenaufstieg wie bei Vanilla ueber die Handels-XP):
 *       1 Codex · 2 Zerfallstraenke, Karten zu Altar und Friedhof · 3 Karte zur Kirche · 4 Karte zum Kloster ·
 *       5 zwei verschiedene Totems (Statuen ihrer Seite, ohne Michael/Behemoth). Nachschub am eigenen Buchstand.</li>
 *   <li><b>Erscheinen:</b> Kreuzritter mit Engelsstand in Doerfern, Satanisten mit Teufelsstand an kaputten Portalen
 *       (je mit Wahrscheinlichkeit, hoechstens 3 bzw. 2). Ein arbeitsloser Dorfbewohner neben einem freien Buchstand
 *       nimmt den Beruf an.</li>
 *   <li><b>Verhalten:</b> greifen nie an. Schlaegt ein Spieler sie, erscheint mit 5 % ein Engel bzw. Teufel (Diener).
 *       Satanisten werden von anderen Mobs nicht angegriffen.</li>
 * </ul>
 */
public final class Followers implements Listener {

    private static final TextColor GOLD = TextColor.color(0xC9A227);
    /**
     * 0.99.2: Minecraft zeichnet Dorfbewohner und Illager mit 0,9375 (34 px hoch = 1,99 Bloecke). Die Anhaenger hatten
     * Massstab 1 (2,13 Bloecke) und wirkten groesser als die Dorfbewohner daneben; jetzt genau gleich gross.
     */
    private static final float VILLAGER_SCALE = 0.9375f;
    private static final float MODEL_CENTER_Y = 1.25f, MODEL_SCALE = 2.0f;

    /** Massstab der Figur: Kreuzritter wie ein Dorfbewohner, Satanisten unveraendert. */
    private static float size(FollowerKind k) {
        return k == FollowerKind.KREUZRITTER ? VILLAGER_SCALE : 1f;
    }
    private static final Matrix4f ITEM_FLIP = new Matrix4f().rotateY((float) Math.PI);
    private static final int POSE_IDLE = 0, POSE_STEP_A = 1, POSE_STEP_B = 2;
    private static NamespacedKey keyBlankStatic;

    private final JavaPlugin plugin;
    private final BookStands stands;
    private final CustomItems items;
    private final StatueManager statues;
    private final SiteManager sites;
    private final ServantManager servants;
    private final CodexManager codex;

    final NamespacedKey keyKind, keyStand, keyTrades, keyLevel, keyRestock, keyDisplay, keyBlank, keyDone, keyPending, keySettled, keyRolled;

    /** geladene Anhaenger mit ihrer Anzeige. */
    private final Map<UUID, Tracked> tracked = new HashMap<>();
    /** Orte, deren Mitte noch nicht geladen war: Ziel-Chunk -> Auftraege (Welt-PDC, Schluessel {@link #keyPending}). */
    private int slowTick;

    private static final class Tracked {
        final Villager body;
        final FollowerKind kind;
        ItemDisplay display;
        int pose = -1, step;
        double lx = Double.NaN, lz;
        float yaw = Float.NaN;
        boolean lying;

        Tracked(Villager body, FollowerKind kind) {
            this.body = body;
            this.kind = kind;
        }
    }

    public Followers(JavaPlugin plugin, BookStands stands, CustomItems items, StatueManager statues, SiteManager sites,
                     ServantManager servants, CodexManager codex) {
        this.plugin = plugin;
        this.stands = stands;
        this.items = items;
        this.statues = statues;
        this.sites = sites;
        this.servants = servants;
        this.codex = codex;
        this.keyKind = new NamespacedKey(plugin, "follower");
        this.keyStand = new NamespacedKey(plugin, "follower_stand");
        this.keyTrades = new NamespacedKey(plugin, "follower_trades");
        this.keyLevel = new NamespacedKey(plugin, "follower_level");
        this.keyRestock = new NamespacedKey(plugin, "follower_restock");
        this.keyDisplay = new NamespacedKey(plugin, "follower_display");
        this.keyBlank = new NamespacedKey(plugin, "codex_blank");
        this.keyDone = new NamespacedKey(plugin, "follower_sites_done");
        this.keyPending = new NamespacedKey(plugin, "follower_sites_pending");
        this.keySettled = new NamespacedKey(plugin, "follower_sites_settled");
        this.keyRolled = new NamespacedKey(plugin, "lectern_rolled");
        keyBlankStatic = this.keyBlank;
    }

    public BookStands stands() {
        return this.stands;
    }

    // =====================================================================
    // Erkennen, Verfolgen
    // =====================================================================

    public FollowerKind kindOf(Entity e) {
        if (!(e instanceof Villager)) return null;
        return FollowerKind.byId(e.getPersistentDataContainer().get(this.keyKind, PersistentDataType.STRING));
    }

    private void track(Villager v) {
        FollowerKind k = kindOf(v);
        if (k == null || this.tracked.containsKey(v.getUniqueId())) return;
        this.tracked.put(v.getUniqueId(), new Tracked(v, k));
    }

    private void untrack(UUID id) {
        Tracked t = this.tracked.remove(id);
        if (t != null && t.display != null) t.display.remove();
    }

    public void adoptLoaded() {
        for (World w : Bukkit.getWorlds()) {
            for (ItemDisplay d : w.getEntitiesByClass(ItemDisplay.class)) {               // Reste alter Anzeigen
                if (d.getPersistentDataContainer().has(this.keyDisplay, PersistentDataType.BYTE)) d.remove();
            }
            for (Villager v : w.getEntitiesByClass(Villager.class)) track(v);
        }
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity e : event.getEntities()) {
            if (e instanceof Villager v) track(v);
            else if (e instanceof ItemDisplay d && d.getPersistentDataContainer().has(this.keyDisplay, PersistentDataType.BYTE)) d.remove();
        }
    }

    @EventHandler
    public void onEntitiesUnload(EntitiesUnloadEvent event) {
        for (Entity e : event.getEntities()) if (e instanceof Villager) untrack(e.getUniqueId());
    }

    @EventHandler
    public void onRemove(EntityRemoveEvent event) {
        if (event.getEntity() instanceof Villager) untrack(event.getEntity().getUniqueId());
    }

    public void shutdown() {
        for (Tracked t : this.tracked.values()) if (t.display != null) t.display.remove();
        this.tracked.clear();
    }

    public int count() {
        return this.tracked.size();
    }

    // =====================================================================
    // Erzeugen
    // =====================================================================

    /** Neuer Anhaenger an dieser Stelle, verbunden mit dem Stand (darf null sein). */
    public Villager spawn(Location at, FollowerKind kind, BookStands.Stand stand) {
        Villager v = at.getWorld().spawn(at, Villager.class, e -> {
            e.setAdult();
            e.setProfession(Villager.Profession.NITWIT);
        });
        makeFollower(v, kind, stand);
        appear(v.getLocation(), kind);
        return v;
    }

    /** Einen Dorfbewohner zum Anhaenger machen (neu oder bekehrt). */
    private void makeFollower(Villager v, FollowerKind kind, BookStands.Stand stand) {
        v.setProfession(Villager.Profession.NITWIT);
        v.setVillagerLevel(1);
        v.setVillagerExperience(0);
        v.setRecipes(new ArrayList<>());
        v.setInvisible(true);
        v.setPersistent(true);
        v.setRemoveWhenFarAway(false);
        v.customName(Component.text(kind.displayName));
        v.setCustomNameVisible(false);
        if (kind == FollowerKind.SATANIST) {
            v.setSilent(true);                                              // eigene Laute (Illager), siehe ambient()
            v.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, PotionEffect.INFINITE_DURATION, 0, false, false));
        }
        PersistentDataContainer pdc = v.getPersistentDataContainer();
        pdc.set(this.keyKind, PersistentDataType.STRING, kind.id());
        if (stand != null) pdc.set(this.keyStand, PersistentDataType.STRING, stand.id());
        pdc.remove(this.keyTrades);
        pdc.set(this.keyLevel, PersistentDataType.INTEGER, 0);
        pdc.set(this.keyRestock, PersistentDataType.LONG, v.getWorld().getFullTime());
        ensureTrades(v, kind, stand == null ? v.getLocation() : stand.center());
        track(v);
    }

    private static void appear(Location at, FollowerKind kind) {
        World w = at.getWorld();
        if (kind == FollowerKind.KREUZRITTER) {
            w.spawnParticle(Particle.END_ROD, at.clone().add(0, 1.0, 0), 16, 0.3, 0.8, 0.3, 0.03);
            w.playSound(at, "minecraft:block.amethyst_block.chime", SoundCategory.NEUTRAL, 1f, 1.2f);
        } else {
            w.spawnParticle(Particle.LARGE_SMOKE, at.clone().add(0, 1.0, 0), 14, 0.3, 0.8, 0.3, 0.01);
            w.spawnParticle(Particle.SMALL_FLAME, at.clone().add(0, 0.4, 0), 12, 0.3, 0.2, 0.3, 0.01);
            w.playSound(at, "minecraft:entity.evoker.prepare_summon", SoundCategory.NEUTRAL, 0.7f, 0.8f);
        }
    }

    // =====================================================================
    // Handel
    // =====================================================================

    private record Trade(String id, int level) {}

    /** Angebote je Stufe. Totems: zwei verschiedene Figuren, beim ersten Erreichen von Stufe 5 ausgewuerfelt. */
    private List<Trade> plan(FollowerKind kind) {
        return List.of(new Trade("codex", 1), new Trade("decay", 2), new Trade("map_shrine", 2), new Trade("map_graveyard", 2),
                new Trade("page_2", 2), new Trade("map_church", 3), new Trade("page_3", 3), new Trade("map_monastery", 4),
                new Trade("page_4", 4), new Trade("totem_a", 5), new Trade("totem_b", 5), new Trade("page_5", 5), new Trade("skin", 5));
    }

    private static List<String> split(String raw) {
        List<String> out = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return out;
        Collections.addAll(out, raw.split(","));
        return out;
    }

    /** Fehlende Angebote bis zur aktuellen Stufe ergaenzen (Karten ohne Ort werden spaeter noch einmal versucht). */
    private void ensureTrades(Villager v, FollowerKind kind, Location from) {
        PersistentDataContainer pdc = v.getPersistentDataContainer();
        List<String> have = split(pdc.get(this.keyTrades, PersistentDataType.STRING));
        int level = Math.max(1, Math.min(5, v.getVillagerLevel()));
        List<MerchantRecipe> recipes = new ArrayList<>(v.getRecipes());
        boolean changed = false;
        List<Integer> totemPool = null;
        for (Trade t : plan(kind)) {
            if (t.level > level) continue;
            boolean present = false;
            for (String h : have) if (h.equals(t.id) || h.startsWith(t.id + ":")) present = true;
            if (present) continue;
            String id = t.id;
            if (t.id.startsWith("totem")) {
                if (totemPool == null) totemPool = totemPool(kind, have);
                if (totemPool.isEmpty()) continue;
                id = t.id + ":" + totemPool.remove(0);
            }
            MerchantRecipe r = build(id, kind, from);
            if (r == null) continue;
            recipes.add(r);
            have.add(id);
            changed = true;
        }
        if (changed) {
            v.setRecipes(recipes);
            pdc.set(this.keyTrades, PersistentDataType.STRING, String.join(",", have));
        }
        pdc.set(this.keyLevel, PersistentDataType.INTEGER, level);
    }

    /** Figuren der eigenen Seite (v0–v5, ohne Mini-Bosse) in zufaelliger Reihenfolge, ohne schon angebotene. */
    private List<Integer> totemPool(FollowerKind kind, List<String> have) {
        int n = Math.max(1, Math.min(de.patrick.forgottenruins.statue.Figures.MAX_VARIANTS, this.statues.models().variantCount(kind.side)));
        List<Integer> pool = new ArrayList<>();
        for (int i = 0; i < n; i++) pool.add(i);
        for (String h : have) {
            int c = h.indexOf(':');
            if (h.startsWith("totem") && c > 0) pool.remove(Integer.valueOf(Integer.parseInt(h.substring(c + 1))));
        }
        Collections.shuffle(pool);
        return pool;
    }

    private MerchantRecipe build(String id, FollowerKind kind, Location from) {
        String base = id.contains(":") ? id.substring(0, id.indexOf(':')) : id;
        String path = "anhaenger.trades." + base + ".";
        ItemStack result;
        ItemStack extra = null;
        switch (base) {
            case "codex" -> {
                result = blankCodex();
                extra = new ItemStack(Material.BOOK);
            }
            case "decay" -> result = this.items.decayPotion();
            case "map_shrine", "map_graveyard", "map_church", "map_monastery" -> {
                SiteType target = switch (base) {
                    case "map_shrine" -> SiteType.SHRINE;
                    case "map_graveyard" -> SiteType.GRAVEYARD;
                    case "map_church" -> SiteType.CHURCH;
                    default -> SiteType.MONASTERY;
                };
                if (Realm.of(from.getWorld()) == Realm.NETHER && target.netherStructure == null) return null;   // kein Nether-Friedhof
                RuinLoot loot = this.sites.loot();
                result = loot == null ? null : loot.explorerMap(from, target, RuinLoot.mapKey(target));
                if (result == null) return null;
                extra = new ItemStack(Material.COMPASS);
            }
            case "page_2", "page_3", "page_4", "page_5" -> {
                if (this.codex == null || this.codex.pages() == null) return null;
                List<String> pool = pagePool(kind, base.charAt(5) - '0');
                if (pool.isEmpty()) return null;
                de.patrick.forgottenruins.codex.CodexPages.Page page =
                        de.patrick.forgottenruins.codex.CodexPages.byId(pool.get(ThreadLocalRandom.current().nextInt(pool.size())));
                if (page == null) return null;
                result = this.codex.pages().create(page);
            }
            case "skin" -> result = CodexSkins.item(kind);
            case "totem_a", "totem_b" -> {
                int variant = Integer.parseInt(id.substring(id.indexOf(':') + 1));
                result = this.items.trophy(kind.side, variant, false);
            }
            default -> {
                return null;
            }
        }
        int price = Math.max(1, Math.min(64, BalanceFile.i(path + "emeralds", defaultPrice(base))));
        int uses = Math.max(1, BalanceFile.i(path + "max-uses", defaultUses(base)));
        int xp = Math.max(0, BalanceFile.i(path + "xp", defaultXp(base)));
        MerchantRecipe r = new MerchantRecipe(result, 0, uses, true, xp, 0.05f);
        // Stufe 5: die wichtigen Seiten gibt es nicht immer (bei jedem Nachschub neu gewuerfelt)
        if (base.equals("page_5") && ThreadLocalRandom.current().nextDouble() >= BalanceFile.d(path + "chance", 0.3)) r.setUses(uses);
        r.addIngredient(new ItemStack(Material.EMERALD, price));
        if (extra != null) r.addIngredient(extra);
        return r;
    }

    /**
     * Seiten je Stufe (TP1b): 2 Strukturen und Allgemeines · 3 Himmel bzw. Hoelle · 4 Diener · 5 Mini-Boss und Boss.
     * Kreuzritter verkaufen die Engel-Seite, Satanisten die Teufel-Seite; Kapitel 1 haben beide.
     */
    private static List<String> pagePool(FollowerKind kind, int level) {
        boolean angel = kind == FollowerKind.KREUZRITTER;
        return switch (level) {
            case 2 -> {
                List<String> l = new ArrayList<>(List.of("ruinen", "karten", "statuen", "zerfallstrank", "totems", "heilige_glocke"));
                l.addAll(angel ? List.of("altaere_oberwelt", "friedhoefe_oberwelt", "kirchen_oberwelt", "kloster_oberwelt", "totems_engel",
                        "daemonenschlaechter", "schutz_gabriels")
                        : List.of("altaere_nether", "kirchen_nether", "kloster_nether", "totems_teufel", "blutsauger", "beelzebubs_fliegen"));
                yield l;
            }
            case 3 -> angel ? List.of("himmel", "kathedrale_himmel") : List.of("hoelle", "kathedrale_hoelle");
            case 4 -> angel ? List.of("engel", "kleine_engel", "mittlere_engel", "uriel", "azrael", "jophiel", "raphael", "gabriel", "camael")
                    : List.of("teufel", "kleine_teufel", "mittlere_teufel", "asmoday", "aym", "amon", "focalor", "morax", "malphas");
            case 5 -> angel ? List.of("michael", "ophaniel") : List.of("behemoth", "satan");
            default -> List.of();
        };
    }

    /** Beim Nachschub: neue Seiten (und ob es Stufe 5 gerade gibt). Reihenfolge der Angebote = Reihenfolge der Kennungen. */
    private void rerollPages(Villager v, FollowerKind kind, Location from) {
        List<String> have = split(v.getPersistentDataContainer().get(this.keyTrades, PersistentDataType.STRING));
        List<MerchantRecipe> recipes = new ArrayList<>(v.getRecipes());
        if (have.size() != recipes.size()) return;                     // nicht von uns verwaltet (z. B. alter Stand)
        boolean changed = false;
        for (int i = 0; i < have.size(); i++) {
            if (!have.get(i).startsWith("page_")) continue;
            MerchantRecipe r = build(have.get(i), kind, from);
            if (r == null) continue;
            recipes.set(i, r);
            changed = true;
        }
        if (changed) v.setRecipes(recipes);
    }

    private static int defaultPrice(String id) {
        return switch (id) {
            case "codex" -> 10;
            case "decay" -> 6;
            case "page_2" -> 6;
            case "page_3" -> 10;
            case "page_4" -> 14;
            case "page_5" -> 28;
            case "skin" -> 40;
            case "map_shrine" -> 8;
            case "map_graveyard" -> 10;
            case "map_church" -> 14;
            case "map_monastery" -> 22;
            default -> 48;
        };
    }

    private static int defaultUses(String id) {
        return switch (id) {
            case "codex" -> 3;
            case "decay" -> 8;
            case "page_2", "page_3", "page_4" -> 2;
            case "totem_a", "totem_b", "page_5", "skin" -> 1;
            default -> 3;
        };
    }

    private static int defaultXp(String id) {
        return switch (id) {
            case "codex" -> 10;
            case "decay" -> 5;
            case "map_shrine", "map_graveyard" -> 10;
            case "map_church" -> 15;
            case "map_monastery" -> 20;
            case "page_2" -> 5;
            case "page_3" -> 10;
            case "page_4" -> 15;
            default -> 0;
        };
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        FollowerKind k = kindOf(event.getRightClicked());
        if (k == null) return;
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) return;
        Villager v = (Villager) event.getRightClicked();
        if (v.isSleeping() || v.isTrading()) return;
        String standId = v.getPersistentDataContainer().get(this.keyStand, PersistentDataType.STRING);
        BookStands.Stand s = this.stands.byId(standId);
        ensureTrades(v, k, s == null ? v.getLocation() : s.center());
        if (v.getRecipes().isEmpty()) {
            v.shakeHead();
            return;
        }
        event.getPlayer().openMerchant(v, false);
        if (k == FollowerKind.SATANIST) v.getWorld().playSound(v.getLocation(), "minecraft:entity.evoker.ambient", SoundCategory.NEUTRAL, 0.8f, 0.9f);
    }

    // =====================================================================
    // Unbeschriebener Codex (Handelsware der Stufe 1)
    // =====================================================================

    public ItemStack blankCodex() {
        ItemStack s = ItemStack.of(Material.PAPER);
        s.setData(DataComponentTypes.ITEM_MODEL, Key.key("minecraft", "book"));
        s.setData(DataComponentTypes.ITEM_NAME, Component.text("Unbeschriebener Codex"));
        s.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        s.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        s.setData(DataComponentTypes.LORE, ItemLore.lore(List.of(
                Component.text("Rechtsklick: wird zu deinem Codex.", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("Jeder Spieler kann nur einen Codex besitzen.", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, true))));
        s.editPersistentDataContainer(pdc -> pdc.set(this.keyBlank, PersistentDataType.BYTE, (byte) 1));
        return s;
    }

    static boolean isBlankCodex(ItemStack s) {
        return keyBlankStatic != null && s != null && !s.isEmpty() && s.hasItemMeta()
                && s.getPersistentDataContainer().has(keyBlankStatic, PersistentDataType.BYTE);
    }

    /** TP1b (0.77): Rechtsklick bindet den gekauften Codex an den Spieler – nur, wenn er noch keinen hat. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onUseBlank(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack hand = event.getItem();
        if (!isBlankCodex(hand)) return;
        event.setCancelled(true);
        Player p = event.getPlayer();
        if (this.codex == null || this.codex.store().failOpen()) return;
        if (this.codex.hasCodex(p.getUniqueId())) {
            p.sendActionBar(Component.text("Du besitzt bereits einen Codex.", NamedTextColor.GRAY));
            return;
        }
        hand.setAmount(hand.getAmount() - 1);
        this.codex.giveFirst(p);
        p.getWorld().spawnParticle(Particle.ENCHANT, p.getLocation().add(0, 1.2, 0), 40, 0.4, 0.6, 0.4, 0.8);
    }

    // =====================================================================
    // Schaden, Ziele, Verwandlung
    // =====================================================================

    private static Player attacker(Entity damager) {
        if (damager instanceof Player p) return p;
        if (damager instanceof Projectile pr && pr.getShooter() instanceof Player p) return p;
        return null;
    }

    /** Satanisten: kein Schaden von anderen Mobs (auch nicht von deren Geschossen). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMobDamage(EntityDamageByEntityEvent event) {
        FollowerKind k = kindOf(event.getEntity());
        if (k != FollowerKind.SATANIST) return;
        if (attacker(event.getDamager()) != null) return;
        Entity src = event.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Entity sh ? sh : event.getDamager();
        if (src instanceof LivingEntity) event.setCancelled(true);
    }

    /** 5 %: Ein Spieler schlaegt einen Anhaenger, und ein Engel bzw. Teufel erscheint und greift ihn an. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerHit(EntityDamageByEntityEvent event) {
        FollowerKind k = kindOf(event.getEntity());
        if (k == null) return;
        Player p = attacker(event.getDamager());
        if (p == null || p.getGameMode() == org.bukkit.GameMode.SPECTATOR) return;
        double chance = BalanceFile.d("anhaenger.servant-chance", 0.05);
        if (ThreadLocalRandom.current().nextDouble() >= chance) return;
        Location at = event.getEntity().getLocation();
        Location spot = freeSpotNear(at, 2, 4);
        if (spot == null) spot = at;
        int variant = this.servants.pickFigure("anhaenger.servant-figures." + k.side.id(), k.side);
        this.servants.spawn(spot, k.side, variant, p, null);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTarget(EntityTargetEvent event) {
        if (kindOf(event.getTarget()) != FollowerKind.SATANIST) return;
        if (event.getEntity() instanceof Player) return;
        event.setCancelled(true);
    }

    /** Keine Zombie-Dorfbewohner oder Hexen aus Anhaengern. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {
        if (kindOf(event.getEntity()) != null) event.setCancelled(true);
    }

    // =====================================================================
    // Tick: Anzeige jeden Tick, Leine/Nachschub/Bekehren alle 2 s
    // =====================================================================

    public void tick() {
        for (Iterator<Tracked> it = this.tracked.values().iterator(); it.hasNext(); ) {
            Tracked t = it.next();
            if (!t.body.isValid()) {
                if (t.display != null) t.display.remove();
                it.remove();
                continue;
            }
            render(t);
        }
        if (this.slowTick % 10 == 0) this.stands.lookTick();
        if (this.slowTick % 4 == 0) this.stands.particleTick();   // 0.95
        if (++this.slowTick % 40 == 0) {
            for (Tracked t : List.copyOf(this.tracked.values())) slow(t);
            this.stands.sync();
            convertNearStands();
        }
    }

    private Key model(FollowerKind k, int pose) {
        return Key.key("forgotten_ruins", "anhaenger/" + k.id() + "_" + pose);
    }

    private void render(Tracked t) {
        Villager v = t.body;
        Location loc = v.getLocation();
        if (t.display == null || !t.display.isValid()) {
            Location at = loc.clone();
            at.setYaw(0);
            at.setPitch(0);
            t.pose = -1;
            t.yaw = Float.NaN;
            t.display = v.getWorld().spawn(at, ItemDisplay.class, e -> {
                e.setPersistent(false);
                e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                e.setBillboard(Display.Billboard.FIXED);
                e.setViewRange((float) BalanceFile.d("anhaenger.view-range", 1.0));
                e.setTeleportDuration(2);
                e.getPersistentDataContainer().set(this.keyDisplay, PersistentDataType.BYTE, (byte) 1);
            });
        }
        // Haltung: gehen, wenn er sich seit dem letzten Tick bewegt hat
        double moved = Double.isNaN(t.lx) ? 0 : Math.hypot(loc.getX() - t.lx, loc.getZ() - t.lz);
        t.lx = loc.getX();
        t.lz = loc.getZ();
        int pose;
        if (moved > 0.015 && !v.isSleeping()) {
            t.step++;
            pose = (t.step / 6) % 2 == 0 ? POSE_STEP_A : POSE_STEP_B;
        } else {
            t.step = 0;
            pose = POSE_IDLE;
        }
        if (pose != t.pose) {
            ItemStack stack = ItemStack.of(Material.PAPER);
            stack.setData(DataComponentTypes.ITEM_MODEL, model(t.kind, pose));
            t.display.setItemStack(stack);
            t.pose = pose;
        }
        Location at = loc.clone();
        at.setYaw(0);
        at.setPitch(0);
        if (t.display.getLocation().distanceSquared(at) > 1.0e-4) t.display.teleport(at);
        // Drehung (Koerper) bzw. liegend im Bett
        boolean lying = v.isSleeping();
        float yaw = v.getBodyYaw();
        if (lying != t.lying || Float.isNaN(t.yaw) || Math.abs(yaw - t.yaw) > 0.5f) {
            t.lying = lying;
            t.yaw = yaw;
            float k = size(t.kind);
            Matrix4f m = lying ? lyingMatrix(v, k) : null;
            if (m == null) {
                m = new Matrix4f().rotateY((float) Math.toRadians(180.0 - yaw))
                        .translate(0f, MODEL_CENTER_Y * k, 0f).scale(MODEL_SCALE * k).mul(ITEM_FLIP);
            }
            t.display.setInterpolationDelay(0);
            t.display.setInterpolationDuration(lying ? 0 : 2);
            t.display.setTransformationMatrix(m);
        }
    }

    /** Im Bett: auf dem Ruecken, Kopf zum Kopfende. Null, wenn kein Bett zu finden ist. */
    private static Matrix4f lyingMatrix(Villager v, float k) {
        Block b = v.getLocation().getBlock();
        if (!(b.getBlockData() instanceof Bed)) b = b.getRelative(0, -1, 0);
        if (!(b.getBlockData() instanceof Bed bed)) return null;
        org.bukkit.block.BlockFace f = bed.getFacing();
        double fx = f.getModX(), fz = f.getModZ();
        // Blickrichtung der stehenden Figur entgegen dem Kopfende, dann nach hinten gekippt
        float headYaw = (float) Math.toDegrees(Math.atan2(-fx, fz));
        float yaw = headYaw + 180f;
        Location loc = v.getLocation();
        double bx = b.getX() + 0.5, bz = b.getZ() + 0.5;
        if (bed.getPart() == Bed.Part.FOOT) {
            bx += fx;
            bz += fz;
        }
        // Fuesse am Fussende: vom Kopfkissen 1,4 Bloecke zurueck
        float ox = (float) (bx - fx * 1.4 - loc.getX()), oz = (float) (bz - fz * 1.4 - loc.getZ());
        float oy = (float) (b.getY() + 0.5625 + 0.22 - loc.getY());
        return new Matrix4f().translate(ox, oy, oz).rotateY((float) Math.toRadians(180.0 - yaw))
                .rotateX((float) Math.toRadians(90)).translate(0f, MODEL_CENTER_Y * k, 0f).scale(MODEL_SCALE * k).mul(ITEM_FLIP);
    }

    private void slow(Tracked t) {
        Villager v = t.body;
        if (!v.isValid()) return;
        PersistentDataContainer pdc = v.getPersistentDataContainer();
        String standId = pdc.get(this.keyStand, PersistentDataType.STRING);
        BookStands.Stand s = this.stands.byId(standId);
        if (s == null && (standId == null || BookStands.chunkLoaded(standId))) {
            // Stand abgebaut oder nie gehabt: an einen anderen Stand derselben Art in der Naehe binden
            BookStands.Stand other = this.stands.nearest(v.getLocation(), t.kind, BalanceFile.d("anhaenger.relink-range", 32));
            if (other != null) {
                pdc.set(this.keyStand, PersistentDataType.STRING, other.id());
                s = other;
            }
        }
        // Stufe gestiegen? Neue Angebote
        int stored = pdc.getOrDefault(this.keyLevel, PersistentDataType.INTEGER, 0);
        if (v.getVillagerLevel() != stored && !v.isTrading()) ensureTrades(v, t.kind, s == null ? v.getLocation() : s.center());
        if (s == null || s.world() != v.getWorld()) return;
        double d = v.getLocation().distance(s.center());
        // Nachschub am Stand (wie Vanilla am Arbeitsplatz), Karten ohne Ort neu versuchen
        long now = v.getWorld().getFullTime();
        long last = pdc.getOrDefault(this.keyRestock, PersistentDataType.LONG, 0L);
        long every = Math.max(20L, (long) (BalanceFile.d("anhaenger.restock-minutes", 10) * 1200));
        if (now - last >= every && d <= BalanceFile.d("anhaenger.restock-range", 16) && !v.isTrading()) {
            v.restock();
            rerollPages(v, t.kind, s.center());
            ensureTrades(v, t.kind, s.center());
            pdc.set(this.keyRestock, PersistentDataType.LONG, now);
            if (v.getRecipes().size() > 0) v.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, v.getLocation().add(0, 2, 0), 4, 0.3, 0.2, 0.3, 0);
        }
        // Leine: nicht zu weit vom Stand weg (Satanisten bleiben nah am Portal)
        double leash = BalanceFile.d(t.kind.path() + "leash", t.kind == FollowerKind.SATANIST ? 10 : 24);
        if (d > leash * 2.5 && !v.isTrading()) {
            Location back = freeSpotNear(s.center(), 1, 3);
            if (back != null) v.teleport(back);
        } else if (d > leash && !v.isTrading() && !v.isSleeping()) {
            v.getPathfinder().moveTo(s.center(), 0.6);
        }
        // Satanisten: ab und zu ein Laut wie ein Illager
        if (t.kind == FollowerKind.SATANIST && ThreadLocalRandom.current().nextDouble() < 0.12) {
            v.getWorld().playSound(v.getLocation(), "minecraft:entity.evoker.ambient", SoundCategory.NEUTRAL, 0.7f, 0.85f);
        }
    }

    /** Ein arbeitsloser Dorfbewohner neben einem Buchstand ohne Anhaenger nimmt den Beruf an. */
    private void convertNearStands() {
        double range = BalanceFile.d("anhaenger.convert-range", 8);
        if (range <= 0) return;
        Set<String> busy = new HashSet<>();
        for (Tracked t : this.tracked.values()) {
            String id = t.body.getPersistentDataContainer().get(this.keyStand, PersistentDataType.STRING);
            if (id != null) busy.add(id);
        }
        for (BookStands.Stand s : this.stands.loadedStands()) {
            if (busy.contains(s.id())) continue;
            Location c = s.center();
            Villager best = null;
            double bd = range * range;
            for (Villager v : c.getWorld().getNearbyEntitiesByType(Villager.class, c, range)) {
                if (kindOf(v) != null || !v.isAdult() || v.isTrading() || v.isSleeping()) continue;
                if (v.getProfession() != Villager.Profession.NONE) continue;
                if (s.id().equals(v.getPersistentDataContainer().get(this.stands.keyRefused, PersistentDataType.STRING))) continue;
                double dd = v.getLocation().distanceSquared(c);
                if (dd < bd) {
                    bd = dd;
                    best = v;
                }
            }
            if (best == null) continue;
            // 0.99.7: einmal je Dorfbewohner und Stand wuerfeln (anhaenger.stand-chance); neu gesetzter Stand = neuer Wurf
            if (ThreadLocalRandom.current().nextDouble() >= BalanceFile.d("anhaenger.stand-chance", 1.0)) {
                best.getPersistentDataContainer().set(this.stands.keyRefused, PersistentDataType.STRING, s.id());
                continue;
            }
            best.getPersistentDataContainer().remove(this.stands.keyRefused);
            makeFollower(best, s.kind(), s);
            appear(best.getLocation(), s.kind());
            busy.add(s.id());
        }
    }

    /**
     * 0.99.6: Nimmt ein Dorfbewohner ein Lesepult als Arbeitsplatz, wird er mit {@code anhaenger.lectern-chance} Kreuzritter
     * oder Satanist (halb/halb) und das Pult zum Engels- bzw. Teufelsstand. Gewuerfelt wird einmal je gesetztem Pult (im
     * Pult gemerkt); wer es abbaut und neu setzt, wuerfelt neu.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLecternJob(org.bukkit.event.entity.VillagerCareerChangeEvent event) {
        if (event.getReason() != org.bukkit.event.entity.VillagerCareerChangeEvent.ChangeReason.EMPLOYED) return;
        if (event.getProfession() != Villager.Profession.LIBRARIAN || kindOf(event.getEntity()) != null) return;
        Villager v = event.getEntity();
        Bukkit.getScheduler().runTask(this.plugin, () -> rollLectern(v));
    }

    private void rollLectern(Villager v) {
        if (!v.isValid() || !v.isAdult() || v.isTrading() || kindOf(v) != null || v.getProfession() != Villager.Profession.LIBRARIAN) return;
        Location job = v.getMemory(org.bukkit.entity.memory.MemoryKey.JOB_SITE);
        if (job == null || job.getWorld() != v.getWorld() || !job.isChunkLoaded()) return;
        Block b = job.getBlock();
        if (b.getType() != Material.LECTERN || !(b.getState() instanceof org.bukkit.block.Lectern lectern)) return;
        if (lectern.getPersistentDataContainer().has(this.keyRolled, PersistentDataType.BYTE)) return;
        ItemStack book = lectern.getInventory().getItem(0);
        if (book != null && !book.isEmpty()) return;                       // liegt ein Buch darauf, bleibt das Pult, wie es ist
        if (ThreadLocalRandom.current().nextDouble() >= BalanceFile.d("anhaenger.lectern-chance", 0.075)) {
            lectern.getPersistentDataContainer().set(this.keyRolled, PersistentDataType.BYTE, (byte) 1);
            lectern.update(true, false);
            return;
        }
        FollowerKind k = ThreadLocalRandom.current().nextBoolean() ? FollowerKind.KREUZRITTER : FollowerKind.SATANIST;
        BlockFace face = b.getBlockData() instanceof Directional d ? d.getFacing() : BlockFace.SOUTH;
        float yaw = (float) Math.toDegrees(Math.atan2(-face.getModX(), face.getModZ()));
        b.setType(Material.AIR, false);
        BookStands.Stand s = this.stands.create(b, k, yaw, false);
        if (s == null) return;
        makeFollower(v, k, s);
        appear(v.getLocation(), k);
        this.plugin.getLogger().info("Anhänger: Bibliothekar am Lesepult " + s.x() + " " + s.y() + " " + s.z() + " wurde " + k.displayName + ".");
    }

    // =====================================================================
    // Erscheinen in Doerfern und an kaputten Portalen
    // =====================================================================

    private static FollowerKind siteKind(GeneratedStructure gs) {
        String key = gs.getStructure().getKey().getKey().toLowerCase(Locale.ROOT);
        if (key.startsWith("village_")) return FollowerKind.KREUZRITTER;
        if (key.startsWith("ruined_portal") && !key.equals("ruined_portal_ocean")) return FollowerKind.SATANIST;
        return null;
    }

    /** Mitte des Startteils (Dorfplatz bzw. Portal), sonst die Mitte des ganzen Ortes. */
    private static BoundingBox startBox(GeneratedStructure gs) {
        for (StructurePiece p : gs.getPieces()) return p.getBoundingBox();
        return gs.getBoundingBox();
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        Chunk c = event.getChunk();
        World w = c.getWorld();
        if (event.isNewChunk()) {
            for (GeneratedStructure gs : c.getStructures()) {
                FollowerKind k = siteKind(gs);
                if (k == null) continue;
                BoundingBox b = startBox(gs);
                int tx = (int) Math.floor(b.getCenterX()), tz = (int) Math.floor(b.getCenterZ());
                String id = tx + ":" + tz;
                Set<String> done = readSet(w, this.keyDone);
                if (done.contains(id)) continue;
                done.add(id);
                writeSet(w, this.keyDone, done);
                if (ThreadLocalRandom.current().nextDouble() >= BalanceFile.d(k.path() + "chance", 0.2)) continue;
                Set<String> pending = readSet(w, this.keyPending);
                String entry = k.id() + ":" + tx + ":" + tz + ":" + (int) Math.floor(b.getMinY()) + ":" + (int) Math.ceil(b.getMaxY());
                if (k == FollowerKind.KREUZRITTER) {
                    // 0.98: der Stand gehoert ins Buecherhaus (neben das Lesepult). Dafuer den ganzen Ort merken und
                    // seine Chunks nach einem Lesepult absuchen, sobald sie geladen sind.
                    BoundingBox all = gs.getBoundingBox();
                    entry += ":" + (int) Math.floor(all.getMinX()) + ":" + (int) Math.floor(all.getMinZ()) + ":"
                            + (int) Math.floor(all.getMaxX()) + ":" + (int) Math.floor(all.getMaxZ()) + ":"
                            + (int) Math.floor(all.getMinY()) + ":" + (int) Math.ceil(all.getMaxY());
                    String fe = entry;
                    Bukkit.getScheduler().runTaskLater(this.plugin, () -> tryLibrary(w, fe, null), 2L);
                }
                pending.add(entry);
                writeSet(w, this.keyPending, pending);
            }
        }
        Set<String> pending = readSet(w, this.keyPending);
        if (pending.isEmpty()) return;
        for (String e : List.copyOf(pending)) {
            String[] p = e.split(":");
            if (p.length >= 11) {                                             // 0.98: Dorf, Stand ins Buecherhaus
                int x0 = Integer.parseInt(p[5]), z0 = Integer.parseInt(p[6]), x1 = Integer.parseInt(p[7]), z1 = Integer.parseInt(p[8]);
                if (c.getX() < x0 >> 4 || c.getX() > x1 >> 4 || c.getZ() < z0 >> 4 || c.getZ() > z1 >> 4) continue;
                Bukkit.getScheduler().runTaskLater(this.plugin, () -> tryLibrary(w, e, c), 2L);
                continue;
            }
            if (p.length < 5) continue;
            int tx = Integer.parseInt(p[1]), tz = Integer.parseInt(p[2]);
            if (tx >> 4 != c.getX() || tz >> 4 != c.getZ()) continue;
            FollowerKind k = FollowerKind.byId(p[0]);
            int minY = Integer.parseInt(p[3]), maxY = Integer.parseInt(p[4]);
            pending.remove(e);
            writeSet(w, this.keyPending, pending);
            if (k == null) continue;
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> settle(w, k, tx, tz, minY, maxY), 2L);
        }
    }

    /** Stand und Anhaenger an einem Dorfplatz bzw. Portal aufstellen. */
    private void settle(World w, FollowerKind k, int tx, int tz, int minY, int maxY) {
        if (!w.isChunkLoaded(tx >> 4, tz >> 4)) return;
        int minR = k == FollowerKind.SATANIST ? 3 : 2;
        Location spot = groundSpot(w, tx, tz, minY - 6, maxY + 3, minR, 9);
        if (spot == null) {
            this.plugin.getLogger().info("Anhänger: kein Platz für einen " + k.standName + " bei " + tx + " " + tz + " (" + w.getName() + ").");
            return;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-(tx + 0.5 - spot.getX()), tz + 0.5 - spot.getZ()));
        BookStands.Stand s = this.stands.create(spot.getBlock(), k, yaw, true);
        if (s == null) return;
        int max = Math.max(1, BalanceFile.i(k.path() + "max", k == FollowerKind.KREUZRITTER ? 3 : 2));
        int n = 1 + ThreadLocalRandom.current().nextInt(max);
        for (int i = 0; i < n; i++) {
            Location at = freeSpotNear(s.center(), 1, 4);
            if (at == null) at = s.center().add(0, 1, 0);
            at.setYaw(ThreadLocalRandom.current().nextFloat() * 360f);
            spawn(at, k, s);
        }
        Set<String> settled = readSet(w, this.keySettled);                 // 0.77.1: fuer /fr anhaenger orte | tp
        settled.add(k.id() + ":" + s.x() + ":" + s.y() + ":" + s.z());
        writeSet(w, this.keySettled, settled);
        this.plugin.getLogger().info("Anhänger: " + k.standName + " mit " + n + " " + k.displayName + " bei "
                + s.x() + " " + s.y() + " " + s.z() + " (" + w.getName() + ").");
    }

    // =====================================================================
    // 0.98: Buchstand der Kreuzritter im Buecherhaus
    // =====================================================================

    private static final List<BlockData> LECTERNS = new ArrayList<>();

    private static List<BlockData> lecternStates() {
        if (LECTERNS.isEmpty()) {
            for (String f : new String[] {"north", "south", "east", "west"})
                for (String book : new String[] {"false", "true"})
                    for (String power : new String[] {"false", "true"})
                        LECTERNS.add(Bukkit.createBlockData("minecraft:lectern[facing=" + f + ",has_book=" + book + ",powered=" + power + "]"));
        }
        return LECTERNS;
    }

    /**
     * Dorf-Auftrag (11 Felder): in den geladenen Chunks des Dorfes ein Lesepult suchen (nur im Chunk {@code only}, wenn
     * gesetzt). Gefunden: Stand daneben aufstellen. Alle Chunks geladen und kein Pult: wie frueher am Dorfplatz.
     */
    private void tryLibrary(World w, String entry, Chunk only) {
        Set<String> pending = readSet(w, this.keyPending);
        if (!pending.contains(entry)) return;
        String[] p = entry.split(":");
        FollowerKind k = FollowerKind.byId(p[0]);
        int tx = Integer.parseInt(p[1]), tz = Integer.parseInt(p[2]);
        int minY = Integer.parseInt(p[3]), maxY = Integer.parseInt(p[4]);
        int x0 = Integer.parseInt(p[5]), z0 = Integer.parseInt(p[6]), x1 = Integer.parseInt(p[7]), z1 = Integer.parseInt(p[8]);
        int y0 = Integer.parseInt(p[9]), y1 = Integer.parseInt(p[10]);
        boolean allLoaded = true;
        Block lectern = null;
        for (int cx = x0 >> 4; cx <= x1 >> 4 && lectern == null; cx++) {
            for (int cz = z0 >> 4; cz <= z1 >> 4 && lectern == null; cz++) {
                if (!w.isChunkLoaded(cx, cz)) { allLoaded = false; continue; }
                if (only != null && (only.getX() != cx || only.getZ() != cz)) continue;
                lectern = findLectern(w.getChunkAt(cx, cz), x0, z0, x1, z1, y0, y1);
            }
        }
        if (lectern == null && only != null) {                           // Rest auf "alles geladen" pruefen
            for (int cx = x0 >> 4; cx <= x1 >> 4 && allLoaded; cx++)
                for (int cz = z0 >> 4; cz <= z1 >> 4 && allLoaded; cz++)
                    if (!w.isChunkLoaded(cx, cz)) allLoaded = false;
        }
        if (lectern == null && !allLoaded) return;                        // weiter warten
        pending.remove(entry);
        writeSet(w, this.keyPending, pending);
        if (k == null) return;
        if (lectern != null && settleLibrary(w, k, lectern)) return;
        settle(w, k, tx, tz, minY, maxY);                                  // kein Buecherhaus: wie bisher am Dorfplatz
    }

    private static Block findLectern(Chunk c, int x0, int z0, int x1, int z1, int y0, int y1) {
        boolean any = false;
        for (BlockData d : lecternStates()) {
            if (c.contains(d)) { any = true; break; }
        }
        if (!any) return null;
        World w = c.getWorld();
        int bx0 = Math.max(x0, c.getX() << 4), bx1 = Math.min(x1, (c.getX() << 4) + 15);
        int bz0 = Math.max(z0, c.getZ() << 4), bz1 = Math.min(z1, (c.getZ() << 4) + 15);
        int ya = Math.max(w.getMinHeight(), y0 - 2), yb = Math.min(w.getMaxHeight() - 1, y1 + 2);
        for (int x = bx0; x <= bx1; x++)
            for (int z = bz0; z <= bz1; z++)
                for (int y = ya; y <= yb; y++) {
                    Block b = w.getBlockAt(x, y, z);
                    if (b.getType() == Material.LECTERN) return b;
                }
        return null;
    }

    /** Stand neben das Lesepult stellen, mit Blick wie das Pult; Kreuzritter im Haus. False = kein Platz. */
    private boolean settleLibrary(World w, FollowerKind k, Block lectern) {
        BlockFace face = lectern.getBlockData() instanceof Directional d ? d.getFacing() : BlockFace.SOUTH;
        BlockFace left = switch (face) {
            case NORTH -> BlockFace.WEST;
            case SOUTH -> BlockFace.EAST;
            case EAST -> BlockFace.NORTH;
            default -> BlockFace.SOUTH;
        };
        BlockFace right = left.getOppositeFace();
        List<Block> cands = new ArrayList<>();
        cands.add(lectern.getRelative(left));                              // neben dem Pult, gleiche Blickrichtung
        cands.add(lectern.getRelative(right));
        cands.add(lectern.getRelative(left, 2));
        cands.add(lectern.getRelative(right, 2));
        cands.add(lectern.getRelative(face.getOppositeFace()).getRelative(left));
        cands.add(lectern.getRelative(face.getOppositeFace()).getRelative(right));
        Block spot = null;
        for (Block b : cands) {
            if (standOk(b)) { spot = b; break; }
        }
        if (spot == null) return false;
        float yaw = (float) Math.toDegrees(Math.atan2(-face.getModX(), face.getModZ()));
        BookStands.Stand s = this.stands.create(spot, k, yaw, true);
        if (s == null) return false;
        int max = Math.max(1, BalanceFile.i(k.path() + "max", 3));
        int n = 1 + ThreadLocalRandom.current().nextInt(max);
        for (int i = 0; i < n; i++) {
            Location at = indoorSpotNear(spot, 1, 4);
            if (at == null) at = freeSpotNear(s.center(), 1, 6);
            if (at == null) at = lectern.getRelative(face).getLocation().add(0.5, 0, 0.5);
            at.setYaw(ThreadLocalRandom.current().nextFloat() * 360f);
            spawn(at, k, s);
        }
        Set<String> settled = readSet(w, this.keySettled);
        settled.add(k.id() + ":" + s.x() + ":" + s.y() + ":" + s.z());
        writeSet(w, this.keySettled, settled);
        this.plugin.getLogger().info("Anhänger: " + k.standName + " im Bücherhaus mit " + n + " " + k.displayName + " bei "
                + s.x() + " " + s.y() + " " + s.z() + " (" + w.getName() + ").");
        return true;
    }

    /** Platz fuer einen Stand im Haus: frei, Kopf frei, fester voller Boden, keine Tuer daneben. */
    private static boolean standOk(Block b) {
        if (!freeAt(b) || !freeAt(b.getRelative(BlockFace.UP))) return false;
        Block g = b.getRelative(BlockFace.DOWN);
        if (!g.getType().isSolid() || !g.getType().isOccluding()) return false;
        for (BlockFace f : new BlockFace[] {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
            Material m = b.getRelative(f).getType();
            if (Tag.DOORS.isTagged(m) || Tag.BEDS.isTagged(m)) return false;
        }
        return true;
    }

    /** Freier Stehplatz im Haus (Holzboden erlaubt), Ring minR..maxR um b, gleiche Hoehe +-1. */
    private static Location indoorSpotNear(Block b, int minR, int maxR) {
        World w = b.getWorld();
        for (int r = minR; r <= maxR; r++) {
            List<int[]> ring = new ArrayList<>();
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) if (Math.max(Math.abs(dx), Math.abs(dz)) == r) ring.add(new int[]{dx, dz});
            Collections.shuffle(ring);
            for (int[] d : ring) {
                for (int dy : new int[] {0, 1, -1}) {
                    Block f = w.getBlockAt(b.getX() + d[0], b.getY() + dy, b.getZ() + d[1]);
                    if (!freeAt(f) || !freeAt(f.getRelative(BlockFace.UP))) continue;
                    Material g = f.getRelative(BlockFace.DOWN).getType();
                    if (!g.isSolid() || g == Material.BARRIER || Tag.BEDS.isTagged(g) || g == Material.LECTERN) continue;
                    return f.getLocation().add(0.5, 0, 0.5);
                }
            }
        }
        return null;
    }

    private Set<String> readSet(World w, NamespacedKey key) {
        String raw = w.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        Set<String> out = new LinkedHashSet<>();
        if (raw != null && !raw.isEmpty()) Collections.addAll(out, raw.split(";"));
        return out;
    }

    private void writeSet(World w, NamespacedKey key, Set<String> set) {
        if (set.isEmpty()) w.getPersistentDataContainer().remove(key);
        else w.getPersistentDataContainer().set(key, PersistentDataType.STRING, String.join(";", set));
    }

    // =====================================================================
    // Plaetze suchen
    // =====================================================================

    private static boolean badGround(Material m) {
        if (!m.isSolid() || m == Material.BARRIER) return true;
        String n = m.name();
        return n.contains("PLANKS") || n.contains("STAIRS") || n.contains("SLAB") || n.contains("LOG") || n.contains("WOOD")
                || n.contains("FENCE") || n.contains("WALL") || n.contains("GLASS") || n.contains("WOOL") || n.contains("BED")
                || n.contains("LEAVES") || n.contains("DOOR") || n.contains("BELL") || n.contains("HAY") || n.contains("CARPET")
                || n.contains("OBSIDIAN") || n.contains("GOLD") || n.contains("CHEST") || n.contains("TABLE") || n.contains("FURNACE")
                || n.contains("COMPOSTER") || n.contains("LECTERN") || n.contains("BARREL") || n.contains("CAULDRON")
                || n.contains("MAGMA") || n.contains("SMOKER") || n.contains("ANVIL") || n.contains("STONECUTTER")
                || m == Material.FARMLAND || m == Material.WATER || m == Material.LAVA;
    }

    private static boolean freeAt(Block b) {
        return (b.isEmpty() || b.isReplaceable() && !b.isLiquid()) && b.getType() != Material.WATER && b.getType() != Material.LAVA;
    }

    /** Fester Boden mit zwei freien Bloecken darueber, im Ring minR..maxR um (x, z), von oben nach unten gesucht. */
    private static Location groundSpot(World w, int x, int z, int yLow, int yHigh, int minR, int maxR) {
        yLow = Math.max(w.getMinHeight() + 1, yLow);
        yHigh = Math.min(w.getMaxHeight() - 3, yHigh);
        for (int r = minR; r <= maxR; r++) {
            List<int[]> ring = new ArrayList<>();
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) if (Math.max(Math.abs(dx), Math.abs(dz)) == r) ring.add(new int[]{dx, dz});
            Collections.shuffle(ring);
            for (int[] d : ring) {
                int bx = x + d[0], bz = z + d[1];
                if (!w.isChunkLoaded(bx >> 4, bz >> 4)) continue;
                for (int y = yHigh; y >= yLow; y--) {
                    Block ground = w.getBlockAt(bx, y - 1, bz);
                    Block feet = w.getBlockAt(bx, y, bz), head = w.getBlockAt(bx, y + 1, bz);
                    if (!freeAt(feet) || !freeAt(head)) continue;
                    if (ground.isEmpty() || ground.isPassable()) continue;
                    if (badGround(ground.getType())) break;                     // Dach, Moebel, Portal: diese Saeule nicht
                    if (!freeAt(w.getBlockAt(bx, y + 2, bz))) break;            // Platz fuer die Figur darueber
                    return new Location(w, bx, y, bz);
                }
            }
        }
        return null;
    }

    /** Freier Stehplatz (Mitte eines Blocks) im Umkreis, fuer Anhaenger und Diener. */
    private static Location freeSpotNear(Location c, int minR, int maxR) {
        Location s = groundSpot(c.getWorld(), c.getBlockX(), c.getBlockZ(), c.getBlockY() - 4, c.getBlockY() + 4, minR, maxR);
        return s == null ? null : s.add(0.5, 0, 0.5);
    }

    // =====================================================================
    // Testbefehle (ueber FrCommand)
    // =====================================================================

    /** /fr anhaenger <art>: Stand vor dem Spieler und volle Gruppe. */
    public String testSpawn(Player p, FollowerKind k, int level) {
        Location eye = p.getLocation();
        Location ahead = eye.clone().add(eye.getDirection().setY(0).normalize().multiply(3));
        Location spot = groundSpot(p.getWorld(), ahead.getBlockX(), ahead.getBlockZ(), ahead.getBlockY() - 4, ahead.getBlockY() + 4, 0, 4);
        if (spot == null) return "Kein freier Platz vor dir.";
        BookStands.Stand s = this.stands.create(spot.getBlock(), k, eye.getYaw() + 180f, false);
        if (s == null) return "Dort steht schon ein Buchstand.";
        int n = Math.max(1, BalanceFile.i(k.path() + "max", k == FollowerKind.KREUZRITTER ? 3 : 2));
        for (int i = 0; i < n; i++) {
            Location at = freeSpotNear(s.center(), 1, 3);
            Villager v = spawn(at == null ? s.center().add(0, 1, 0) : at, k, s);
            if (level > 1) setLevel(v, level);
        }
        return k.standName + " und " + n + " " + k.displayName + (level > 1 ? " (Stufe " + level + ")" : "") + " gesetzt.";
    }

    /** Stufe direkt setzen (Test): fehlende Angebote kommen dazu. */
    public void setLevel(Villager v, int level) {
        FollowerKind k = kindOf(v);
        if (k == null) return;
        v.setVillagerLevel(Math.max(1, Math.min(5, level)));
        String standId = v.getPersistentDataContainer().get(this.keyStand, PersistentDataType.STRING);
        BookStands.Stand s = this.stands.byId(standId);
        ensureTrades(v, k, s == null ? v.getLocation() : s.center());
    }

    /** Naechster Anhaenger im Umkreis (fuer Testbefehle). */
    public Villager nearest(Location at, double max) {
        Villager best = null;
        double bd = max * max;
        for (Tracked t : this.tracked.values()) {
            if (t.body.getWorld() != at.getWorld()) continue;
            double d = t.body.getLocation().distanceSquared(at);
            if (d < bd) {
                bd = d;
                best = t.body;
            }
        }
        return best;
    }

    /** Ein bekannter Ort mit Anhaengern: gebaut (Stand steht) oder ausgewuerfelt, aber noch nicht geladen. */
    public record Site(FollowerKind kind, int x, int y, int z, boolean built) {}

    /** Alle Orte dieser Welt, die naechsten zuerst. */
    public List<Site> sites(World w, Location near) {
        List<Site> out = new ArrayList<>();
        for (String e : readSet(w, this.keySettled)) {
            String[] p = e.split(":");
            if (p.length < 4) continue;
            FollowerKind k = FollowerKind.byId(p[0]);
            if (k != null) out.add(new Site(k, Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]), true));
        }
        for (BookStands.Stand st : this.stands.loadedStands()) {          // auch Staende aus 0.76/0.77 (vor der Liste)
            if (st.world() != w || !st.natural()) continue;
            boolean known = out.stream().anyMatch(o -> o.x == st.x() && o.y == st.y() && o.z == st.z());
            if (!known) out.add(new Site(st.kind(), st.x(), st.y(), st.z(), true));
        }
        for (String e : readSet(w, this.keyPending)) {
            String[] p = e.split(":");
            if (p.length < 5) continue;
            FollowerKind k = FollowerKind.byId(p[0]);
            if (k != null) out.add(new Site(k, Integer.parseInt(p[1]), Integer.parseInt(p[4]), Integer.parseInt(p[2]), false));
        }
        out.sort(java.util.Comparator.comparingDouble(o -> Math.hypot(o.x - near.getX(), o.z - near.getZ())));
        return out;
    }

    public String status() {
        int kr = 0, sa = 0;
        for (Tracked t : this.tracked.values()) {
            if (t.kind == FollowerKind.KREUZRITTER) kr++;
            else sa++;
        }
        return "Geladen: " + kr + " Kreuzritter, " + sa + " Satanisten, " + this.stands.loadedStands().size() + " Buchstände.";
    }
}
