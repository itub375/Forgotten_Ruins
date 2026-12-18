package de.patrick.forgottenruins.codex;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Codex (Phase 6.1, CO1): jeder Spieler bekommt beim ersten Betreten genau ein Buch.
 * <ul>
 *   <li>Nur der Besitzer kann es oeffnen. Andere Spieler und Mobs koennen es nicht aufheben; landet es trotzdem in
 *       fremden Haenden (z. B. aus einer Truhe genommen), kehrt es zum Besitzer zurueck.</li>
 *   <li>Frei ablegbar (Boden, Truhe, Rahmen). Liegend brennt es nicht, verschwindet nicht und schwimmt auf Lava.</li>
 *   <li>Faellt es in Lava oder aus der Welt, kehrt es ins Inventar des Besitzers zurueck (offline: beim naechsten
 *       Betreten).</li>
 *   <li>Beim Tod bleibt es erhalten: Es faellt nicht, sondern ist nach dem Wiederbeleben wieder im Inventar.</li>
 *   <li>Je Besitzer gilt nur eine Kennung. Alte oder kopierte Exemplare zerfallen.</li>
 * </ul>
 * Der Inhalt steht in {@link CodexStore}, nicht im Item.
 */
public final class CodexManager implements Listener {

    private static final TextColor GOLD = TextColor.color(0xC9A227);

    private final JavaPlugin plugin;
    private final CodexStore store;
    private final CodexBook book;
    /** liegende Buecher, die auf Lava und Leere geprueft werden */
    private final Set<UUID> drops = new HashSet<>();
    private int ticks;
    /** CO2/CO3 (0.44) */
    private PageItems pages;
    private CodexLoot loot;
    private CodexTasks tasks;

    public CodexManager(JavaPlugin plugin, CodexStore store, CodexBook book) {
        this.plugin = plugin;
        this.store = store;
        this.book = book;
    }

    public CodexBook book() {
        return this.book;
    }

    public CodexStore store() {
        return this.store;
    }

    public void setParts(PageItems pages, CodexLoot loot, CodexTasks tasks) {
        this.pages = pages;
        this.loot = loot;
        this.tasks = tasks;
    }

    public PageItems pages() {
        return this.pages;
    }

    public CodexLoot loot() {
        return this.loot;
    }

    public CodexTasks tasks() {
        return this.tasks;
    }

    public void start() {
        this.store.load();
        for (World w : Bukkit.getWorlds()) {
            for (Item i : w.getEntitiesByClass(Item.class)) if (this.book.isCodex(i.getItemStack())) adoptDrop(i);
        }
        for (Player p : Bukkit.getOnlinePlayers()) onJoinLater(p);            // /reload: wer schon da ist
    }

    public void shutdown() {
        this.store.save();
    }

    /** Jeden Tick aus dem Plugin-Takt. */
    public void tick() {
        this.ticks++;
        if (this.ticks % 5 == 0) checkDrops();
        if (this.ticks % 20 == 0) scanPlayers();
        if (this.ticks % 200 == 0) this.store.saveIfDirty();
        if (this.loot != null) this.loot.tick();
        if (this.tasks != null) this.tasks.tick();
    }

