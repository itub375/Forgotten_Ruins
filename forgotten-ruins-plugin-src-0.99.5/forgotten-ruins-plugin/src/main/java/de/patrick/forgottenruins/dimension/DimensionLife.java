package de.patrick.forgottenruins.dimension;

import de.patrick.forgottenruins.BalanceFile;
import de.patrick.forgottenruins.dimension.terrain.CathedralPlan;
import de.patrick.forgottenruins.servant.Servant;
import de.patrick.forgottenruins.servant.ServantManager;
import de.patrick.forgottenruins.statue.StatueKind;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.DyeColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Bee;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.WitherSkeleton;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 0.13 (Paket E): Leben in Himmel und Hoelle.
 * <ul>
 *   <li>SH4 (0.49.0): In der Hoelle erscheinen die Teufel wie normale Mobs irgendwo in den geladenen Chunks
 *       ({@code dimensions.wild-servants.hell}), nicht mehr gezielt beim Spieler.</li>
 *   <li>H7: Diener streifen auch draussen umher (nicht in der Kathedrale, nicht am Rueckkehrportal), mit Obergrenzen
 *       je Dimension und je Spieler. Weit weg von allen Spielern verschwinden sie wieder.</li>
 *   <li>H6: Jeder Diener, den ein Spieler draussen besiegt, zaehlt fuer alle. Nach {@code kills-needed} (Standard 5)
 *       oeffnen sich die Tore der Kathedrale.</li>
 *   <li>H8: Himmel: Schafe und Bienen. Hoelle: Skelette und Witherskelette.</li>
 * </ul>
 * Alle Werte stehen in balance.yml unter {@code dimensions}.
 */
public final class DimensionLife {

    /** Gruppe der Diener, die draussen umherstreifen (je Dimension). */
    public static String wildGroup(DimensionKind kind) {
        return "wild:" + kind.id();
    }

    private final JavaPlugin plugin;
    private final DimensionManager dims;
    private final CathedralManager cathedrals;
    private final ServantManager servants;
    private int tick;

    public DimensionLife(JavaPlugin plugin, DimensionManager dims, CathedralManager cathedrals, ServantManager servants) {
        this.plugin = plugin;
        this.dims = dims;
        this.cathedrals = cathedrals;
        this.servants = servants;
        servants.onDeath(this::onServantDeath);
        // 0.99.2: Diener von draussen jagen niemanden, der in der Kathedrale ist
        Servant.OFF_LIMITS = (g, p) -> g.equals(wildGroup(DimensionKind.HEAVEN)) && cathedrals.inInterior(p.getLocation());
    }

    // =====================================================================
    // Tick
    // =====================================================================

    public void tick() {
        if (!this.dims.enabled()) return;
        this.tick++;
        int wildEvery = BalanceFile.ticks("dimensions.wild-servants.interval-seconds", 6);
        int lifeEvery = BalanceFile.ticks("dimensions.creatures.interval-seconds", 8);
        for (DimensionKind kind : DimensionKind.values()) {
            World w = this.dims.world(kind);
            if (w == null || w.getPlayers().isEmpty()) continue;
            if (this.tick % 40 == 0) despawnFarServants(kind, w);
            if (this.tick % 5 == 0 && kind == DimensionKind.HEAVEN) keepWildOutside(kind, w);   // 0.99.2
            if (this.tick % wildEvery == 0 && BalanceFile.b("dimensions.wild-servants.enabled", true)) spawnWildServant(kind, w);
            if (this.tick % lifeEvery == 0 && BalanceFile.b("dimensions.creatures.enabled", true)) spawnCreature(kind, w);
        }
    }

    // =====================================================================
    // H7: Diener draussen
    // =====================================================================

    private void spawnWildServant(DimensionKind kind, World w) {
        if (this.cathedrals.building(kind)) return;
        String group = wildGroup(kind);
        if (kind == DimensionKind.HELL && BalanceFile.b("dimensions.wild-servants.hell.natural-spawn", true)) {
            spawnNaturalDevil(w, group);
            return;
        }
        if (this.servants.count(group) >= BalanceFile.i("dimensions.wild-servants.max-per-dimension", 6)) return;
        Player p = randomHuntable(w);
        if (p == null) return;
        if (this.cathedrals.inInterior(p.getLocation())) return;               // nicht, wenn er gerade drinnen ist
        int near = BalanceFile.i("dimensions.wild-servants.max-near-player", 3);
        double nearR = BalanceFile.d("dimensions.wild-servants.near-radius", 48);
        if (countWildNear(kind, p.getLocation(), nearR) >= near) return;
        Location at = findSpot(kind, w, p.getLocation(),
                BalanceFile.d("dimensions.wild-servants.min-distance", 18), BalanceFile.d("dimensions.wild-servants.max-distance", 34));
        if (at == null) return;
        StatueKind figure = kind == DimensionKind.HEAVEN ? StatueKind.ENGEL : StatueKind.TEUFEL;
        int variant = this.servants.pickFigure("dimensions.wild-servants.figures", figure);       // DI7: v0–v5
        this.servants.spawn(at, figure, variant, null, group);
    }

