package de.patrick.forgottenruins.codex;

import de.patrick.forgottenruins.Balance;
import de.patrick.forgottenruins.site.Realm;
import de.patrick.forgottenruins.site.Site;
import de.patrick.forgottenruins.site.SiteManager;
import de.patrick.forgottenruins.site.SiteType;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Lectern;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerTakeLecternBookEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Wo Codex-Seiten liegen (CO2 und KO6, 0.44).
 * <ul>
 *   <li><b>Truhen:</b> Chance je Truhe, Mindest- und Hoechstzahl je Ort und Nachfuellen stehen unter
 *       {@code loot.places} (0.99.6), solange der Ort sein Maximum noch nicht erreicht hat.</li>
 *   <li><b>Scriptorium:</b> Im Kloster liegen die Seiten nicht in den Truhen, sondern auf 1–3 der 14 Pulte im
 *       Schreibsaal. Belegt werden sie, sobald zum ersten Mal ein Spieler in die Naehe kommt (und nach jedem
 *       Nachfuellen wieder). Welche Seite es wird, entscheidet sich beim Nehmen.</li>
 *   <li><b>Boss-Truhen:</b> Michael legt die Seite zu seinem Schwert dazu, Behemoth die zu seiner Axt. Die Seiten zu
 *       Ophaniels und Satans Belohnungen gibt es seit 0.44.1 nicht als Item, sondern ueber den Sieg-Erfolg bzw.
 *       beim Betreten der Arena nach dem Sieg ({@code CodexTasks.bossPages}).</li>
 * </ul>
 * Fundregeln aus {@link CodexPages.Gate}: Kapitel 1 ueberall, Himmelsseiten nur in der Oberwelt, Hoellenseiten nur
 * im Nether; Kapitel 3/4 bzw. 6/7 erst, wenn irgendwo auf dem Server Michael bzw. Behemoth besiegt ist.
 * Seiten, die der Oeffnende noch nicht hat, kommen haeufiger ({@code codex.pages.unknown-weight}); die Seite selbst
 * gehoert trotzdem niemandem.
 */
public final class CodexLoot implements Listener {

    private final SiteManager sites;
    private final PageItems pages;
    private final CodexStore store;
    private final Balance balance;
    private int ticks;

    public CodexLoot(SiteManager sites, PageItems pages, CodexStore store, Balance balance) {
        this.sites = sites;
        this.pages = pages;
        this.store = store;
        this.balance = balance;
    }

    // =====================================================================
    // Fundregeln
    // =====================================================================

    /** Michael (Oberwelt) bzw. Behemoth (Nether) irgendwo besiegt? Beide stehen in {@code michaelDefeated} ihres Klosters. */
    public boolean miniBossDefeated(Realm realm) {
        for (Site s : this.sites.sites()) {
            if (s.type == SiteType.MONASTERY && s.data.michaelDefeated && s.realm() == realm) return true;
        }
        return false;
    }

    /** Seiten, die an diesem Ort liegen koennen. */
    public List<CodexPages.Page> pool(Site site) {
        Realm realm = site == null ? Realm.OVERWORLD : site.realm();
        SiteType type = site == null ? null : site.type;
        boolean after = miniBossDefeated(realm);
        List<CodexPages.Page> out = new ArrayList<>();
        for (CodexPages.Page p : CodexPages.ALL) if (allowed(p.gate(), realm, type, after)) out.add(p);
        return out;
    }

    private static boolean allowed(CodexPages.Gate g, Realm realm, SiteType type, boolean after) {
        boolean ow = realm == Realm.OVERWORLD, ne = realm == Realm.NETHER;
        return switch (g) {
            case EVERYWHERE -> true;
            case OVERWORLD -> ow;
            case MONASTERY -> ow && type == SiteType.MONASTERY;
            case AFTER_MICHAEL -> ow && after;
            case NETHER -> ne;
            case NETHER_MONASTERY -> ne && type == SiteType.MONASTERY;
            case AFTER_BEHEMOTH -> ne && after;
            default -> false;                                            // Boss-Truhen
        };
    }

    /** Zufaellige Seite aus dem Vorrat; was {@code who} noch fehlt, wiegt mehr. */
    public CodexPages.Page pick(List<CodexPages.Page> pool, UUID who) {
        if (pool.isEmpty()) return null;
        CodexStore.Entry e = who == null ? null : this.store.get(who);
        double heavy = this.balance.codexUnknownWeight, sum = 0;
        double[] w = new double[pool.size()];
        for (int i = 0; i < w.length; i++) {
            w[i] = e != null && !e.pages.contains(pool.get(i).id()) ? heavy : 1.0;
            sum += w[i];
        }
        double r = ThreadLocalRandom.current().nextDouble(sum);
        for (int i = 0; i < w.length; i++) {
            r -= w[i];
            if (r < 0) return pool.get(i);
        }
        return pool.get(pool.size() - 1);
    }

    // =====================================================================
    // Truhen
    // =====================================================================

