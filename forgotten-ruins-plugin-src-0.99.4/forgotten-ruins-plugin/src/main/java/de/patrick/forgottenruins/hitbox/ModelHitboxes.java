package de.patrick.forgottenruins.hitbox;

import de.patrick.forgottenruins.BalanceFile;
import de.patrick.forgottenruins.boss.ArenaBoss;
import de.patrick.forgottenruins.boss.BossFight;
import de.patrick.forgottenruins.boss.BossManager;
import de.patrick.forgottenruins.boss.OphanielBoss;
import de.patrick.forgottenruins.dimension.DimensionKind;
import de.patrick.forgottenruins.servant.Servant;
import de.patrick.forgottenruins.servant.ServantManager;
import de.patrick.forgottenruins.statue.Statue;
import de.patrick.forgottenruins.statue.StatueKind;
import de.patrick.forgottenruins.statue.StatueManager;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Roadmap G5: Trefferboxen passend zu den Modellen.
 * <p>
 * Der echte Koerper aller Figuren ist ein unsichtbarer Zombie (bzw. Ghast) mit fester Form (0,6 × 1,95 Bloecke mal
 * Groesse). Die sichtbaren Figuren sind groesser und breiter (Fluegel, Hoerner, Waffen). Den Koerper einfach
 * aufzublasen geht bei den Statuen nicht, sie passen sonst nicht mehr durch Tueren und Kellergaenge.
 * <p>
 * Deshalb gibt es zusaetzlich eine <b>Modellbox</b> je Figur (Werte in balance.yml unter {@code hitboxes}): Schlaegt ein
 * Spieler in die Luft und trifft dabei die sichtbare Figur, aber nicht den echten Koerper, zaehlt das als normaler
 * Nahkampftreffer auf den Koerper (mit Aufladung, Verzauberungen und allen Regeln der Statuen). Pfeile und andere
 * Geschosse treffen weiterhin den echten Koerper.
 * <p>
 * {@code /fr hitbox} zeigt beide als Partikelrahmen: weiss = Koerper, gelb = Figur.
 */
public final class ModelHitboxes implements Listener {

    private static final Particle.DustOptions BODY = new Particle.DustOptions(Color.WHITE, 0.6f);
    private static final Particle.DustOptions MODEL = new Particle.DustOptions(Color.fromRGB(255, 210, 40), 0.6f);
    private static final Particle.DustOptions BOSS = new Particle.DustOptions(Color.fromRGB(255, 60, 60), 0.7f);

    private final JavaPlugin plugin;
    private final StatueManager statues;
    private final ServantManager servants;
    private final BossManager bosses;
    /** /fr hitbox: wer die Rahmen sieht, bis zu welchem Tick. */
    private final Map<UUID, Integer> viewers = new HashMap<>();
    /** Letzter Ersatztreffer je Spieler (Tick), damit ein Schwung nur einmal zaehlt. */
    private final Map<UUID, Integer> lastAssist = new HashMap<>();
    private int age;

    public ModelHitboxes(JavaPlugin plugin, StatueManager statues, ServantManager servants, BossManager bosses) {
        this.plugin = plugin;
        this.statues = statues;
        this.servants = servants;
        this.bosses = bosses;
    }

    /** Eine Figur: ihr echter Koerper und die Box um die sichtbare Figur (null = keine eigene). */
    public record Target(LivingEntity body, BoundingBox model, String label) {}

    // =====================================================================
    // Boxen
    // =====================================================================

    /** MO8 (Phase 2): Wert der Variante, sonst der Figur, sonst der Standard. */
    private static double size(String variantPath, String kindPath, String key, double def) {
        return BalanceFile.d(variantPath + "." + key, BalanceFile.d(kindPath + "." + key, def));
    }

