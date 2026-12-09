package de.patrick.forgottenruins.item;

import de.patrick.forgottenruins.statue.StatueKind;
import de.patrick.forgottenruins.statue.StatueManager;
import de.patrick.forgottenruins.statue.StatueModels;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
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
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Aufgestellte Trophaeen: dieselben Modelle wie die jagenden Statuen, aber reine Deko.
 * Ein unsichtbares Interaction-Wesen nimmt Klicks an (Rechtsklick = naechste Pose, Schlag = einsammeln)
 * und traegt Figur, Variante, Pose und Blickrichtung. Die Koerperteile sind gespeicherte Item-Displays.
 */
public final class DecoStatues implements Listener {

    /** Blickrichtung in Schritten von 22,5 Grad, wie bei Schildern und Koepfen. */
    public static final float YAW_STEP = 22.5f;

    private final JavaPlugin plugin;
    private final CustomItems items;
    private final StatueManager statues;
    private final NamespacedKey keyDeco, keyDecoOf, keyDecoPart, keyPose, keyYaw, keyLocked;

    public DecoStatues(JavaPlugin plugin, CustomItems items, StatueManager statues) {
        this.plugin = plugin;
        this.items = items;
        this.statues = statues;
        this.keyDeco = new NamespacedKey(plugin, "deco");
        this.keyDecoOf = new NamespacedKey(plugin, "deco_of");
        this.keyDecoPart = new NamespacedKey(plugin, "deco_part");
        this.keyPose = new NamespacedKey(plugin, "deco_pose");
        this.keyYaw = new NamespacedKey(plugin, "deco_yaw");
        this.keyLocked = new NamespacedKey(plugin, "deco_locked");
    }

    // =====================================================================
    // Aufstellen
    // =====================================================================

