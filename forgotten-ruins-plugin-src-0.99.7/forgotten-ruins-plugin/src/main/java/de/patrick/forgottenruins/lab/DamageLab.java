package de.patrick.forgottenruins.lab;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import de.patrick.forgottenruins.BalanceFile;
import de.patrick.forgottenruins.boss.ArenaBoss;
import de.patrick.forgottenruins.boss.BehemothBoss;
import de.patrick.forgottenruins.boss.BehemothFigure;
import de.patrick.forgottenruins.boss.BossFight;
import de.patrick.forgottenruins.boss.BossManager;
import de.patrick.forgottenruins.boss.MichaelBoss;
import de.patrick.forgottenruins.boss.MichaelFigure;
import de.patrick.forgottenruins.boss.MiniBoss;
import de.patrick.forgottenruins.boss.PlayerScaling;
import de.patrick.forgottenruins.dimension.CathedralManager;
import de.patrick.forgottenruins.dimension.DimensionKind;
import de.patrick.forgottenruins.dimension.DimensionManager;
import de.patrick.forgottenruins.servant.Servant;
import de.patrick.forgottenruins.servant.ServantManager;
import de.patrick.forgottenruins.statue.Figures;
import de.patrick.forgottenruins.statue.StatueKind;
import de.patrick.forgottenruins.statue.StatueManager;
import de.patrick.forgottenruins.statue.StatueModels;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 0.84 Schadens-Labor (Wunsch 09.12.2026). {@code /fr labor} bringt den Spieler in eine leere Testwelt mit einer
 * Plattform (Raster alle 5 Bloecke, Ringe bei 5/10/15/20). Dort stellt er Michael, Behemoth oder einen beliebigen Diener
 * auf; Satan und Ophaniel werden in ihrer eigenen Arena getestet (der Kampf haengt an Arena und Kathedrale). Alle
 * Testfiguren greifen nur auf Befehl an ({@code /fr labor angriff <name>}).
 * <p>
 * Angezeigt wird: die Trefferzone des Angriffs (aus dem Code, {@link LabZones}), jeder Treffer mit Rohschaden, Schaden
 * nach Ruestung, Abstand und Richtung, eine Markierung am Trefferort, die Summe je Angriff und die Vorschau fuer 1–4
 * Spieler. Der Spieler hat im Labor 1024 Leben und wird jeden Tick aufgefuellt (stirbt also nicht, Treffer zaehlen aber
 * mit der normalen Unverwundbarkeitszeit wie im echten Kampf). Werte aendern: {@code /fr labor wert <pfad> <wert>}.
 */
public final class DamageLab implements Listener {

    public static final String WORLD = "fr_labor";
    private static final int Y = 64, R = 24;
    private static DamageLab instance;

    private final JavaPlugin plugin;
    private final BossManager bosses;
    private final ServantManager servants;
    private final StatueManager statues;
    private final DimensionManager dims;
    private final CathedralManager cathedrals;
    private final NamespacedKey keyLab;
    private final Map<UUID, Session> sessions = new HashMap<>();
    /** Mini-Boss-Koerper im Labor -> „michael“/„behemoth“ (fuer die Skalierung). */
    private static final Map<UUID, String> MINI = new HashMap<>();

    private enum Kind { SATAN, OPHANIEL, MICHAEL, BEHEMOTH, SERVANT }

    private static final class Hit {
        final String attack;
        int count;
        double raw, fin;
        long last;

        Hit(String attack) {
            this.attack = attack;
        }
    }

    private final class Session {
        final UUID player;
        Location back;
        GameMode mode;
        double maxBase;
        Kind kind;
        String name;
        BossFight fight;
        MiniBoss mini;
        MichaelFigure figure;
        Servant servant;
        StatueKind servantKind;
        int servantVariant;
        final Deque<TextDisplay> markers = new ArrayDeque<>();
        final Map<String, Hit> hits = new LinkedHashMap<>();
        UUID watched;

        Session(UUID player) {
            this.player = player;
        }

        LivingEntity body() {
            if (this.kind == null) return null;
            return switch (this.kind) {
                case SATAN, OPHANIEL -> this.fight != null && this.fight.boss() != null ? this.fight.boss().body() : null;
                case MICHAEL, BEHEMOTH -> this.mini != null ? this.mini.body() : null;
                case SERVANT -> this.servant != null ? this.servant.body() : null;
            };
        }

        String attackNow() {
            if (this.kind == null) return "?";
            return switch (this.kind) {
                case SATAN, OPHANIEL -> this.fight != null && this.fight.boss() != null ? this.fight.boss().currentAttack() : "?";
                case MICHAEL, BEHEMOTH -> this.mini != null && this.mini.currentAttack() != null ? this.mini.currentAttack() : "?";
                case SERVANT -> this.servant != null ? this.servant.abilityName() : "?";
            };
        }