    /** Alle Figuren dieser Welt in der Naehe einer Stelle. */
    public List<Target> targets(World w, Location near, double radius) {
        List<Target> out = new ArrayList<>();
        double r2 = radius * radius;
        for (Statue s : this.statues.statues()) {
            LivingEntity b = s.body();
            if (b.getWorld() != w || !b.isValid() || b.getLocation().distanceSquared(near) > r2) continue;
            String base = s.isSmall() ? "hitboxes.small." : "hitboxes.statues.";
            String kind = s.kind().id();
            double defW = s.isSmall() ? (s.kind() == StatueKind.ENGEL ? 0.9 : 0.95) : (s.kind() == StatueKind.ENGEL ? 1.3 : 1.4);
            double defH = s.isSmall() ? (s.kind() == StatueKind.ENGEL ? 1.6 : 1.8) : (s.kind() == StatueKind.ENGEL ? 2.75 : 2.7);
            String vb = s.isSmall() ? base + kind : base + kind + ".v" + s.variant();   // MO8: eigene Werte je Variante
            out.add(new Target(b, box(b.getLocation(), size(vb, base + kind, "width", defW), size(vb, base + kind, "height", defH)),
                    s.isSmall() ? "kleine " + kind + " v" + s.variant() : de.patrick.forgottenruins.statue.Figures.label(s.kind(), s.variant())));
        }
        for (Servant s : this.servants.servants()) {
            LivingEntity b = s.body();
            if (b.getWorld() != w || !b.isValid() || b.getLocation().distanceSquared(near) > r2) continue;
            String kind = s.kind().id();
            double f = s.sizeFactor();
            String sb = "hitboxes.servants." + kind;
            double width = size(sb + ".v" + s.variant(), sb, "width", kind.equals("engel") ? 1.2 : 1.3) * f;
            double height = size(sb + ".v" + s.variant(), sb, "height", 2.2) * f;
            out.add(new Target(b, box(b.getLocation(), width, height), "Diener " + de.patrick.forgottenruins.statue.Figures.label(s.kind(), s.variant())));
        }
        for (DimensionKind k : DimensionKind.values()) {
            BossFight f = this.bosses.fight(k);
            ArenaBoss boss = f == null ? null : f.boss();
            if (boss == null || boss.body() == null || !boss.body().isValid()) continue;
            LivingEntity b = boss.body();
            if (b.getWorld() != w || b.getLocation().distanceSquared(near) > r2 * 4) continue;
            BoundingBox model = null;
            if (boss instanceof de.patrick.forgottenruins.boss.ArenaBoss && boss.getClass().getSimpleName().equals("SatanGiant")) {
                model = box(b.getLocation(), BalanceFile.d("hitboxes.satan.model.width", 2.6),
                        BalanceFile.d("hitboxes.satan.model.height", 7.6));
            } else if (boss instanceof de.patrick.forgottenruins.boss.OphanielForm of) {   // AR13: Mensch bzw. Loewe
                model = box(b.getLocation(), of.modelWidth(), of.modelHeight());
            } else if (boss instanceof OphanielBoss) {
                double d = BalanceFile.d("bosses.ophaniel.ring-diameter", 5.2);
                Vector c = b.getBoundingBox().getCenter();
                model = BoundingBox.of(c, d / 2, d / 2, d / 2);
            }
            out.add(new Target(b, model, f.bossName()));
        }
        return out;
    }

    /** Box um die Fuesse: Breite in x und z gleich (die Figuren drehen sich), Hoehe ab den Fuessen. */
    private static BoundingBox box(Location feet, double width, double height) {
        double h = width / 2;
        return new BoundingBox(feet.getX() - h, feet.getY(), feet.getZ() - h, feet.getX() + h, feet.getY() + height, feet.getZ() + h);
    }

    // =====================================================================
    // Nahkampf auf die Modellbox
    // =====================================================================

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSwing(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) return;
        if (!BalanceFile.b("hitboxes.model-boxes", true)) return;
        Player p = event.getPlayer();
        if (p.getGameMode() == GameMode.SPECTATOR) return;
        Integer last = this.lastAssist.get(p.getUniqueId());
        if (last != null && this.age - last < 4) return;
        Integer use = this.lastUse.get(p.getUniqueId());
        if (use != null && this.age - use <= 1) return;                    // Schwung vom Rechtsklick (Trank werfen, Block setzen)
        World w = p.getWorld();
        AttributeInstance range = p.getAttribute(Attribute.ENTITY_INTERACTION_RANGE);
        double reach = range == null ? 3.0 : range.getValue();
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        List<Target> list = targets(w, eye, reach + 6);
        if (list.isEmpty()) return;

