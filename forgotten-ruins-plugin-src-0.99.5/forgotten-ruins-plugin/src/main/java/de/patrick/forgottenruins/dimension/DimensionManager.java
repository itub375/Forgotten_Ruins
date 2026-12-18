package de.patrick.forgottenruins.dimension;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Biome;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.weather.ThunderChangeEvent;
import org.bukkit.event.weather.WeatherChangeEvent;
import org.bukkit.event.world.PortalCreateEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Phase 6.0: die Dimensionen Himmel und Hoelle.
 * <ul>
 *   <li>legt beide Welten beim Start an bzw. laedt sie (eigene Generatoren, Weltgrenze),</li>
 *   <li>Himmel: immer Tag, kein Wetter; wer von der Insel faellt, stirbt im Nichts und verliert alles,</li>
 *   <li>beide: keine natuerlichen Mobs, keine Nether- oder Endportale hinein oder hinaus,</li>
 *   <li>Stimmung: Lichtfunken im Himmel, Asche und Glut in der Hoelle (nur fuer Spieler dort sichtbar),</li>
 *   <li>Reisen fuer die Testbefehle (die Portale folgen in Teil 6.1) mit gespeicherter Rueckkehr-Position.</li>
 * </ul>
 */
public final class DimensionManager implements Listener {

    /** Todesart beim Absturz aus dem Himmel (Datapack). */
    public static final Key HEAVEN_FALL_DAMAGE = Key.key("forgotten_ruins", "heaven_fall");

    private final JavaPlugin plugin;
    private final Map<DimensionKind, World> worlds = new EnumMap<>(DimensionKind.class);
    private final Map<DimensionKind, HeavenGenerator> heavenGen = new EnumMap<>(DimensionKind.class);
    private final Map<DimensionKind, HellGenerator> hellGen = new EnumMap<>(DimensionKind.class);
    /** Spieler, die gerade aus dem Himmel gestuerzt sind (ihr Tod loescht alle Drops). */
    private final Set<UUID> fallen = new HashSet<>();
    private final NamespacedKey returnKey;

    private boolean enabled;
    private long heavenTime;
    private int fallDeathY;
    private boolean ambientParticles;
    private int tick;