        List<String> attacks() {
            if (this.kind == null) return List.of();
            return switch (this.kind) {
                case SATAN, OPHANIEL -> this.fight != null && this.fight.boss() != null ? this.fight.boss().attackNames() : List.of();
                case MICHAEL -> MichaelBoss.ATTACKS;
                case BEHEMOTH -> BehemothBoss.ATTACKS;
                case SERVANT -> {
                    List<String> out = new ArrayList<>();
                    for (Servant.Ability a : Servant.Ability.all(this.servantKind, this.servantVariant)) out.add(key(a));
                    yield out;
                }
            };
        }

        /** Boss-Schluessel fuer die Skalierung (null bei Dienern). */
        String scaleKey() {
            if (this.kind == null) return null;
            return switch (this.kind) {
                case SATAN -> "satan";
                case OPHANIEL -> "ophaniel";
                case MICHAEL -> "michael";
                case BEHEMOTH -> "behemoth";
                case SERVANT -> null;
            };
        }

        /** Pfade in der balance.yml, die zu dieser Figur gehoeren. */
        List<String> prefixes() {
            if (this.kind == null) return List.of();
            return switch (this.kind) {
                case SATAN -> List.of("bosses.satan.attacks.", "bosses.satan.crack-damage", "bosses.satan.phases.", "bosses.player-scaling.satan.");
                case OPHANIEL -> List.of("bosses.ophaniel.", "bosses.player-scaling.ophaniel.");
                case MICHAEL -> List.of("michael.", "bosses.player-scaling.michael.");
                case BEHEMOTH -> List.of("behemoth.", "bosses.player-scaling.behemoth.");
                case SERVANT -> {
                    List<String> out = new ArrayList<>();
                    for (Servant.Ability a : Servant.Ability.all(this.servantKind, this.servantVariant)) out.add(Servant.configPath(a) + ".");
                    out.add("servants." + (this.servantKind == StatueKind.ENGEL ? "angel" : "devil") + ".");
                    yield out;
                }
            };
        }
    }