    /**
     * SH4 (0.49.0): Teufel erscheinen in der Hoelle wie normale Mobs: irgendwo in den geladenen Chunks, nicht gezielt
     * beim Spieler. Nur ein Mindestabstand zu allen Spielern gilt (wie bei normalen Monstern), dazu die bisherigen
     * Regeln (nicht in der Arena, nicht am Rueckkehrportal, fester Boden, keine Lava).
     */
    private void spawnNaturalDevil(World w, String group) {
        if (this.servants.count(group) >= BalanceFile.i("dimensions.wild-servants.hell.max", 10)) return;
        if (randomHuntable(w) == null) return;
        org.bukkit.Chunk[] chunks = w.getLoadedChunks();
        if (chunks.length == 0) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double minPlayer = BalanceFile.d("dimensions.wild-servants.hell.min-player-distance", 24);
        double far = BalanceFile.d("dimensions.wild-servants.hell.despawn-distance", 128);
        Location arrival = this.dims.arrival(DimensionKind.HELL);
        double keepArrival = BalanceFile.d("dimensions.wild-servants.arrival-distance", 24);
        Location center = w.getWorldBorder().getCenter();
        double inside = w.getWorldBorder().getSize() / 2 - 24;                 // nicht auf der Randmauer
        for (int attempt = 0; attempt < 12; attempt++) {
            org.bukkit.Chunk c = chunks[r.nextInt(chunks.length)];
            if (c.getLoadLevel() != org.bukkit.Chunk.LoadLevel.ENTITY_TICKING) continue;
            int x = (c.getX() << 4) + r.nextInt(16), z = (c.getZ() << 4) + r.nextInt(16);
            if (Math.abs(x - center.getX()) > inside || Math.abs(z - center.getZ()) > inside) continue;
            if (CathedralManager.onFootprint(DimensionKind.HELL, x, z)) continue;
            if (arrival != null && Math.hypot(x - arrival.getX(), z - arrival.getZ()) < keepArrival) continue;
            Location at = spotInColumn(w, x, z, w.getHighestBlockYAt(x, z) + 1, 1, -4);
            if (at == null) continue;
            double nearest = Double.MAX_VALUE;
            for (Player p : w.getPlayers()) {
                if (p.getGameMode() == GameMode.SPECTATOR) continue;
                nearest = Math.min(nearest, p.getLocation().distance(at));
            }
            if (nearest < minPlayer || nearest > far) continue;
            int variant = this.servants.pickFigure("dimensions.wild-servants.figures", StatueKind.TEUFEL);
            this.servants.spawn(at, StatueKind.TEUFEL, variant, null, group);
            return;
        }
    }

    /** Erste freie Stelle in einer Spalte, von baseY + up abwaerts bis baseY + down. Regeln wie {@link #findSpot}. */
    private Location spotInColumn(World w, int x, int z, int baseY, int up, int down) {
        for (int dy = up; dy >= down; dy--) {
            Block feet = w.getBlockAt(x, baseY + dy, z);
            Block below = feet.getRelative(0, -1, 0);
            if (!feet.isPassable() || feet.isLiquid() || !feet.getRelative(0, 1, 0).isPassable()
                    || feet.getRelative(0, 1, 0).isLiquid()) continue;
            if (below.isPassable() || below.isLiquid()) continue;
            String m = below.getType().name();
            if (m.contains("MAGMA") || m.contains("LEAVES") || m.contains("WOOL") || m.contains("CAMPFIRE")) continue;
            if (feet.getType().name().contains("FIRE")) continue;
            Location l = feet.getLocation().add(0.5, 0, 0.5);
            if (this.cathedrals.inInterior(l)) continue;
            return l;
        }
        return null;
    }

    private int countWildNear(DimensionKind kind, Location at, double r) {
        String group = wildGroup(kind);
        int n = 0;
        for (Servant s : this.servants.servants()) {
            if (!group.equals(s.group()) || s.body().getWorld() != at.getWorld()) continue;
            if (s.body().getLocation().distanceSquared(at) <= r * r) n++;
        }
        return n;
    }

