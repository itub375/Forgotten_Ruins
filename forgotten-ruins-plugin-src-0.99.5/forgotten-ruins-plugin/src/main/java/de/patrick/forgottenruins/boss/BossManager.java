package de.patrick.forgottenruins.boss;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import de.patrick.forgottenruins.dimension.CathedralManager;
import de.patrick.forgottenruins.dimension.DimensionKind;
import de.patrick.forgottenruins.dimension.DimensionManager;
import de.patrick.forgottenruins.gate.GateManager;
import de.patrick.forgottenruins.servant.Servant;
import de.patrick.forgottenruins.servant.ServantManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Phase 6.4: Bosskaempfe in beiden Kathedralen. Haelt je Dimension einen {@link BossFight}, speichert, welche Bosse
 * besiegt sind ({@code bosses.json}), und verbindet Kampf, Diener, Kathedrale (Arenatore) und Tor in der Oberwelt.
 */
public final class BossManager implements Listener {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final JavaPlugin plugin;
    private final DimensionManager dims;
    private final CathedralManager cathedrals;
    private final GateManager gates;
    private final ServantManager servants;
    private final BossConfig config;
    private final Map<DimensionKind, BossFight> fights = new EnumMap<>(DimensionKind.class);
    private final Path file;
    /** heaven / hell -> besiegt */
    private Map<String, Boolean> defeated = new HashMap<>();
    private BiConsumer<DimensionKind, Inventory> rewardFiller;
    /** Markiert den Koerper eines Bosses (heaven / hell), damit Reste nach einem Absturz entfernt werden koennen. */
    final org.bukkit.NamespacedKey keyBoss;

    public BossManager(JavaPlugin plugin, DimensionManager dims, CathedralManager cathedrals, GateManager gates,
                       ServantManager servants) {
        this.plugin = plugin;
        this.dims = dims;
        this.cathedrals = cathedrals;
        this.gates = gates;
        this.servants = servants;
        this.config = new BossConfig(de.patrick.forgottenruins.BalanceFile.root());
        this.file = plugin.getDataFolder().toPath().resolve("bosses.json");
        for (DimensionKind k : DimensionKind.values()) this.fights.put(k, new BossFight(this, k));
        // 0.52.2: Arena-Teufel ohne Ziel laufen in der Arena umher (nicht an den Rand)
        this.servants.arenaWander = l -> {
            for (BossFight f : this.fights.values()) {
                org.bukkit.Location c = f.center();
                if (c != null && c.getWorld() == l.getWorld()) return f.wanderSpot();
            }
            return null;
        };
        this.keyBoss = new org.bukkit.NamespacedKey(plugin, "arena_boss");
        this.remnants = new BossRemnants(plugin);
    }

    /** TP-A (0.67): Ueberreste der Bosse als Beutetruhen (Ophaniels Ring, spaeter Keule, Schwert, Axt). */
    private final BossRemnants remnants;

    public BossRemnants remnants() {
        return this.remnants;
    }

    /** Beim Start: gespeicherten Stand laden, ein noch geschlossenes Arenator (Absturz mitten im Kampf) oeffnen. */
    public void start() {
        load();
        this.plugin.getServer().getPluginManager().registerEvents(this.remnants, this.plugin);
        this.remnants.startSparkles();   // Paket B (0.80): Funkeln an den Ueberresten
        this.plugin.getServer().getPluginManager().registerEvents(new PlayerScaling(this.plugin, this), this.plugin);
        // H5: Kathedralentore bleiben offen, sobald der Boss besiegt ist.
        this.cathedrals.setConquered(this::isDefeated);
        for (DimensionKind k : DimensionKind.values()) {
            // Sieg vor 0.13: Tore oeffnen; sonst bleibt der gespeicherte Zustand
            if (isDefeated(k) && this.cathedrals.doorsClosed(k)) this.cathedrals.setDoors(k, false, false);
        }
        for (DimensionKind k : DimensionKind.values()) {
            CathedralManager.State st = this.cathedrals.state(k);
            if (st != null && st.gateClosed) this.cathedrals.setGate(k, false);
        }
    }

    // =====================================================================
    // Zugriff fuer BossFight
    // =====================================================================

