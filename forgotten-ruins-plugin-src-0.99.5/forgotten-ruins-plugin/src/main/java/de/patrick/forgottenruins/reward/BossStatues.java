package de.patrick.forgottenruins.reward;

import de.patrick.forgottenruins.statue.StatueAbilities;
import de.patrick.forgottenruins.statue.StatueModels;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Aufgestellte Statuen des Ophaniel und des Satans (Phase 6.7).
 * <p>
 * Wie bei den Trophaeen traegt ein unsichtbares Interaction-Wesen Art, Kennung und Haltung; die Teile sind
 * gespeicherte Item-Displays. Ophaniel: drei Augenringe um einen Lichtkern, die sich langsam drehen
 * (Rechtsklick: Augen offen, geschlossen, leuchtend). Satan: die Figur des Bosses, kleiner
 * (Rechtsklick: naechste Haltung). Ein Schlag sammelt die Statue wieder ein, auch im Kreativmodus,
 * denn es gibt sie nur einmal.
 */
final class BossStatues implements Listener {

    private static final Key RING_CLOSED = Key.key("forgotten_ruins", "boss/ophaniel/ring_closed");
    private static final Key RING_OPEN = Key.key("forgotten_ruins", "boss/ophaniel/ring_open");
    private static final Key RING_LIT = Key.key("forgotten_ruins", "boss/ophaniel/ring_lit");
    /** Ophaniel-Haltungen: Augen offen, geschlossen, leuchtend. */
    private static final int OPH_POSES = 3;
    /** Satan-Haltungen der Statue (24.11.2026): Grundhaltung, Schrei, Stampfen, Flug (Namen aus SatanFigure). */
    private static final String[] BZ_POSE_NAMES = {"bereit", "statue_schrei", "statue_stampf", "statue_flug"};
    private static final int[] BZ_POSES = java.util.Arrays.stream(BZ_POSE_NAMES)
            .mapToInt(n -> Math.max(0, de.patrick.forgottenruins.boss.SatanFigure.pose(n))).toArray();
    /** Fassung je Statuen-Haltung: Schrei = Augen und Pentagramm gluehen (wie die Beschwoerung), Flug = Glutrisse
     *  (wie die Lava-Heilung). */
    private static final StatueModels.Finish[] BZ_FINISH = {StatueModels.Finish.NORMAL, StatueModels.Finish.HEAVEN,
            StatueModels.Finish.NORMAL, StatueModels.Finish.HELL};
    /** Alle so viele Ticks drehen sich die Ringe weiter (mit genau so langer Interpolation). */
    private static final int SPIN_INTERVAL = 4;
    private static final double ANIMATE_RANGE = 96;   // so weit, wie man die Ringe sieht (Sichtweite 1,5)
    private static final Matrix4f ITEM_FLIP = new Matrix4f().rotateY((float) Math.PI);
    /** 0.91: Teil-Index des Sockels (ausserhalb der Ring- und Figurenteile). */
    private static final int SOCKEL_PART = 100;
    private static final Key SOCKEL_OPHANIEL = Key.key("forgotten_ruins", "sockel/himmel_ophaniel_lit");
    private static final Key SOCKEL_SATAN = Key.key("forgotten_ruins", "sockel/hoelle_satan_lit");

    private final RewardManager manager;
    private final NamespacedKey keyStatue, keyOf, keyPart, keyPose, keyYaw, keyParts;
    /** geladene Ophaniel-Statuen: Anker -> Teile (Ringe 0..2, Kern 3) */
    private final Map<UUID, ItemDisplay[]> ophaniels = new HashMap<>();
    private final Vector3f[] axes = {new Vector3f(1, 0, 0), new Vector3f(0, 0, 1), new Vector3f(0, 1, 0)};
    private final Quaternionf[] tilts = {new Quaternionf().rotateX(0.35f), new Quaternionf().rotateZ(1.2f).rotateY(0.6f),
            new Quaternionf().rotateX(0.4f).rotateY(1.4f).rotateZ(0.9f)};
    private final float[] axisSpeed = {3.0f, -4.0f, 5.0f}, spinSpeed = {2.0f, -3.0f, 4.5f};
    /** Paket H: alle geladenen, aufgestellten Statuen (Anker -> Art und Standort), fuer die Zonen BL1 und BL2. */
    private final Map<UUID, Standing> standing = new HashMap<>();
    private int age;