    /**
     * Aus {@code RuinLoot}: beim ersten Oeffnen einer Truhe nach dem Nachfuellen. 0.99.6: Chance, Mindest- und Hoechstzahl
     * je Ort ({@code loot.places.<ort>.page-*}). Wird es mit den noch geschlossenen Truhen knapp, liegt sicher eine Seite
     * darin: Wer alle Truhen oeffnet, findet mindestens {@code pages-min}.
     */
    public void onChest(LootGenerateEvent event, Site site) {
        if (site == null) return;
        String path = site.lootPath();
        int have = site.data.codexPages;
        int min = de.patrick.forgottenruins.BalanceFile.i(path + ".pages-min", 0);
        int max = Math.max(min, de.patrick.forgottenruins.BalanceFile.i(path + ".pages-max", 1));
        // Mit Mindestzahl wird die Anzahl des Ortes einmal zwischen min und max gewuerfelt (sonst waere es fast immer max)
        if (min > 0 && site.data.pageTarget == 0) site.data.pageTarget = min + ThreadLocalRandom.current().nextInt(max - min + 1);
        if (have >= (min > 0 ? Math.min(max, site.data.pageTarget) : max)) return;
        int missing = min - have;
        boolean force = missing > 0 && site.lootChestCount() - site.data.lootChests < missing;
        if (!force && ThreadLocalRandom.current().nextDouble()
                >= de.patrick.forgottenruins.BalanceFile.d(path + ".page-chance", 0.5)) return;
        UUID who = event.getEntity() instanceof Player p ? p.getUniqueId() : null;
        CodexPages.Page page = pick(pool(site), who);
        if (page == null) return;
        event.getLoot().add(this.pages.create(page));
        site.data.codexPages++;
        this.sites.markDirty();
    }

    /** Boss-Truhe: alle Seiten mit dieser Fundregel. */
    public void bossChest(CodexPages.Gate gate, Inventory inv) {
        for (CodexPages.Page p : CodexPages.ALL) if (p.gate() == gate) inv.addItem(this.pages.create(p));
    }

    // =====================================================================
    // Scriptorium (KO6)
    // =====================================================================

    /** Jeden Tick aus dem Codex-Takt. */
    public void tick() {
        if (++this.ticks % 40 != 0) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getGameMode() == GameMode.SPECTATOR) continue;
            Site s = this.sites.nearest(p.getLocation(), SiteType.MONASTERY, 96);
            if (s != null && !s.data.scriptoriumStocked) stock(s);
        }
    }

    /** Pulte neu belegen: alte Platzhalter weg, dann {@code min..max} zufaellige Pulte mit einem Buch. */
    public int stock(Site site) {
        World w = site.world();
        if (w == null) return 0;
        List<Block> all = site.lecterns(w);
        List<Block> free = new ArrayList<>();
        for (Block b : all) {
            if (!(b.getState(false) instanceof Lectern l)) continue;
            ItemStack in = l.getInventory().getItem(0);
            if (this.pages.isLecternBook(in)) l.getInventory().setItem(0, null);
            if (l.getInventory().getItem(0) == null || l.getInventory().getItem(0).isEmpty()) free.add(b);
        }
        Collections.shuffle(free);
        int min = this.balance.codexScriptoriumMin, max = this.balance.codexScriptoriumMax;
        int n = Math.min(free.size(), min + ThreadLocalRandom.current().nextInt(max - min + 1));
        for (int i = 0; i < n; i++) {
            if (free.get(i).getState(false) instanceof Lectern l) l.getInventory().setItem(0, this.pages.lecternBook());
        }
        site.data.scriptoriumStocked = true;
        this.sites.markDirty();
        return n;
    }

    /** Rechtsklick auf ein belegtes Pult: Die Seite wird gewuerfelt und kommt ins Inventar. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onLectern(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND) return;
        Block b = event.getClickedBlock();
        if (b == null || b.getType() != Material.LECTERN || !(b.getState(false) instanceof Lectern l)) return;
        if (!this.pages.isLecternBook(l.getInventory().getItem(0))) return;
        event.setCancelled(true);
        Player p = event.getPlayer();
        if (p.getGameMode() == GameMode.SPECTATOR) return;
        ItemStack page = pageFor(b.getLocation(), p.getUniqueId());
        l.getInventory().setItem(0, null);
        if (page == null) return;
        if (!p.getInventory().addItem(page).isEmpty()) p.getWorld().dropItemNaturally(p.getLocation(), page);
        Location at = b.getLocation().add(0.5, 1.0, 0.5);
        p.playSound(at, "minecraft:item.book.page_turn", SoundCategory.BLOCKS, 1.0f, 0.9f);
        p.getWorld().spawnParticle(Particle.ENCHANT, at, 20, 0.3, 0.3, 0.3, 0.5);
    }

    /** Das Pult-Buch laesst sich nie als Buch nehmen. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTake(PlayerTakeLecternBookEvent event) {
        if (this.pages.isLecternBook(event.getBook())) event.setCancelled(true);
    }

    /** Pult abgebaut oder gesprengt: statt des Buchs faellt eine echte Seite. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(ItemSpawnEvent event) {
        Item i = event.getEntity();
        if (!this.pages.isLecternBook(i.getItemStack())) return;
        ItemStack page = pageFor(i.getLocation(), null);
        if (page == null) event.setCancelled(true);
        else i.setItemStack(page);
    }

    private ItemStack pageFor(Location at, UUID who) {
        Site s = this.sites.nearest(at, SiteType.MONASTERY, 160);
        CodexPages.Page page = pick(pool(s), who);
        return page == null ? null : this.pages.create(page);
    }
}