    JavaPlugin plugin() { return this.plugin; }
    DimensionManager dims() { return this.dims; }
    CathedralManager cathedrals() { return this.cathedrals; }
    GateManager gates() { return this.gates; }
    ServantManager servants() { return this.servants; }
    BossConfig config() { return this.config; }

    /** /fr reload: neue Werte aus balance.yml (laufende Bosse uebernehmen sie beim naechsten Erscheinen). */
    public void reloadConfig() {
        this.config.load(de.patrick.forgottenruins.BalanceFile.root());
    }

    /** Laeuft in dieser Dimension gerade ein Kampf (auch ein Testkampf)? */
    public boolean fightActive(DimensionKind kind) {
        BossFight f = this.fights.get(kind);
        return f != null && (f.isTest() || f.state() != BossFight.State.IDLE);
    }

    public BossFight fight(DimensionKind kind) {
        return this.fights.get(kind);
    }

    public boolean isDefeated(DimensionKind kind) {
        return Boolean.TRUE.equals(this.defeated.get(kind.id()));
    }

    /** Sieg speichern bzw. zuruecknehmen (/fr boss unlock). */
    public void setDefeated(DimensionKind kind, boolean value) {
        this.defeated.put(kind.id(), value);
        save();
    }

    /**
     * Phase 6.7 haengt hier die Belohnungen ein (Statue, Schwingen bzw. Schwert, Auge bzw. Herz).
     * Bis dahin liegt nur ein Zettel in der Truhe.
     */
    /** CO3 (0.44): Boss besiegt (kein Testkampf); Spieler in Reichweite der Bossleiste. */
    public java.util.function.BiConsumer<DimensionKind, List<org.bukkit.entity.Player>> onWin;

    public void setRewardFiller(BiConsumer<DimensionKind, Inventory> filler) {
        this.rewardFiller = filler;
    }

    void fillRewards(DimensionKind kind, Inventory inv) {
        if (this.rewardFiller != null) {
            this.rewardFiller.accept(kind, inv);
            return;
        }
        ItemStack note = ItemStack.of(Material.PAPER);
        note.editMeta(m -> {
            m.displayName(Component.text("Die Belohnungen folgen", NamedTextColor.GOLD));
            m.lore(List.of(Component.text("Schwingen, Auge, Schwert, Herz und Boss-Statuen", NamedTextColor.GRAY),
                    Component.text("kommen mit Phase 6.7.", NamedTextColor.GRAY)));
        });
        inv.addItem(note);
    }

    // =====================================================================
    // Tick und Ereignisse
    // =====================================================================

    public void tick() {
        for (BossFight f : this.fights.values()) f.tick();
    }

    /** Paket B (0.80): fuer die Mehrspieler-Skalierung. */
    BossFight fightOfEntity(Entity e) {
        return fightOf(e);
    }

    private BossFight fightOf(Entity e) {
        for (BossFight f : this.fights.values()) {
            ArenaBoss b = f.boss();
            if (b != null && b.body().getUniqueId().equals(e.getUniqueId())) return f;
        }
        return null;
    }