    public DamageLab(JavaPlugin plugin, BossManager bosses, ServantManager servants, StatueManager statues,
                     DimensionManager dims, CathedralManager cathedrals) {
        this.plugin = plugin;
        this.bosses = bosses;
        this.servants = servants;
        this.statues = statues;
        this.dims = dims;
        this.cathedrals = cathedrals;
        this.keyLab = new NamespacedKey(plugin, "lab_boss");
        instance = this;
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public static DamageLab get() {
        return instance;
    }

    /** Fuer {@link PlayerScaling}: Mini-Boss im Labor? */
    public static String miniBossOf(Entity e) {
        return e == null || MINI.isEmpty() ? null : MINI.get(e.getUniqueId());
    }

    private static String key(Servant.Ability a) {
        return a.name().toLowerCase(Locale.ROOT);
    }

    // =====================================================================
    // Welt und Plattform
    // =====================================================================

    /** Leere Welt ohne Gelaende. */
    private static final class VoidGenerator extends ChunkGenerator {
    }

    private World world() {
        World w = Bukkit.getWorld(WORLD);
        if (w == null) {
            w = new WorldCreator(WORLD).generator(new VoidGenerator()).environment(World.Environment.NORMAL)
                    .generateStructures(false).createWorld();
            if (w == null) return null;
            w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
            w.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
            w.setGameRule(GameRule.DO_MOB_SPAWNING, false);
            w.setGameRule(GameRule.KEEP_INVENTORY, true);
            w.setStorm(false);
            w.setSpawnLocation(0, Y + 1, 6);
        }
        // 0.84.1: immer Nacht – am Tag brennen die Zombie-Koerper von Michael, Behemoth und den Dienern in der Sonne
        if (w.getTime() != 18000) w.setTime(18000);
        if (w.getBlockAt(0, Y, 0).getType() != Material.GOLD_BLOCK) buildPlatform(w);
        if (w.getBlockAt(0, Y + 5, 0).getType() != Material.LIGHT) placeLights(w);
        return w;
    }

    private void buildPlatform(World w) {
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                Material m = Material.SMOOTH_STONE;
                double d = Math.sqrt(x * x + z * z);
                if (x % 5 == 0 || z % 5 == 0) m = Material.POLISHED_ANDESITE;          // Raster alle 5 Bloecke
                for (int ring : new int[] {5, 10, 15, 20}) {
                    if (Math.abs(d - ring) < 0.5) m = Material.WHITE_CONCRETE;          // Ringe um die Mitte
                }
                if (z == 0 && x != 0) m = x > 0 ? Material.RED_CONCRETE : Material.BLUE_CONCRETE;   // Ost rot, West blau
                if (x == 0 && z != 0) m = z > 0 ? Material.LIME_CONCRETE : Material.YELLOW_CONCRETE; // Sued gruen, Nord gelb
                if (x == 0 && z == 0) m = Material.GOLD_BLOCK;
                w.getBlockAt(x, Y, z).setType(m, false);
                for (int y = Y + 1; y <= Y + 12; y++) w.getBlockAt(x, y, z).setType(Material.AIR, false);
                boolean edge = Math.abs(x) == R || Math.abs(z) == R;
                if (edge) w.getBlockAt(x, Y + 1, z).setType(Material.GLASS, false);
            }
        }
        for (int x = -R; x <= R; x += 6) {
            for (int z = -R; z <= R; z += 6) w.getBlockAt(x, Y - 1, z).setType(Material.SEA_LANTERN, false);
        }
    }

    /** Unsichtbare Lichtquellen ueber der Plattform (Nacht, aber taghell). */
    private void placeLights(World w) {
        for (int x = -R + 2; x <= R - 2; x += 4) {
            for (int z = -R + 2; z <= R - 2; z += 4) w.getBlockAt(x, Y + 5, z).setType(Material.LIGHT, false);
        }
        w.getBlockAt(0, Y + 5, 0).setType(Material.LIGHT, false);
    }

    private Location center() {
        World w = world();
        return w == null ? null : new Location(w, 0.5, Y + 1, 0.5, 0f, 0f);
    }

    // =====================================================================
    // Betreten, Verlassen
    // =====================================================================

    private Session enter(Player p) {
        Session s = this.sessions.get(p.getUniqueId());
        if (s == null) {
            s = new Session(p.getUniqueId());
            s.back = p.getLocation();
            s.mode = p.getGameMode();
            AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
            s.maxBase = max != null ? max.getBaseValue() : 20;
            this.sessions.put(p.getUniqueId(), s);
        }
        p.setGameMode(GameMode.SURVIVAL);
        AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
        if (max != null) max.setBaseValue(1024);
        p.setHealthScale(20);                                         // 0.84.2: trotzdem nur 10 Herzen in der Anzeige
        p.setHealthScaled(true);
        p.setHealth(Math.min(1024, maxHealth(p)));
        return s;
    }

    private static double maxHealth(Player p) {
        AttributeInstance a = p.getAttribute(Attribute.MAX_HEALTH);
        return a != null ? a.getValue() : 20;
    }

    private void leave(Player p) {
        Session s = this.sessions.remove(p.getUniqueId());
        if (s == null) return;
        clearSubject(s);
        clearMarkers(s);
        p.setHealthScaled(false);
        AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
        if (max != null) max.setBaseValue(s.maxBase);
        p.setHealth(Math.min(maxHealth(p), Math.max(1, s.maxBase)));
        p.setFireTicks(0);
        p.setGameMode(s.mode);
        if (s.back != null) p.teleportAsync(s.back);
    }

    public void shutdown() {
        for (UUID id : new ArrayList<>(this.sessions.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) leave(p);
        }
        LabZones.clear();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        leave(e.getPlayer());
    }

    // =====================================================================
    // Testfiguren
    // =====================================================================

    private void clearSubject(Session s) {
        if (s.watched != null) {
            LabZones.unwatch(s.watched);
            LabZones.setPuppet(s.watched, false);
            s.watched = null;
        }
        if (s.mini != null) {
            MINI.remove(s.mini.body().getUniqueId());
            s.mini.remove();
            s.mini = null;
        }
        if (s.figure != null) {
            s.figure.remove();
            s.figure = null;
        }
        if (s.servant != null) {
            this.servants.remove(s.servant);
            s.servant = null;
        }
        if (s.fight != null) {
            s.fight.endLab();
            s.fight = null;
        }
        s.kind = null;
        s.name = null;
        s.hits.clear();
        LabZones.clear();
    }

    private String spawnMini(Player p, Session s, boolean behemoth) {
        clearSubject(s);
        Location c = center();
        if (c == null) return "Die Laborwelt konnte nicht erstellt werden.";
        StatueModels models = this.statues.models();
        MichaelFigure fig;
        if (behemoth) {
            fig = BehemothFigure.create(models, BalanceFile.d("behemoth.scale", 1.0));
        } else {
            var model = MichaelFigure.model(models);
            fig = model == null ? null : new MichaelFigure(model, models.rig("michael"), StatueModels.Finish.NORMAL,
                    BalanceFile.d("michael.scale", 1.0));
        }
        if (fig == null) return "Das Modell fehlt (Ressourcenpaket?).";
        Location home = c.clone();
        home.setYaw(0f);                                              // Blick nach Sueden zum Spieler
        fig.spawn(home, 0f, 0, this.statues.itemFlip);
        MichaelBoss.Arena arena = new MichaelBoss.Arena() {
            @Override public boolean inHall(Location l) {
                return l.getWorld() != null && l.getWorld().getName().equals(WORLD)
                        && Math.abs(l.getX()) <= R && Math.abs(l.getZ()) <= R && l.getY() > Y - 4 && l.getY() < Y + 30;
            }
            @Override public List<Player> fighters() {
                List<Player> out = new ArrayList<>();
                World w = Bukkit.getWorld(WORLD);
                if (w == null) return out;
                for (Player pl : w.getPlayers()) {
                    if (pl.isDead() || (pl.getGameMode() != GameMode.SURVIVAL && pl.getGameMode() != GameMode.ADVENTURE)) continue;
                    if (inHall(pl.getLocation())) out.add(pl);
                }
                return out;
            }
            @Override public Location home() {
                return home.clone();
            }
        };
        s.mini = behemoth
                ? new BehemothBoss(arena, fig, BehemothBoss.Config.load(), this.statues.itemFlip, this.keyLab, "labor")
                : new MichaelBoss(arena, fig, MichaelBoss.Config.load(), this.statues.itemFlip, this.keyLab, "labor");
        s.figure = fig;
        s.kind = behemoth ? Kind.BEHEMOTH : Kind.MICHAEL;
        s.name = behemoth ? "Behemoth" : "Michael";
        MINI.put(s.mini.body().getUniqueId(), behemoth ? "behemoth" : "michael");
        placePlayer(p);
        return null;
    }

    private String spawnServant(Player p, Session s, StatueKind kind, int variant) {
        clearSubject(s);
        Location c = center();
        if (c == null) return "Die Laborwelt konnte nicht erstellt werden.";
        s.servant = this.servants.spawn(c, kind, variant, p, "lab:" + p.getUniqueId());
        s.servantKind = kind;
        s.servantVariant = Math.floorMod(variant, 6);
        s.kind = Kind.SERVANT;
        s.name = Figures.name(kind, s.servantVariant);
        placePlayer(p);
        return null;
    }

    private void placePlayer(Player p) {
        Location c = center();
        if (c == null) return;
        Location at = c.clone().add(0, 0, 6);
        at.setYaw(180f);                                              // Blick nach Norden zur Figur
        at.setPitch(10f);
        if (p.getWorld() != c.getWorld() || p.getLocation().distanceSquared(at) > 30 * 30) p.teleportAsync(at);
    }

    private String startArena(Player p, Session s, DimensionKind k, int phase) {
        clearSubject(s);
        if (!this.dims.enabled() || this.dims.world(k) == null) return (k == DimensionKind.HELL ? "Die Hölle" : "Der Himmel") + " ist nicht geladen.";
        Location arena = this.cathedrals.arenaCenter(k);
        if (arena == null) return "Die Arena ist noch nicht gebaut.";
        BossFight f = this.bosses.fight(k);
        if (f == null) return "Kein Bosskampf in dieser Dimension.";
        Location spot = k == DimensionKind.HELL
                ? new Location(arena.getWorld(), 13.5, arena.getY(), -14.5, 90f, 0f)   // neben Satans Landestelle
                : arena.clone().add(0, 0, 9);
        if (k == DimensionKind.HEAVEN) spot.setYaw(180f);
        s.kind = k == DimensionKind.HELL ? Kind.SATAN : Kind.OPHANIEL;
        s.name = k == DimensionKind.HELL ? "Satan" : "Ophaniel";
        s.fight = f;
        p.teleportAsync(spot).thenRun(() -> Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (this.sessions.get(p.getUniqueId()) != s || s.fight != f) return;
            f.startLab(phase);
            p.sendMessage(Component.text("Labor: " + s.name + " steht in der Arena (Phase " + phase + ") und greift nur auf Befehl an. "
                    + "Angriffe: " + String.join(", ", s.attacks()), NamedTextColor.GOLD));
        }, 20L));
        return null;
    }

    // =====================================================================
    // Tick
    // =====================================================================

    private void tick() {
        if (this.sessions.isEmpty()) return;
        World lab = Bukkit.getWorld(WORLD);
        long now = lab != null ? lab.getGameTime() : 0;
        for (Session s : new ArrayList<>(this.sessions.values())) {
            Player p = Bukkit.getPlayer(s.player);
            if (p == null) continue;
            // unverwundbar: jeden Tick volles Leben, satt
            double max = maxHealth(p);
            if (!p.isDead() && p.getHealth() < max) p.setHealth(max);
            p.setFoodLevel(20);
            p.setSaturation(10f);
            if (lab != null && p.getWorld() == lab && p.getLocation().getY() < Y - 20) placePlayer(p);   // vom Rand gefallen
            // Testfigur: beobachten, passiv halten, Mini-Boss ticken
            LivingEntity body = s.body();
            UUID id = body != null && body.isValid() ? body.getUniqueId() : null;
            if (id != null && !id.equals(s.watched)) {
                if (s.watched != null) {
                    LabZones.unwatch(s.watched);
                    LabZones.setPuppet(s.watched, false);
                }
                LabZones.watch(id);
                LabZones.setPuppet(id, true);
                s.watched = id;
                // 0.84.1: fester Platz. Auf der Plattform in der Mitte mit Blick nach Sueden, in der Arena dort, wo der
                // Boss steht, mit Blick zum Spieler
                Location anchor;
                if (s.kind == Kind.SATAN || s.kind == Kind.OPHANIEL) {
                    anchor = body.getLocation();
                    Vector to = p.getLocation().toVector().subtract(anchor.toVector()).setY(0);
                    if (to.lengthSquared() > 0.01) anchor.setYaw((float) Math.toDegrees(Math.atan2(-to.getX(), to.getZ())));
                    anchor.setPitch(0f);
                } else {
                    anchor = center();
                    if (anchor != null) anchor.setY(body.getLocation().getY());
                }
                if (anchor != null) {
                    LabZones.setAnchor(id, anchor);
                    body.teleport(anchor);
                }
            }
            snapBack(s, body);
            if (body != null && body.getFireTicks() > 0) body.setFireTicks(0);   // 0.84.1: Laborfiguren brennen nie
            if (s.mini != null && s.mini.body().isValid()) s.mini.tick();
            if (s.figure != null && s.figure.isValid()) s.figure.tick();      // Ueberblendung der Haltungen (sonst macht das der Ort)
            if (s.servant != null && s.servant.body().isValid() && s.servant.target() != p) s.servant.setTarget(p);
            if (s.fight != null && !s.fight.lab() && s.fight.boss() == null && s.kind != null && this.plugin.getServer().getCurrentTick() % 40 == 0) {
                // Kampf wurde anders beendet (z. B. /fr boss reset)
                p.sendActionBar(Component.text("Labor: der Kampf ist beendet – /fr labor arena " + s.name.toLowerCase(Locale.ROOT)
                        + " startet ihn neu.", NamedTextColor.GRAY));
            }
            // Zusammenfassung je Angriff, 1,5 s nach dem letzten Treffer
            for (var it = s.hits.values().iterator(); it.hasNext(); ) {
                Hit h = it.next();
                World pw = p.getWorld();
                if (pw.getGameTime() - h.last < 30) continue;
                if (h.count > 1) {
                    p.sendMessage(Component.text("  Σ " + h.attack + ": " + h.count + " Treffer, " + f1(h.raw) + " roh → "
                            + f1(h.fin) + " nach Rüstung (" + f1(h.fin / 2) + " ♥)", NamedTextColor.GOLD));
                }
                it.remove();
            }
            // Markierungen altern
            int keep = (int) Math.round(BalanceFile.d("lab.marker-seconds", 20) * 20);
            while (!s.markers.isEmpty() && (!s.markers.peekFirst().isValid() || s.markers.peekFirst().getTicksLived() > keep)) {
                TextDisplay td = s.markers.pollFirst();
                if (td.isValid()) td.remove();
            }
        }
        if (Bukkit.getCurrentTick() % 4 == 0) LabZones.render();
    }

    /**
     * 0.84.1: Ausserhalb eines Angriffs steht die Figur fest auf ihrem Platz und schaut in ihre Richtung (nach Sprung,
     * Sturzflug, Sprint geht sie dorthin zurueck). Ophaniel im Flug bleibt in der Luft, wo er ist.
     */
    private void snapBack(Session s, LivingEntity body) {
        if (body == null || !body.isValid()) return;
        Location a = LabZones.anchor(body);
        if (a == null || a.getWorld() != body.getWorld()) return;
        boolean busy = switch (s.kind) {
            case SATAN -> s.fight != null && s.fight.boss() != null && s.fight.boss().attacking();
            case OPHANIEL -> true;                                      // fliegt bzw. laeuft in der Kathedrale selbst
            case MICHAEL, BEHEMOTH -> s.mini != null && s.mini.currentAttack() != null;
            case SERVANT -> s.servant != null && s.servant.busy();
        };
        if (busy) return;
        Location now = body.getLocation();
        double yawDiff = Math.abs(((now.getYaw() - a.getYaw()) % 360 + 540) % 360 - 180);
        if (now.distanceSquared(a) > 0.04 || yawDiff > 2) {
            Location to = a.clone();
            if (now.getY() >= a.getY() - 1) to.setY(now.getY());          // Schwebende (Raphael, Flug-Teufel) behalten ihre Hoehe
            body.teleport(to);
            body.setVelocity(new Vector());
        }
    }

    // =====================================================================
    // Treffer-Protokoll
    // =====================================================================

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Session s = this.sessions.get(p.getUniqueId());
        if (s == null) return;
        Entity src = null;
        if (e instanceof EntityDamageByEntityEvent be) {
            src = be.getDamager();
            if (src instanceof Projectile pr && pr.getShooter() instanceof Entity shooter) src = shooter;
        }
        Entity cause = e.getDamageSource().getCausingEntity();
        if (src == null || (cause != null && cause != src && !(src instanceof LivingEntity))) src = cause;
        String who, attack;
        String scale = null;
        LivingEntity body = s.body();
        if (src != null && body != null && src.getUniqueId().equals(body.getUniqueId())) {
            who = s.name;
            attack = s.attackNow();
            scale = s.scaleKey();
        } else if (src != null && this.servants.get(src.getUniqueId()) != null) {
            Servant sv = this.servants.get(src.getUniqueId());
            who = Figures.name(sv.kind(), sv.variant());
            attack = sv.abilityName();
        } else if (src != null) {
            who = src.getName();
            attack = "Treffer";
        } else {
            who = switch (e.getCause()) {
                case FIRE, FIRE_TICK, CAMPFIRE -> "Feuer";
                case LAVA -> "Lava";
                case HOT_FLOOR -> "Magma";
                case FALL -> "Fall";
                case MAGIC, POISON, WITHER -> "Trank";
                default -> e.getCause().name().toLowerCase(Locale.ROOT);
            };
            attack = e.getCause() == EntityDamageEvent.DamageCause.FIRE_TICK ? "Nachbrennen" : "Umgebung";
        }
        double raw = e.getDamage(), fin = e.getFinalDamage();
        StringBuilder line = new StringBuilder();
        line.append(who).append(" · ").append(attack).append(": ").append(f1(raw)).append(" roh → ").append(f1(fin))
                .append(" nach Rüstung (").append(f1(fin / 2)).append(" ♥)");
        if (src != null && src.getWorld() == p.getWorld()) {
            Location a = src.getLocation(), b = p.getLocation();
            Vector to = b.toVector().subtract(a.toVector());
            double dy = to.getY();
            to.setY(0);
            double dist = to.length();
            line.append(" · ").append(f1(dist)).append(" Blöcke");
            if (dist > 0.3) {
                Vector fwd = a.getDirection().setY(0);
                if (fwd.lengthSquared() > 1.0E-4) {
                    double ang = Math.toDegrees(fwd.normalize().angle(to.clone().normalize()));
                    String dir = ang <= 45 ? "vorn" : ang <= 135 ? "seitlich" : "hinten";
                    line.append(' ').append(dir).append(' ').append(Math.round(ang)).append('°');
                }
            }
            if (Math.abs(dy) >= 0.5) line.append(", Höhe ").append(dy > 0 ? "+" : "").append(f1(dy));
        }
        if (e.isCancelled()) line.append(" · abgefangen (Testmodus /fr test aus?)");
        p.sendMessage(Component.text("[Labor] ", NamedTextColor.DARK_RED).append(Component.text(line.toString(), NamedTextColor.RED)));
        if (scale != null) {
            double now = PlayerScaling.factor(scale, "damage", 1);
            double base = now > 0 ? raw / now : raw;
            StringBuilder pre = new StringBuilder("   bei 1/2/3/4 Spielern: ");
            for (int n = 1; n <= 4; n++) {
                if (n > 1) pre.append(" / ");
                pre.append(f1(base * PlayerScaling.factor(scale, "damage", n)));
            }
            p.sendMessage(Component.text(pre.append(" roh").toString(), NamedTextColor.GRAY));
        }
        // Summe je Angriff
        String key = who + " · " + attack;
        Hit h = s.hits.computeIfAbsent(key, Hit::new);
        h.count++;
        h.raw += raw;
        h.fin += fin;
        h.last = p.getWorld().getGameTime();
        // Markierung am Trefferort
        Location at = p.getLocation();
        p.getWorld().spawnParticle(Particle.DUST, at.clone().add(0, 1.0, 0), 20, 0.25, 0.5, 0.25, 0,
                new Particle.DustOptions(Color.RED, 1.2f));
        TextDisplay td = p.getWorld().spawn(at.clone().add(0, 2.2, 0), TextDisplay.class, t -> {
            t.text(Component.text("−" + f1(fin), TextColor.color(0xFF4040))
                    .append(Component.text(" (" + f1(raw) + ")", NamedTextColor.GRAY)));
            t.setBillboard(Display.Billboard.CENTER);
            t.setSeeThrough(true);
            t.setPersistent(false);
            t.setBrightness(new Display.Brightness(15, 15));
        });
        s.markers.addLast(td);
        while (s.markers.size() > 60) {
            TextDisplay old = s.markers.pollFirst();
            if (old.isValid()) old.remove();
        }
        // Bodenmarke (bleibt wie die Beschriftung)
        Block below = at.clone().add(0, -0.2, 0).getBlock();
        p.getWorld().spawnParticle(Particle.DUST, below.getLocation().add(0.5, 1.05, 0.5), 6, 0.2, 0, 0.2, 0,
                new Particle.DustOptions(Color.RED, 1.5f));
    }

    private void clearMarkers(Session s) {
        for (TextDisplay td : s.markers) if (td.isValid()) td.remove();
        s.markers.clear();
    }

    private static String f1(double v) {
        return String.format(Locale.GERMANY, "%.1f", v);
    }

    // =====================================================================
    // Befehle
    // =====================================================================

    private static Player player(CommandContext<CommandSourceStack> ctx) {
        return ctx.getSource().getExecutor() instanceof Player p ? p : null;
    }

    private static int say(CommandContext<CommandSourceStack> ctx, String msg) {
        ctx.getSource().getSender().sendMessage(Component.text(msg, NamedTextColor.GOLD));
        return 1;
    }

    private static int err(CommandContext<CommandSourceStack> ctx, String msg) {
        ctx.getSource().getSender().sendMessage(Component.text(msg, NamedTextColor.RED));
        return 0;
    }

    private Session session(CommandContext<CommandSourceStack> ctx) {
        Player p = player(ctx);
        return p == null ? null : this.sessions.get(p.getUniqueId());
    }

    private static final String HELP = "Labor: /fr labor figur michael|behemoth|engel <figur>|teufel <figur> · /fr labor arena satan|ophaniel [phase] · "
            + "/fr labor angriff <name> · /fr labor wert [pfad] [wert] · /fr labor leeren · /fr labor verlassen";

    /** {@code /fr labor …} */
    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("labor");
        root.executes(ctx -> {
            DamageLab lab = get();
            Player p = player(ctx);
            if (lab == null || p == null) return err(ctx, "Nur für Spieler.");
            lab.enter(p);
            lab.placePlayer(p);
            return say(ctx, "Schadens-Labor: du wirst ständig geheilt und kannst nicht sterben. Satan und Ophaniel: /fr labor arena satan|ophaniel. " + HELP);
        });
        root.then(Commands.literal("verlassen").executes(ctx -> {
            DamageLab lab = get();
            Player p = player(ctx);
            if (lab == null || p == null || !lab.sessions.containsKey(p.getUniqueId())) return err(ctx, "Du bist nicht im Labor.");
            lab.leave(p);
            return say(ctx, "Labor verlassen – Leben, Spielmodus und Ort sind wiederhergestellt.");
        }));
        root.then(Commands.literal("leeren").executes(ctx -> {
            DamageLab lab = get();
            Session s = lab == null ? null : lab.session(ctx);
            if (s == null) return err(ctx, "Du bist nicht im Labor.");
            lab.clearMarkers(s);
            LabZones.clear();
            return say(ctx, "Markierungen und Zonen entfernt.");
        }));
        // figur
        LiteralArgumentBuilder<CommandSourceStack> figur = Commands.literal("figur");
        figur.then(Commands.literal("michael").executes(ctx -> figure(ctx, "michael", null, 0)));
        figur.then(Commands.literal("behemoth").executes(ctx -> figure(ctx, "behemoth", null, 0)));
        for (StatueKind k : new StatueKind[] {StatueKind.ENGEL, StatueKind.TEUFEL}) {
            String lit = k == StatueKind.ENGEL ? "engel" : "teufel";
            figur.then(Commands.literal(lit).then(Commands.argument("figur", StringArgumentType.word())
                    .suggests((ctx, b) -> {
                        for (int v = 0; v < 6; v++) {
                            String n = Figures.name(k, v).toLowerCase(Locale.ROOT);
                            if (n.startsWith(b.getRemainingLowerCase())) b.suggest(n);
                        }
                        return b.buildFuture();
                    })
                    .executes(ctx -> figure(ctx, lit, k, variantOf(k, StringArgumentType.getString(ctx, "figur"))))));
        }
        root.then(figur);
        // arena
        for (DimensionKind k : DimensionKind.values()) {
            String lit = k == DimensionKind.HELL ? "satan" : "ophaniel";
            root.then(Commands.literal("arena").then(Commands.literal(lit)
                    .executes(ctx -> arena(ctx, k, 1))
                    .then(Commands.argument("phase", IntegerArgumentType.integer(1, 3))
                            .executes(ctx -> arena(ctx, k, IntegerArgumentType.getInteger(ctx, "phase"))))));
        }
        // angriff
        root.then(Commands.literal("angriff").then(Commands.argument("name", StringArgumentType.word())
                .suggests((ctx, b) -> {
                    DamageLab lab = get();
                    Session s = lab == null ? null : lab.session(ctx);
                    if (s != null) for (String n : s.attacks()) if (n.startsWith(b.getRemainingLowerCase())) b.suggest(n);
                    return b.buildFuture();
                })
                .executes(ctx -> attack(ctx, StringArgumentType.getString(ctx, "name")))));
        // wert
        root.then(Commands.literal("wert")
                .executes(ctx -> values(ctx))
                .then(Commands.argument("pfad", StringArgumentType.string())
                        .suggests((ctx, b) -> {
                            DamageLab lab = get();
                            Session s = lab == null ? null : lab.session(ctx);
                            if (s != null) for (String path : lab.paths(s, false)) if (path.startsWith(b.getRemaining())) b.suggest(path);
                            return b.buildFuture();
                        })
                        .executes(ctx -> {
                            String path = StringArgumentType.getString(ctx, "pfad");
                            String v = BalanceFile.get().describe(path);
                            return v == null ? err(ctx, "Unbekannter Pfad: " + path) : say(ctx, path + " = " + v);
                        })
                        .then(Commands.argument("wert", StringArgumentType.greedyString())
                                .executes(ctx -> setValue(ctx, StringArgumentType.getString(ctx, "pfad"),
                                        StringArgumentType.getString(ctx, "wert"))))));
        return root;
    }

    private static int variantOf(StatueKind k, String s) {
        try {
            return Integer.parseInt(s.replaceFirst("^v", ""));
        } catch (NumberFormatException e) {
            for (int v = 0; v < 6; v++) if (Figures.name(k, v).equalsIgnoreCase(s)) return v;
            return -1;
        }
    }

    private static int figure(CommandContext<CommandSourceStack> ctx, String what, StatueKind k, int v) {
        DamageLab lab = get();
        Player p = player(ctx);
        if (lab == null || p == null) return err(ctx, "Nur für Spieler.");
        if (k != null && (v < 0 || v > 5)) return err(ctx, "Unbekannte Figur. Möglich: " + names(k));
        Session s = lab.enter(p);
        String error = switch (what) {
            case "michael" -> lab.spawnMini(p, s, false);
            case "behemoth" -> lab.spawnMini(p, s, true);
            default -> lab.spawnServant(p, s, k, v);
        };
        if (error != null) return err(ctx, error);
        return say(ctx, s.name + " steht in der Mitte und greift nur auf Befehl an. Angriffe: " + String.join(", ", s.attacks())
                + " → /fr labor angriff <name>");
    }

    private static String names(StatueKind k) {
        List<String> out = new ArrayList<>();
        for (int v = 0; v < 6; v++) out.add(Figures.name(k, v).toLowerCase(Locale.ROOT));
        return String.join(", ", out);
    }

    private static int arena(CommandContext<CommandSourceStack> ctx, DimensionKind k, int phase) {
        DamageLab lab = get();
        Player p = player(ctx);
        if (lab == null || p == null) return err(ctx, "Nur für Spieler.");
        Session s = lab.enter(p);
        String error = lab.startArena(p, s, k, phase);
        if (error != null) return err(ctx, error);
        return say(ctx, "Labor in der Arena: " + s.name + " erscheint gleich in Phase " + phase + ".");
    }

    private static int attack(CommandContext<CommandSourceStack> ctx, String name) {
        DamageLab lab = get();
        Session s = lab == null ? null : lab.session(ctx);
        if (s == null || s.kind == null) return err(ctx, "Erst eine Figur aufstellen: " + HELP);
        String n = name.toLowerCase(Locale.ROOT);
        boolean ok;
        switch (s.kind) {
            case SATAN, OPHANIEL -> {
                ArenaBoss b = s.fight != null ? s.fight.boss() : null;
                if (b == null) return err(ctx, s.name + " ist gerade nicht da.");
                if (!b.attackNames().contains(n)) return err(ctx, "Unbekannter Angriff. Möglich: " + String.join(", ", b.attackNames()));
                ok = b.forceAttack(n);
            }
            case MICHAEL, BEHEMOTH -> ok = s.mini != null && s.mini.force(n);
            default -> {
                Servant.Ability a = null;
                for (Servant.Ability x : Servant.Ability.values()) if (key(x).equals(n)) a = x;
                if (a == null || s.servant == null) return err(ctx, "Unbekannte Fähigkeit. Möglich: " + String.join(", ", s.attacks()));
                ok = s.servant.forceAbility(a);
            }
        }
        if (!ok) return err(ctx, "Geht gerade nicht (läuft noch ein Angriff, oder stehst du nicht im Überlebensmodus auf der Plattform/in der Arena?).");
        s.hits.clear();
        return say(ctx, s.name + ": " + n);
    }

    /** Relevante Pfade (Schaden, Radius, Reichweite …) der Figur; {@code all} = alle unter ihren Abschnitten. */
    private List<String> paths(Session s, boolean all) {
        List<String> out = new ArrayList<>();
        if (s == null || s.kind == null) return out;
        for (String path : BalanceFile.get().paths()) {
            boolean mine = false;
            for (String pre : s.prefixes()) if (path.startsWith(pre) || path.equals(pre)) mine = true;
            if (!mine) continue;
            String leaf = path.substring(path.lastIndexOf('.') + 1);
            if (all || leaf.contains("damage") || leaf.contains("radius") || leaf.contains("range") || leaf.contains("reach")
                    || leaf.contains("angle") || leaf.contains("width")) out.add(path);
        }
        return out;
    }

    private static int values(CommandContext<CommandSourceStack> ctx) {
        DamageLab lab = get();
        Session s = lab == null ? null : lab.session(ctx);
        if (s == null || s.kind == null) return err(ctx, "Erst eine Figur aufstellen: " + HELP);
        List<String> paths = lab.paths(s, false);
        if (paths.isEmpty()) return say(ctx, "Keine passenden Werte gefunden.");
        ctx.getSource().getSender().sendMessage(Component.text("Werte für " + s.name + " (ändern: /fr labor wert <pfad> <wert>):", NamedTextColor.GOLD));
        for (String path : paths) {
            ctx.getSource().getSender().sendMessage(Component.text("  " + path + " = " + BalanceFile.get().describe(path), NamedTextColor.YELLOW));
        }
        return 1;
    }

    private static int setValue(CommandContext<CommandSourceStack> ctx, String path, String raw) {
        DamageLab lab = get();
        Player p = player(ctx);
        Session s = lab == null ? null : lab.session(ctx);
        String error = BalanceFile.get().set(path, raw);
        if (error != null) return err(ctx, error);
        // Figuren mit zwischengespeicherten Werten neu aufstellen
        if (s != null && p != null && s.kind != null) {
            switch (s.kind) {
                case MICHAEL -> lab.spawnMini(p, s, false);
                case BEHEMOTH -> lab.spawnMini(p, s, true);
                case SERVANT -> lab.spawnServant(p, s, s.servantKind, s.servantVariant);
                case OPHANIEL -> {
                    int ph = s.fight != null ? s.fight.phaseNow() : 1;
                    lab.startArena(p, s, DimensionKind.HEAVEN, ph);
                }
                default -> { }                                         // Satan liest seine Werte bei jedem Angriff neu
            }
        }
        return say(ctx, path + " = " + BalanceFile.get().describe(path) + " (in balance.yml gespeichert)");
    }
}
