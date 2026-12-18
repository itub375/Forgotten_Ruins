package de.patrick.forgottenruins.boss;

import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * TP-A (0.67): Ueberreste der Bosse als Beutetruhe. Ein Ueberrest ist ein Modell (Item-Display, z. B. Ophaniels grosser
 * Ring) plus eine unsichtbare Interaction-Box darum. Rechtsklick auf die Box oeffnet ein gemeinsames Inventar; der Inhalt
 * liegt im PDC der Box (ueberlebt Neustarts). Leer bleibt der Ueberrest als Deko liegen (Entscheidung 04.12.2026).
 * <p>
 * Testkampf: Ueberrest ohne Beute, verschwindet nach {@code bosses.remnant.test-seconds} (Standard 120 s).
 */
public final class BossRemnants implements Listener {

    private static final TextColor GOLD = TextColor.color(0xFFD86E);
    private static final int SIZE = 27;

    private final JavaPlugin plugin;
    /** Box und Modell tragen dieselbe Kennung. */
    private final NamespacedKey keyId;
    private final NamespacedKey keyItems;
    private final NamespacedKey keyTitle;
    /** Offene Inventare je Box (mehrere Spieler sehen dasselbe). */
    private final Map<UUID, Holder> open = new HashMap<>();

    BossRemnants(JavaPlugin plugin) {
        this.plugin = plugin;
        this.keyId = new NamespacedKey(plugin, "remnant");
        this.keyItems = new NamespacedKey(plugin, "remnant_items");
        this.keyTitle = new NamespacedKey(plugin, "remnant_title");
    }

    private static final class Holder implements InventoryHolder {
        final UUID box;
        Inventory inv;

        Holder(UUID box) {
            this.box = box;
        }

        @Override
        public Inventory getInventory() {
            return this.inv;
        }
    }

    /**
     * Ueberrest aufstellen.
     *
     * @param modelAt  Ort des Modells (Mitte der Transformation)
     * @param base     Fusspunkt der Klickbox (auf dem Boden)
     * @param filler   fuellt die Beute einmalig; null = leer
     * @param test     nur zum Ansehen: nicht gespeichert, verschwindet nach einer Weile
     * @return die Klickbox
     */
    public Interaction spawn(Location modelAt, Location base, Key model, Matrix4f transform, float width, float height,
                             String title, Consumer<Inventory> filler, boolean test) {
        return spawn(modelAt, base, java.util.List.of(model), java.util.List.of(transform), width, height, title, filler, test);
    }