    /** Treffer bis zur Grenze einer Phase: der Boss verschwindet dort, die Welle beginnt. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        BossFight f = fightOf(event.getEntity());
        if (f == null) return;
        // 0.63.3: Ophaniel (alle Gestalten) nimmt nur Schaden von Spielern – nicht von Schuss-Engeln, Chor, Wellen-Engeln,
        // Heuschrecken oder seinen eigenen Angriffen
        if (f.kind() == de.patrick.forgottenruins.dimension.DimensionKind.HEAVEN && !fromPlayer(event)) {
            event.setCancelled(true);
            return;
        }
        // Ophaniel im Schutzwirbel: Geschosse prallen ab
        if (f.boss() instanceof OphanielBoss o && o.shielded() && event instanceof org.bukkit.event.entity.EntityDamageByEntityEvent ev
                && ev.getDamager() instanceof org.bukkit.entity.Projectile proj) {
            event.setCancelled(true);
            proj.setVelocity(proj.getVelocity().multiply(-0.6));
            o.onDeflect(proj.getLocation());
            return;
        }
        if (f.boss() instanceof SatanGiant || f.boss() instanceof OphanielForm) {   // SH15 (0.52), AR13: immun gegen Feuer, Lava, Fall
            switch (event.getCause().name()) {
                case "FIRE", "FIRE_TICK", "LAVA", "HOT_FLOOR", "CAMPFIRE", "FALL", "SUFFOCATION", "DROWNING" -> {
                    event.setCancelled(true);
                    event.getEntity().setFireTicks(0);
                    return;
                }
                default -> { }
            }
        }
        PlayerScaling.scaleHit(event, f.kind() == de.patrick.forgottenruins.dimension.DimensionKind.HELL ? "satan" : "ophaniel");   // 0.99.2
        if (f.boss() instanceof SatanGiant g) {                       // TP8 (0.68): Satans Tod statt Sofortsieg
            if (g.dying()) {
                event.setCancelled(true);
                return;
            }
            if (g.onHit(event.getFinalDamage())) {                    // Paket A (0.78): Phasengrenze / Lava-Heilung
                event.setCancelled(true);
                return;
            }
            if (SatanDeath.enabled() && event.getFinalDamage() >= g.body().getHealth() && f.startDeath()) {
                event.setCancelled(true);
                return;
            }
        }
        if (f.boss() instanceof OphanielBoss o) {                     // TP9 (0.67): Todesablauf statt Sofortsieg
            if (o.dying()) {
                event.setCancelled(true);
                return;
            }
            if (f.phase() >= 3 && OphanielBoss.deathEnabled() && event.getFinalDamage() >= o.body().getHealth() && f.startDeath()) {
                event.setCancelled(true);
                return;
            }
        }
        if (f.kind() == de.patrick.forgottenruins.dimension.DimensionKind.HEAVEN) f.rallyAngels(causingPlayer(event));   // 0.65
        if (f.onBossDamage(event.getFinalDamage())) event.setCancelled(true);
        else if (f.boss() instanceof OphanielBoss o) o.onHurt(event.getFinalDamage());   // B1: nach 5 Herzen weg
    }

    /** 0.65: Spieler hinter dem Schaden (direkt, Geschoss, gezaehmtes Tier), sonst null. */
    private static Player causingPlayer(EntityDamageEvent event) {
        org.bukkit.entity.Entity causing = event.getDamageSource().getCausingEntity();
        if (causing == null && event instanceof org.bukkit.event.entity.EntityDamageByEntityEvent ev) {
            causing = ev.getDamager();
            if (causing instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof org.bukkit.entity.Entity sh) causing = sh;
        }
        if (causing instanceof Player p) return p;
        if (causing instanceof org.bukkit.entity.Tameable t && t.getOwner() instanceof Player p) return p;
        return null;
    }

    /** Stammt der Schaden von einem Spieler (direkt, Geschoss, gezaehmtes Tier) oder von einer Wirkung, die nur Spieler setzen? */
    private static boolean fromPlayer(EntityDamageEvent event) {
        org.bukkit.entity.Entity causing = event.getDamageSource().getCausingEntity();
        if (causing == null && event instanceof org.bukkit.event.entity.EntityDamageByEntityEvent ev) {
            causing = ev.getDamager();
            if (causing instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof org.bukkit.entity.Entity sh) causing = sh;
        }
        if (causing != null) {
            if (causing instanceof Player) return true;
            return causing instanceof org.bukkit.entity.Tameable t && t.getOwner() instanceof Player;
        }
        return switch (event.getCause().name()) {
            case "POISON", "WITHER", "MAGIC", "KILL", "VOID" -> true;   // Gift/Verdorrung setzen nur Spieler (Traenke anderer sind gesperrt)
            default -> false;
        };
    }