    // =====================================================================
    // Ausgeben und Zurueckgeben
    // =====================================================================

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        onJoinLater(event.getPlayer());
    }

    private void onJoinLater(Player p) {
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            if (!p.isOnline() || this.store.failOpen()) return;          // codex.json kaputt: lieber nichts ausgeben
            this.store.rename(p.getUniqueId(), p.getName());
            CodexStore.Entry e = this.store.get(p.getUniqueId());
            // TP1b (0.77): kein Codex mehr beim ersten Betreten – es gibt ihn nur noch bei den Anhaengern
            if (e == null) return;
            if (e.pending && !p.isDead()) giveBack(p);
            Advancements.grant(p, "codex/root");                          // CO2: Reiter „Codex“
        }, 40L);                                                            // nach Ressourcenpaket und Begruessung
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.store.saveIfDirty();
    }

    /** Neues Buch (neue Kennung) ins Inventar. Ein bisheriges Exemplar zerfaellt, sobald es auftaucht. */
    public ItemStack giveNew(Player p, boolean firstTime) {
        CodexStore.Entry e = this.store.issue(p.getUniqueId(), p.getName());
        ItemStack s = this.book.create(p.getUniqueId(), p.getName(), e.id, e.skin);
        put(p, s);
        this.store.save();
        if (firstTime) {
            p.sendMessage(Component.translatable("message.forgotten_ruins.codex.received").color(GOLD));
            p.playSound(p.getLocation(), "minecraft:item.book.page_turn", SoundCategory.PLAYERS, 1.0f, 0.8f);
            p.playSound(p.getLocation(), "minecraft:block.enchantment_table.use", SoundCategory.PLAYERS, 0.6f, 0.7f);
        }
        this.plugin.getLogger().info("Codex an " + p.getName() + " ausgegeben" + (firstTime ? " (erstes Betreten)." : "."));
        return s;
    }

    /** Wartendes Buch (Tod, Lava, Leere, offline) mit derselben Kennung zurueck ins Inventar. */
    private void giveBack(Player p) {
        CodexStore.Entry e = this.store.get(p.getUniqueId());
        if (e == null || !e.pending || e.id == null) return;
        if (!p.isOnline() || p.isDead()) return;
        this.store.setPending(p.getUniqueId(), false);
        put(p, this.book.create(p.getUniqueId(), p.getName(), e.id, e.skin));
        this.store.saveIfDirty();
        returnedEffect(p);
    }

    private void put(Player p, ItemStack s) {
        if (!p.getInventory().addItem(s).isEmpty()) {
            Item i = p.getWorld().dropItem(p.getLocation(), s);
            i.setPickupDelay(0);
            adoptDrop(i);
        }
    }

    private void returnedEffect(Player p) {
        p.sendActionBar(Component.translatable("message.forgotten_ruins.codex.returned").color(GOLD));
        p.playSound(p.getLocation(), "minecraft:item.book.page_turn", SoundCategory.PLAYERS, 1.0f, 1.2f);
        p.getWorld().spawnParticle(Particle.ENCHANT, p.getLocation().add(0, 1.2, 0), 30, 0.4, 0.6, 0.4, 0.6);
    }

    /**
     * Buch zum Besitzer zurueckschicken (dieselbe Kennung). Ist er online und lebt, sofort ins Inventar, sonst beim
     * naechsten Betreten bzw. Wiederbeleben.
     */
    private void sendHome(UUID owner) {
        CodexStore.Entry e = this.store.get(owner);
        if (e == null) return;
        this.store.setPending(owner, true);
        Player p = Bukkit.getPlayer(owner);
        if (p != null) giveBack(p);
        this.store.saveIfDirty();
    }

    // =====================================================================
    // TP1b (0.77): Buchstand und Einband
    // =====================================================================

    /** Hat der Spieler einen Codex (egal wo er gerade ist)? */
    public boolean hasCodex(UUID player) {
        CodexStore.Entry e = this.store.get(player);
        return e != null && e.id != null;
    }

    /** Erster Codex fuer einen Spieler ohne Codex (gekauft beim Anhaenger). */
    public void giveFirst(Player p) {
        giveNew(p, true);
        Advancements.grant(p, "codex/root");
    }

    /** Neues Exemplar mit der gueltigen Kennung (Buch vom Buchstand nehmen). Null ohne Codex. */
    public ItemStack bookFor(UUID owner) {
        CodexStore.Entry e = this.store.get(owner);
        if (e == null || e.id == null) return null;
        return this.book.create(owner, e.name == null ? "?" : e.name, e.id, e.skin);
    }

    /** Buch, das nirgends mehr liegt (z. B. Buchstand weg), zum Besitzer zurueckschicken. */
    public void returnHome(UUID owner) {
        sendHome(owner);
    }

    public String ownerName(UUID owner) {
        return nameOf(owner);
    }

    /** Einband auftragen: im Speicher und an allen eigenen Exemplaren im Inventar. False, wenn er ihn schon hat. */
    public boolean applySkin(Player p, String skin) {
        CodexStore.Entry e = this.store.get(p.getUniqueId());
        if (e == null || e.id == null || java.util.Objects.equals(e.skin, skin)) return false;
        e.skin = skin;
        this.store.markDirty();
        this.store.saveIfDirty();
        for (ItemStack s : p.getInventory().getContents()) {
            if (this.book.isCodex(s) && p.getUniqueId().equals(this.book.ownerOf(s))) {
                s.setData(io.papermc.paper.datacomponent.DataComponentTypes.ITEM_MODEL, CodexBook.model(skin));
            }
        }
        return true;
    }

    // =====================================================================
    // Oeffnen
    // =====================================================================

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        Action a = event.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack stack = event.getItem();
        if (this.pages != null && this.pages.isPage(stack)) {
            usePage(event, stack);
            return;
        }
        if (!this.book.isCodex(stack)) return;
        Player p = event.getPlayer();
        // Truhen, Tueren usw. gehen vor, ausser beim Schleichen (wie bei Vanilla-Items ohne Wirkung)
        Block b = event.getClickedBlock();
        if (a == Action.RIGHT_CLICK_BLOCK && b != null && b.getType().isInteractable() && !p.isSneaking()) return;
        // Beide Haende: nur einmal oeffnen
        if (event.getHand() == EquipmentSlot.OFF_HAND && this.book.isCodex(p.getInventory().getItemInMainHand())) return;
        event.setCancelled(true);
        open(p, stack);
    }

    private void open(Player p, ItemStack stack) {
        UUID owner = this.book.ownerOf(stack);
        if (owner == null || !this.store.isGenuine(owner, this.book.idOf(stack))) {
            stack.setAmount(0);
            crumbleMessage(p);
            return;
        }
        if (!owner.equals(p.getUniqueId())) {
            p.sendActionBar(Component.translatable("message.forgotten_ruins.codex.sealed").color(NamedTextColor.GRAY));
            p.playSound(p.getLocation(), "minecraft:block.chiseled_bookshelf.pickup", SoundCategory.PLAYERS, 0.8f, 0.6f);
            return;
        }
        CodexStore.Entry entry = this.store.get(owner);
        p.openBook(this.book.content(p.getName(), entry, taskPages(p, entry)));
        p.playSound(p.getLocation(), "minecraft:item.book.page_turn", SoundCategory.PLAYERS, 1.0f, 1.0f);
    }

    /** Fuer /fr codex view: den Codex eines Spielers ansehen (zum Pruefen). */
    public boolean openFor(Player viewer, UUID owner) {
        CodexStore.Entry e = this.store.get(owner);
        if (e == null) return false;
        viewer.openBook(this.book.content(e.name == null ? "?" : e.name, e, taskPages(Bukkit.getPlayer(owner), e)));
        return true;
    }

    private List<net.kyori.adventure.text.Component> taskPages(Player owner, CodexStore.Entry e) {
        if (this.tasks == null || owner == null) return null;
        this.tasks.evaluate(owner, e, true);
        return this.tasks.pages(owner, e);
    }

    // =====================================================================
    // Seiten eintragen (CO2)
    // =====================================================================

    /** Rechtsklick mit einer Seite: ins eigene Buch, die Seite wird verbraucht. Kennt man sie schon, bleibt sie. */
    private void usePage(PlayerInteractEvent event, ItemStack stack) {
        Player p = event.getPlayer();
        Block b = event.getClickedBlock();
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && b != null && b.getType().isInteractable() && !p.isSneaking()) return;
        if (event.getHand() == EquipmentSlot.OFF_HAND && this.pages.isPage(p.getInventory().getItemInMainHand())) return;
        event.setCancelled(true);
        CodexPages.Page page = this.pages.pageOf(stack);
        if (page == null) return;
        if (this.store.failOpen()) return;
        if (this.store.get(p.getUniqueId()) == null) {                  // TP1b (0.77): erst einen Codex kaufen
            p.sendActionBar(Component.text("Du hast noch keinen Codex. Kreuzritter und Satanisten verkaufen ihn.", NamedTextColor.GRAY));
            return;
        }
        if (!addPage(p, page, true)) {
            p.sendActionBar(Component.translatable("message.forgotten_ruins.codex.page_known", page.title().get()).color(NamedTextColor.GRAY));
            return;
        }
        stack.setAmount(stack.getAmount() - 1);
    }

    /**
     * Seite eintragen: Klang, Fortschritt fuer das Thema, beim ersten Eintrag eines Kapitels dessen Fortschritt,
     * bei allen 55 der fuer den vollstaendigen Codex. False, wenn sie schon drin war.
     */
    public boolean addPage(Player p, CodexPages.Page page, boolean effects) {
        if (!this.store.addPage(p.getUniqueId(), page.id())) return false;
        this.store.saveIfDirty();
        Advancements.grant(p, "codex/root");
        Advancements.grant(p, "codex/chapter" + page.chapter().number());
        Advancements.grant(p, "codex/page/" + page.id());
        CodexStore.Entry e = this.store.get(p.getUniqueId());
        if (e != null && e.pages.size() >= CodexPages.total()) Advancements.grant(p, "codex/complete");
        if (effects) {
            p.sendActionBar(Component.translatable("message.forgotten_ruins.codex.page_added", page.title().get()).color(GOLD));
            p.playSound(p.getLocation(), "minecraft:item.book.page_turn", SoundCategory.PLAYERS, 1.0f, 1.0f);
            p.playSound(p.getLocation(), "minecraft:block.enchantment_table.use", SoundCategory.PLAYERS, 0.5f, 1.3f);
            p.getWorld().spawnParticle(Particle.ENCHANT, p.getLocation().add(0, 1.2, 0), 30, 0.4, 0.6, 0.4, 0.6);
        }
        return true;
    }

    /**
     * 0.44.1: alle Seiten einer Fundregel eintragen (Ophaniels bzw. Satans Belohnungen). Eine Meldung fuer alle
     * neuen Seiten zusammen; die Fortschritte je Seite kommen wie beim Rechtsklick.
     */
    public int addGate(Player p, CodexPages.Gate gate) {
        if (this.store.failOpen()) return 0;
        if (this.store.get(p.getUniqueId()) == null) return 0;             // TP1b (0.77): ohne Codex keine Seiten
        int added = 0;
        for (CodexPages.Page page : CodexPages.ALL) if (page.gate() == gate && addPage(p, page, false)) added++;
        if (added > 0) {
            p.sendActionBar(Component.translatable("message.forgotten_ruins.codex.pages_added", "%s neue Seiten im Codex",
                    Component.text(added)).color(GOLD));
            p.playSound(p.getLocation(), "minecraft:item.book.page_turn", SoundCategory.PLAYERS, 1.0f, 1.0f);
            p.playSound(p.getLocation(), "minecraft:block.enchantment_table.use", SoundCategory.PLAYERS, 0.5f, 1.3f);
            p.getWorld().spawnParticle(Particle.ENCHANT, p.getLocation().add(0, 1.2, 0), 40, 0.4, 0.6, 0.4, 0.6);
        }
        return added;
    }

    // =====================================================================
    // Tod
    // =====================================================================

    /**
     * Der Codex faellt beim Tod nicht: Er verschwindet aus Inventar und Beute und ist nach dem Wiederbeleben wieder
     * da. Das gilt auch beim Absturz aus dem Himmel (dessen Handler leert die Beute erst danach). Traegt jemand ein
     * fremdes Buch, kehrt es zu dessen Besitzer zurueck.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        Player p = event.getPlayer();
        Inventory inv = p.getInventory();
        Set<UUID> owners = new HashSet<>();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!this.book.isCodex(s)) continue;
            UUID owner = this.book.ownerOf(s);
            String id = this.book.idOf(s);
            inv.setItem(i, null);
            if (owner != null && this.store.isGenuine(owner, id)) owners.add(owner);
        }
        ItemStack cursor = p.getItemOnCursor();
        if (this.book.isCodex(cursor)) {
            UUID owner = this.book.ownerOf(cursor);
            if (owner != null && this.store.isGenuine(owner, this.book.idOf(cursor))) owners.add(owner);
            p.setItemOnCursor(null);
        }
        event.getDrops().removeIf(this.book::isCodex);
        event.getItemsToKeep().removeIf(this.book::isCodex);
        for (UUID owner : owners) {
            if (owner.equals(p.getUniqueId())) this.store.setPending(owner, true);
            else sendHome(owner);
        }
        this.store.saveIfDirty();
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player p = event.getPlayer();
        Bukkit.getScheduler().runTask(this.plugin, () -> giveBack(p));
    }

    // =====================================================================
    // Liegende Buecher
    // =====================================================================

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent event) {
        Item i = event.getEntity();
        if (!this.book.isCodex(i.getItemStack())) return;
        if (!genuine(i.getItemStack())) {
            Bukkit.getScheduler().runTask(this.plugin, () -> crumble(i));
            return;
        }
        adoptDrop(i);
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity e : event.getEntities()) {
            if (!(e instanceof Item i) || !this.book.isCodex(i.getItemStack())) continue;
            if (!genuine(i.getItemStack())) {
                Bukkit.getScheduler().runTask(this.plugin, () -> crumble(i));
                continue;
            }
            adoptDrop(i);
        }
    }

    private void adoptDrop(Item i) {
        i.setInvulnerable(true);
        i.setUnlimitedLifetime(true);
        this.drops.add(i.getUniqueId());
    }

    /** Nur der Besitzer hebt sein Buch auf; Mobs (Fuechse, Hilfsgeister, Zombies) nie. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        ItemStack s = event.getItem().getItemStack();
        if (!this.book.isCodex(s)) return;
        if (!genuine(s)) {
            event.setCancelled(true);
            crumble(event.getItem());
            return;
        }
        if (!(event.getEntity() instanceof Player p) || !p.getUniqueId().equals(this.book.ownerOf(s))) {
            event.setCancelled(true);
            return;
        }
        this.drops.remove(event.getItem().getUniqueId());
    }

    /** Lava oder Leere: zurueck zum Besitzer. */
    private void checkDrops() {
        if (this.drops.isEmpty()) return;
        for (Iterator<UUID> it = this.drops.iterator(); it.hasNext(); ) {
            Entity e = Bukkit.getEntity(it.next());
            if (!(e instanceof Item i) || !i.isValid()) {
                it.remove();
                continue;
            }
            boolean lost = i.getY() < i.getWorld().getMinHeight() || i.isInLava()
                    || i.getLocation().getBlock().getType() == Material.LAVA;
            if (!lost) continue;
            ItemStack s = i.getItemStack();
            UUID owner = this.book.ownerOf(s);
            boolean real = genuine(s);
            Location at = i.getLocation();
            i.remove();
            it.remove();
            if (at.getY() >= at.getWorld().getMinHeight()) {
                at.getWorld().spawnParticle(Particle.ENCHANT, at.clone().add(0, 0.5, 0), 25, 0.2, 0.4, 0.2, 0.8);
                at.getWorld().playSound(at, "minecraft:item.book.page_turn", SoundCategory.BLOCKS, 0.8f, 0.6f);
            }
            if (real && owner != null) {
                this.plugin.getLogger().info("Codex von " + nameOf(owner) + " aus " + (i.isInLava() ? "Lava" : "der Leere")
                        + " zurückgeholt (" + where(at) + ").");
                sendHome(owner);
            }
        }
    }

    // =====================================================================
    // Inventare: Faelschungen, Kopien, fremde Haende
    // =====================================================================

    /** Einmal je Sekunde: Inventare, Endertruhen und Cursor aller Spieler. */
    private void scanPlayers() {
        Map<String, UUID> seen = new HashMap<>();                          // Kennung -> wer sie schon hat
        Set<UUID> sendHome = new HashSet<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            scan(p, p.getInventory(), seen, sendHome, true);
            scan(p, p.getEnderChest(), seen, sendHome, false);
            ItemStack cursor = p.getItemOnCursor();
            if (this.book.isCodex(cursor)) {
                Verdict v = judge(p, cursor, seen, true);
                if (v != Verdict.KEEP) p.setItemOnCursor(null);
                if (v == Verdict.FAKE) crumbleMessage(p);
                if (v == Verdict.FOREIGN) sendHome.add(this.book.ownerOf(cursor));
            }
        }
        for (UUID owner : sendHome) {
            Player o = Bukkit.getPlayer(owner);
            if (o != null) o.sendActionBar(Component.translatable("message.forgotten_ruins.codex.returned").color(GOLD));
            sendHome(owner);
        }
    }

    private void scan(Player p, Inventory inv, Map<String, UUID> seen, Set<UUID> sendHome, boolean carried) {
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!this.book.isCodex(s)) continue;
            Verdict v = judge(p, s, seen, carried);
            if (v == Verdict.KEEP) continue;
            inv.setItem(i, null);
            if (v == Verdict.FAKE) crumbleMessage(p);
            if (v == Verdict.FOREIGN) {
                sendHome.add(this.book.ownerOf(s));
                p.sendActionBar(Component.translatable("message.forgotten_ruins.codex.left").color(NamedTextColor.GRAY));
            }
        }
    }

    private enum Verdict { KEEP, FAKE, FOREIGN }

    /**
     * Echt und beim Besitzer: behalten. Falsche Kennung oder schon einmal gesehen (Kopie): zerfaellt. Echt, aber bei
     * einem anderen Spieler: kehrt zum Besitzer zurueck. Spieler im Kreativ- oder Zuschauermodus duerfen fremde
     * Buecher halten (zum Pruefen), oeffnen koennen sie sie trotzdem nicht.
     */
    private Verdict judge(Player holder, ItemStack s, Map<String, UUID> seen, boolean carried) {
        if (!genuine(s)) return Verdict.FAKE;
        String id = this.book.idOf(s);
        if (seen.putIfAbsent(id, holder.getUniqueId()) != null) return Verdict.FAKE;
        UUID owner = this.book.ownerOf(s);
        if (holder.getUniqueId().equals(owner)) return Verdict.KEEP;
        if (holder.getGameMode() == GameMode.CREATIVE || holder.getGameMode() == GameMode.SPECTATOR) return Verdict.KEEP;
        return Verdict.FOREIGN;
    }

    /** Behaelter oeffnen: alte und kopierte Buecher zerfallen. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        Inventory top = event.getView().getTopInventory();
        Player viewer = event.getPlayer() instanceof Player p ? p : null;
        for (int i = 0; i < top.getSize(); i++) {
            ItemStack s = top.getItem(i);
            if (!this.book.isCodex(s) || genuine(s)) continue;
            top.setItem(i, null);
            if (viewer != null) crumbleMessage(viewer);
        }
    }

    /** Amboss: nicht umbenennen, nicht kombinieren. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAnvil(PrepareAnvilEvent event) {
        for (ItemStack s : event.getInventory().getContents()) {
            if (this.book.isCodex(s)) {
                event.setResult(null);
                return;
            }
        }
    }

    // =====================================================================
    // Hilfen
    // =====================================================================

    private boolean genuine(ItemStack s) {
        UUID owner = this.book.ownerOf(s);
        return owner != null && this.store.isGenuine(owner, this.book.idOf(s));
    }

    private void crumble(Item i) {
        if (!i.isValid()) return;
        Location l = i.getLocation();
        i.remove();
        this.drops.remove(i.getUniqueId());
        l.getWorld().spawnParticle(Particle.ASH, l, 20, 0.2, 0.2, 0.2, 0);
        l.getWorld().playSound(l, "minecraft:block.sand.break", SoundCategory.BLOCKS, 0.8f, 0.6f);
    }

    private void crumbleMessage(Player p) {
        if (p == null) return;
        p.sendMessage(Component.translatable("message.forgotten_ruins.codex.fake").color(NamedTextColor.GRAY));
        p.playSound(p.getLocation(), "minecraft:block.sand.break", SoundCategory.PLAYERS, 0.8f, 0.6f);
        p.getWorld().spawnParticle(Particle.ASH, p.getLocation().add(0, 1, 0), 20, 0.3, 0.4, 0.3, 0);
    }

    private String nameOf(UUID owner) {
        CodexStore.Entry e = this.store.get(owner);
        return e != null && e.name != null ? e.name : owner.toString();
    }

    private static String where(Location l) {
        return l.getWorld().getName() + " " + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ();
    }

    // =====================================================================
    // Befehle
    // =====================================================================

    /** /fr codex info &lt;spieler&gt; */
    public String describe(UUID player) {
        CodexStore.Entry e = this.store.get(player);
        if (e == null) return "kein Codex (gibt es bei Kreuzrittern und Satanisten)";
        return "Seiten " + e.pages.size() + "/" + CodexBook.TOTAL_PAGES
                + (e.pending ? ", wartet auf Rückgabe" : "")
                + ", Kennung " + (e.id == null ? "–" : e.id.substring(0, 8))
                + (this.store.failOpen() ? " (codex.json nicht lesbar!)" : "");
    }

    /** /fr codex reset &lt;spieler&gt;: Seiten weg, neues Buch, das alte zerfaellt. Die Seiten-Fortschritte gehen mit. */
    public void reset(Player p) {
        CodexStore.Entry e = this.store.get(p.getUniqueId());
        if (e != null) for (String id : e.pages) Advancements.revoke(p, "codex/page/" + id);
        for (int i = 1; i <= CodexPages.CHAPTERS.size(); i++) Advancements.revoke(p, "codex/chapter" + i);
        Advancements.revoke(p, "codex/complete");
        this.store.clearPages(p.getUniqueId());
        giveNew(p, false);
    }

    /**
     * AR7 (0.61): Codex an der Werkbank nachgebaut. Wie {@link #reset}: neue Kennung (das alte Buch zerfaellt,
     * wo es auch liegt), Seiten und Seiten-Erfolge weg. Aufgaben, Merker und Ruinen-Erfolge bleiben.
     */
    public void rebuild(Player p) {
        boolean had = this.store.get(p.getUniqueId()) != null;
        if (had) reset(p);
        else giveNew(p, false);
        this.plugin.getLogger().info("Codex von " + p.getName() + " nachgebaut" + (had ? " (Seiten gelöscht)." : "."));
    }

    /** /fr codex tasks reset &lt;spieler&gt;: Aufgaben, Merker und alle Ruinen-Erfolge zuruecksetzen (zum Testen). */
    public void resetTasks(Player p) {
        this.store.clearTasks(p.getUniqueId());
        for (String path : RUIN_ADVANCEMENTS) Advancements.revoke(p, path);
        this.store.saveIfDirty();
    }

    /** Alle Erfolge im Reiter „Forgotten Ruins“ (fuer das Zuruecksetzen). */
    public static final List<String> RUIN_ADVANCEMENTS;

    static {
        java.util.ArrayList<String> l = new java.util.ArrayList<>(List.of("ruins/find_shrine", "ruins/find_graveyard",
                "ruins/find_church", "ruins/find_monastery", "ruins/find_nether_shrine", "ruins/find_nether_church",
                "ruins/find_nether_monastery", "ruins/kill_michael", "ruins/kill_behemoth", "ruins/kill_ophaniel",
                "ruins/kill_satan", "ruins/angels", "ruins/devils"));
        for (String a : CodexTasks.ANGELS) l.add("ruins/angel/" + a);
        for (String d : CodexTasks.DEVILS) l.add("ruins/devil/" + d);
        RUIN_ADVANCEMENTS = List.copyOf(l);
    }

    /** /fr codex tasks &lt;spieler&gt;: Stand aller Aufgaben als Text. */
    public List<String> taskReport(Player p) {
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        CodexStore.Entry e = this.store.get(p.getUniqueId());
        if (e == null || this.tasks == null) return out;
        this.tasks.evaluate(p, e, false);
        out.add("Erster Fund: Oberwelt " + (e.firstOverworld == null ? "–" : e.firstOverworld)
                + ", Nether " + (e.firstNether == null ? "–" : e.firstNether));
        for (CodexTasks.Task t : CodexTasks.TASKS) {
            boolean v = this.tasks.visible(p, e, t), d = e.tasksDone.contains(t.id());
            out.add((d ? "[x] " : "[ ] ") + t.id() + (v ? "" : " (noch verborgen)") + (e.tasksPaid.contains(t.id()) ? ", " + this.tasks.xpFor(t) + " XP" : ""));
        }
        out.add("Merker: " + String.join(", ", e.flags));
        return out;
    }

    /**
     * /fr codex add &lt;spieler&gt; &lt;seite|kapitelN|all&gt;: Seiten direkt eintragen (zum Testen, bis Schritt 2 sie in
     * die Truhen legt). Gibt die Zahl neu eingetragener Seiten zurueck, -1 bei unbekannter Angabe.
     */
    public int addForTest(Player p, String spec) {
        if (this.store.get(p.getUniqueId()) == null) giveNew(p, false);
        List<CodexPages.Page> pick = new java.util.ArrayList<>();
        String s = spec.toLowerCase(java.util.Locale.ROOT);
        if (s.equals("all")) {
            pick.addAll(CodexPages.ALL);
        } else if (s.startsWith("kapitel")) {
            int n;
            try {
                n = Integer.parseInt(s.substring(7));
            } catch (NumberFormatException e) {
                return -1;
            }
            if (n < 1 || n > CodexPages.CHAPTERS.size()) return -1;
            pick.addAll(CodexPages.of(CodexPages.CHAPTERS.get(n - 1)));
        } else {
            CodexPages.Page page = CodexPages.byId(s);
            if (page == null) return -1;
            pick.add(page);
        }
        int added = 0;
        for (CodexPages.Page page : pick) if (addPage(p, page, false)) added++;
        this.store.saveIfDirty();
        if (added > 0) p.playSound(p.getLocation(), "minecraft:item.book.page_turn", SoundCategory.PLAYERS, 1.0f, 1.0f);
        return added;
    }

    /** Liste fuer /fr codex: Spieler mit Codex. */
    public List<String> overview() {
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName() + ": " + describe(p.getUniqueId()));
        return out;
    }
}
