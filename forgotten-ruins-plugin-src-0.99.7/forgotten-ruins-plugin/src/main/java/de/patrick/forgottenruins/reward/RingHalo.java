package de.patrick.forgottenruins.reward;

import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Ring des Ophaniel (0.87): Solange der Ring in der zweiten Hand steckt, kreist einer von Ophaniels inneren Ringen
 * (mit offenen Augen, leuchtend) um den Traeger - schraeg gekippt, dreht sich um sich selbst, und seine Achse wandert
 * langsam um die Senkrechte (wie Ophaniels Ringe, nur einer und auf Spielergroesse).
 * <p>
 * Ein Item-Display je Traeger, nicht gespeichert, folgt jeden Tick der Koerpermitte (Hocken, Schwimmen und Gleiten
 * eingeschlossen). Die Bewegung des letzten Ticks wird vorausgerechnet, damit der Ring beim Rennen und Fliegen nicht
 * hinterherhaengt.
 */
final class RingHalo {

    private static final Key MODEL = Key.key("forgotten_ruins", "boss/ophaniel/ring2_open");
    /** 0.88: beim Abwehren leuchten die Augen. */
    private static final Key MODEL_LIT = Key.key("forgotten_ruins", "boss/ophaniel/ring2_lit");
    /** Ophaniels Ringmodell ist bei Groesse 1 zwei Bloecke breit. */
    private static final double MODEL_DIAMETER = 2.0;

    private final RewardManager manager;
    private final Map<UUID, Halo> halos = new HashMap<>();

    private static final class Halo {
        final ItemDisplay display;
        Location last;
        float axis, spin, sway;
        /** 0.88: Restdauer der Abwehr (schnell drehen, Augen leuchten) in Ticks. */
        int flare;
        boolean lit;

        Halo(ItemDisplay display, Location last, float axis) {
            this.display = display;
            this.last = last;
            this.axis = axis;
        }
    }

    RingHalo(RewardManager manager) {
        this.manager = manager;
    }

    private RewardConfig cfg() {
        return this.manager.config();
    }

    /** Jeden Tick fuer jeden Spieler: on = traegt gerade den echten Ring. */
    void update(Player p, boolean on) {
        UUID id = p.getUniqueId();
        Halo h = this.halos.get(id);
        boolean show = on && cfg().ringHalo && !p.isDead() && !p.hasPotionEffect(PotionEffectType.INVISIBILITY)
                && p.getGameMode() != org.bukkit.GameMode.SPECTATOR;
        if (!show) {
            if (h != null) remove(id);
            return;
        }
        Location center = center(p);
        if (h != null && (!h.display.isValid() || h.display.getWorld() != p.getWorld()
                || h.display.getLocation().distanceSquared(center) > 64)) {
            remove(id);                                                     // Welt gewechselt oder teleportiert
            h = null;
        }
        if (h == null) {
            h = new Halo(spawn(center, p), center.clone(), (float) (Math.random() * 360));
            h.sway = (float) (Math.random() * 2 * Math.PI);
            this.halos.put(id, h);
        }
        // vorausrechnen: dort, wo der Spieler im naechsten Tick sein wird
        Vector step = center.toVector().subtract(h.last.toVector());
        if (step.lengthSquared() > 9) step.zero();
        h.last = center.clone();
        h.display.teleport(center.clone().add(step));

        RewardConfig c = cfg();
        // 0.88: bei einer Abwehr kurz schnell drehen (laeuft weich aus) und die Augen leuchten lassen
        float boost = 1f;
        if (h.flare > 0) {
            float f = (float) h.flare / Math.max(1, c.ringHaloFlareTicks);
            boost += (float) (c.ringHaloFlareSpin - 1) * Math.min(1f, f * 1.5f);
            h.flare--;
        }
        setLit(h, h.flare > 0);
        h.axis += (float) c.ringHaloPrecession * boost;
        h.spin += (float) c.ringHaloSpin * boost;
        // 0.88: Neigung pendelt weich zwischen tilt-min und tilt-max
        h.sway += (float) (2 * Math.PI / Math.max(20, c.ringHaloTiltPeriodTicks));
        double tilt = c.ringHaloTiltMin + (c.ringHaloTiltMax - c.ringHaloTiltMin) * (0.5 - 0.5 * Math.cos(h.sway));
        Quaternionf q = new Quaternionf()
                .rotateY((float) Math.toRadians(h.axis))
                .rotateX((float) Math.toRadians(tilt))
                .rotateY((float) Math.toRadians(h.spin));
        float scale = (float) (c.ringHaloDiameter / MODEL_DIAMETER);
        h.display.setInterpolationDelay(0);
        h.display.setInterpolationDuration(1);
        h.display.setTransformationMatrix(new Matrix4f().rotate(q).scale(scale));
    }

    /** 0.88: Der Ring hat etwas abgewehrt. */
    void flare(Player p) {
        Halo h = this.halos.get(p.getUniqueId());
        if (h == null) return;
        h.flare = Math.max(1, cfg().ringHaloFlareTicks);
        setLit(h, true);
    }

    private static void setLit(Halo h, boolean lit) {
        if (h.lit == lit) return;
        h.lit = lit;
        ItemStack stack = ItemStack.of(Material.PAPER);
        stack.setData(DataComponentTypes.ITEM_MODEL, lit ? MODEL_LIT : MODEL);
        h.display.setItemStack(stack);
    }

    /** Mitte der Trefferbox: steht, hockt, schwimmt oder gleitet der Spieler - der Ring sitzt immer um den Koerper. */
    private static Location center(Player p) {
        BoundingBox b = p.getBoundingBox();
        Location l = new Location(p.getWorld(), b.getCenterX(), b.getCenterY(), b.getCenterZ());
        l.setYaw(0);
        l.setPitch(0);
        return l;
    }

    private ItemDisplay spawn(Location at, Player owner) {
        ItemStack stack = ItemStack.of(Material.PAPER);
        stack.setData(DataComponentTypes.ITEM_MODEL, MODEL);
        ItemDisplay d = at.getWorld().spawn(at, ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.setItemStack(stack);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setBillboard(Display.Billboard.FIXED);
            e.setTeleportDuration(1);
            e.setViewRange(1.5f);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setTransformationMatrix(new Matrix4f().scale(0.001f));
        });
        if (!cfg().ringHaloSelf) owner.hideEntity(this.manager.plugin(), d);
        return d;
    }

    void remove(UUID id) {
        Halo h = this.halos.remove(id);
        if (h != null && h.display.isValid()) h.display.remove();
    }

    void clear() {
        for (Iterator<Map.Entry<UUID, Halo>> it = this.halos.entrySet().iterator(); it.hasNext(); ) {
            Halo h = it.next().getValue();
            if (h.display.isValid()) h.display.remove();
            it.remove();
        }
    }
}