    /** SH14 (0.52): Satans TNT und Feuerbaelle machen nur Schaden, zerstoeren aber keine Bloecke. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onExplode(org.bukkit.event.entity.EntityExplodeEvent event) {
        String tag = event.getEntity().getPersistentDataContainer().get(this.keyBoss, org.bukkit.persistence.PersistentDataType.STRING);
        if (SatanThrone.TAG_THROWN.equals(tag)) event.blockList().clear();
    }

    /** Ein Boss-Koerper sucht sich nie selbst ein Ziel und brennt nicht. */
    @EventHandler(ignoreCancelled = true)
    public void onTarget(org.bukkit.event.entity.EntityTargetEvent event) {
        if (fightOf(event.getEntity()) != null) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onCombust(org.bukkit.event.entity.EntityCombustEvent event) {
        if (fightOf(event.getEntity()) != null) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTransform(org.bukkit.event.entity.EntityTransformEvent event) {
        if (fightOf(event.getEntity()) != null) event.setCancelled(true);
    }

    /** Tod eines Bosses: keine Vanilla-Beute, Erfahrung nach config, Sieg. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(org.bukkit.event.entity.EntityDeathEvent event) {
        BossFight f = fightOf(event.getEntity());
        if (f == null) return;
        event.getDrops().clear();
        event.setDroppedExp(event.getEntity().getKiller() != null ? this.config.side(f.kind()).experience() : 0);
        f.win(event.getEntity().getLocation());
    }

    /** Ophaniel ist immun gegen Wurftraenke (und verweilende Traenke). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSplash(org.bukkit.event.entity.PotionSplashEvent event) {
        boolean byPlayer = event.getPotion().getShooter() instanceof Player;
        for (BossFight f : this.fights.values()) {
            if (f.boss() instanceof OphanielBoss o && event.getAffectedEntities().contains(o.body())) event.setIntensity(o.body(), 0);
            else if (!byPlayer && f.boss() instanceof OphanielForm o && event.getAffectedEntities().contains(o.body())) {
                event.setIntensity(o.body(), 0);                          // 0.63.3: Traenke der Engel treffen Ophaniel nicht
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCloud(org.bukkit.event.entity.AreaEffectCloudApplyEvent event) {
        boolean byPlayer = event.getEntity().getSource() instanceof Player;
        for (BossFight f : this.fights.values()) {
            if (f.boss() instanceof OphanielBoss o) event.getAffectedEntities().remove(o.body());
            else if (!byPlayer && f.boss() instanceof OphanielForm o) event.getAffectedEntities().remove(o.body());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPotionEffect(org.bukkit.event.entity.EntityPotionEffectEvent event) {
        BossFight f = fightOf(event.getEntity());
        if (f == null || !(f.boss() instanceof OphanielBoss)) return;
        String cause = event.getCause().name();
        if (cause.equals("POTION_SPLASH") || cause.equals("AREA_EFFECT_CLOUD")) event.setCancelled(true);
    }

    /** Uebrig gebliebene Boss-Koerper (z. B. nach einem Absturz des Servers) entfernen. */
    @EventHandler
    public void onEntitiesLoad(org.bukkit.event.world.EntitiesLoadEvent event) {
        for (Entity e : event.getEntities()) {
            if (e.getPersistentDataContainer().has(this.keyBoss, org.bukkit.persistence.PersistentDataType.STRING) && fightOf(e) == null) {
                this.plugin.getServer().getScheduler().runTask(this.plugin, e::remove);
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        for (BossFight f : this.fights.values()) f.forgetViewer(event.getPlayer().getUniqueId());
    }

    public void shutdown() {
        this.remnants.saveAll();
        for (BossFight f : this.fights.values()) f.shutdown();
        save();
    }

    // =====================================================================
    // Speichern
    // =====================================================================

    private void load() {
        if (!Files.exists(this.file)) return;
        try (Reader r = Files.newBufferedReader(this.file, StandardCharsets.UTF_8)) {
            Map<String, Boolean> m = GSON.fromJson(r, new TypeToken<Map<String, Boolean>>() {}.getType());
            if (m != null) this.defeated = new HashMap<>(m);
        } catch (IOException | RuntimeException e) {
            this.plugin.getLogger().warning("bosses.json konnte nicht gelesen werden: " + e.getMessage());
        }
    }

    private void save() {
        try {
            Files.createDirectories(this.file.getParent());
            Path tmp = this.file.resolveSibling("bosses.json.tmp");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(this.defeated, w);
            }
            Files.move(tmp, this.file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            this.plugin.getLogger().warning("bosses.json konnte nicht gespeichert werden: " + e.getMessage());
        }
    }
}