    /** 0.68: Ueberrest aus mehreren Teilen (Satans Keule: Stiel und zwei Kopfteile), alle mit Mitte {@code modelAt}. */
    public Interaction spawn(Location modelAt, Location base, java.util.List<Key> models, java.util.List<Matrix4f> transforms,
                             float width, float height, String title, Consumer<Inventory> filler, boolean test) {
        String id = UUID.randomUUID().toString();
        Location m = modelAt.clone();
        m.setYaw(0);
        m.setPitch(0);
        java.util.List<ItemDisplay> displays = new java.util.ArrayList<>();
        for (int i = 0; i < models.size() && i < transforms.size(); i++) {
            ItemStack stack = ItemStack.of(Material.PAPER);
            stack.setData(DataComponentTypes.ITEM_MODEL, models.get(i));
            Matrix4f transform = transforms.get(i);
            displays.add(m.getWorld().spawn(m, ItemDisplay.class, e -> {
                e.setPersistent(!test);
                e.setItemStack(stack);
                e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                e.setBillboard(Display.Billboard.FIXED);
                e.setViewRange(3.0f);
                e.setTransformationMatrix(transform);
                e.getPersistentDataContainer().set(this.keyId, PersistentDataType.STRING, id);
            }));
        }
        Location b = base.clone();
        b.setYaw(0);
        b.setPitch(0);
        Interaction box = b.getWorld().spawn(b, Interaction.class, e -> {
            e.setPersistent(!test);
            e.setInteractionWidth(width);
            e.setInteractionHeight(height);
            e.setResponsive(true);
            PersistentDataContainer pdc = e.getPersistentDataContainer();
            pdc.set(this.keyId, PersistentDataType.STRING, id);
            pdc.set(this.keyTitle, PersistentDataType.STRING, title);
        });
        if (filler != null) {
            Inventory inv = Bukkit.createInventory(null, SIZE, Component.text(title, GOLD));
            filler.accept(inv);
            save(box, inv);
        }
        if (test) {
            long ticks = Math.max(20L, de.patrick.forgottenruins.BalanceFile.ticks("bosses.remnant.test-seconds", 120));
            Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                for (ItemDisplay display : displays) {
                    if (!display.isValid()) continue;
                    display.getWorld().spawnParticle(Particle.END_ROD, b.clone().add(0, 0.5, 0), 40, 1, 1, 1, 0.05);
                    display.remove();
                }
                Holder h = this.open.remove(box.getUniqueId());
                if (h != null && h.inv != null) h.inv.close();
                if (box.isValid()) box.remove();
            }, ticks);
        }
        return box;
    }

    private boolean isRemnant(Entity e) {
        return e instanceof Interaction && e.getPersistentDataContainer().has(this.keyId, PersistentDataType.STRING);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (!isRemnant(event.getRightClicked())) return;
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) return;
        Interaction box = (Interaction) event.getRightClicked();
        Player p = event.getPlayer();
        Holder h = this.open.get(box.getUniqueId());
        if (h == null) {
            h = new Holder(box.getUniqueId());
            String title = box.getPersistentDataContainer().getOrDefault(this.keyTitle, PersistentDataType.STRING, "Beute");
            h.inv = Bukkit.createInventory(h, SIZE, Component.text(title, GOLD));
            byte[] data = box.getPersistentDataContainer().get(this.keyItems, PersistentDataType.BYTE_ARRAY);
            if (data != null) {
                try {
                    ItemStack[] items = ItemStack.deserializeItemsFromBytes(data);
                    for (int i = 0; i < Math.min(items.length, SIZE); i++) h.inv.setItem(i, items[i]);
                } catch (RuntimeException ex) {
                    this.plugin.getLogger().warning("Beute eines Ueberrests nicht lesbar: " + ex.getMessage());
                }
            }
            this.open.put(box.getUniqueId(), h);
        }
        p.openInventory(h.inv);
        Location at = box.getLocation().add(0, box.getInteractionHeight() / 2.0, 0);
        p.playSound(at, "minecraft:block.chest.open", SoundCategory.BLOCKS, 1.0f, 0.7f);
        p.playSound(at, "minecraft:block.amethyst_block.chime", SoundCategory.BLOCKS, 1.0f, 0.8f);
        box.getWorld().spawnParticle(Particle.END_ROD, at, 12, 0.6, 0.8, 0.6, 0.02);
    }

    /** Die Klickbox nimmt keinen Schaden (Linksklick, Explosionen). */
    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (isRemnant(event.getEntity())) event.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder(false) instanceof Holder h)) return;
        Entity e = Bukkit.getEntity(h.box);
        if (e instanceof Interaction box) save(box, h.inv);
        if (event.getInventory().getViewers().size() <= 1) {
            this.open.remove(h.box);
            if (e != null) e.getWorld().playSound(e.getLocation(), "minecraft:block.chest.close", SoundCategory.BLOCKS, 1.0f, 0.7f);
        }
    }

    private void save(Interaction box, Inventory inv) {
        ItemStack[] items = new ItemStack[SIZE];
        boolean empty = true;
        for (int i = 0; i < SIZE; i++) {
            ItemStack it = inv.getItem(i);
            items[i] = it == null ? ItemStack.empty() : it;
            if (it != null && !it.isEmpty()) empty = false;
        }
        PersistentDataContainer pdc = box.getPersistentDataContainer();
        if (empty) pdc.remove(this.keyItems);
        else pdc.set(this.keyItems, PersistentDataType.BYTE_ARRAY, ItemStack.serializeItemsAsBytes(items));
    }

    // ---- Paket B (0.80): Funkeln an den Ueberresten ------------------------------------------------------------------

    private org.bukkit.scheduler.BukkitTask sparkleTask;
    private int sparkleTick;

    /**
     * Startet das Funkeln: alle {@code bosses.remnant.sparkle.interval} Ticks bekommt jeder Ueberrest in Reichweite eines
     * Spielers Partikel passend zum Boss (Keule: Glut, Ring: Licht, Schwert: Gold, Axt: Flammen). Nur solange noch Beute
     * drin liegt; leere Ueberreste bleiben stille Deko ({@code sparkle.empty: true} laesst auch sie funkeln).
     */
    public void startSparkles() {
        if (this.sparkleTask != null) return;
        int interval = Math.max(2, de.patrick.forgottenruins.BalanceFile.i("bosses.remnant.sparkle.interval", 5));
        this.sparkleTask = Bukkit.getScheduler().runTaskTimer(this.plugin, this::sparkle, 40L, interval);
    }

    public void stopSparkles() {
        if (this.sparkleTask != null) this.sparkleTask.cancel();
        this.sparkleTask = null;
    }

    private void sparkle() {
        if (!de.patrick.forgottenruins.BalanceFile.b("bosses.remnant.sparkle.enabled", true)) return;
        double range = de.patrick.forgottenruins.BalanceFile.d("bosses.remnant.sparkle.range", 48);
        boolean empty = de.patrick.forgottenruins.BalanceFile.b("bosses.remnant.sparkle.empty", false);
        double amount = de.patrick.forgottenruins.BalanceFile.d("bosses.remnant.sparkle.amount", 1.0);
        this.sparkleTick++;
        java.util.Set<UUID> done = new java.util.HashSet<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            for (Interaction box : p.getLocation().getNearbyEntitiesByType(Interaction.class, range)) {
                if (!done.add(box.getUniqueId()) || !isRemnant(box)) continue;
                PersistentDataContainer pdc = box.getPersistentDataContainer();
                // Testueberreste haben keine Beute, sollen aber trotzdem funkeln
                boolean loot = pdc.has(this.keyItems, PersistentDataType.BYTE_ARRAY) || !box.isPersistent()
                        || this.open.containsKey(box.getUniqueId());
                if (!loot && !empty) continue;
                sparkle(box, pdc.getOrDefault(this.keyTitle, PersistentDataType.STRING, ""), amount);
            }
        }
    }

    private void sparkle(Interaction box, String title, double amount) {
        org.bukkit.World w = box.getWorld();
        double hw = box.getInteractionWidth() / 2.0;
        double h = box.getInteractionHeight();
        Location c = box.getLocation().add(0, h * 0.5, 0);
        java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
        int n = Math.max(1, (int) Math.round(3 * amount));
        String t = title.toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; i < n; i++) {
            Location at = c.clone().add(r.nextDouble(-hw, hw) * 0.9, r.nextDouble(-h * 0.5, h * 0.5), r.nextDouble(-hw, hw) * 0.9);
            if (t.contains("satan")) {
                // Keule: Glut und aufsteigende Lavafunken
                w.spawnParticle(Particle.DUST, at, 1, 0, 0, 0, 0, new Particle.DustOptions(org.bukkit.Color.fromRGB(255, 110 + r.nextInt(60), 20), 1.1f));
                if (r.nextInt(3) == 0) w.spawnParticle(Particle.SMALL_FLAME, at, 1, 0.05, 0.1, 0.05, 0.01);
            } else if (t.contains("behemoth")) {
                // Axt: kleine Flammen und Asche
                w.spawnParticle(Particle.SMALL_FLAME, at, 1, 0.05, 0.1, 0.05, 0.01);
                if (r.nextInt(3) == 0) w.spawnParticle(Particle.DUST, at, 1, 0, 0, 0, 0, new Particle.DustOptions(org.bukkit.Color.fromRGB(255, 70, 20), 1.0f));
            } else if (t.contains("michael")) {
                // Schwert: goldener Glanz
                w.spawnParticle(Particle.DUST, at, 1, 0, 0, 0, 0, new Particle.DustOptions(org.bukkit.Color.fromRGB(255, 215, 90), 1.0f));
                if (r.nextInt(3) == 0) w.spawnParticle(Particle.WAX_ON, at, 1, 0.1, 0.1, 0.1, 0);
            } else {
                // Ring (Ophaniel) und alles andere: helles Licht
                w.spawnParticle(Particle.END_ROD, at, 1, 0.02, 0.04, 0.02, 0.005);
                if (r.nextInt(3) == 0) w.spawnParticle(Particle.DUST, at, 1, 0, 0, 0, 0, new Particle.DustOptions(org.bukkit.Color.fromRGB(255, 240, 170), 1.0f));
            }
        }
        // alle ~2 s ein heller Funke, der die Truhe aus der Entfernung verraet
        if (this.sparkleTick % 8 == Math.floorMod(box.getUniqueId().hashCode(), 8)) {
            w.spawnParticle(Particle.ELECTRIC_SPARK, c.clone().add(0, h * 0.3, 0), 6, hw * 0.6, h * 0.3, hw * 0.6, 0.02);
        }
    }

    /** Beim Abschalten: offene Inventare speichern und schliessen. */
    public void saveAll() {
        stopSparkles();
        for (Holder h : this.open.values()) {
            Entity e = Bukkit.getEntity(h.box);
            if (e instanceof Interaction box && h.inv != null) save(box, h.inv);
            if (h.inv != null) h.inv.close();
        }
        this.open.clear();
    }
}