    @SuppressWarnings("deprecation")    // isInteractable reicht hier: Truhen, Tueren, Knoepfe normal benutzen
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlace(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND) return;
        if (event.useItemInHand() == Event.Result.DENY) return;     // z. B. Sockel eines Portals (Phase 6.1)
        ItemStack stack = event.getItem();
        CustomItems.TrophyData d = this.items.trophyData(stack);
        if (d == null) return;
        Player p = event.getPlayer();
        Block clicked = event.getClickedBlock();
        if (clicked == null) return;
        // Truhen, Tueren usw. normal benutzen; mit Schleichen wird trotzdem aufgestellt.
        if (clicked.getType().isInteractable() && !p.isSneaking()) return;
        event.setUseItemInHand(Event.Result.DENY);
        event.setUseInteractedBlock(Event.Result.DENY);
        BlockFace face = event.getBlockFace();
        Block feet = clicked.isReplaceable() ? clicked : clicked.getRelative(face);
        // Mini-Bosse brauchen mehr Platz nach oben: Michael 3 Bloecke, Behemoth 4 (0.40)
        boolean mini = d.variant() == de.patrick.forgottenruins.statue.Figures.MINI_BOSS;
        boolean tall = mini && d.kind() == StatueKind.TEUFEL;
        if (!canStand(feet) || (mini && !feet.getRelative(0, 2, 0).isPassable()) || (tall && !feet.getRelative(0, 3, 0).isPassable())) {
            p.sendActionBar(net.kyori.adventure.text.Component.translatable("message.forgotten_ruins.trophy.no_room"));
            return;
        }
        Location at = feet.getLocation().add(0.5, 0, 0.5);
        float yaw = Math.round((p.getYaw() + 180f) / YAW_STEP) * YAW_STEP;   // zum Spieler hin
        place(at, d, yaw);
        if (p.getGameMode() != GameMode.CREATIVE) stack.subtract();
        at.getWorld().playSound(at, "minecraft:block.stone.place", SoundCategory.BLOCKS, 1.0f, 0.8f);
    }

    private static boolean canStand(Block feet) {
        return feet.isReplaceable() && !feet.isLiquid()
                && feet.getRelative(0, 1, 0).isPassable() && !feet.getRelative(0, -1, 0).isPassable();
    }

    /** Deko-Statue aufstellen (auch fuer /fr). */
    public void place(Location at, CustomItems.TrophyData d, float yaw) {
        place(at, d, yaw, false);
    }

    /**
     * Deko-Statue aufstellen. {@code locked}: laesst sich nicht einsammeln (Statuen im Portalrahmen, Phase 6.1).
     * Liefert das Interaction-Wesen, das die Statue traegt.
     */
    public Interaction place(Location at, CustomItems.TrophyData d, float yaw, boolean locked) {
        return place(at, d, yaw, locked, d.weathered() ? StatueModels.Finish.WEATHERED : StatueModels.Finish.NORMAL, 0);
    }

    /**
     * Gesperrte Deko-Statue in einer bestimmten Fassung und Pose (Kathedralen, Phase 6.2): makellos, nicht einsammelbar.
     */
    public Interaction placeFinished(Location at, StatueKind kind, int variant, StatueModels.Finish finish, float yaw, int pose) {
        return place(at, new CustomItems.TrophyData(kind, variant, false, this.items.defaultUses()), yaw, true, finish, pose);
    }

    private Interaction place(Location at, CustomItems.TrophyData d, float yaw, boolean locked, StatueModels.Finish finish, int pose) {
        Location anchorAt = at.clone();
        anchorAt.setYaw(0);
        anchorAt.setPitch(0);
        Interaction anchor = at.getWorld().spawn(anchorAt, Interaction.class, i -> {
            i.setInteractionWidth(d.variant() == de.patrick.forgottenruins.statue.Figures.MINI_BOSS && d.kind() == StatueKind.TEUFEL ? 1.6f : 0.9f);
            i.setInteractionHeight(d.variant() == de.patrick.forgottenruins.statue.Figures.MINI_BOSS ? (d.kind() == StatueKind.TEUFEL ? 4.0f : 3.4f)
                    : d.kind() == StatueKind.TEUFEL ? 2.5f : 2.4f);
            i.setResponsive(true);
            i.setPersistent(true);
            PersistentDataContainer pdc = i.getPersistentDataContainer();
            pdc.set(this.keyDeco, PersistentDataType.STRING, d.kind().id());
            pdc.set(this.items.keyVariant, PersistentDataType.INTEGER, d.variant());
            pdc.set(this.items.keyWeathered, PersistentDataType.BOOLEAN, d.weathered());
            pdc.set(this.items.keyUses, PersistentDataType.INTEGER, d.uses());
            pdc.set(this.keyPose, PersistentDataType.INTEGER, pose);
            pdc.set(this.keyYaw, PersistentDataType.FLOAT, yaw);
            if (locked) pdc.set(this.keyLocked, PersistentDataType.BOOLEAN, true);
        });
        StatueModels.Variant v = this.statues.models().variant(d.kind(), d.variant());
        // Matrizen schon beim Spawnen setzen: In Chunks ohne Spieler (Kathedralen, Tore) findet die Suche nach den
        // Teilen sie direkt nach dem Spawnen nicht immer, dann blieben die Teile ungedreht (Figur auf dem Kopf).
        Matrix4f[] mats = v.poses().get(Math.floorMod(pose, v.poses().size()));
        for (int idx = 0; idx < v.parts().size(); idx++) {
            StatueModels.Part part = v.parts().get(idx);
            if (finish == StatueModels.Finish.WEATHERED && part.broken()) continue;   // abgebrochene Teile fehlen
            ItemStack model = ItemStack.of(Material.PAPER);
            model.setData(DataComponentTypes.ITEM_MODEL, part.model(finish));
            int partIndex = idx;
            anchorAt.getWorld().spawn(anchorAt, ItemDisplay.class, e -> {
                e.setPersistent(true);
                e.setItemStack(model);
                e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                e.setBillboard(Display.Billboard.FIXED);
                e.setViewRange(1.0f);
                if (partIndex < mats.length) {
                    e.setInterpolationDuration(0);
                    e.setTransformationMatrix(StatueModels.partMatrix(mats[partIndex], yaw, this.statues.itemFlip));
                }
                e.getPersistentDataContainer().set(this.keyDecoOf, PersistentDataType.STRING, anchor.getUniqueId().toString());
                e.getPersistentDataContainer().set(this.keyDecoPart, PersistentDataType.INTEGER, partIndex);
            });
        }
        applyPose(anchor);
        return anchor;
    }

    /** Statue zu Staub zerfallen lassen (ohne Gegenstand). False, wenn sie gerade nicht geladen ist. */
    public boolean crumble(UUID anchorId, boolean effects) {
        Entity e = Bukkit.getEntity(anchorId);
        if (!(e instanceof Interaction anchor) || !isDeco(anchor)) return false;
        Location at = anchor.getLocation();
        for (ItemDisplay part : parts(anchor)) part.remove();
        anchor.remove();
        if (effects) {
            at.getWorld().playSound(at, "minecraft:block.stone.break", SoundCategory.BLOCKS, 1.0f, 0.5f);
            at.getWorld().spawnParticle(Particle.BLOCK, at.clone().add(0, 1.2, 0), 60, 0.4, 0.9, 0.4, 0,
                    Material.GRAVEL.createBlockData());
            at.getWorld().spawnParticle(Particle.ASH, at.clone().add(0, 1.2, 0), 40, 0.5, 1.0, 0.5, 0);
        }
        return true;
    }

    // =====================================================================
    // Pose wechseln, einsammeln
    // =====================================================================

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Interaction anchor) || !isDeco(anchor)) return;
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) return;
        PersistentDataContainer pdc = anchor.getPersistentDataContainer();
        int pose = Math.floorMod(pdc.getOrDefault(this.keyPose, PersistentDataType.INTEGER, 0) + 1, StatueModels.POSE_COUNT);
        pdc.set(this.keyPose, PersistentDataType.INTEGER, pose);
        applyPose(anchor);
        Location at = anchor.getLocation();
        at.getWorld().playSound(at, "minecraft:block.stone.hit", SoundCategory.BLOCKS, 1.0f, 0.7f);
        at.getWorld().spawnParticle(Particle.BLOCK, at.clone().add(0, 1.2, 0), 8, 0.3, 0.6, 0.3, 0,
                Material.STONE.createBlockData());
    }

    /** Ein Schlag sammelt die Statue wieder ein (im Kreativmodus verschwindet sie ohne Gegenstand). */
    @EventHandler(priority = EventPriority.HIGH)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        if (!(event.getAttacked() instanceof Interaction anchor) || !isDeco(anchor)) return;
        event.setCancelled(true);
        if (anchor.getPersistentDataContainer().has(this.keyLocked, PersistentDataType.BOOLEAN)) {
            anchor.getWorld().playSound(anchor.getLocation(), "minecraft:block.stone.hit", SoundCategory.BLOCKS, 1.0f, 0.5f);
            return;                                                     // im Portalrahmen: verbraucht, nicht einsammelbar
        }
        Player p = event.getPlayer();
        CustomItems.TrophyData d = data(anchor);
        Location at = anchor.getLocation();
        for (ItemDisplay part : parts(anchor)) part.remove();
        anchor.remove();
        at.getWorld().playSound(at, "minecraft:block.stone.break", SoundCategory.BLOCKS, 1.0f, 0.8f);
        at.getWorld().spawnParticle(Particle.BLOCK, at.clone().add(0, 1.2, 0), 30, 0.35, 0.8, 0.35, 0,
                Material.STONE.createBlockData());
        if (p.getGameMode() != GameMode.CREATIVE && d != null) {
            at.getWorld().dropItemNaturally(at.clone().add(0, 0.5, 0), this.items.trophy(d.kind(), d.variant(), d.weathered(), d.uses()));
        }
    }

    private boolean isDeco(Entity e) {
        return e.getPersistentDataContainer().has(this.keyDeco, PersistentDataType.STRING);
    }

    private CustomItems.TrophyData data(Interaction anchor) {
        PersistentDataContainer pdc = anchor.getPersistentDataContainer();
        try {
            return new CustomItems.TrophyData(StatueKind.byId(pdc.getOrDefault(this.keyDeco, PersistentDataType.STRING, "engel")),
                    pdc.getOrDefault(this.items.keyVariant, PersistentDataType.INTEGER, 0),
                    pdc.getOrDefault(this.items.keyWeathered, PersistentDataType.BOOLEAN, false),
                    pdc.getOrDefault(this.items.keyUses, PersistentDataType.INTEGER, this.items.defaultUses()));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private List<ItemDisplay> parts(Interaction anchor) {
        String id = anchor.getUniqueId().toString();
        List<ItemDisplay> out = new ArrayList<>();
        for (ItemDisplay d : anchor.getWorld().getNearbyEntitiesByType(ItemDisplay.class, anchor.getLocation(), 1.0)) {
            if (id.equals(d.getPersistentDataContainer().get(this.keyDecoOf, PersistentDataType.STRING))) out.add(d);
        }
        return out;
    }

    /** Matrizen der aktuellen Pose an alle Teile schicken. */
    private void applyPose(Interaction anchor) {
        CustomItems.TrophyData d = data(anchor);
        if (d == null) return;
        PersistentDataContainer pdc = anchor.getPersistentDataContainer();
        int pose = pdc.getOrDefault(this.keyPose, PersistentDataType.INTEGER, 0);
        float yaw = pdc.getOrDefault(this.keyYaw, PersistentDataType.FLOAT, 0f);
        StatueModels.Variant v = this.statues.models().variant(d.kind(), d.variant());
        Matrix4f[] mats = v.poses().get(Math.floorMod(pose, v.poses().size()));
        for (ItemDisplay part : parts(anchor)) {
            int idx = part.getPersistentDataContainer().getOrDefault(this.keyDecoPart, PersistentDataType.INTEGER, -1);
            if (idx < 0 || idx >= mats.length) continue;
            part.setInterpolationDuration(0);
            part.setTransformationMatrix(StatueModels.partMatrix(mats[idx], yaw, this.statues.itemFlip));
        }
    }

    /** Alle geladenen Deko-Statuen neu ausrichten (nach /fr debug itemflip). */
    public int refreshAll() {
        int n = 0;
        for (var w : Bukkit.getWorlds()) {
            for (Interaction i : w.getEntitiesByClass(Interaction.class)) {
                if (!isDeco(i)) continue;
                applyPose(i);
                n++;
            }
        }
        return n;
    }

    /** Verwaiste Teile (Interaction fehlt, z. B. nach /kill) beim Laden entfernen. */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        List<ItemDisplay> orphans = new ArrayList<>();
        List<Interaction> anchors = new ArrayList<>();
        for (Entity e : event.getEntities()) {
            if (e instanceof Interaction i && isDeco(i)) anchors.add(i);
            if (e instanceof ItemDisplay d && d.getPersistentDataContainer().has(this.keyDecoOf, PersistentDataType.STRING)) orphans.add(d);
        }
        if (!anchors.isEmpty()) {
            // Ausrichtung beim Laden auffrischen (repariert auch Statuen, die frueher ungedreht gespawnt wurden)
            Bukkit.getScheduler().runTask(this.plugin, () -> {
                for (Interaction i : anchors) if (i.isValid()) applyPose(i);
            });
        }
        if (orphans.isEmpty()) return;
        Bukkit.getScheduler().runTask(this.plugin, () -> {
            for (ItemDisplay d : orphans) {
                if (!d.isValid()) continue;
                String owner = d.getPersistentDataContainer().get(this.keyDecoOf, PersistentDataType.STRING);
                Entity anchor = owner == null ? null : Bukkit.getEntity(UUID.fromString(owner));
                if (anchor == null || !anchor.isValid()) d.remove();
            }
        });
    }
}
