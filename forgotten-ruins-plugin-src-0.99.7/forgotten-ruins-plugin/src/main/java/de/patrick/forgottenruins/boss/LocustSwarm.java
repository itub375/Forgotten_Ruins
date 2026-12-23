package de.patrick.forgottenruins.boss;

import de.patrick.forgottenruins.BalanceFile;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Display;
import org.bukkit.entity.Endermite;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Paket 2E (AR14, 0.63): Heuschreckenplage der Menschengestalt.
 * <p>
 * Jede Heuschrecke ist eine unsichtbare, stumme Endermilbe (Trefferbox, Wegfindung, Biss) mit einem Item-Display im
 * Heuschrecken-Modell (tools/gen_heuschrecke.py). Sie springen in Saetzen auf die Spieler zu, fliegen kurze Strecken
 * (Fluegelschlag aus zwei Bildern) und zirpen jede fuer sich ({@code forgotten_ruins:boss.locust.chirp}).
 * Werte unter {@code bosses.ophaniel.forms.mensch.plague}.
 */
final class LocustSwarm {

    static final Key SIT = Key.key("forgotten_ruins", "heuschrecke/sitzen");
    static final Key FLY_A = Key.key("forgotten_ruins", "heuschrecke/flug_a");
    static final Key FLY_B = Key.key("forgotten_ruins", "heuschrecke/flug_b");
    /** Modellraum wie in gen_heuschrecke.py: Mitte C = 0,35 ueber dem Boden, verkleinert um K = 0,4. */
    private static final float MODEL_CENTER_Y = 0.35f, MODEL_SCALE = 2.5f;
    private static final Matrix4f ITEM_FLIP = new Matrix4f().rotateY((float) Math.PI);

    private static final class Locust {
        final Endermite body;
        final ItemDisplay display;
        Key model = SIT;
        int hop, chirp, life;
        float yaw;

        Locust(Endermite body, ItemDisplay display) {
            this.body = body;
            this.display = display;
        }
    }

    private final BossFight fight;
    private final List<Locust> locusts = new ArrayList<>();
    private int age;

    LocustSwarm(BossFight fight) {
        this.fight = fight;
    }

    private static double cfg(String key, double def) {
        return BalanceFile.d("bosses.ophaniel.forms.mensch.plague." + key, def);
    }

    int alive() {
        return this.locusts.size();
    }