        Target best = null;
        double bestDist = Double.MAX_VALUE;
        for (Target t : list) {
            if (t.model() == null || t.body().isDead()) continue;
            if (t.model().contains(eye.toVector())) {                       // man steht in der Figur: zaehlt als Treffer
                best = t;
                bestDist = 0;
                break;
            }
            RayTraceResult r = t.model().rayTrace(eye.toVector(), dir, reach);
            if (r == null) continue;
            double d = r.getHitPosition().distance(eye.toVector());
            if (d < bestDist) {
                bestDist = d;
                best = t;
            }
        }
        if (best == null) return;
        // Trifft der normale Schlag schon ein Wesen davor (oder genau diesen Koerper), regelt das Minecraft selbst.
        RayTraceResult vanilla = w.rayTraceEntities(eye, dir, reach, 0.0,
                e -> e != p && e instanceof LivingEntity && !(e instanceof Player other && other.getGameMode() == GameMode.SPECTATOR));
        if (vanilla != null && vanilla.getHitEntity() != null) {
            double vd = vanilla.getHitPosition().distance(eye.toVector());
            if (vanilla.getHitEntity() == best.body() || vd <= bestDist + 1.0E-3) return;
        }
        // Wand dazwischen?
        RayTraceResult block = w.rayTraceBlocks(eye, dir, reach, FluidCollisionMode.NEVER, true);
        if (block != null && block.getHitPosition().distance(eye.toVector()) < bestDist - 1.0E-3) return;
        this.lastAssist.put(p.getUniqueId(), this.age);
        p.attack(best.body());
    }

    /** Letzter Rechtsklick je Spieler (Tick): der Arm schwingt dann auch, das ist aber kein Schlag. */
    private final Map<UUID, Integer> lastUse = new HashMap<>();

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(org.bukkit.event.player.PlayerInteractEvent event) {
        org.bukkit.event.block.Action a = event.getAction();
        if (a == org.bukkit.event.block.Action.RIGHT_CLICK_AIR || a == org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) {
            this.lastUse.put(event.getPlayer().getUniqueId(), this.age);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUseEntity(org.bukkit.event.player.PlayerInteractEntityEvent event) {
        this.lastUse.put(event.getPlayer().getUniqueId(), this.age);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.viewers.remove(event.getPlayer().getUniqueId());
        this.lastAssist.remove(event.getPlayer().getUniqueId());
        this.lastUse.remove(event.getPlayer().getUniqueId());
    }

    // =====================================================================
    // /fr hitbox
    // =====================================================================

    /** Rahmen fuer diesen Spieler so viele Sekunden zeigen (0 = aus). */
    public void show(Player p, int seconds) {
        if (seconds <= 0) this.viewers.remove(p.getUniqueId());
        else this.viewers.put(p.getUniqueId(), this.age + seconds * 20);
    }

    public boolean showing(Player p) {
        return this.viewers.containsKey(p.getUniqueId());
    }

    public void tick() {
        this.age++;
        if (this.viewers.isEmpty() || this.age % 4 != 0) return;
        this.viewers.entrySet().removeIf(e -> e.getValue() < this.age);
        for (UUID id : List.copyOf(this.viewers.keySet())) {
            Player p = this.plugin.getServer().getPlayer(id);
            if (p == null) continue;
            for (Target t : targets(p.getWorld(), p.getLocation(), 32)) {
                boolean boss = t.label() != null && (t.label().equals("Ophaniel") || t.label().equals("Satan"));
                frame(p, t.body().getBoundingBox(), boss ? BOSS : BODY);
                if (t.model() != null) frame(p, t.model(), MODEL);
            }
        }
    }

    /** Partikelrahmen (nur fuer diesen Spieler sichtbar). */
    private static void frame(Player p, BoundingBox b, Particle.DustOptions color) {
        double[] xs = {b.getMinX(), b.getMaxX()}, ys = {b.getMinY(), b.getMaxY()}, zs = {b.getMinZ(), b.getMaxZ()};
        for (double y : ys) for (double z : zs) line(p, b.getMinX(), y, z, b.getMaxX(), y, z, color);
        for (double x : xs) for (double z : zs) line(p, x, b.getMinY(), z, x, b.getMaxY(), z, color);
        for (double x : xs) for (double y : ys) line(p, x, y, b.getMinZ(), x, y, b.getMaxZ(), color);
    }

    private static void line(Player p, double x1, double y1, double z1, double x2, double y2, double z2, Particle.DustOptions c) {
        double len = Math.sqrt((x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1) + (z2 - z1) * (z2 - z1));
        int n = Math.max(2, (int) Math.ceil(len / 0.25));
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            p.spawnParticle(Particle.DUST, x1 + (x2 - x1) * t, y1 + (y2 - y1) * t, z1 + (z2 - z1) * t, 1, 0, 0, 0, 0, c);
        }
    }

    /** Fuer /fr hitbox info: Masse der naechsten Figur. */
    public String describeNearest(Player p) {
        Target best = null;
        double bestD = Double.MAX_VALUE;
        for (Target t : targets(p.getWorld(), p.getLocation(), 32)) {
            double d = t.body().getLocation().distanceSquared(p.getLocation());
            if (d < bestD) {
                bestD = d;
                best = t;
            }
        }
        if (best == null) return null;
        BoundingBox b = best.body().getBoundingBox();
        StringBuilder sb = new StringBuilder(String.format(java.util.Locale.ROOT, "%s: Körper %.2f × %.2f × %.2f", best.label(),
                b.getWidthX(), b.getHeight(), b.getWidthZ()));
        if (best.model() != null) {
            BoundingBox m = best.model();
            sb.append(String.format(java.util.Locale.ROOT, ", Figur %.2f × %.2f × %.2f", m.getWidthX(), m.getHeight(), m.getWidthZ()));
        }
        return sb.toString();
    }

    /** Wird das Wesen von einer dieser Figuren gestellt? (fuer Testbefehle) */
    public boolean isFigure(Entity e) {
        return this.statues.get(e.getUniqueId()) != null || this.servants.get(e.getUniqueId()) != null;
    }
}