    /** 0.99.2: letzte Stelle draussen je Diener (fuer {@link #keepWildOutside}). */
    private final java.util.Map<java.util.UUID, Location> lastOutside = new java.util.HashMap<>();

    /**
     * 0.99.2: Diener, die draussen erscheinen, duerfen nicht in die Kathedrale. Laeuft einer hinein (z. B. hinter einem
     * Spieler her), steht er wieder an seiner letzten Stelle draussen; ist sein Ziel drinnen, laesst er es los.
     */
    private void keepWildOutside(DimensionKind kind, World w) {
        String group = wildGroup(kind);
        java.util.Set<java.util.UUID> seen = new java.util.HashSet<>();
        for (Servant s : List.copyOf(this.servants.servants())) {
            if (!group.equals(s.group()) || s.body().getWorld() != w) continue;
            java.util.UUID id = s.body().getUniqueId();
            seen.add(id);
            Location l = s.body().getLocation();
            Player t = s.target();
            if (t != null && this.cathedrals.inInterior(t.getLocation())) {
                s.setTarget(null);
                s.body().getPathfinder().stopPathfinding();
            }
            if (this.cathedrals.inInterior(l) || this.cathedrals.inInterior(l.clone().add(0, 1, 0))) {
                Location back = this.lastOutside.get(id);
                if (back == null) this.servants.remove(s);
                else {
                    back.setYaw(l.getYaw());
                    s.body().teleport(back);
                    s.body().getPathfinder().stopPathfinding();
                }
            } else {
                this.lastOutside.put(id, l.clone());
            }
        }
        this.lastOutside.keySet().retainAll(seen);
    }

    /** Diener draussen, die weit weg von allen Spielern sind, verschwinden (sie werden ohnehin nicht gespeichert). */
    private void despawnFarServants(DimensionKind kind, World w) {
        String group = wildGroup(kind);
        double far = kind == DimensionKind.HELL && BalanceFile.b("dimensions.wild-servants.hell.natural-spawn", true)
                ? BalanceFile.d("dimensions.wild-servants.hell.despawn-distance", 128)
                : BalanceFile.d("dimensions.wild-servants.despawn-distance", 80);
        for (Servant s : List.copyOf(this.servants.servants())) {
            if (!group.equals(s.group()) || s.body().getWorld() != w) continue;
            boolean close = false;
            for (Player p : w.getPlayers()) {
                if (p.getLocation().distanceSquared(s.body().getLocation()) <= far * far) {
                    close = true;
                    break;
                }
            }
            if (!close) this.servants.remove(s);
        }
    }

    // =====================================================================
    // H6: Zaehlen
    // =====================================================================

    private void onServantDeath(Servant s) {
        String group = s.group();
        if (group == null || !group.startsWith("wild:")) return;
        DimensionKind kind = this.dims.kindOf(s.body().getWorld());
        if (kind == null || !wildGroup(kind).equals(group)) return;
        Player killer = s.body().getKiller();
        if (killer == null) return;
        int need = CathedralManager.killsNeeded();
        int n = this.cathedrals.countKill(kind);
        if (n < 0) return;                                         // Tore schon offen
        NamedTextColor color = kind == DimensionKind.HEAVEN ? NamedTextColor.GOLD : NamedTextColor.DARK_RED;
        World w = s.body().getWorld();
        if (n >= need) {
            Title t = Title.title(Component.text("Die Tore öffnen sich", color),
                    Component.text(kind == DimensionKind.HEAVEN ? "Die Kathedrale des Himmels erwartet dich" : "Das Kolosseum der Hölle erwartet dich",
                            NamedTextColor.GRAY),
                    Title.Times.times(Duration.ofMillis(400), Duration.ofMillis(2500), Duration.ofMillis(800)));
            for (Player p : w.getPlayers()) {
                p.showTitle(t);
                p.playSound(p.getLocation(), kind == DimensionKind.HEAVEN ? "minecraft:block.bell.use" : "minecraft:entity.wither.ambient",
                        SoundCategory.MASTER, kind == DimensionKind.HEAVEN ? 1.0f : 0.5f, 0.5f);
            }
        } else {
            Component msg = Component.text((kind == DimensionKind.HEAVEN ? "Engel" : "Teufel") + " besiegt: " + n + " / " + need, color);
            for (Player p : w.getPlayers()) {
                p.sendActionBar(msg);
                p.playSound(p.getLocation(), "minecraft:block.note_block.bell", SoundCategory.MASTER, 0.6f, 0.5f + 0.1f * n);
            }
        }
    }

    // =====================================================================
    // H8: Tiere und Monster
    // =====================================================================