    private record Standing(RewardType type, Location at, float yaw) {}

    /** SH30: Standort und Blickrichtung (Grad, wie bei Spielern) einer aufgestellten Statue. */
    record Spot(Location at, float yaw) {}

    BossStatues(RewardManager manager) {
        this.manager = manager;
        var plugin = manager.plugin();
        this.keyStatue = new NamespacedKey(plugin, "boss_statue");
        this.keyOf = new NamespacedKey(plugin, "boss_statue_of");
        this.keyPart = new NamespacedKey(plugin, "boss_statue_part");
        this.keyPose = new NamespacedKey(plugin, "boss_statue_pose");
        this.keyYaw = new NamespacedKey(plugin, "boss_statue_yaw");
        this.keyParts = new NamespacedKey(plugin, "boss_statue_parts");
    }

    // =====================================================================
    // Aufstellen
    // =====================================================================

    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlace(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND) return;
        if (event.useItemInHand() == Event.Result.DENY) return;
        ItemStack stack = event.getItem();
        RewardType type = this.manager.items().typeOf(stack);
        if (type == null || !type.isStatue()) return;
        Player p = event.getPlayer();
        Block clicked = event.getClickedBlock();
        if (clicked == null) return;
        if (clicked.getType().isInteractable() && !p.isSneaking()) return;
        event.setUseItemInHand(Event.Result.DENY);
        event.setUseInteractedBlock(Event.Result.DENY);
        if (!this.manager.checkGenuine(p, stack)) return;                  // Faelschung: zerfaellt statt aufgestellt zu werden
        Block feet = clicked.isReplaceable() ? clicked : clicked.getRelative(event.getBlockFace());
        if (!hasRoom(feet, type)) {
            p.sendActionBar(Component.translatable("message.forgotten_ruins.trophy.no_room"));
            return;
        }
        Location at = feet.getLocation().add(0.5, 0, 0.5);
        float yaw = Math.round((p.getYaw() + 180f) / 22.5f) * 22.5f;
        String id = this.manager.items().idOf(stack);
        Interaction anchor = place(at, type, id, yaw);
        stack.setAmount(0);                                                // einzigartig: auch im Kreativmodus weg
        this.manager.registry().seen(type, RewardRegistry.decoHolder(anchor.getUniqueId()), describe(at));
        at.getWorld().playSound(at, "minecraft:block.stone.place", SoundCategory.BLOCKS, 1.0f, 0.7f);
        if (type == RewardType.OPHANIEL_STATUE) {
            at.getWorld().playSound(at, "minecraft:block.amethyst_block.resonate", SoundCategory.BLOCKS, 1.0f, 0.8f);
            at.getWorld().spawnParticle(Particle.END_ROD, at.clone().add(0, 1.4, 0), 30, 0.6, 0.6, 0.6, 0.04);
        } else {
            at.getWorld().playSound(at, "minecraft:entity.ravager.roar", SoundCategory.BLOCKS, 0.5f, 0.6f);
            at.getWorld().spawnParticle(Particle.FLAME, at.clone().add(0, 1.0, 0), 30, 0.5, 0.8, 0.5, 0.02);
        }
    }

    /** BL3: In voller Groesse braucht die Statue eine freie Saeule bis zum Scheitel (Breite darf in Waende ragen). */
    private boolean hasRoom(Block feet, RewardType type) {
        if (!feet.isReplaceable() || feet.isLiquid() || feet.getRelative(0, -1, 0).isPassable()) return false;
        int height = (int) Math.ceil(type == RewardType.OPHANIEL_STATUE ? ophanielHeight() : satanHeight());
        for (int dy = 1; dy < Math.max(2, height); dy++) {
            if (!feet.getRelative(0, dy, 0).isPassable()) return false;
        }
        return true;
    }

    /** Hoehe der Ophaniel-Statue: Ringe ueber dem Boden, Scheitel des groessten Rings (0.91: mit Sockel). */
    private double ophanielHeight() {
        return sockelHeight(RewardType.OPHANIEL_STATUE) + this.manager.ophanielDiameter() * this.manager.config().ophanielStatueScale + 0.4;
    }

    /** 0.91: Hoehe des Sockels (das Sockelmodell ist bei Groesse 1 genau einen Block hoch). */
    private double sockelHeight(RewardType type) {
        RewardConfig c = this.manager.config();
        return Math.max(0, type == RewardType.OPHANIEL_STATUE ? c.ophanielSockelScale : c.satanSockelScale);
    }

    /** Hoehe der Satan-Statue (SH11: die neue Figur ist bei Massstab 1 bis zu den Hornspitzen gut 9 Bloecke hoch). */
    private double satanHeight() {
        return sockelHeight(RewardType.SATAN_STATUE) + 9.1 * this.manager.config().satanStatueScale;
    }

    /** Klickflaeche passend zur Groesse (auch fuer schon aufgestellte Statuen nach einer Groessenaenderung). */
    private void fit(Interaction anchor, RewardType type) {
        if (type == RewardType.OPHANIEL_STATUE) {
            double d = this.manager.ophanielDiameter() * this.manager.config().ophanielStatueScale;
            anchor.setInteractionWidth((float) Math.max(0.8, d * 0.55));
            anchor.setInteractionHeight((float) ophanielHeight());
        } else {
            double f = this.manager.config().satanStatueScale;
            anchor.setInteractionWidth((float) Math.max(0.8, 2.6 * f));
            anchor.setInteractionHeight((float) satanHeight());
        }
    }

    static String describe(Location at) {
        return "Statue bei " + at.getWorld().getName() + " " + at.getBlockX() + " " + at.getBlockY() + " " + at.getBlockZ();
    }

    Interaction place(Location at, RewardType type, String id, float yaw) {
        Location a = at.clone();
        a.setYaw(0);
        a.setPitch(0);
        boolean oph = type == RewardType.OPHANIEL_STATUE;
        Interaction anchor = a.getWorld().spawn(a, Interaction.class, i -> {
            fit(i, type);
            i.setResponsive(true);
            i.setPersistent(true);
            PersistentDataContainer pdc = i.getPersistentDataContainer();
            pdc.set(this.keyStatue, PersistentDataType.STRING, type.id());
            pdc.set(this.manager.items().items().keyId, PersistentDataType.STRING, id);
            pdc.set(this.keyPose, PersistentDataType.INTEGER, 0);
            pdc.set(this.keyYaw, PersistentDataType.FLOAT, yaw);
        });
        if (oph) {
            ItemDisplay[] parts = new ItemDisplay[4];
            Location c = ringCenter(a);
            for (int i = 0; i < 3; i++) parts[i] = spawnPart(c, RING_OPEN, false, Display.Billboard.FIXED, anchor, i);
            parts[3] = spawnPart(c, StatueAbilities.LIGHT_BALL_MODEL, true, Display.Billboard.CENTER, anchor, 3);
            parts[3].setTransformationMatrix(coreMatrix());
            rememberParts(anchor, parts);
            this.ophaniels.put(anchor.getUniqueId(), parts);
            spinRings(parts, 0);
        } else {
            StatueModels.Variant v = satan();
            if (v != null) {
                // Matrizen gleich beim Spawnen setzen (die Suche nach den Teilen findet sie direkt danach nicht immer)
                for (int i = 0; i < v.parts().size(); i++) {
                    spawnPart(a, v.parts().get(i).model(), false, Display.Billboard.FIXED, anchor, i).setTransformationMatrix(satanMatrix(v, i, 0, yaw));
                }
                if (v.eyesModel() != null && !v.eyeLivingPoses().isEmpty()) {
                    int eyes = v.parts().size();
                    spawnPart(a, v.eyesModel(), true, Display.Billboard.FIXED, anchor, eyes).setTransformationMatrix(satanMatrix(v, eyes, 0, yaw));
                }
            }
        }
        ensureSockel(anchor, type);
        this.standing.put(anchor.getUniqueId(), new Standing(type, a.clone(), yaw));
        return anchor;
    }

    /**
     * 0.91: Sockel unter der Statue (Ophaniel weiss/Gold, Satan schwarz mit Glut, Name vorn, Bauart wie bei Michael
     * und Behemoth, vergroessert). Fehlt er, wird er gesetzt; Groesse und Richtung werden nachgezogen.
     */
    private void ensureSockel(Interaction anchor, RewardType type) {
        double h = sockelHeight(type);
        ItemDisplay found = null;
        for (ItemDisplay d : parts(anchor)) {
            if (d.getPersistentDataContainer().getOrDefault(this.keyPart, PersistentDataType.INTEGER, -1) != SOCKEL_PART) continue;
            if (found == null && h > 0) found = d;
            else d.remove();
        }
        if (h <= 0) return;
        float yaw = anchor.getPersistentDataContainer().getOrDefault(this.keyYaw, PersistentDataType.FLOAT, 0f);
        Location at = anchor.getLocation().add(0, h / 2.0, 0);
        at.setYaw(yaw);
        at.setPitch(0);
        if (found == null) {
            found = spawnPart(at, type == RewardType.OPHANIEL_STATUE ? SOCKEL_OPHANIEL : SOCKEL_SATAN, true,
                    Display.Billboard.FIXED, anchor, SOCKEL_PART);
            found.setViewRange(2.0f);
        } else if (found.getLocation().distanceSquared(at) > 0.0025 || Math.abs(found.getYaw() - yaw) > 0.1f) {
            found.teleport(at);
        }
        // Item-Displays drehen Items um 180 Grad um die Hochachse: zurueckdrehen, damit der Name nach vorn zeigt
        found.setTransformationMatrix(new Matrix4f().rotateY((float) Math.PI).scale((float) h));
    }

    /** Lichtkern in der Mitte der Ringe, mitwachsend. */
    private Matrix4f coreMatrix() {
        return new Matrix4f().scale((float) (0.9 * this.manager.config().ophanielStatueScale / 0.4));
    }

    private StatueModels.Variant satan() {
        StatueModels.Variant v = this.manager.statueModels().boss("satan");
        return v != null && v.hasLivingPoses() ? v : null;
    }

    private Location ringCenter(Location feet) {
        double r = this.manager.ophanielDiameter() * this.manager.config().ophanielStatueScale / 2.0;
        Location c = feet.clone().add(0, sockelHeight(RewardType.OPHANIEL_STATUE) + r + 0.35, 0);
        c.setYaw(0);
        c.setPitch(0);
        return c;
    }

    private ItemDisplay spawnPart(Location at, Key model, boolean bright, Display.Billboard billboard, Interaction anchor, int index) {
        ItemStack stack = ItemStack.of(Material.PAPER);
        stack.setData(DataComponentTypes.ITEM_MODEL, model);
        return at.getWorld().spawn(at, ItemDisplay.class, e -> {
            e.setPersistent(true);
            e.setItemStack(stack);
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setBillboard(billboard);
            e.setViewRange(1.5f);
            if (bright) e.setBrightness(new Display.Brightness(15, 15));
            e.getPersistentDataContainer().set(this.keyOf, PersistentDataType.STRING, anchor.getUniqueId().toString());
            e.getPersistentDataContainer().set(this.keyPart, PersistentDataType.INTEGER, index);
        });
    }

    // =====================================================================
    // Haltung, Drehung
    // =====================================================================

    void tick() {
        this.age++;
        if (this.age % 20 == 7) pruneStanding();
        if (this.age % 100 == 3) adoptNearPlayers();
        if (this.age % SPIN_INTERVAL != 0) return;
        for (Iterator<Map.Entry<UUID, ItemDisplay[]>> it = this.ophaniels.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, ItemDisplay[]> e = it.next();
            Entity anchor = Bukkit.getEntity(e.getKey());
            if (!(anchor instanceof Interaction) || !anchor.isValid()) {
                it.remove();
                continue;
            }
            if (!playerNear(anchor.getLocation())) continue;
            ItemDisplay[] parts = e.getValue();
            boolean stale = false;
            for (ItemDisplay d : parts) if (d == null || !d.isValid()) stale = true;
            if (stale) {
                parts = collectOphaniel((Interaction) anchor);
                e.setValue(parts);
            }
            spinRings(parts, SPIN_INTERVAL);
        }
    }

    private static boolean playerNear(Location l) {
        for (Player p : l.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(l) < ANIMATE_RANGE * ANIMATE_RANGE) return true;
        }
        return false;
    }

    /** Drehwinkel aus der Weltzeit: alle Statuen drehen sich gleich, ohne etwas speichern zu muessen. */
    private void spinRings(ItemDisplay[] parts, int interp) {
        long t = Bukkit.getCurrentTick();
        double scale = this.manager.config().ophanielStatueScale;
        double d = this.manager.ophanielDiameter() * scale;
        double[] diameters = {d, d * 0.73, d * 0.5};
        for (int i = 0; i < 3; i++) {
            ItemDisplay ring = parts[i];
            if (ring == null || !ring.isValid()) continue;
            float axisDeg = (float) ((this.axisSpeed[i] * 0.5 * t) % 360.0);
            float spinDeg = (float) ((this.spinSpeed[i] * 0.5 * t) % 360.0);
            Quaternionf q = new Quaternionf().rotationAxis((float) Math.toRadians(axisDeg), this.axes[i])
                    .mul(this.tilts[i]).rotateY((float) Math.toRadians(spinDeg));
            ring.setInterpolationDelay(0);
            ring.setInterpolationDuration(interp);
            ring.setTransformationMatrix(new Matrix4f().rotate(q).scale((float) (diameters[i] / 2.0)));
        }
    }

    /**
     * Ringe und Kern einer Ophaniel-Statue. Zuerst ueber die am Anker gespeicherten Kennungen (zuverlaessig, auch
     * direkt nach dem Laden), sonst ueber die Umgebungssuche; dann werden die Kennungen nachgetragen.
     */
    private ItemDisplay[] collectOphaniel(Interaction anchor) {
        ItemDisplay[] out = new ItemDisplay[4];
        String ids = anchor.getPersistentDataContainer().get(this.keyParts, PersistentDataType.STRING);
        boolean complete = ids != null;
        if (ids != null) {
            String[] a = ids.split(",");
            for (int i = 0; i < out.length && i < a.length; i++) {
                try {
                    if (Bukkit.getEntity(UUID.fromString(a[i])) instanceof ItemDisplay d && d.isValid()) out[i] = d;
                } catch (IllegalArgumentException ignored) {
                    // kaputte Kennung: Umgebungssuche unten
                }
                if (out[i] == null) complete = false;
            }
        }
        if (complete) return out;
        for (ItemDisplay d : parts(anchor)) {
            int idx = d.getPersistentDataContainer().getOrDefault(this.keyPart, PersistentDataType.INTEGER, -1);
            if (idx >= 0 && idx < out.length && out[idx] == null) out[idx] = d;
        }
        boolean all = true;
        for (ItemDisplay d : out) if (d == null) all = false;
        if (all) rememberParts(anchor, out);
        return out;
    }

    private void rememberParts(Interaction anchor, ItemDisplay[] parts) {
        StringBuilder sb = new StringBuilder();
        for (ItemDisplay d : parts) {
            if (sb.length() > 0) sb.append(',');
            sb.append(d.getUniqueId());
        }
        anchor.getPersistentDataContainer().set(this.keyParts, PersistentDataType.STRING, sb.toString());
    }

    /**
     * Alle 5 s: Ophaniel-Statuen in der Naehe von Spielern, die (noch) nicht gedreht werden, aufnehmen. Faengt alles
     * ab, was beim Laden durchgerutscht ist (Ladereihenfolge, Neustart, Welt gewechselt).
     */
    private void adoptNearPlayers() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            for (Interaction i : p.getWorld().getNearbyEntitiesByType(Interaction.class, p.getLocation(), ANIMATE_RANGE)) {
                if (!isStatue(i)) continue;
                RewardType t = typeOf(i);
                if (t != null && !this.standing.containsKey(i.getUniqueId())
                        && this.manager.registry().isGenuine(t, i.getPersistentDataContainer().get(this.manager.items().items().keyId, PersistentDataType.STRING))) {
                    this.standing.put(i.getUniqueId(), new Standing(t, i.getLocation(),
                            i.getPersistentDataContainer().getOrDefault(this.keyYaw, PersistentDataType.FLOAT, 0f)));
                }
                if (this.ophaniels.containsKey(i.getUniqueId()) || t != RewardType.OPHANIEL_STATUE) continue;
                applyOphanielPose(i);
            }
        }
    }

    private void applyOphanielPose(Interaction anchor) {
        int pose = anchor.getPersistentDataContainer().getOrDefault(this.keyPose, PersistentDataType.INTEGER, 0);
        Key model = pose == 1 ? RING_CLOSED : pose == 2 ? RING_LIT : RING_OPEN;
        ItemStack stack = ItemStack.of(Material.PAPER);
        stack.setData(DataComponentTypes.ITEM_MODEL, model);
        ItemDisplay[] parts = collectOphaniel(anchor);
        Location center = ringCenter(anchor.getLocation());
        for (int i = 0; i < 4; i++) {
            if (parts[i] == null) continue;
            if (parts[i].getLocation().distanceSquared(center) > 0.0025) parts[i].teleport(center);   // BL3: Groesse geaendert
            if (i == 3) {
                parts[i].setTransformationMatrix(coreMatrix());
                continue;
            }
            parts[i].setItemStack(stack);
            parts[i].setBrightness(pose == 2 ? new Display.Brightness(15, 15) : null);
        }
        fit(anchor, RewardType.OPHANIEL_STATUE);
        ensureSockel(anchor, RewardType.OPHANIEL_STATUE);
        this.ophaniels.put(anchor.getUniqueId(), parts);
    }

    private void applySatan(Interaction anchor) {
        StatueModels.Variant v = satan();
        if (v == null) return;
        PersistentDataContainer pdc = anchor.getPersistentDataContainer();
        int slot = Math.floorMod(pdc.getOrDefault(this.keyPose, PersistentDataType.INTEGER, 0), BZ_POSES.length);
        int pose = BZ_POSES[slot];
        StatueModels.Finish finish = BZ_FINISH[slot];
        boolean glowing = finish != StatueModels.Finish.NORMAL;
        float yaw = pdc.getOrDefault(this.keyYaw, PersistentDataType.FLOAT, 0f);
        fit(anchor, RewardType.SATAN_STATUE);
        ensureSockel(anchor, RewardType.SATAN_STATUE);
        for (ItemDisplay d : parts(anchor)) {
            int idx = d.getPersistentDataContainer().getOrDefault(this.keyPart, PersistentDataType.INTEGER, -1);
            Matrix4f m = satanMatrix(v, idx, pose, yaw);
            if (m == null) continue;
            if (idx >= 0 && idx < v.parts().size()) {
                Key want = v.parts().get(idx).model(finish);
                ItemStack stack = d.getItemStack();
                if (want != null && !want.equals(stack.getData(DataComponentTypes.ITEM_MODEL))) {
                    stack.setData(DataComponentTypes.ITEM_MODEL, want);
                    d.setItemStack(stack);
                }
                d.setBrightness(glowing ? new Display.Brightness(15, 15) : null);
            }
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(6);
            d.setTransformationMatrix(m);
        }
    }

    /** Matrix eines Teils (Index = Anzahl der Teile: die Augen) in einer der lebendigen Haltungen, null wenn es das Teil nicht gibt. */
    private Matrix4f satanMatrix(StatueModels.Variant v, int idx, int pose, float yaw) {
        int p = Math.min(pose, v.livingPoses().size() - 1);
        Matrix4f[] mats = v.livingPoses().get(p);
        Matrix4f base = new Matrix4f().translate(0, (float) sockelHeight(RewardType.SATAN_STATUE), 0)   // 0.91: auf dem Sockel
                .rotateY((float) Math.toRadians(180.0 - yaw)).scale((float) this.manager.config().satanStatueScale);
        Matrix4f m;
        if (idx >= 0 && idx < mats.length) m = base.mul(mats[idx]);
        else if (idx == v.parts().size() && p < v.eyeLivingPoses().size()) m = base.mul(v.eyeLivingPoses().get(p));
        else return null;
        if (this.manager.itemFlip()) m.mul(ITEM_FLIP);
        return m;
    }

    // =====================================================================
    // Klicks
    // =====================================================================

    private boolean isStatue(Entity e) {
        return e instanceof Interaction && e.getPersistentDataContainer().has(this.keyStatue, PersistentDataType.STRING);
    }

    private RewardType typeOf(Entity anchor) {
        return RewardType.byId(anchor.getPersistentDataContainer().get(this.keyStatue, PersistentDataType.STRING));
    }

    /** Rechtsklick: naechste Haltung. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (!isStatue(event.getRightClicked())) return;
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) return;
        Interaction anchor = (Interaction) event.getRightClicked();
        RewardType type = typeOf(anchor);
        PersistentDataContainer pdc = anchor.getPersistentDataContainer();
        int count = type == RewardType.OPHANIEL_STATUE ? OPH_POSES : BZ_POSES.length;
        int pose = Math.floorMod(pdc.getOrDefault(this.keyPose, PersistentDataType.INTEGER, 0) + 1, count);
        pdc.set(this.keyPose, PersistentDataType.INTEGER, pose);
        Location at = anchor.getLocation();
        if (type == RewardType.OPHANIEL_STATUE) {
            applyOphanielPose(anchor);
            at.getWorld().playSound(at, pose == 1 ? "minecraft:block.amethyst_block.step" : "minecraft:block.amethyst_block.resonate",
                    SoundCategory.BLOCKS, 1.0f, pose == 2 ? 1.4f : 0.9f);
            at.getWorld().spawnParticle(Particle.END_ROD, ringCenter(at), 10, 0.5, 0.5, 0.5, 0.02);
        } else {
            applySatan(anchor);
            at.getWorld().playSound(at, "minecraft:block.stone.hit", SoundCategory.BLOCKS, 1.0f, 0.6f);
            at.getWorld().spawnParticle(Particle.FLAME, at.clone().add(0, 1.2, 0), 8, 0.4, 0.6, 0.4, 0.01);
        }
    }

    /** Ein Schlag sammelt die Statue ein. Es gibt sie nur einmal, deshalb auch im Kreativmodus als Gegenstand. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        if (!isStatue(event.getAttacked())) return;
        event.setCancelled(true);
        Interaction anchor = (Interaction) event.getAttacked();
        RewardType type = typeOf(anchor);
        String id = anchor.getPersistentDataContainer().get(this.manager.items().items().keyId, PersistentDataType.STRING);
        Location at = anchor.getLocation();
        remove(anchor);
        at.getWorld().playSound(at, "minecraft:block.stone.break", SoundCategory.BLOCKS, 1.0f, 0.7f);
        at.getWorld().spawnParticle(Particle.BLOCK, at.clone().add(0, 1.2, 0), 30, 0.4, 0.8, 0.4, 0,
                (type == RewardType.OPHANIEL_STATUE ? Material.GOLD_BLOCK : Material.BLACKSTONE).createBlockData());
        if (type == null || id == null) return;
        if (!this.manager.registry().isGenuine(type, id)) return;          // altes Exemplar (nach /fr reward restore): zerfaellt
        Player p = event.getPlayer();
        ItemStack item = this.manager.items().create(type, id);
        if (p.getInventory().addItem(item).isEmpty()) {
            this.manager.registry().seen(type, RewardRegistry.playerHolder(p.getUniqueId()), p.getName());
        } else {
            this.manager.drop(at.clone().add(0, 0.5, 0), item);
        }
    }

    void remove(Interaction anchor) {
        for (ItemDisplay d : parts(anchor)) d.remove();
        ItemDisplay[] known = this.ophaniels.get(anchor.getUniqueId());           // 0.94: Ringe sicher mit entfernen
        if (known != null) for (ItemDisplay d : known) if (d != null && d.isValid()) d.remove();
        if (typeOf(anchor) == RewardType.OPHANIEL_STATUE) {
            for (ItemDisplay d : collectOphaniel(anchor)) if (d != null && d.isValid()) d.remove();
        }
        this.ophaniels.remove(anchor.getUniqueId());
        this.standing.remove(anchor.getUniqueId());
        anchor.remove();
    }

    private List<ItemDisplay> parts(Interaction anchor) {
        String id = anchor.getUniqueId().toString();
        List<ItemDisplay> out = new ArrayList<>();
        // 0.94: Suchradius nach Statuenhoehe (mit Sockel lagen Ophaniels Ringe ausserhalb von 4 Bloecken)
        double r = Math.max(4.0, anchor.getInteractionHeight() + 2.0);
        for (ItemDisplay d : anchor.getWorld().getNearbyEntitiesByType(ItemDisplay.class, anchor.getLocation(), r)) {
            if (id.equals(d.getPersistentDataContainer().get(this.keyOf, PersistentDataType.STRING))) out.add(d);
        }
        return out;
    }

    // =====================================================================
    // Paket H: Zonen der aufgestellten Statuen (BL1, BL2)
    // =====================================================================

    /** Nicht mehr geladene oder entfernte Statuen vergessen. */
    private void pruneStanding() {
        this.standing.keySet().removeIf(id -> {
            Entity e = Bukkit.getEntity(id);
            return !(e instanceof Interaction) || !e.isValid();
        });
    }

    /** Standort der naechsten aufgestellten Statue dieser Art, in deren Umkreis r der Ort liegt; sonst null. */
    Location zoneAt(RewardType type, Location l, double r) {
        if (r <= 0 || this.standing.isEmpty() || l == null || l.getWorld() == null) return null;
        Location best = null;
        double bestD = r * r;
        for (Standing st : this.standing.values()) {
            if (st.type() != type || st.at().getWorld() != l.getWorld()) continue;
            double d = st.at().distanceSquared(l);
            if (d <= bestD) {
                bestD = d;
                best = st.at();
            }
        }
        return best == null ? null : best.clone();
    }

    /** Gibt es aufgestellte Statuen dieser Art (geladen)? */
    boolean anyStanding(RewardType type) {
        for (Standing st : this.standing.values()) if (st.type() == type) return true;
        return false;
    }

    /** SH30: Standorte und Blickrichtungen aller geladenen Statuen dieser Art. */
    List<Spot> spotsOf(RewardType type) {
        List<Spot> out = new ArrayList<>();
        for (Standing st : this.standing.values()) if (st.type() == type) out.add(new Spot(st.at().clone(), st.yaw()));
        return out;
    }

    /** Standorte aller geladenen Statuen dieser Art. */
    List<Location> standingOf(RewardType type) {
        List<Location> out = new ArrayList<>();
        for (Standing st : this.standing.values()) if (st.type() == type) out.add(st.at().clone());
        return out;
    }

    /** Steht diese aufgestellte Statue noch (fuer die Kopie-Erkennung)? Null, wenn das nicht pruefbar ist (nicht geladen). */
    Boolean standing(UUID anchor, String id) {
        Entity e = Bukkit.getEntity(anchor);
        if (e == null) return null;
        return e.isValid() && isStatue(e)
                && id.equals(e.getPersistentDataContainer().get(this.manager.items().items().keyId, PersistentDataType.STRING));
    }

    /** Beim Start: schon geladene Statuen uebernehmen (Chunks, die vor dem Plugin geladen wurden). */
    void adoptLoaded() {
        for (World w : Bukkit.getWorlds()) {
            List<Entity> loaded = new ArrayList<>(w.getEntitiesByClass(Interaction.class));
            loaded.addAll(w.getEntitiesByClass(ItemDisplay.class));
            handleLoaded(loaded);
        }
    }

    /** Beim Laden: Ophaniel-Statuen fuer die Drehung merken, Kopien und verwaiste Teile entfernen. */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        handleLoaded(event.getEntities());
    }

    private void handleLoaded(List<Entity> entities) {
        List<Interaction> anchors = new ArrayList<>();
        List<ItemDisplay> orphans = new ArrayList<>();
        for (Entity e : entities) {
            if (isStatue(e)) anchors.add((Interaction) e);
            if (e instanceof ItemDisplay d && d.getPersistentDataContainer().has(this.keyOf, PersistentDataType.STRING)) orphans.add(d);
        }
        if (anchors.isEmpty() && orphans.isEmpty()) return;
        Bukkit.getScheduler().runTask(this.manager.plugin(), () -> {
            for (Interaction a : anchors) {
                if (!a.isValid()) continue;
                RewardType type = typeOf(a);
                String id = a.getPersistentDataContainer().get(this.manager.items().items().keyId, PersistentDataType.STRING);
                if (type == null || !this.manager.registry().isGenuine(type, id)) {
                    remove(a);                                             // altes Exemplar: zerfaellt
                    continue;
                }
                this.manager.registry().seen(type, RewardRegistry.decoHolder(a.getUniqueId()), describe(a.getLocation()));
                this.standing.put(a.getUniqueId(), new Standing(type, a.getLocation(),
                        a.getPersistentDataContainer().getOrDefault(this.keyYaw, PersistentDataType.FLOAT, 0f)));
                if (type == RewardType.OPHANIEL_STATUE) applyOphanielPose(a);
                else applySatan(a);
            }
            for (ItemDisplay d : orphans) {
                if (!d.isValid()) continue;
                String owner = d.getPersistentDataContainer().get(this.keyOf, PersistentDataType.STRING);
                Entity anchor = owner == null ? null : Bukkit.getEntity(UUID.fromString(owner));
                if (anchor == null || !anchor.isValid()) d.remove();
            }
        });
    }

    /** Alle geladenen Statuen neu ausrichten (nach /fr debug itemflip). */
    int refreshAll() {
        int n = 0;
        for (World w : Bukkit.getWorlds()) {
            for (Interaction i : w.getEntitiesByClass(Interaction.class)) {
                if (!isStatue(i)) continue;
                if (typeOf(i) == RewardType.SATAN_STATUE) applySatan(i);
                else applyOphanielPose(i);
                n++;
            }
        }
        return n;
    }
}