    public DimensionManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.returnKey = new NamespacedKey(plugin, "dimension_return");
    }

    /** Beide Welten anlegen bzw. laden. Muss in onEnable laufen. */
    public void start() {
        FileConfiguration cfg = this.plugin.getConfig();
        this.enabled = cfg.getBoolean("dimensions.enabled", true);
        if (!this.enabled) {
            this.plugin.getLogger().info("Dimensionen sind in der config.yml ausgeschaltet.");
            return;
        }
        this.heavenTime = cfg.getLong("dimensions.heaven.time", 6000L);
        this.fallDeathY = cfg.getInt("dimensions.heaven.fall-death-y", 60);
        this.ambientParticles = cfg.getBoolean("dimensions.ambient-particles", true);
        for (DimensionKind kind : DimensionKind.values()) {
            try {
                create(kind, cfg.getConfigurationSection(kind.configPath()));
            } catch (RuntimeException e) {
                this.plugin.getLogger().severe("Dimension " + kind.displayName() + " konnte nicht angelegt werden: " + e);
            }
        }
    }

    private void create(DimensionKind kind, ConfigurationSection sec) {
        String name = sec == null ? kind.defaultWorldName() : sec.getString("world-name", kind.defaultWorldName());
        String biomeId = sec == null ? kind.defaultBiome() : sec.getString("biome", kind.defaultBiome());
        // TP5 (0.75): alte Standardwerte aus aelteren config.yml auf die eigenen Biome umstellen
        if ("minecraft:cherry_grove".equals(biomeId) || "minecraft:crimson_forest".equals(biomeId)) biomeId = kind.defaultBiome();
        Biome biome = resolveBiome(biomeId, kind == DimensionKind.HEAVEN ? Biome.CHERRY_GROVE : Biome.CRIMSON_FOREST);
        int defaultSize = 600;                              // H1 (0.13): beide 600 x 600
        int size = sec == null ? defaultSize : sec.getInt("size", defaultSize);

        WorldCreator creator = new WorldCreator(name).generateStructures(false);
        if (kind == DimensionKind.HEAVEN) {
            int radius = sec == null ? 270 : sec.getInt("island-radius", 270);   // H2: groessere Insel
            int surface = sec == null ? 100 : sec.getInt("island-height", 100);
            HeavenGenerator gen = new HeavenGenerator(radius, surface, biome);
            this.heavenGen.put(kind, gen);
            creator.environment(World.Environment.NORMAL).generator(gen);
        } else {
            int floor = sec == null ? 48 : sec.getInt("floor-height", 48);
            int wall = sec == null ? 150 : sec.getInt("wall-height", 150);
            HellGenerator gen = new HellGenerator(size / 2, floor, wall, biome);
            this.hellGen.put(kind, gen);
            creator.environment(World.Environment.NETHER).generator(gen);
        }

        World w = this.plugin.getServer().createWorld(creator);
        if (w == null) throw new IllegalStateException("createWorld lieferte nichts für " + name);
        w.getWorldBorder().setCenter(0.5, 0.5);
        w.getWorldBorder().setSize(size);
        w.setSpawnLocation(arrivalOf(kind, w));
        if (kind == DimensionKind.HEAVEN) {
            w.setStorm(false);
            w.setThundering(false);
            w.setClearWeatherDuration(Integer.MAX_VALUE);
            w.setTime(this.heavenTime);
        }
        this.worlds.put(kind, w);
        this.plugin.getLogger().info("Dimension " + kind.displayName() + " bereit: Welt \"" + w.getName()
                + "\", Biom " + biomeId + ", Grenze " + size + " × " + size + ".");
    }

    private Biome resolveBiome(String id, Biome fallback) {
        NamespacedKey key = NamespacedKey.fromString(id);
        Biome b = key == null ? null : RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME).get(key);
        if (b == null) {
            this.plugin.getLogger().warning("Biom \"" + id + "\" unbekannt, nehme " + fallback.getKey() + ".");
            return fallback;
        }
        return b;
    }

    // ------------------------------------------------------------------ Abfragen

    public boolean enabled() {
        return this.enabled;
    }

    public World world(DimensionKind kind) {
        return this.worlds.get(kind);
    }

    /** Die Dimension dieser Welt, oder {@code null} fuer jede andere Welt. */
    public DimensionKind kindOf(World w) {
        if (w == null) return null;
        for (Map.Entry<DimensionKind, World> e : this.worlds.entrySet()) {
            if (e.getValue().getUID().equals(w.getUID())) return e.getKey();
        }
        return null;
    }

    public boolean isDimension(World w) {
        return kindOf(w) != null;
    }

    /** Ankunftspunkt (dort steht in Teil 6.1 das Rueckkehrportal), mit Blick zur Mitte. */
    public Location arrival(DimensionKind kind) {
        World w = this.worlds.get(kind);
        return w == null ? null : arrivalOf(kind, w);
    }

    private Location arrivalOf(DimensionKind kind, World w) {
        Location l;
        if (kind == DimensionKind.HEAVEN) {
            var s = this.heavenGen.get(kind).shape(w.getSeed());
            l = new Location(w, s.arrivalX + 0.5, s.top(s.arrivalX, s.arrivalZ) + 1, s.arrivalZ + 0.5);
        } else {
            var s = this.hellGen.get(kind).shape(w.getSeed());
            l = new Location(w, s.arrivalX + 0.5, s.ground(s.arrivalX, s.arrivalZ) + 1, s.arrivalZ + 0.5);
        }
        l.setYaw(180f); // Blick nach Norden, zur Mitte
        return l;
    }

    /** Form der Himmelsinsel (null, wenn der Himmel nicht geladen ist). */
    public de.patrick.forgottenruins.dimension.terrain.HeavenShape heavenShape() {
        World w = this.worlds.get(DimensionKind.HEAVEN);
        HeavenGenerator g = this.heavenGen.get(DimensionKind.HEAVEN);
        return w == null || g == null ? null : g.shape(w.getSeed());
    }

    /** Form des Hoellenkessels (null, wenn die Hoelle nicht geladen ist). */
    public de.patrick.forgottenruins.dimension.terrain.HellShape hellShape() {
        World w = this.worlds.get(DimensionKind.HELL);
        HellGenerator g = this.hellGen.get(DimensionKind.HELL);
        return w == null || g == null ? null : g.shape(w.getSeed());
    }

    /** Mitte der Dimension auf Bodenhoehe (dort entsteht in Teil 6.2 die Kathedrale). */
    public Location center(DimensionKind kind) {
        World w = this.worlds.get(kind);
        if (w == null) return null;
        int y = kind == DimensionKind.HEAVEN
                ? this.heavenGen.get(kind).shape(w.getSeed()).top(0, 0)
                : this.hellGen.get(kind).shape(w.getSeed()).ground(0, 0);
        return new Location(w, 0.5, y + 1, 0.5);
    }

    // ------------------------------------------------------------------ Reisen

    /** Spieler in die Dimension bringen. Seine Position in der Oberwelt wird fuer die Rueckkehr gemerkt. */
    public boolean send(Player p, DimensionKind kind) {
        Location to = arrival(kind);
        if (to == null) return false;
        if (!isDimension(p.getWorld())) rememberReturn(p, p.getLocation());
        p.teleportAsync(to);
        return true;
    }

    /** Spieler in die Dimension bringen; zurueck geht es spaeter an {@code back} (z. B. vor das Tor). */
    public boolean sendWithReturn(Player p, DimensionKind kind, Location back) {
        Location to = arrival(kind);
        if (to == null) return false;
        if (back != null) rememberReturn(p, back);
        p.teleportAsync(to);
        return true;
    }

    /** Zurueck an die gemerkte Stelle, sonst zum Spawn der Hauptwelt. */
    public void sendBack(Player p) {
        Location back = storedReturn(p);
        if (back == null) back = this.plugin.getServer().getWorlds().getFirst().getSpawnLocation();
        p.teleportAsync(back);
    }

    public void rememberReturn(Player p, Location l) {
        if (l.getWorld() == null) return;
        String s = l.getWorld().getUID() + ";" + l.getX() + ";" + l.getY() + ";" + l.getZ() + ";" + l.getYaw() + ";" + l.getPitch();
        p.getPersistentDataContainer().set(this.returnKey, PersistentDataType.STRING, s);
    }

    public Location storedReturn(Player p) {
        String s = p.getPersistentDataContainer().get(this.returnKey, PersistentDataType.STRING);
        if (s == null) return null;
        try {
            String[] a = s.split(";");
            World w = this.plugin.getServer().getWorld(UUID.fromString(a[0]));
            if (w == null || isDimension(w)) return null;
            return new Location(w, Double.parseDouble(a[1]), Double.parseDouble(a[2]), Double.parseDouble(a[3]),
                    Float.parseFloat(a[4]), Float.parseFloat(a[5]));
        } catch (RuntimeException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ Tick

    public void tick() {
        if (!this.enabled) return;
        this.tick++;
        World heaven = this.worlds.get(DimensionKind.HEAVEN);
        if (heaven != null) {
            if (this.tick % 20 == 0) heaven.setTime(this.heavenTime);
            if (this.tick % 2 == 0) {
                for (Player p : heaven.getPlayers()) checkFall(p);
            }
        }
        if (this.ambientParticles && this.tick % 10 == 0) {
            if (heaven != null) for (Player p : heaven.getPlayers()) heavenAmbience(p);
            World hell = this.worlds.get(DimensionKind.HELL);
            if (hell != null) for (Player p : hell.getPlayers()) hellAmbience(p);
        }
    }

    /**
     * Absturz aus dem Himmel: Unterhalb von {@code fall-death-y} und ohne festen Block darunter (also im freien Fall
     * ins Nichts) stirbt der Spieler sofort und verliert alles. Wer in der Insel gräbt, steht auf Fels und ist sicher.
     */
    private void checkFall(Player p) {
        if (p.isDead() || p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) return;
        Location l = p.getLocation();
        if (l.getY() >= this.fallDeathY) return;
        if (isRescuedByWings(p)) return;
        World w = p.getWorld();
        int x = l.getBlockX();
        int z = l.getBlockZ();
        for (int y = l.getBlockY(); y >= w.getMinHeight(); y--) {
            if (w.getBlockAt(x, y, z).getType().isSolid()) return;
        }
        killFall(p);
    }

    /** Teil 6.7: Wer die Schwingen des Ophanim traegt, wird von einem Aufwind gerettet (siehe RewardManager). */
    private boolean isRescuedByWings(Player p) {
        return this.wingsRescue != null && this.wingsRescue.test(p);
    }

    private java.util.function.Predicate<Player> wingsRescue;

    /** Phase 6.7: Rettung durch die Schwingen des Ophanim einhaengen. Liefert true, wenn der Spieler gerettet wird. */
    public void setWingsRescue(java.util.function.Predicate<Player> rescue) {
        this.wingsRescue = rescue;
    }

    /** Stirbt dieser Spieler gerade am Absturz aus dem Himmel (alles verloren)? */
    public boolean isFalling(UUID player) {
        return this.fallen.contains(player);
    }

    private void killFall(Player p) {
        this.fallen.add(p.getUniqueId());
        DamageType type = RegistryAccess.registryAccess().getRegistry(RegistryKey.DAMAGE_TYPE).get(HEAVEN_FALL_DAMAGE);
        if (type == null) type = DamageType.OUT_OF_WORLD;
        p.damage(10000.0, DamageSource.builder(type).withDamageLocation(p.getLocation()).build());
        if (!p.isDead()) p.setHealth(0.0);
    }

    private void heavenAmbience(Player p) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Location l = p.getLocation();
        for (int i = 0; i < 3; i++) {
            p.spawnParticle(Particle.END_ROD, l.getX() + r.nextDouble(-12, 12), l.getY() + r.nextDouble(-2, 8),
                    l.getZ() + r.nextDouble(-12, 12), 0, 0, -0.02, 0, 1);
        }
        p.spawnParticle(Particle.WHITE_ASH, l.getX(), l.getY() + 4, l.getZ(), 12, 10, 4, 10, 0);
    }

    private void hellAmbience(Player p) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Location l = p.getLocation();
        p.spawnParticle(Particle.ASH, l.getX(), l.getY() + 3, l.getZ(), 20, 10, 4, 10, 0);
        if (r.nextInt(3) == 0) {
            p.spawnParticle(Particle.LARGE_SMOKE, l.getX() + r.nextDouble(-10, 10), l.getY() + r.nextDouble(0, 6),
                    l.getZ() + r.nextDouble(-10, 10), 0, 0, 0.05, 0, 1);
        }
        if (r.nextInt(2) == 0) {
            p.spawnParticle(Particle.LAVA, l.getX() + r.nextDouble(-8, 8), l.getY(), l.getZ() + r.nextDouble(-8, 8), 1);
        }
    }

    // ------------------------------------------------------------------ Ereignisse

    /** Absturz aus dem Himmel: alles ist verloren, auch bei keepInventory. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent event) {
        Player p = event.getPlayer();
        if (!this.fallen.remove(p.getUniqueId())) return;
        event.setKeepInventory(false);
        event.setKeepLevel(false);
        event.getDrops().clear();
        event.setDroppedExp(0);
        event.setNewExp(0);
        event.setNewLevel(0);
        event.setNewTotalExp(0);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.fallen.remove(event.getPlayer().getUniqueId());
    }

    /** Keine natuerlichen Mobs. Mobs aus dem Plugin (Diener, Bosse), Befehle und Spawn-Eier bleiben erlaubt. */
    /** TP5 (0.75): die verbrannten Baeume der Hoelle brennen ewig, aber verbrennen nicht und Feuer breitet sich nicht aus. */
    @EventHandler(ignoreCancelled = true)
    public void onHellBurn(org.bukkit.event.block.BlockBurnEvent event) {
        if (kindOf(event.getBlock().getWorld()) == DimensionKind.HELL) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onHellFireSpread(org.bukkit.event.block.BlockIgniteEvent event) {
        if (event.getCause() == org.bukkit.event.block.BlockIgniteEvent.IgniteCause.SPREAD
                && kindOf(event.getBlock().getWorld()) == DimensionKind.HELL) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (!isDimension(event.getLocation().getWorld())) return;
        switch (event.getSpawnReason().name()) {
            case "NATURAL", "CHUNK_GEN", "PATROL", "NETHER_PORTAL", "REINFORCEMENTS", "VILLAGE_INVASION",
                 "VILLAGE_DEFENSE", "RAID", "TRAP", "SPAWNER", "TRIAL_SPAWNER", "ENDER_PEARL", "SILVERFISH_BLOCK",
                 "LIGHTNING", "JOCKEY", "MOUNT", "SPAWNER_MINECART" -> event.setCancelled(true);
            default -> { }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onWeather(WeatherChangeEvent event) {
        if (event.toWeatherState() && kindOf(event.getWorld()) == DimensionKind.HEAVEN) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onThunder(ThunderChangeEvent event) {
        if (event.toThunderState() && kindOf(event.getWorld()) == DimensionKind.HEAVEN) event.setCancelled(true);
    }

    /** Nether- und Endportale fuehren weder hinein noch hinaus (Ein- und Ausgang sind die eigenen Portale). */
    @EventHandler(ignoreCancelled = true)
    public void onPlayerPortal(PlayerPortalEvent event) {
        if (isDimension(event.getFrom().getWorld())
                || (event.getTo() != null && isDimension(event.getTo().getWorld()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityPortal(EntityPortalEvent event) {
        if (isDimension(event.getFrom().getWorld())
                || (event.getTo() != null && isDimension(event.getTo().getWorld()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPortalCreate(PortalCreateEvent event) {
        if (isDimension(event.getWorld())) event.setCancelled(true);
    }

    /** In den Dimensionen laesst sich kein Wiedereinstiegspunkt setzen (Bett im Himmel), man erwacht in der Oberwelt. */
    @EventHandler(ignoreCancelled = true)
    public void onSetSpawn(com.destroystokyo.paper.event.player.PlayerSetSpawnEvent event) {
        Location l = event.getLocation();
        if (l != null && isDimension(l.getWorld())) {
            event.setCancelled(true);
            event.getPlayer().sendActionBar(Component.text("Hier findest du keine Ruhe.", NamedTextColor.GRAY));
        }
    }

    @EventHandler
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        Player p = event.getPlayer();
        applyClientTime(p);
        DimensionKind kind = kindOf(p.getWorld());
        if (kind != null) {
            p.sendActionBar(Component.text(kind == DimensionKind.HEAVEN ? "Der Himmel" : "Die Hölle",
                    kind == DimensionKind.HEAVEN ? NamedTextColor.GOLD : NamedTextColor.DARK_RED));
            playIntro(p, kind);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        applyClientTime(event.getPlayer());
    }

    /**
     * G7: Beim Betreten der Dimension hoert nur der Ankommende einen Klang: im Himmel ein anschwellender Chor mit
     * Glocken, in der Hoelle tiefes Grollen mit dunklem Chor und Feuerknistern. Laufende Musik wird dafuer angehalten.
     * Kurz nach der Ankunft, damit die Welt schon geladen ist. Eigene Aufnahmen: sounds/dimension/*.ogg ersetzen.
     */
    private void playIntro(Player p, DimensionKind kind) {
        if (!de.patrick.forgottenruins.BalanceFile.b("dimensions.intro-sound.enabled", true)) return;
        float volume = (float) Math.max(0, de.patrick.forgottenruins.BalanceFile.d("dimensions.intro-sound.volume", 1.0));
        if (volume <= 0) return;
        String sound = kind == DimensionKind.HEAVEN ? "forgotten_ruins:dimension.heaven.intro" : "forgotten_ruins:dimension.hell.intro";
        org.bukkit.Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (!p.isOnline() || kindOf(p.getWorld()) != kind) return;
            p.stopSound(org.bukkit.SoundCategory.MUSIC);
            p.playSound(p, sound, org.bukkit.SoundCategory.AMBIENT, volume, 1.0f);
        }, 10L);
    }

    /** Im Himmel steht die Sonne fuer den Spieler still. */
    private void applyClientTime(Player p) {
        if (kindOf(p.getWorld()) == DimensionKind.HEAVEN) p.setPlayerTime(this.heavenTime, false);
        else p.resetPlayerTime();
    }
}