    private void spawnCreature(DimensionKind kind, World w) {
        Player p = randomPlayer(w);
        if (p == null) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        String base = "dimensions.creatures." + kind.id() + ".";
        Class<? extends LivingEntity> type;
        String key;
        if (kind == DimensionKind.HEAVEN) {
            boolean bee = r.nextDouble() < BalanceFile.d(base + "bee-share", 0.35);
            type = bee ? Bee.class : Sheep.class;
            key = bee ? "bees" : "sheep";
        } else {
            boolean wither = r.nextDouble() < BalanceFile.d(base + "wither-skeleton-share", 0.4);
            type = wither ? WitherSkeleton.class : Skeleton.class;
            key = wither ? "wither-skeletons" : "skeletons";
        }
        int max = BalanceFile.i(base + key, kind == DimensionKind.HEAVEN ? (key.equals("bees") ? 6 : 12) : (key.equals("skeletons") ? 6 : 4));
        if (max <= 0 || w.getEntitiesByClass(type).size() >= max) return;
        Location at = findSpot(kind, w, p.getLocation(), BalanceFile.d("dimensions.creatures.min-distance", 24),
                BalanceFile.d("dimensions.creatures.max-distance", 48));
        if (at == null) return;
        if (type == Bee.class) at.add(0, 1.5, 0);
        LivingEntity e = w.spawn(at, type, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.CUSTOM, mob -> {
            if (mob instanceof Sheep sheep) sheep.setColor(sheepColor(r));
        });
        if (e instanceof Bee bee) bee.setAnger(0);
    }

    private static DyeColor sheepColor(ThreadLocalRandom r) {
        double d = r.nextDouble();
        if (d < 0.70) return DyeColor.WHITE;
        if (d < 0.85) return DyeColor.PINK;
        if (d < 0.95) return DyeColor.LIGHT_GRAY;
        return DyeColor.LIGHT_BLUE;
    }

    // =====================================================================
    // Hilfen
    // =====================================================================

    private static Player randomPlayer(World w) {
        List<Player> list = new ArrayList<>();
        for (Player p : w.getPlayers()) if (p.getGameMode() != GameMode.SPECTATOR) list.add(p);
        return list.isEmpty() ? null : list.get(ThreadLocalRandom.current().nextInt(list.size()));
    }

    private static Player randomHuntable(World w) {
        List<Player> list = new ArrayList<>();
        for (Player p : w.getPlayers()) {
            if (!p.isDead() && (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE)) list.add(p);
        }
        return list.isEmpty() ? null : list.get(ThreadLocalRandom.current().nextInt(list.size()));
    }

    /**
     * Freie Stelle im Ring min..max um den Spieler: fester Boden, zwei Bloecke Luft, kein Wasser und keine Lava,
     * nicht auf oder in der Kathedrale, nicht am Rueckkehrportal, nur in geladenen Chunks.
     */
    private Location findSpot(DimensionKind kind, World w, Location around, double min, double max) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Location arrival = this.dims.arrival(kind);
        double keepArrival = BalanceFile.d("dimensions.wild-servants.arrival-distance", 24);
        for (int attempt = 0; attempt < 16; attempt++) {
            double a = r.nextDouble() * Math.PI * 2;
            double d = min + r.nextDouble() * Math.max(0.1, max - min);
            int x = (int) Math.floor(around.getX() + Math.cos(a) * d);
            int z = (int) Math.floor(around.getZ() + Math.sin(a) * d);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            if (CathedralManager.onFootprint(kind, x, z)) continue;
            if (arrival != null && Math.hypot(x - arrival.getX(), z - arrival.getZ()) < keepArrival) continue;
            if (!w.getWorldBorder().isInside(new Location(w, x, around.getY(), z))) continue;
            Location l = spotInColumn(w, x, z, (int) Math.floor(around.getY()), 6, -10);
            if (l != null) return l;
        }
        return null;
    }

    /** /fr: Diener draussen und Tiere zaehlen (fuer die Info-Ausgabe). */
    public String summary(DimensionKind kind) {
        World w = this.dims.world(kind);
        if (w == null) return "nicht geladen";
        int wild = this.servants.count(wildGroup(kind));
        if (kind == DimensionKind.HEAVEN) {
            return wild + " Diener draußen, " + w.getEntitiesByClass(Sheep.class).size() + " Schafe, "
                    + w.getEntitiesByClass(Bee.class).size() + " Bienen";
        }
        return wild + " Diener draußen, " + w.getEntitiesByClass(Skeleton.class).size() + " Skelette, "
                + w.getEntitiesByClass(WitherSkeleton.class).size() + " Witherskelette";
    }
}
