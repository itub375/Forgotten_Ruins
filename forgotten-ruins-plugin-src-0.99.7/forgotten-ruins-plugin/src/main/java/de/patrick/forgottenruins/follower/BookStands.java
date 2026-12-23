package de.patrick.forgottenruins.follower;

import de.patrick.forgottenruins.BalanceFile;
import de.patrick.forgottenruins.item.CustomItems;
import de.patrick.forgottenruins.statue.StatueKind;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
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
import org.bukkit.block.BlockState;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * TP1 (0.76): Buchstaende, die Arbeitsplaetze der Anhaenger (Engelsstand mit Fluegeln, Teufelsstand mit Krallen).
 * <p>
 * Technik wie die Sockel der Tore (TP7): Der echte Block ist eine Barriere, sichtbar ist ein Item-Display mit dem Modell
 * {@code forgotten_ruins:anhaenger/buchstand_<engel|teufel>}. Welche Bloecke Buchstaende sind, steht im Chunk
 * (PersistentDataContainer, Schluessel {@code book_stands}); geladene Staende haelt {@link #loaded} bereit.
 * <ul>
 *   <li>Rezept wie das Lesepult, oben links und rechts je eine Statue (beliebige Engels- bzw. Teufelstrophaee):
 *       {@code Statue · Holzstufe · Statue / – · Buecherregal · – / – · Holzstufe · –}.</li>
 *   <li>Setzen mit Rechtsklick, Abbauen mit drei Schlaegen (Kreativ: einer). Dabei laufen die normalen
 *       Bau-Ereignisse, Schutzbereiche (z. B. Kathedrale) gelten also auch hier.</li>
 * </ul>
 */
public final class BookStands implements Listener {

    /** Ein Buchstand in der Welt. Gier: Blickrichtung der Vorderseite (Leser steht davor). */
    public record Stand(World world, int x, int y, int z, FollowerKind kind, float yaw, boolean natural, String owner) {
        /** TP1b (0.77): Besitzer des abgelegten Codex (UUID) oder null. */
        public java.util.UUID ownerId() {
            try {
                return this.owner == null ? null : java.util.UUID.fromString(this.owner);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }

        Stand withOwner(String o) {
            return new Stand(this.world, this.x, this.y, this.z, this.kind, this.yaw, this.natural, o);
        }

        public Location center() {
            return new Location(this.world, this.x + 0.5, this.y, this.z + 0.5);
        }

        public String id() {
            return this.world.getName() + ";" + this.x + ";" + this.y + ";" + this.z;
        }

        String encode() {
            return this.x + "," + this.y + "," + this.z + "," + this.kind.id() + "," + Math.round(this.yaw) + "," + (this.natural ? 1 : 0)
                    + "," + (this.owner == null ? "-" : this.owner);
        }
    }

    private static final float MODEL_CENTER_Y = 1.25f, MODEL_SCALE = 2.0f;
    private static final Matrix4f ITEM_FLIP = new Matrix4f().rotateY((float) Math.PI);

    private final JavaPlugin plugin;
    /** TP1b (0.77): Codex ablegen. */
    private de.patrick.forgottenruins.codex.CodexManager codex;
    private final CustomItems items;
    final NamespacedKey keyItem, keyChunk, keyDisplay, keyRecipe, keyRecipeDevil;
    /** 0.99.7: Stand, an dem dieser Dorfbewohner schon ohne Erfolg gewuerfelt hat. */
    final NamespacedKey keyRefused;
    /** geladene Staende je Welt, Schluessel Block-Schluessel ({@link Block#getBlockKey}). */
    private final Map<World, Map<Long, Stand>> loaded = new HashMap<>();
    /** Abbauen: Schlaege je Spieler auf denselben Block. */
    private final Map<java.util.UUID, long[]> hits = new HashMap<>();

    public BookStands(JavaPlugin plugin, CustomItems items) {
        this.plugin = plugin;
        this.items = items;
        this.keyItem = new NamespacedKey(plugin, "book_stand");
        this.keyChunk = new NamespacedKey(plugin, "book_stands");
        this.keyDisplay = new NamespacedKey(plugin, "book_stand_display");
        this.keyRecipe = new NamespacedKey(plugin, "book_stand");
        this.keyRecipeDevil = new NamespacedKey(plugin, "book_stand_devil");
        this.keyRefused = new NamespacedKey(plugin, "stand_refused");
    }

    public void setCodex(de.patrick.forgottenruins.codex.CodexManager codex) {
        this.codex = codex;
    }

    // =====================================================================
    // Gegenstand und Rezept
    // =====================================================================

    public ItemStack item(FollowerKind kind) {
        ItemStack s = ItemStack.of(Material.PAPER);
        s.setData(DataComponentTypes.ITEM_MODEL, Key.key("forgotten_ruins", "anhaenger/buchstand_" + kind.standId + "_item"));
        s.setData(DataComponentTypes.ITEM_NAME, Component.text(kind.standName));
        s.setData(DataComponentTypes.RARITY, ItemRarity.UNCOMMON);
        s.setData(DataComponentTypes.MAX_STACK_SIZE, 16);
        s.setData(DataComponentTypes.LORE, io.papermc.paper.datacomponent.item.ItemLore.lore(List.of(
                Component.text("Arbeitsplatz der " + (kind == FollowerKind.KREUZRITTER ? "Kreuzritter" : "Satanisten"), NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false))));
        s.editPersistentDataContainer(pdc -> pdc.set(this.keyItem, PersistentDataType.STRING, kind.id()));
        return s;
    }

    public FollowerKind kindOf(ItemStack s) {
        if (s == null || s.isEmpty() || !s.hasItemMeta()) return null;
        return FollowerKind.byId(s.getPersistentDataContainer().get(this.keyItem, PersistentDataType.STRING));
    }

    /**
     * 0.96: zwei Rezepte (Engelsstand, Teufelsstand). Die Statuen sind eine {@link RecipeChoice#predicateChoice}: im
     * Rezeptbuch erscheint eine echte Statue (Uriel bzw. Asmoday), angenommen wird jede Trophaee der jeweiligen Seite,
     * auch verwahrlost (Trophaeen sind technisch Papier mit eigener Kennung, eine genaue Item-Wahl passt nie).
     */
    public void registerRecipe() {
        Bukkit.removeRecipe(this.keyRecipe, false);
        Bukkit.removeRecipe(this.keyRecipeDevil, false);
        addRecipe(this.keyRecipe, FollowerKind.KREUZRITTER, StatueKind.ENGEL, 0);
        addRecipe(this.keyRecipeDevil, FollowerKind.SATANIST, StatueKind.TEUFEL, 0);
        for (Player p : Bukkit.getOnlinePlayers()) discover(p);
    }

    private void addRecipe(NamespacedKey key, FollowerKind kind, StatueKind side, int exampleVariant) {
        ShapedRecipe r = new ShapedRecipe(key, item(kind));
        r.shape("ASA", " B ", " S ");
        ItemStack example = this.items.trophy(side, exampleVariant, false);
        r.setIngredient('A', RecipeChoice.predicateChoice(st -> {
            CustomItems.TrophyData d = st == null ? null : this.items.trophyData(st);
            return d != null && d.kind() == side;
        }, example));
        r.setIngredient('S', new RecipeChoice.MaterialChoice(Tag.WOODEN_SLABS));
        r.setIngredient('B', Material.BOOKSHELF);
        Bukkit.addRecipe(r, true);
    }

    private void discover(Player p) {
        p.discoverRecipe(this.keyRecipe);
        p.discoverRecipe(this.keyRecipeDevil);
    }

    public void unregisterRecipe() {
        Bukkit.removeRecipe(this.keyRecipe, true);
        Bukkit.removeRecipe(this.keyRecipeDevil, true);
    }

    private boolean ours(Recipe r) {
        return r instanceof Keyed k && (k.getKey().equals(this.keyRecipe) || k.getKey().equals(this.keyRecipeDevil));
    }

    /** Nach dem Item-Schutz: zwei Statuen derselben Seite oben links und rechts, sonst kein Ergebnis. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepare(PrepareItemCraftEvent event) {
        CraftingInventory inv = event.getInventory();
        if (!ours(event.getRecipe())) {
            // eigene Staende und Rohlinge sind technisch Papier: nicht in Vanilla-Rezepten verbrauchen
            for (ItemStack s : inv.getMatrix()) {
                if (kindOf(s) != null || Followers.isBlankCodex(s) || CodexSkins.kindOf(s) != null) {
                    inv.setResult(null);
                    return;
                }
            }
            return;
        }
        ItemStack[] m = inv.getMatrix();
        FollowerKind k = recipeKind(m);
        inv.setResult(k == null ? null : item(k));
    }

    /** Welche Seite die Statuen im Rezept haben (beide gleich), sonst null. Beachtet 2x2- und 3x3-Feld. */
    private FollowerKind recipeKind(ItemStack[] m) {
        if (m == null) return null;
        StatueKind seen = null;
        int statues = 0;
        for (ItemStack s : m) {
            if (s == null || s.isEmpty() || s.getType() != Material.PAPER) continue;
            CustomItems.TrophyData d = this.items.trophyData(s);
            if (d == null) return null;                                    // normales Papier oder anderes eigenes Item
            if (seen != null && seen != d.kind()) return null;
            seen = d.kind();
            statues++;
        }
        return statues == 2 && seen != null ? FollowerKind.of(seen) : null;
    }

    // =====================================================================
    // Register (Chunk-PDC) und geladene Staende
    // =====================================================================

    public Collection<Stand> loadedStands() {
        List<Stand> out = new ArrayList<>();
        for (Map<Long, Stand> m : this.loaded.values()) out.addAll(m.values());
        return out;
    }

    public Stand at(Block b) {
        Map<Long, Stand> m = this.loaded.get(b.getWorld());
        return m == null ? null : m.get(b.getBlockKey());
    }

    public Stand byId(String id) {
        if (id == null) return null;
        String[] p = id.split(";");
        if (p.length != 4) return null;
        World w = Bukkit.getWorld(p[0]);
        if (w == null) return null;
        try {
            int x = Integer.parseInt(p[1]), y = Integer.parseInt(p[2]), z = Integer.parseInt(p[3]);
            Map<Long, Stand> m = this.loaded.get(w);
            return m == null ? null : m.get(Block.getBlockKey(x, y, z));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Ist der Chunk des Standes geladen (sonst weiss man nicht, ob es ihn noch gibt)? */
    public static boolean chunkLoaded(String id) {
        if (id == null) return false;
        String[] p = id.split(";");
        if (p.length != 4) return false;
        World w = Bukkit.getWorld(p[0]);
        try {
            return w != null && w.isChunkLoaded(Integer.parseInt(p[1]) >> 4, Integer.parseInt(p[3]) >> 4);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** Naechster geladener Stand dieser Art im Umkreis, sonst null. */
    public Stand nearest(Location at, FollowerKind kind, double max) {
        Stand best = null;
        double bd = max * max;
        Map<Long, Stand> m = this.loaded.get(at.getWorld());
        if (m == null) return null;
        for (Stand s : m.values()) {
            if (kind != null && s.kind != kind) continue;
            double d = s.center().distanceSquared(at);
            if (d <= bd) {
                bd = d;
                best = s;
            }
        }
        return best;
    }

    private List<Stand> read(Chunk c) {
        List<Stand> out = new ArrayList<>();
        String raw = c.getPersistentDataContainer().get(this.keyChunk, PersistentDataType.STRING);
        if (raw == null || raw.isEmpty()) return out;
        for (String e : raw.split(";")) {
            String[] p = e.split(",");
            if (p.length < 5) continue;
            try {
                FollowerKind k = FollowerKind.byId(p[3]);
                if (k == null) continue;
                out.add(new Stand(c.getWorld(), Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), k,
                        Float.parseFloat(p[4]), p.length > 5 && "1".equals(p[5]), p.length > 6 && !"-".equals(p[6]) ? p[6] : null));
            } catch (NumberFormatException ignored) {
                // kaputter Eintrag
            }
        }
        return out;
    }

    private void write(Chunk c, List<Stand> list) {
        PersistentDataContainer pdc = c.getPersistentDataContainer();
        if (list.isEmpty()) {
            pdc.remove(this.keyChunk);
            return;
        }
        StringBuilder b = new StringBuilder();
        for (Stand s : list) {
            if (!b.isEmpty()) b.append(';');
            b.append(s.encode());
        }
        pdc.set(this.keyChunk, PersistentDataType.STRING, b.toString());
    }

    private void loadChunk(Chunk c) {
        List<Stand> list = read(c);
        if (list.isEmpty()) return;
        Map<Long, Stand> m = this.loaded.computeIfAbsent(c.getWorld(), w -> new HashMap<>());
        for (Stand s : list) m.put(Block.getBlockKey(s.x, s.y, s.z), s);
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        loadChunk(event.getChunk());
    }

    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent event) {
        Map<Long, Stand> m = this.loaded.get(event.getWorld());
        if (m == null) return;
        Chunk c = event.getChunk();
        m.values().removeIf(s -> (s.x >> 4) == c.getX() && (s.z >> 4) == c.getZ());
    }

    public void scanLoaded() {
        for (World w : Bukkit.getWorlds()) for (Chunk c : w.getLoadedChunks()) loadChunk(c);
    }

    /** Neuen Stand setzen (Block, Register, Display). Liefert ihn, oder null, wenn dort schon einer steht. */
    public Stand create(Block b, FollowerKind kind, float yaw, boolean natural) {
        if (at(b) != null) return null;
        yaw = Math.round(yaw / 90f) * 90f;
        Stand s = new Stand(b.getWorld(), b.getX(), b.getY(), b.getZ(), kind, yaw, natural, null);
        b.setType(Material.BARRIER, false);
        Chunk c = b.getChunk();
        List<Stand> list = read(c);
        list.removeIf(o -> o.x == s.x && o.y == s.y && o.z == s.z);
        list.add(s);
        write(c, list);
        this.loaded.computeIfAbsent(b.getWorld(), w -> new HashMap<>()).put(b.getBlockKey(), s);
        placeDisplay(s);
        return s;
    }

    /** Stand entfernen (Block wird Luft). */
    public void remove(Stand s) {
        if (s.ownerId() != null && this.codex != null) this.codex.returnHome(s.ownerId());   // Codex lag noch darauf
        light(s, false);
        for (org.bukkit.entity.Villager v : s.world.getNearbyEntitiesByType(org.bukkit.entity.Villager.class, s.center(), 48)) {
            if (s.id().equals(v.getPersistentDataContainer().get(this.keyRefused, PersistentDataType.STRING))) {
                v.getPersistentDataContainer().remove(this.keyRefused);      // neu gesetzt: neuer Wurf
            }
        }
        Block b = s.world.getBlockAt(s.x, s.y, s.z);
        if (b.getType() == Material.BARRIER) b.setType(Material.AIR, false);
        Chunk c = b.getChunk();
        List<Stand> list = read(c);
        list.removeIf(o -> o.x == s.x && o.y == s.y && o.z == s.z);
        write(c, list);
        Map<Long, Stand> m = this.loaded.get(s.world);
        if (m != null) m.remove(b.getBlockKey());
        for (ItemDisplay d : s.world.getNearbyEntitiesByType(ItemDisplay.class, s.center(), 0.6)) {
            if (d.getPersistentDataContainer().has(this.keyDisplay, PersistentDataType.STRING)) d.remove();
        }
    }

    // =====================================================================
    // Anzeige
    // =====================================================================

    /** Alle 2 s: fehlende Displays setzen, doppelte weg, Barriere wieder herstellen (nur Chunks mit geladenen Entitaeten). */
    public void sync() {
        for (Stand s : loadedStands()) {
            if (!s.world.isChunkLoaded(s.x >> 4, s.z >> 4)) continue;
            Chunk c = s.world.getChunkAt(s.x >> 4, s.z >> 4);
            if (!c.isEntitiesLoaded()) continue;
            Block b = s.world.getBlockAt(s.x, s.y, s.z);
            if (b.getType() != Material.BARRIER) {
                if (b.getType().isAir()) b.setType(Material.BARRIER, false);         // z. B. von einem Befehl geleert
                else {                                                                // ueberbaut (Kreativ, Befehl): Stand weg
                    remove(s);
                    continue;
                }
            }
            placeDisplay(s);
            if (s.owner != null) {
                light(s, true);
            }
        }
    }

    /** Lichtblock ueber dem Stand, solange ein Codex darauf liegt. */
    private void light(Stand s, boolean on) {
        Block above = s.world.getBlockAt(s.x, s.y + 1, s.z);
        if (on) {
            if (!above.getType().isAir()) return;
            above.setType(Material.LIGHT, false);
            if (above.getBlockData() instanceof org.bukkit.block.data.type.Light l) {
                l.setLevel(Math.max(1, Math.min(15, BalanceFile.i("anhaenger.stand-light", 12))));
                above.setBlockData(l, false);
            }
        } else if (above.getType() == Material.LIGHT) {
            above.setType(Material.AIR, false);
        }
    }

    /** 0.95: Modell mit aufgeschlagenem Buch nur, wenn ein Codex darauf liegt; sonst das leere Pult. */
    private static String modelOf(Stand s) {
        return "anhaenger/buchstand_" + s.kind.standId + (s.owner == null ? "_leer" : "");
    }

    private void placeDisplay(Stand s) {
        Location at = s.center();
        String want = modelOf(s);
        ItemDisplay found = null;
        for (ItemDisplay e : s.world.getNearbyEntitiesByType(ItemDisplay.class, at, 0.4)) {
            if (!e.getPersistentDataContainer().has(this.keyDisplay, PersistentDataType.STRING)) continue;
            if (found == null) found = e;
            else e.remove();
        }
        Display.Brightness glow = s.owner == null ? null : new Display.Brightness(15, 15);
        if (found != null) {
            if (!java.util.Objects.equals(found.getBrightness(), glow)) found.setBrightness(glow);
            if (!want.equals(found.getPersistentDataContainer().get(this.keyDisplay, PersistentDataType.STRING))) {
                ItemStack stack = ItemStack.of(Material.PAPER);
                stack.setData(DataComponentTypes.ITEM_MODEL, Key.key("forgotten_ruins", want));
                found.setItemStack(stack);
                found.getPersistentDataContainer().set(this.keyDisplay, PersistentDataType.STRING, want);
            }
            return;
        }
        at.setYaw(0);
        at.setPitch(0);
        s.world.spawn(at, ItemDisplay.class, e -> {
            e.setPersistent(true);
            ItemStack stack = ItemStack.of(Material.PAPER);
            stack.setData(DataComponentTypes.ITEM_MODEL, Key.key("forgotten_ruins", want));
            e.setItemStack(stack);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setBillboard(Display.Billboard.FIXED);
            e.setViewRange((float) BalanceFile.d("anhaenger.view-range", 1.0));
            e.setBrightness(glow);
            e.setTransformationMatrix(new Matrix4f().rotateY((float) Math.toRadians(180.0 - s.yaw))
                    .translate(0f, MODEL_CENTER_Y, 0f).scale(MODEL_SCALE).mul(ITEM_FLIP));
            e.getPersistentDataContainer().set(this.keyDisplay, PersistentDataType.STRING, want);
        });
    }

    /**
     * 0.95: Alle 4 Ticks: belegte Staende in der Naehe von Spielern geben Partikel ab. Engel: Lichtfunken, die um den
     * Stand kreisen und aufsteigen; Teufel: kleine Flammen im Kreis am Boden, aufsteigende Glut und ab und zu Lava.
     */
    private int particleTick;

    public void particleTick() {
        if (!BalanceFile.b("anhaenger.stand-particles.enabled", true)) return;
        this.particleTick++;
        double radius = BalanceFile.d("anhaenger.stand-particles.radius", 0.9);
        double range = BalanceFile.d("anhaenger.stand-particles.view-distance", 32);
        double t = this.particleTick * 0.35;
        for (Stand s : loadedStands()) {
            if (s.owner == null || !s.world.isChunkLoaded(s.x >> 4, s.z >> 4)) continue;
            Location c = s.center();
            boolean near = false;
            for (Player p : s.world.getPlayers()) if (p.getLocation().distanceSquared(c) < range * range) { near = true; break; }
            if (!near) continue;
            if (s.kind == FollowerKind.KREUZRITTER) {
                for (int i = 0; i < 3; i++) {                                          // drei Lichter auf der Kreisbahn
                    double a = t + i * Math.PI * 2 / 3, y = 0.4 + 0.7 * ((Math.sin(t * 0.5 + i) + 1) / 2);
                    s.world.spawnParticle(Particle.END_ROD, c.clone().add(Math.cos(a) * radius, y, Math.sin(a) * radius), 1, 0, 0, 0, 0);
                }
                s.world.spawnParticle(Particle.WAX_OFF, c.clone().add(0, 1.2, 0), 2, 0.35, 0.25, 0.35, 0.4);
                if (this.particleTick % 3 == 0)
                    s.world.spawnParticle(Particle.GLOW, c.clone().add(0, 0.6, 0), 2, 0.5, 0.5, 0.5, 0.01);
                if (this.particleTick % 10 == 0)
                    s.world.spawnParticle(Particle.ENCHANT, c.clone().add(0, 1.3, 0), 10, 0.3, 0.2, 0.3, 0.8);
            } else {
                for (int i = 0; i < 4; i++) {                                          // Flammenkreis am Boden
                    double a = -t + i * Math.PI / 2;
                    s.world.spawnParticle(Particle.FLAME, c.clone().add(Math.cos(a) * radius, 0.1, Math.sin(a) * radius), 1, 0.02, 0.02, 0.02, 0.005);
                }
                s.world.spawnParticle(Particle.SMALL_FLAME, c.clone().add(0, 1.15, 0), 2, 0.25, 0.1, 0.25, 0.01);
                if (this.particleTick % 2 == 0)
                    s.world.spawnParticle(Particle.SMOKE, c.clone().add(0, 1.4, 0), 1, 0.2, 0.1, 0.2, 0.01);
                if (this.particleTick % 6 == 0)
                    s.world.spawnParticle(Particle.LAVA, c.clone().add(0, 0.3, 0), 1, 0.4, 0.1, 0.4, 0);
                if (this.particleTick % 10 == 0)
                    s.world.spawnParticle(Particle.ENCHANT, c.clone().add(0, 1.3, 0), 10, 0.3, 0.2, 0.3, 0.8);
            }
        }
    }

    /** 0.95: Rezept im Rezeptbuch freischalten (sonst sieht man es dort nicht). */
    @EventHandler
    public void onJoin(org.bukkit.event.player.PlayerJoinEvent event) {
        discover(event.getPlayer());
    }

    /** Besitzer im Register und im Chunk aendern. */
    private Stand setOwner(Stand s, String owner) {
        Stand n = s.withOwner(owner);
        Chunk c = s.world.getChunkAt(s.x >> 4, s.z >> 4);
        List<Stand> list = read(c);
        list.removeIf(o -> o.x == s.x && o.y == s.y && o.z == s.z);
        list.add(n);
        write(c, list);
        this.loaded.computeIfAbsent(s.world, w -> new HashMap<>()).put(Block.getBlockKey(s.x, s.y, s.z), n);
        placeDisplay(n);
        light(n, owner != null);
        return n;
    }

    /** Alle 10 Ticks: wer auf einen belegten Stand schaut, sieht, wem der Codex gehoert. */
    public void lookTick() {
        if (this.codex == null) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            Map<Long, Stand> m = this.loaded.get(p.getWorld());
            if (m == null || m.isEmpty()) continue;
            Block b = p.getTargetBlockExact(6);
            if (b == null) continue;
            Stand s = m.get(b.getBlockKey());
            if (s == null || s.ownerId() == null) continue;
            boolean own = s.ownerId().equals(p.getUniqueId());
            p.sendActionBar(Component.text("Codex von " + this.codex.ownerName(s.ownerId()),
                    s.kind == FollowerKind.KREUZRITTER ? NamedTextColor.GOLD : NamedTextColor.RED)
                    .append(Component.text(own ? "  ·  Rechtsklick mit leerer Hand: nehmen" : "", NamedTextColor.GRAY)));
        }
    }

    // =====================================================================
    // Setzen und Abbauen
    // =====================================================================

    /** LOWEST: vor dem Codex (der sonst beim Rechtsklick aufgeht). */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onInteract(PlayerInteractEvent event) {
        Block clicked = event.getClickedBlock();
        if (clicked == null) return;
        Player p = event.getPlayer();
        if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
            Stand s = at(clicked);
            if (s != null) hit(p, s, event);
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack hand = event.getItem();
        Stand onStand = at(clicked);
        if (onStand != null && useStand(p, onStand, hand, event)) return;
        FollowerKind kind = kindOf(hand);
        if (kind == null) return;
        event.setCancelled(true);
        Block target = clicked.isReplaceable() ? clicked : clicked.getRelative(event.getBlockFace());
        if (!target.isReplaceable() || target.isLiquid() && target.getType() != Material.WATER) return;
        if (!target.getWorld().getNearbyEntities(target.getBoundingBox().expand(-0.05),
                e -> e instanceof org.bukkit.entity.LivingEntity).isEmpty()) return;
        BlockState replaced = target.getState();
        // Schutzbereiche: normales Bau-Ereignis vorschicken
        BlockPlaceEvent check = new BlockPlaceEvent(target, replaced, clicked, hand, p, true,
                event.getHand() == null ? EquipmentSlot.HAND : event.getHand());
        Bukkit.getPluginManager().callEvent(check);
        if (check.isCancelled() || !check.canBuild()) return;
        Stand s = create(target, kind, p.getLocation().getYaw() + 180f, false);
        if (s == null) return;
        if (p.getGameMode() != GameMode.CREATIVE) hand.setAmount(hand.getAmount() - 1);
        p.swingHand(event.getHand() == null ? EquipmentSlot.HAND : event.getHand());
        Location c = s.center();
        String sound = kind == FollowerKind.KREUZRITTER ? "minecraft:block.wood.place" : "minecraft:block.bone_block.place";
        s.world.playSound(c, sound, SoundCategory.BLOCKS, 1f, 0.8f);
        s.world.playSound(c, "minecraft:item.book.put", SoundCategory.BLOCKS, 1f, 1f);
    }

    /**
     * Rechtsklick auf einen Stand: Codex ablegen (nur der eigene, nur Codexe), mit leerer Hand wieder nehmen (nur der
     * Besitzer). True, wenn der Klick damit erledigt ist; Bloecke in der Hand werden normal daneben gesetzt.
     */
    private boolean useStand(Player p, Stand s, ItemStack hand, PlayerInteractEvent event) {
        if (this.codex == null) return false;
        if (event.getHand() == EquipmentSlot.OFF_HAND) {
            // nur die Haupthand zaehlt; ein Codex in der Nebenhand oeffnet sich hier nicht
            if (hand != null && this.codex.book().isCodex(hand)) event.setCancelled(true);
            return hand != null && this.codex.book().isCodex(hand);
        }
        boolean empty = hand == null || hand.isEmpty();
        if (!empty && hand.getType().isBlock() && !this.codex.book().isCodex(hand) && kindOf(hand) == null) return false;
        event.setCancelled(true);
        Location c = s.center().add(0, 1, 0);
        if (!empty && this.codex.book().isCodex(hand)) {
            if (s.ownerId() != null) {
                p.sendActionBar(Component.text("Hier liegt schon der Codex von " + this.codex.ownerName(s.ownerId()) + ".", NamedTextColor.GRAY));
                return true;
            }
            java.util.UUID owner = this.codex.book().ownerOf(hand);
            if (!p.getUniqueId().equals(owner)) {
                p.sendActionBar(Component.text("Nur deinen eigenen Codex kannst du hier ablegen.", NamedTextColor.GRAY));
                return true;
            }
            if (!this.codex.store().isGenuine(owner, this.codex.book().idOf(hand))) return true;
            hand.setAmount(0);                                              // auch fuer den Codex-Listener danach leer
            setOwner(s, owner.toString());
            s.world.playSound(c, "minecraft:item.book.put", SoundCategory.BLOCKS, 1f, 0.9f);
            s.world.playSound(c, "minecraft:block.enchantment_table.use", SoundCategory.BLOCKS, 0.6f, 1.2f);
            s.world.spawnParticle(Particle.ENCHANT, c, 30, 0.3, 0.3, 0.3, 0.8);
            p.sendActionBar(Component.text("Dein Codex liegt sicher auf dem " + s.kind.standName + ".", NamedTextColor.GOLD));
            return true;
        }
        if (s.ownerId() != null) {
            if (!s.ownerId().equals(p.getUniqueId())) {
                p.sendActionBar(Component.text("Nur " + this.codex.ownerName(s.ownerId()) + " kann diesen Codex nehmen.", NamedTextColor.GRAY));
                return true;
            }
            if (!empty) {
                p.sendActionBar(Component.text("Mit leerer Hand nimmst du deinen Codex.", NamedTextColor.GRAY));
                return true;
            }
            ItemStack book = this.codex.bookFor(p.getUniqueId());
            setOwner(s, null);
            if (book != null) {
                p.getInventory().setItemInMainHand(book);
                s.world.playSound(c, "minecraft:item.book.page_turn", SoundCategory.BLOCKS, 1f, 1.1f);
            }
            return true;
        }
        if (!empty && kindOf(hand) == null) {
            p.sendActionBar(Component.text("Auf den Buchstand passt nur ein Codex.", NamedTextColor.GRAY));
            return true;
        }
        if (empty) {
            p.sendActionBar(Component.text(s.kind.standName + " – Arbeitsplatz der "
                    + (s.kind == FollowerKind.KREUZRITTER ? "Kreuzritter" : "Satanisten") + ". Hier kannst du deinen Codex ablegen.",
                    NamedTextColor.GRAY));
            return true;
        }
        return false;                                                       // Stand in der Hand: daneben setzen
    }

    private void hit(Player p, Stand s, PlayerInteractEvent event) {
        event.setCancelled(true);
        if (s.ownerId() != null) {
            p.sendActionBar(Component.text("Auf dem Stand liegt der Codex von " + (this.codex == null ? "?" : this.codex.ownerName(s.ownerId()))
                    + " – erst abnehmen.", NamedTextColor.GRAY));
            return;
        }
        boolean creative = p.getGameMode() == GameMode.CREATIVE;
        long now = s.world.getFullTime();
        long key = Block.getBlockKey(s.x, s.y, s.z);
        long[] h = this.hits.get(p.getUniqueId());
        int need = Math.max(1, BalanceFile.i("anhaenger.stand-hits", 3));
        int count = 1;
        if (h != null && h[0] == key && now - h[1] <= 40) count = (int) h[2] + 1;
        Location c = s.center().add(0, 0.6, 0);
        Material look = s.kind == FollowerKind.KREUZRITTER ? Material.QUARTZ_BLOCK : Material.BLACKSTONE;
        s.world.spawnParticle(Particle.BLOCK, c, 12, 0.3, 0.3, 0.3, 0, look.createBlockData());
        if (!creative && count < need) {
            this.hits.put(p.getUniqueId(), new long[]{key, now, count});
            s.world.playSound(c, s.kind == FollowerKind.KREUZRITTER ? "minecraft:block.wood.hit" : "minecraft:block.bone_block.hit",
                    SoundCategory.BLOCKS, 1f, 0.8f);
            return;
        }
        this.hits.remove(p.getUniqueId());
        Block b = s.world.getBlockAt(s.x, s.y, s.z);
        BlockBreakEvent check = new BlockBreakEvent(b, p);
        check.setDropItems(false);
        Bukkit.getPluginManager().callEvent(check);
        if (check.isCancelled()) return;
        remove(s);
        s.world.playSound(c, s.kind == FollowerKind.KREUZRITTER ? "minecraft:block.wood.break" : "minecraft:block.bone_block.break",
                SoundCategory.BLOCKS, 1f, 0.8f);
        s.world.spawnParticle(Particle.BLOCK, c, 40, 0.35, 0.4, 0.35, 0, look.createBlockData());
        if (!creative) s.world.dropItemNaturally(c, item(s.kind));
    }

    JavaPlugin plugin() {
        return this.plugin;
    }
}