    /** Schwarm aus dem Boden um Ophaniel: {@code count} Heuschrecken (Standard 50). */
    void spawn(Location around, int count, LivingEntity owner) {
        World w = around.getWorld();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double radius = cfg("spawn-radius", 3.0);
        double damage = cfg("damage", 1.0), health = cfg("health", 2.0), speed = cfg("speed", 0.32);
        float scale = (float) cfg("model-scale", 1.0);
        int lifetime = (int) Math.round(cfg("lifetime-seconds", 30) * 20);
        for (int i = 0; i < count; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = 0.8 + r.nextDouble() * radius;
            Location at = around.clone().add(Math.cos(a) * d, 0.2 + r.nextDouble() * 1.4, Math.sin(a) * d);
            if (!this.fight.contains(at) || !at.getBlock().isPassable()) at = around.clone().add(0, 0.5, 0);
            float yaw = r.nextFloat() * 360f;
            at.setYaw(yaw);
            Endermite e = w.spawn(at, Endermite.class, m -> {
                m.setSilent(true);
                m.setPersistent(false);
                m.setRemoveWhenFarAway(false);
                m.setInvisible(true);
                m.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false));
                m.setLifetimeTicks(0);
                set(m, Attribute.MAX_HEALTH, health);
                m.setHealth(health);
                set(m, Attribute.ATTACK_DAMAGE, damage);
                set(m, Attribute.MOVEMENT_SPEED, speed);
                set(m, Attribute.FOLLOW_RANGE, 48);
            });
            ItemStack stack = ItemStack.of(Material.PAPER);
            stack.setData(DataComponentTypes.ITEM_MODEL, SIT);
            Location dl = e.getLocation();
            dl.setYaw(0);
            dl.setPitch(0);
            ItemDisplay disp = w.spawn(dl, ItemDisplay.class, d2 -> {
                d2.setPersistent(false);
                d2.setItemStack(stack);
                d2.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                d2.setBillboard(Display.Billboard.FIXED);
                d2.setTeleportDuration(2);
                d2.setViewRange(1.2f);
            });
            Locust l = new Locust(e, disp);
            l.yaw = yaw;
            l.hop = r.nextInt(10, 40);
            l.chirp = r.nextInt(5, 60);
            l.life = lifetime + r.nextInt(0, 60);
            disp.setTransformationMatrix(matrix(l.yaw, scale));
            // sofort hochspringen: der Schwarm bricht aus dem Boden hervor
            e.setVelocity(new Vector(Math.cos(a) * 0.25, 0.35 + r.nextDouble() * 0.3, Math.sin(a) * 0.25));
            this.locusts.add(l);
        }
        w.playSound(around, "minecraft:entity.bee.loop_aggressive", SoundCategory.HOSTILE, 2.0f, 1.6f);
        w.spawnParticle(Particle.BLOCK, around.clone().add(0, 0.2, 0), 60, radius * 0.6, 0.2, radius * 0.6, 0,
                around.clone().add(0, -0.5, 0).getBlock().getBlockData());
    }

    private static Matrix4f matrix(float yaw, float scale) {
        return new Matrix4f().rotateY((float) Math.toRadians(180.0 - yaw)).scale(scale)
                .translate(0f, MODEL_CENTER_Y, 0f).scale(MODEL_SCALE).mul(ITEM_FLIP);
    }

    private static void set(LivingEntity e, Attribute a, double v) {
        AttributeInstance i = e.getAttribute(a);
        if (i != null) i.setBaseValue(v);
    }

    void tick(List<Player> players) {
        this.age++;
        if (this.locusts.isEmpty()) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        float scale = (float) cfg("model-scale", 1.0);
        double hopSpeed = cfg("hop-speed", 0.42), hopHeight = cfg("hop-height", 0.42);
        double chirpVolume = cfg("chirp-volume", 0.55);
        for (Iterator<Locust> it = this.locusts.iterator(); it.hasNext(); ) {
            Locust l = it.next();
            if (!l.body.isValid() || l.body.isDead() || --l.life <= 0 || !this.fight.contains(l.body.getLocation())) {
                if (l.body.isValid()) {
                    l.body.getWorld().spawnParticle(Particle.ITEM_SLIME, l.body.getLocation().add(0, 0.2, 0), 3, 0.1, 0.1, 0.1, 0);
                    l.body.remove();
                }
                l.display.remove();
                it.remove();
                continue;
            }
            Location at = l.body.getLocation();
            Player target = nearest(players, at);
            if (target != null && !target.equals(l.body.getTarget())) l.body.setTarget(target);
            // Sprung in Saetzen auf das Ziel zu (manchmal ein laengerer Flug)
            if (--l.hop <= 0 && l.body.isOnGround() && target != null) {
                Vector to = target.getLocation().toVector().subtract(at.toVector()).setY(0);
                if (to.lengthSquared() > 0.01) {
                    boolean flight = r.nextInt(4) == 0;
                    to.normalize().multiply(hopSpeed * (flight ? 1.4 : 1.0) * (0.8 + r.nextDouble() * 0.4));
                    l.body.setVelocity(to.setY(hopHeight * (flight ? 1.3 : 1.0)));
                }
                l.hop = r.nextInt(12, 36);
            }
            // Blickrichtung aus der Bewegung (sonst zum Ziel)
            Vector v = l.body.getVelocity();
            if (v.getX() * v.getX() + v.getZ() * v.getZ() > 0.004) {
                l.yaw = (float) Math.toDegrees(Math.atan2(-v.getX(), v.getZ()));
            } else if (target != null) {
                Vector d = target.getLocation().toVector().subtract(at.toVector());
                l.yaw = (float) Math.toDegrees(Math.atan2(-d.getX(), d.getZ()));
            }
            // Fluegel: in der Luft schlagen sie (zwei Bilder), am Boden angelegt
            Key want = l.body.isOnGround() ? SIT : (((this.age >> 1) & 1) == 0 ? FLY_A : FLY_B);
            if (want != l.model) {
                ItemStack stack = ItemStack.of(Material.PAPER);
                stack.setData(DataComponentTypes.ITEM_MODEL, want);
                l.display.setItemStack(stack);
                l.model = want;
            }
            if ((this.age & 1) == 0) {
                Location dl = at.clone();
                dl.setYaw(0);
                dl.setPitch(0);
                l.display.teleport(dl);
                l.display.setTransformationMatrix(matrix(l.yaw, scale));
            }
            // Jede Heuschrecke zirpt fuer sich
            if (--l.chirp <= 0) {
                at.getWorld().playSound(at, "forgotten_ruins:boss.locust.chirp", SoundCategory.HOSTILE, (float) chirpVolume,
                        0.85f + r.nextFloat() * 0.35f);
                l.chirp = r.nextInt(30, 90);
            }
        }
    }

    private static Player nearest(List<Player> players, Location at) {
        Player best = null;
        double bd = Double.MAX_VALUE;
        for (Player p : players) {
            double d = p.getLocation().distanceSquared(at);
            if (d < bd) {
                bd = d;
                best = p;
            }
        }
        return best;
    }

    void remove() {
        for (Locust l : this.locusts) {
            if (l.body.isValid()) l.body.remove();
            l.display.remove();
        }
        this.locusts.clear();
    }
}
