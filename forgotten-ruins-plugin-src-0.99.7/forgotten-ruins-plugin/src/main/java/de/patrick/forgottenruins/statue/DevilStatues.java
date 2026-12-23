package de.patrick.forgottenruins.statue;

import de.patrick.forgottenruins.Balance;
import de.patrick.forgottenruins.servant.ServantManager;
import de.patrick.forgottenruins.site.Site;
import de.patrick.forgottenruins.site.SiteManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Chest;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Paket 1J (0.57): Teufelsstatuen.
 * <ul>
 *   <li><b>SH28 Loot-Klau (seit 0.99.6 alle Statuen, auch Engel und kleine):</b> Toetet eine Statue (oder ihr Lichtball
 *       bzw. ihr Skelett) einen Spieler, wandern seine Items in eine grosse Truhe neben
 *       ihrem Sockel bzw. Altar (Statuen ohne Ort: neben ihrem Platz bzw. dort, wo sie steht). Der Codex ist schon
 *       vorher aus der Beute genommen ({@code CodexManager}, Prioritaet HIGH). XP faellt normal. Beim
 *       Wiedererscheinen bekommt der Spieler eine Karte zu dieser Truhe.</li>
 *   <li><b>SH29 Echter Teufel:</b> Zaehler je Spieler (im Spieler gespeichert). Nach jeder n-ten besiegten (mittleren)
 *       Teufelsstatue erscheint kurz darauf hinter ihm ein Diener-Teufel der zuletzt besiegten Figur.</li>
 * </ul>
 * Die Portalsperre (SH27) sitzt in {@link StatueManager#onPortal}.
 */
public final class DevilStatues implements Listener {

    private static final Component CHEST_NAME = Component.text("Beute der Statue");
    private static final BlockFace[] SIDES = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};

    private final JavaPlugin plugin;
    private final StatueManager statues;
    private final SiteManager sites;
    private final ServantManager servants;
    private final Balance balance;
    private final NamespacedKey keyLootChest;
    private final NamespacedKey keyDevilKills;
    private final NamespacedKey keyPendingMaps;

    public DevilStatues(JavaPlugin plugin, StatueManager statues, SiteManager sites, ServantManager servants, Balance balance) {
        this.plugin = plugin;
        this.statues = statues;
        this.sites = sites;
        this.servants = servants;
        this.balance = balance;
        this.keyLootChest = new NamespacedKey(plugin, "devil_loot");
        this.keyDevilKills = new NamespacedKey(plugin, "devil_statues_killed");
        this.keyPendingMaps = new NamespacedKey(plugin, "loot_maps");
        statues.setKillListener(this::onStatueKilled);
    }

    // =====================================================================
    // SH28: Beute in die Truhe am Sockel
    // =====================================================================

    /** Nach Codex (HIGH) und Belohnungen (HIGH); der Absturz-Handler des Himmels betrifft keine Statuen. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!this.balance.devilLootTheft || event.getKeepInventory()) return;
        Entity cause = event.getDamageSource().getCausingEntity();
        Statue st = this.statues.statueOf(cause);
        if (st == null && this.statues.abilities() != null) st = this.statues.abilities().summonerOf(cause);
        if (st == null) return;
        List<ItemStack> loot = new ArrayList<>();
        for (ItemStack it : event.getDrops()) {
            if (it != null && !it.getType().isAir() && it.getAmount() > 0) loot.add(it);
        }
        if (loot.isEmpty()) return;
        Location anchor = anchorOf(st);
        if (anchor == null || anchor.getWorld() == null) return;
        this.lastChest = null;
        List<ItemStack> rest = store(anchor, loot);
        if (rest == null) return;                                        // kein Platz gefunden: Beute faellt normal
        event.getDrops().clear();
        event.getDrops().addAll(rest);                                   // passt nicht alles hinein: der Rest faellt normal
        Player p = event.getPlayer();
        World w = anchor.getWorld();
        w.playSound(anchor, "minecraft:block.chest.close", SoundCategory.HOSTILE, 1.0f, 0.5f);
        w.playSound(anchor, "minecraft:entity.blaze.shoot", SoundCategory.HOSTILE, 0.6f, 0.5f);
        w.spawnParticle(Particle.LARGE_SMOKE, anchor.clone().add(0.5, 1.0, 0.5), 20, 0.5, 0.5, 0.5, 0.02);
        Location chest = this.lastChest == null ? anchor : this.lastChest;
        p.sendMessage(Component.text("Die Statue hat deine Sachen mitgenommen. Sie liegen in einer Truhe bei "
                + chest.getBlockX() + " " + chest.getBlockY() + " " + chest.getBlockZ() + ".", NamedTextColor.DARK_RED));
        remember(p, chest);
    }

    // ---------------------------------------------------------------- 0.99.6: Karte zur Truhe

    /** Truhe, in die zuletzt etwas gelegt wurde. */
    private Location lastChest;

    /** Karte vormerken (im Spieler gespeichert, uebersteht auch das Ausloggen auf dem Todesbildschirm). */
    private void remember(Player p, Location chest) {
        if (!de.patrick.forgottenruins.BalanceFile.b("statues.loot-theft.map", true)) return;
        String entry = chest.getWorld().getUID() + ";" + chest.getBlockX() + ";" + chest.getBlockY() + ";" + chest.getBlockZ();
        String old = p.getPersistentDataContainer().get(this.keyPendingMaps, PersistentDataType.STRING);
        p.getPersistentDataContainer().set(this.keyPendingMaps, PersistentDataType.STRING, old == null || old.isEmpty() ? entry : old + "|" + entry);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(org.bukkit.event.player.PlayerRespawnEvent event) {
        Player p = event.getPlayer();
        this.plugin.getServer().getScheduler().runTask(this.plugin, () -> giveMaps(p));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(org.bukkit.event.player.PlayerJoinEvent event) {
        Player p = event.getPlayer();
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> giveMaps(p), 20L);
    }

    private void giveMaps(Player p) {
        if (!p.isOnline() || p.isDead()) return;
        String raw = p.getPersistentDataContainer().get(this.keyPendingMaps, PersistentDataType.STRING);
        if (raw == null || raw.isEmpty()) return;
        p.getPersistentDataContainer().remove(this.keyPendingMaps);
        for (String e : raw.split("\\|")) {
            String[] a = e.split(";");
            World w = a.length < 4 ? null : this.plugin.getServer().getWorld(java.util.UUID.fromString(a[0]));
            if (w == null) continue;
            ItemStack map = lootMap(new Location(w, Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3])));
            for (ItemStack left : p.getInventory().addItem(map).values()) p.getWorld().dropItemNaturally(p.getLocation(), left);
        }
        p.sendMessage(Component.text("Du hast eine Karte zu der Truhe mit deinen Sachen.", NamedTextColor.GRAY));
    }

    /** Karte mit rotem X auf der Truhe; Welt und Koordinaten stehen im Text. */
    public static ItemStack lootMap(Location chest) {
        World w = chest.getWorld();
        String where = switch (w.getEnvironment()) {
            case NETHER -> "Im Nether bei ";
            case NORMAL -> "In der Oberwelt bei ";
            default -> "Bei ";
        };
        return de.patrick.forgottenruins.site.RuinLoot.mapTo(chest, Component.text("Karte zu deinen Sachen"),
                List.of(where + chest.getBlockX() + " " + chest.getBlockY() + " " + chest.getBlockZ()));
    }

    /** Sockel bzw. Altar der Statue; ohne Ort ihr Platz, sonst wo sie gerade steht. */
    private Location anchorOf(Statue st) {
        if (st.siteId() != null && st.socket() >= 0 && this.sites != null) {
            Site site = this.sites.site(st.siteId());
            if (site != null) {
                try {
                    Block b = site.socketBlock(st.socket());
                    if (b != null) return b.getLocation();
                } catch (RuntimeException ignored) {
                    // Sockel nicht (mehr) im Bauplan: Platz der Statue
                }
            }
        }
        Location home = st.home();
        if (home != null) return home.getBlock().getLocation();
        return st.body().getLocation().getBlock().getLocation();
    }

    /**
     * Items in Truhen am Sockel legen: zuerst in eine schon vorhandene Beutetruhe der Statue, dann in neue grosse
     * Truhen. Liefert, was nicht mehr hineinpasst (leer = alles verstaut), oder null, wenn kein Platz fuer eine Truhe da war.
     */
    private List<ItemStack> store(Location anchor, List<ItemStack> loot) {
        List<ItemStack> rest = new ArrayList<>(loot);
        boolean placedAny = false;
        Inventory existing = existingChest(anchor);
        if (existing != null) {
            rest = add(existing, rest);
            placedAny = true;
        }
        for (int tries = 0; tries < 3 && !rest.isEmpty(); tries++) {
            Inventory inv = placeChest(anchor);
            if (inv == null) break;
            placedAny = true;
            rest = add(inv, rest);
        }
        return placedAny ? rest : null;
    }

    private static List<ItemStack> add(Inventory inv, List<ItemStack> items) {
        Map<Integer, ItemStack> left = inv.addItem(items.toArray(new ItemStack[0]));
        return new ArrayList<>(left.values());
    }

    /** Beutetruhe einer frueheren Niederlage in der Naehe mit freiem Platz. */
    private Inventory existingChest(Location anchor) {
        int r = this.balance.devilLootSearchRadius + 1;
        World w = anchor.getWorld();
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -8; dy <= 8; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    Block b = w.getBlockAt(anchor.getBlockX() + dx, anchor.getBlockY() + dy, anchor.getBlockZ() + dz);
                    if (b.getType() != Material.CHEST) continue;
                    if (!(b.getState() instanceof org.bukkit.block.Chest chest)) continue;
                    if (!chest.getPersistentDataContainer().has(this.keyLootChest, PersistentDataType.BYTE)) continue;
                    Inventory inv = chest.getInventory();
                    if (inv.firstEmpty() >= 0) {
                        this.lastChest = b.getLocation();
                        return inv;
                    }
                }
            }
        }
        return null;
    }

    /**
     * Grosse Truhe (zwei Bloecke) nahe am Sockel: auf festem Boden, mit Luft darueber, Vorderseite zum Sockel.
     * Gesucht wird im Umkreis {@code search-radius} und 8 Bloecke nach oben und unten (kopfueber haengende Sockel:
     * die Truhe steht dann auf dem Boden des Raumes darunter). Gibt das Inventar zurueck, null = kein Platz.
     */
    private Inventory placeChest(Location anchor) {
        World w = anchor.getWorld();
        int r = this.balance.devilLootSearchRadius;
        int ax = anchor.getBlockX(), ay = anchor.getBlockY(), az = anchor.getBlockZ();
        Block best = null;
        BlockFace bestFace = null;
        double bestScore = Double.MAX_VALUE;
        for (int dy = -8; dy <= 8; dy++) {
            int y = ay + dy;
            if (y <= w.getMinHeight() || y >= w.getMaxHeight() - 2) continue;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx == 0 && dz == 0) continue;                   // nicht auf den Sockel selbst
                    Block a = w.getBlockAt(ax + dx, y, az + dz);
                    BlockFace face = faceToward(dx, dz);
                    Block b = a.getRelative(clockwise(face));
                    if (!free(a) || !free(b)) continue;
                    if (!ground(a.getRelative(BlockFace.DOWN)) || !ground(b.getRelative(BlockFace.DOWN))) continue;
                    if (!free(a.getRelative(BlockFace.UP)) || !free(b.getRelative(BlockFace.UP))) continue;
                    // nah am Sockel, moeglichst auf seiner Hoehe (aufrecht: Sockel + 1), keine Lava daneben
                    double score = dx * dx + dz * dz + 3.0 * Math.abs(dy - 1);
                    if (nearLava(a) || nearLava(b)) score += 50;
                    if (score < bestScore) {
                        bestScore = score;
                        best = a;
                        bestFace = face;
                    }
                }
            }
        }
        if (best == null) return null;
        Block left = best;
        Block right = best.getRelative(clockwise(bestFace));
        set(left, bestFace, Chest.Type.LEFT);
        set(right, bestFace, Chest.Type.RIGHT);
        if (!(left.getState() instanceof org.bukkit.block.Chest chest)) return null;
        this.lastChest = left.getLocation();
        chest.customName(CHEST_NAME);
        chest.getPersistentDataContainer().set(this.keyLootChest, PersistentDataType.BYTE, (byte) 1);
        chest.update(true, false);
        if (right.getState() instanceof org.bukkit.block.Chest other) {
            other.customName(CHEST_NAME);
            other.getPersistentDataContainer().set(this.keyLootChest, PersistentDataType.BYTE, (byte) 1);
            other.update(true, false);
        }
        return ((org.bukkit.block.Chest) left.getState()).getInventory();
    }

    private static void set(Block b, BlockFace facing, Chest.Type type) {
        b.setType(Material.CHEST, false);
        Chest data = (Chest) Material.CHEST.createBlockData();
        data.setFacing(facing);
        data.setType(type);
        b.setBlockData(data, false);
    }

    /** Vorderseite zeigt zum Sockel (Truhe bei dx/dz vom Sockel aus). */
    private static BlockFace faceToward(int dx, int dz) {
        if (Math.abs(dx) >= Math.abs(dz)) return dx > 0 ? BlockFace.WEST : BlockFace.EAST;
        return dz > 0 ? BlockFace.NORTH : BlockFace.SOUTH;
    }

    /** Vanilla: die linke Haelfte (type=left) hat ihren Partner im Uhrzeigersinn neben sich. */
    private static BlockFace clockwise(BlockFace f) {
        for (int i = 0; i < SIDES.length; i++) if (SIDES[i] == f) return SIDES[(i + 1) % SIDES.length];
        return BlockFace.EAST;
    }

    private static boolean free(Block b) {
        Material m = b.getType();
        if (m.isAir()) return true;
        return b.isReplaceable() && !b.isLiquid() && m != Material.FIRE && m != Material.SOUL_FIRE;
    }

    private static boolean ground(Block b) {
        Material m = b.getType();
        return m.isSolid() && m.isOccluding() && m != Material.MAGMA_BLOCK && m != Material.CHEST && m != Material.SPAWNER;
    }

    private static boolean nearLava(Block b) {
        for (BlockFace f : SIDES) if (b.getRelative(f).getType() == Material.LAVA) return true;
        return b.getRelative(BlockFace.DOWN).getType() == Material.LAVA;
    }

    // =====================================================================
    // SH29: echter Teufel nach jeder n-ten besiegten Teufelsstatue
    // =====================================================================

    private void onStatueKilled(Player killer, StatueKind kind, int variant, Location where) {
        if (killer == null || kind != StatueKind.TEUFEL) return;
        var pdc = killer.getPersistentDataContainer();
        int count = pdc.getOrDefault(this.keyDevilKills, PersistentDataType.INTEGER, 0) + 1;
        pdc.set(this.keyDevilKills, PersistentDataType.INTEGER, count);
        int every = this.balance.realDevilEvery;
        if (every <= 0 || count % every != 0 || this.servants == null) return;
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> summonBehind(killer, variant),
                Math.max(1, this.balance.realDevilDelayTicks));
    }

    /** Zaehler eines Spielers (fuer /fr). */
    public int killCount(Player p) {
        return p.getPersistentDataContainer().getOrDefault(this.keyDevilKills, PersistentDataType.INTEGER, 0);
    }

    public void setKillCount(Player p, int count) {
        p.getPersistentDataContainer().set(this.keyDevilKills, PersistentDataType.INTEGER, Math.max(0, count));
    }

    /** Diener-Teufel der Figur {@code variant} hinter dem Spieler; findet sich dort kein Platz, seitlich oder nahe. */
    public void summonBehind(Player p, int variant) {
        if (!p.isOnline() || p.isDead()) return;
        Location at = behind(p);
        Statue.whisperBehind(p);
        p.getWorld().playSound(at, "minecraft:entity.wither.ambient", SoundCategory.HOSTILE, 0.6f, 0.6f);
        this.servants.spawn(at, StatueKind.TEUFEL, variant, p, null);
    }

    private Location behind(Player p) {
        Location eye = p.getLocation();
        Vector dir = eye.getDirection().setY(0);
        if (dir.lengthSquared() < 1.0e-4) dir = new Vector(0, 0, 1);
        dir.normalize();
        double d = this.balance.realDevilDistance;
        Vector side = new Vector(-dir.getZ(), 0, dir.getX());
        Vector[] tries = {dir.clone().multiply(-d), dir.clone().multiply(-d * 0.6), side.clone().multiply(d),
                side.clone().multiply(-d), dir.clone().multiply(-1.2)};
        for (Vector v : tries) {
            Location l = eye.clone().add(v);
            for (int dy : new int[] {0, 1, -1, 2, -2}) {
                Block feet = l.getWorld().getBlockAt(l.getBlockX(), l.getBlockY() + dy, l.getBlockZ());
                if (feet.isPassable() && !feet.isLiquid() && feet.getRelative(BlockFace.UP).isPassable()
                        && !feet.getRelative(BlockFace.DOWN).isPassable()) {
                    Location out = feet.getLocation().add(0.5, 0, 0.5);
                    out.setYaw(eye.getYaw());                            // blickt in dieselbe Richtung wie der Spieler, also auf ihn
                    return out;
                }
            }
        }
        return eye.clone();
    }
}
