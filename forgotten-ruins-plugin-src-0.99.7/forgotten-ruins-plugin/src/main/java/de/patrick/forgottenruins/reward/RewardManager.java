package de.patrick.forgottenruins.reward;

import de.patrick.forgottenruins.boss.BossManager;
import de.patrick.forgottenruins.dimension.DimensionKind;
import de.patrick.forgottenruins.dimension.DimensionManager;
import de.patrick.forgottenruins.item.CustomItems;
import de.patrick.forgottenruins.statue.StatueManager;
import de.patrick.forgottenruins.statue.StatueModels;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.entity.ElderGuardian;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Warden;
import org.bukkit.entity.Wither;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Phase 6.7: die Belohnungen der Bosse.
 * <ul>
 *   <li>fuellt die Belohnungstruhe (Haken {@link BossManager#setRewardFiller}), jede Belohnung gibt es nur einmal</li>
 *   <li>Wirkung: Auge (Leuchtball), Schwert (Feuer, Feuerschweif), Herz (Mobs fliehen, Statuen-Haken), Schwingen
 *       (bleiben beim Tod, Aufwind im Himmel), Statuen (siehe {@link BossStatues})</li>
 *   <li>Schutz vor Verlust: liegen gelassene Belohnungen brennen nicht, verschwinden nicht und kehren aus dem Nichts
 *       in die Belohnungstruhe zurueck; beim Absturz aus dem Himmel ebenso</li>
 *   <li>Schutz vor Vervielfaeltigung: Faelschungen, alte Exemplare und Kopien zerfallen, sobald das Plugin sie sieht</li>
 * </ul>
 */
public final class RewardManager implements Listener {

    private static final TextColor GOLD = TextColor.color(0xFFD86E);

    private final JavaPlugin plugin;
    private final DimensionManager dims;
    private final BossManager bosses;
    private final StatueManager statues;
    private final RewardConfig cfg;
    private final RewardItems items;
    private final RewardRegistry registry;
    private final RewardEffects effects;
    private final BossStatues bossStatues;
    private final RewardRing ring;
    /** TP6 (0.86): Helm mit Schaedel des Satans (Lava-Heilung, Lava-Schwimmen). */
    private final SkullHelmet skull;
    private final NamespacedKey keyPendingWings;
    /** liegen gelassene Belohnungen (Item-Wesen), jeden Tick auf Absturz ins Nichts geprueft */
    private final Set<UUID> drops = new HashSet<>();
    private final Map<UUID, Long> eyeReady = new HashMap<>(), swordReady = new HashMap<>(), waveReady = new HashMap<>();
    private int age;

    public RewardManager(JavaPlugin plugin, CustomItems customItems, StatueManager statues, DimensionManager dims, BossManager bosses) {
        this.plugin = plugin;
        this.dims = dims;
        this.bosses = bosses;
        this.statues = statues;
        this.cfg = new RewardConfig(de.patrick.forgottenruins.BalanceFile.root());
        this.items = new RewardItems(customItems, this.cfg);
        this.registry = new RewardRegistry(plugin);
        this.effects = new RewardEffects(this);
        this.bossStatues = new BossStatues(this);
        this.ring = new RewardRing(this);
        this.skull = new SkullHelmet(this);
        this.keyPendingWings = new NamespacedKey(plugin, "pending_wings");
    }

    /** Beim Start: Stand laden und sich in Bosskampf, Himmel und Statuen einhaengen. */
    public void start() {
        this.registry.load();
        this.bosses.setRewardFiller(this::fill);
        // BL7: Die Schwingen sind ein Skin; der Aufwind im Himmel und das Behalten beim Tod entfallen.
        hookStatues();
        this.plugin.getServer().getPluginManager().registerEvents(this.bossStatues, this.plugin);
        this.plugin.getServer().getPluginManager().registerEvents(this.ring, this.plugin);
        this.plugin.getServer().getPluginManager().registerEvents(this.skull, this.plugin);
        this.bossStatues.adoptLoaded();
        for (World w : Bukkit.getWorlds()) {
            for (Item i : w.getEntitiesByClass(Item.class)) if (this.items.typeOf(i.getItemStack()) != null) protect(i);
        }
        Bukkit.getScheduler().runTaskLater(this.plugin, () -> guard("Nachlieferung", this::deliverLateRewards), 100L);
    }

    /** Herz, Auge und Statue des Satans in die Statuen einhaengen (beim Start und nach /fr reload). */
    private void hookStatues() {
        this.statues.setHeartBearer(this::holdsHeart, this.cfg.heartAngelCountdownFactor);
        this.statues.setEyeBearer(this::holdsEye, this.cfg.eyeDevilCountdownFactor);
        this.statues.setRepeller(this::dreadAt, this.cfg.satanFleeRadius);   // SH31: auch um Teufelstrophaeen
        this.statues.setRepelRadiusOf(this::dreadRadius);
    }

    /**
     * BL6: Belohnungen, die es beim Sieg ueber den Boss noch nicht gab (der Schaedel des Satans). Ist der Boss schon
     * besiegt (die anderen Belohnungen seiner Seite sind vergeben), kommt die neue in seine Belohnungstruhe.
     */
    private void deliverLateRewards() {
        for (RewardType t : RewardType.values()) {
            if (this.registry.issued(t) || this.registry.revoked(t)) continue;
            boolean bossBeaten = false;
            for (RewardType o : RewardType.values()) if (o != t && o.side() == t.side() && this.registry.issued(o)) bossBeaten = true;
            if (!bossBeaten) continue;
            String id = this.registry.issue(t);
            returnHome(t, id, null);
            this.plugin.getLogger().info(t.displayName() + " neu im Boss-Loot: in die Belohnungstruhe gelegt.");
        }
    }

    // =====================================================================
    // Zugriff fuer die Teilsysteme
    // =====================================================================

    JavaPlugin plugin() { return this.plugin; }
    RewardConfig config() { return this.cfg; }

    /** /fr reload: neue Werte aus balance.yml. */
    public void reloadConfig() {
        this.cfg.load(de.patrick.forgottenruins.BalanceFile.root());
        hookStatues();
        this.bossStatues.refreshAll();                                     // BL3: Groesse kann sich geaendert haben
    }
    public RewardItems items() { return this.items; }
    public RewardRegistry registry() { return this.registry; }
    StatueModels statueModels() { return this.statues.models(); }
    boolean itemFlip() { return this.statues.itemFlip; }

    double ophanielDiameter() {
        return de.patrick.forgottenruins.BalanceFile.d("bosses.ophaniel.ring-diameter", 5.2);
    }

    // =====================================================================
    // Tick
    // =====================================================================

    /** Jeder Teil einzeln abgesichert, damit ein Fehler in einem die anderen nicht anhaelt. */
    public void tick() {
        this.age++;
        guard("Wirkungen", this.effects::tick);
        guard("Boss-Statuen", this.bossStatues::tick);
        guard("Ring", this.ring::tick);
        guard("Schädel", this.skull::tick);
        guard("Keule", this::clubTick);
        guard("liegende Belohnungen", this::checkDrops);
        if (this.age % 5 == 0) guard("Herz", this::heartTick);
        if (this.age % 5 == 2) guard("Frieden", this::peaceTick);
        if (this.age % 20 == 9) guard("Satans Zonen", this::refreshSatanZones);
        if (this.age % 5 == 4) guard("Schrecken", this::dreadTick);
        if (this.age % 2 == 0) guard("Schwingen", this::wingsTick);
        if (this.age % 20 == 5) guard("Prüfung", this::scanPlayers);
        if (this.age % 100 == 0) guard("Speichern", this.registry::saveIfDirty);
    }

    private final Set<String> reported = new HashSet<>();

    private void guard(String what, Runnable r) {
        try {
            r.run();
        } catch (RuntimeException e) {
            if (this.reported.add(what)) this.plugin.getLogger().log(java.util.logging.Level.WARNING, "Belohnungen, " + what + ": " + e, e);
        }
    }

    public void shutdown() {
        this.clubCracks.restoreAll();
        this.slams.clear();
        this.slamHands.clear();
        this.effects.clear();
        this.ring.clear();
        this.skull.clear();
        this.registry.saveIfDirty();
    }

    // =====================================================================
    // Belohnungstruhe
    // =====================================================================

    /** CO2 (0.44): legt die Codex-Seiten zu den Belohnungen (Ophaniel bzw. Satan). */
    private java.util.function.BiConsumer<DimensionKind, Inventory> extra;

    public void setExtra(java.util.function.BiConsumer<DimensionKind, Inventory> extra) {
        this.extra = extra;
    }

    /** Truhe am Todesort des Bosses fuellen: alles, was von dieser Seite noch nie vergeben wurde. */
    private void fill(DimensionKind side, Inventory inv) {
        Location chest = inv.getLocation();
        this.registry.setHome(side, chest);
        int added = 0;
        for (RewardType t : RewardType.values()) {
            if (t.side() != side || this.registry.issued(t)) continue;
            String id = this.registry.issue(t);
            inv.addItem(this.items.create(t, id));
            if (chest != null) this.registry.seen(t, RewardRegistry.blockHolder(chest), "Belohnungstruhe (" + side.displayName() + ")");
            added++;
        }
        if (added == 0) {
            ItemStack note = ItemStack.of(Material.PAPER);
            note.editMeta(m -> {
                m.itemName(Component.translatable("item.forgotten_ruins.reward_note"));
                m.lore(List.of(Component.translatable("lore.forgotten_ruins.reward_note").color(NamedTextColor.GRAY)));
            });
            inv.addItem(note);
        }
        if (this.extra != null) this.extra.accept(side, inv);
        this.registry.saveIfDirty();
    }

    // =====================================================================
    // Benutzen: Auge und Schwert (Rechtsklick)
    // =====================================================================

    @SuppressWarnings("deprecation")    // isInteractable reicht hier: Truhen, Tueren, Knoepfe normal benutzen
    // =====================================================================
    // I4: Feuer des Schweifs breitet sich nicht aus, verbrennt nichts und verletzt den Traeger nicht
    // =====================================================================

    @EventHandler(ignoreCancelled = true)
    public void onFireSpread(org.bukkit.event.block.BlockSpreadEvent event) {
        if (this.effects.trailFireOwner(event.getSource()) != null) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFireBurn(org.bukkit.event.block.BlockBurnEvent event) {
        if (event.getIgnitingBlock() != null && this.effects.trailFireOwner(event.getIgnitingBlock()) != null) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFireIgnite(org.bukkit.event.block.BlockIgniteEvent event) {
        if (event.getCause() == org.bukkit.event.block.BlockIgniteEvent.IgniteCause.SPREAD && event.getIgnitingBlock() != null
                && this.effects.trailFireOwner(event.getIgnitingBlock()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onOwnFire(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player p)) return;
        EntityDamageEvent.DamageCause c = event.getCause();
        if (c != EntityDamageEvent.DamageCause.FIRE && c != EntityDamageEvent.DamageCause.FIRE_TICK) return;
        Block feet = p.getLocation().getBlock();
        java.util.UUID owner = this.effects.trailFireOwner(feet);
        if (owner == null) owner = this.effects.trailFireOwner(feet.getRelative(0, 1, 0));
        if (c == EntityDamageEvent.DamageCause.FIRE_TICK && owner == null && this.ownFireUntil.getOrDefault(p.getUniqueId(), 0L) > p.getWorld().getGameTime()) {
            owner = p.getUniqueId();
        }
        if (owner == null || !owner.equals(p.getUniqueId())) return;
        event.setCancelled(true);
        p.setFireTicks(0);
        this.ownFireUntil.put(p.getUniqueId(), p.getWorld().getGameTime() + 20);
    }

    /** Wer gerade durch das eigene Schweif-Feuer gelaufen ist (Nachbrennen ebenfalls harmlos). */
    private final java.util.Map<java.util.UUID, Long> ownFireUntil = new java.util.HashMap<>();

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        Action a = event.getAction();
        ItemStack stack = event.getItem();
        RewardType type = this.items.typeOf(stack);
        if (type != RewardType.EYE && type != RewardType.SWORD) return;
        Player p = event.getPlayer();
        if (type == RewardType.EYE && (a == Action.LEFT_CLICK_AIR || a == Action.LEFT_CLICK_BLOCK)) {
            if (event.getHand() != EquipmentSlot.HAND) return;
            event.setCancelled(true);                                      // BL4: Linksklick ist der Leuchtball, kein Abbauen
            shootBall(p, stack);
            return;
        }
        if (type == RewardType.SWORD && (a == Action.LEFT_CLICK_AIR || a == Action.LEFT_CLICK_BLOCK)) {
            if (event.getHand() == EquipmentSlot.HAND) clubSwing(p, stack);   // 0.58.2: Hauptangriff = Magma-Riss
            return;
        }
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        if (a == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null
                && event.getClickedBlock().getType().isInteractable() && !p.isSneaking()) return;
        event.setUseItemInHand(Event.Result.DENY);
        if (!checkGenuine(p, stack)) return;
        long now = System.currentTimeMillis();
        if (type == RewardType.EYE) {                                      // BL4: Rechtsklick ist die heilige Druckwelle
            if (this.waveReady.getOrDefault(p.getUniqueId(), 0L) > now) return;
            int cd = this.cfg.waveCooldownTicks;
            this.waveReady.put(p.getUniqueId(), now + cd * 50L);
            p.setCooldown(RewardItems.EYE_GROUP, cd);
            this.effects.holyWave(p);
            p.swingHand(event.getHand() == null ? EquipmentSlot.HAND : event.getHand());
            return;
        }
        if (this.swordReady.getOrDefault(p.getUniqueId(), 0L) > now) return;
        int cd = this.cfg.swordCooldownTicks;
        this.swordReady.put(p.getUniqueId(), now + cd * 50L);
        p.setCooldown(RewardItems.SWORD_GROUP, cd);
        startSlam(p, event.getHand() == null ? EquipmentSlot.HAND : event.getHand());   // 0.58.2: Sprung und Keulenschlag
    }

    /**
     * BL4: Leuchtball. Die Abklingzeit ist die Ladeanzeige des Angriffs (das Schwert-Symbol unter dem Fadenkreuz):
     * Nur wenn sie voll ist, fliegt ein Ball. Jeder Linksklick setzt sie zurueck, wie es auch das Spiel bei jedem
     * Schwung tut, so laufen Anzeige und Server gleich.
     */
    private void shootBall(Player p, ItemStack stack) {
        if (!checkGenuine(p, stack)) return;
        if (!this.items.eyeAttributesCurrent(stack)) this.items.eyeAttributes(stack);
        boolean charged = p.getAttackCooldown() >= 0.9f;
        p.resetCooldown();
        if (!charged) return;
        this.effects.shootEye(p);
    }

    /** BL4: Linksklick auf ein Wesen mit dem Auge: statt eines Schlags der Leuchtball. Aufgestellte Statuen sammelt er weiter ein. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEyeAttack(io.papermc.paper.event.player.PrePlayerAttackEntityEvent event) {
        if (event.getAttacked() instanceof org.bukkit.entity.Interaction) return;
        Player p = event.getPlayer();
        ItemStack stack = p.getInventory().getItemInMainHand();
        if (!this.items.is(stack, RewardType.EYE)) return;
        event.setCancelled(true);
        shootBall(p, stack);
    }

    // =====================================================================
    // Keule des Satans (0.58.2): Magma-Riss und Sprungschlag
    // =====================================================================

    private final ClubCracks clubCracks = new ClubCracks(this::clubCrackOpened);
    private final Map<UUID, Long> clubMainReady = new HashMap<>();
    /** Spieler im Sprung: Tick des Absprungs. */
    private final Map<UUID, Integer> slams = new HashMap<>();
    /** Mit welcher Hand geschlagen wird (0.58.4: der Armschwung kommt erst beim Aufkommen). */
    private final Map<UUID, EquipmentSlot> slamHands = new HashMap<>();

    /** Linksklick auch auf ein Wesen: der Hieb trifft normal, dazu der Riss. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClubAttack(io.papermc.paper.event.player.PrePlayerAttackEntityEvent event) {
        if (event.getAttacked() instanceof org.bukkit.entity.Interaction) return;
        ItemStack stack = event.getPlayer().getInventory().getItemInMainHand();
        if (this.items.is(stack, RewardType.SWORD)) clubSwing(event.getPlayer(), stack);
    }

    /** Hauptangriff: nur mit voll geladenem Schlag (Anzeige unter dem Fadenkreuz) und nach eigener kurzer Abklingzeit. */
    private void clubSwing(Player p, ItemStack stack) {
        if (p.getAttackCooldown() < 0.9f) return;
        long now = System.currentTimeMillis();
        if (this.clubMainReady.getOrDefault(p.getUniqueId(), 0L) > now) return;
        if (!this.registry.isGenuine(RewardType.SWORD, this.items.idOf(stack))) return;
        this.clubMainReady.put(p.getUniqueId(), now + this.cfg.clubMainCooldownTicks * 50L);
        Vector dir = p.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() < 1.0E-4) dir = new Vector(0, 0, 1);
        dir.normalize();
        Location start = p.getLocation().add(dir.clone().multiply(1.2));
        this.clubCracks.line(p, start, dir, this.cfg.trailLength, 0);
        World w = p.getWorld();
        w.playSound(p.getLocation(), "minecraft:entity.blaze.shoot", SoundCategory.PLAYERS, 0.8f, 0.6f);
        w.playSound(p.getLocation(), "minecraft:block.basalt.break", SoundCategory.PLAYERS, 1.0f, 0.5f);
    }

    /** Rechtsklick: hoch springen, beim Aufkommen schlaegt die Keule auf den Boden. */
    private void startSlam(Player p, EquipmentSlot hand) {
        this.slamHands.put(p.getUniqueId(), hand);
        Vector v = p.getLocation().getDirection().setY(0);
        if (v.lengthSquared() > 1.0E-4) v.normalize().multiply(0.35);
        p.setVelocity(v.setY(this.cfg.slamJump));
        p.setFallDistance(0);
        this.slams.put(p.getUniqueId(), this.age);
        p.getWorld().playSound(p.getLocation(), "minecraft:entity.ravager.roar", SoundCategory.PLAYERS, 0.6f, 1.3f);
        p.getWorld().spawnParticle(Particle.FLAME, p.getLocation().add(0, 0.2, 0), 12, 0.4, 0.1, 0.4, 0.03);
    }

    /** Jeden Tick: Risse und Spieler im Sprung. */
    private void clubTick() {
        this.clubCracks.tick(this.cfg.clubCrackTicks);
        if (this.slams.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, Integer>> it = this.slams.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Integer> e = it.next();
            Player p = Bukkit.getPlayer(e.getKey());
            int airborne = this.age - e.getValue();
            if (p == null || !p.isOnline() || p.isDead()) {
                it.remove();
                this.slamHands.remove(e.getKey());
                continue;
            }
            p.setFallDistance(0);                                          // kein Fallschaden durch den eigenen Sprung
            @SuppressWarnings("deprecation") boolean ground = p.isOnGround();
            boolean wet = p.isInWater() || p.isInLava();
            if (airborne > 60 || wet || airborne >= 5 && ground) {
                it.remove();
                if (!wet) slam(p);
                this.slamHands.remove(e.getKey());
            }
        }
    }

    private void slam(Player p) {
        p.swingHand(this.slamHands.getOrDefault(p.getUniqueId(), EquipmentSlot.HAND));   // Schlag erst am Boden
        Location at = p.getLocation();
        World w = at.getWorld();
        Vector fwd = at.getDirection().setY(0);
        if (fwd.lengthSquared() < 1.0E-4) fwd = new Vector(0, 0, 1);
        fwd.normalize();
        this.clubCracks.star(p, at, fwd, this.cfg.slamRays, this.cfg.slamLength, this.cfg.slamCrater);
        w.playSound(at, "minecraft:entity.generic.explode", SoundCategory.PLAYERS, 0.8f, 0.6f);
        w.playSound(at, "minecraft:block.anvil.land", SoundCategory.PLAYERS, 0.7f, 0.5f);
        w.spawnParticle(Particle.EXPLOSION, at.clone().add(0, 0.3, 0), 2, 0.6, 0.1, 0.6, 0);
        w.spawnParticle(Particle.LAVA, at.clone().add(0, 0.3, 0), 12, 1.2, 0.1, 1.2, 0);
        Block below = at.clone().add(0, -0.5, 0).getBlock();
        if (below.getType().isSolid()) {
            w.spawnParticle(Particle.BLOCK, at.clone().add(0, 0.2, 0), 40, 1.5, 0.1, 1.5, 0.1, below.getBlockData());
        }
        double r = this.cfg.slamRadius;
        if (r <= 0) return;
        org.bukkit.damage.DamageSource src = org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.PLAYER_ATTACK)
                .withCausingEntity(p).withDirectEntity(p).withDamageLocation(at).build();
        for (LivingEntity e : w.getNearbyLivingEntities(at, r, 2.0, r)) {
            if (!clubHittable(e, p) || e.getLocation().distanceSquared(at) > r * r) continue;
            this.pairDamageDone = true;                                    // schon verstaerkt, nicht noch einmal
            try {
                e.damage(this.cfg.slamDamage * clubFactor(p), src);
            } finally {
                this.pairDamageDone = false;
            }
            Vector away = e.getLocation().toVector().subtract(at.toVector()).setY(0);
            if (away.lengthSquared() < 1.0E-4) away = fwd.clone();
            e.setVelocity(away.normalize().multiply(this.cfg.slamKnockback).setY(0.45));
            e.setFireTicks(Math.max(e.getFireTicks(), this.cfg.swordBurnTicks));
        }
    }

    /** Wen Riss und Schlag treffen: keine Spieler, keine Ruestungsstaender, nichts Eigenes. */
    private static boolean clubHittable(LivingEntity e, Player owner) {
        if (!e.isValid() || e.isDead() || e instanceof Player || e instanceof org.bukkit.entity.ArmorStand) return false;
        if (e instanceof Tameable t && t.isTamed() && t.getOwner() != null && t.getOwner().getUniqueId().equals(owner.getUniqueId())) return false;
        return !e.getPassengers().contains(owner) && !owner.getPassengers().contains(e);
    }

    /** Ein Block reisst auf: wer darauf steht, nimmt Schaden und brennt. */
    private void clubCrackOpened(Location top, UUID owner) {
        Player p = Bukkit.getPlayer(owner);
        if (p == null) return;
        org.bukkit.damage.DamageSource src = org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.HOT_FLOOR)
                .withCausingEntity(p).withDamageLocation(top).build();
        for (LivingEntity e : top.getWorld().getNearbyLivingEntities(top, 0.8, 1.2, 0.8)) {
            if (!clubHittable(e, p)) continue;
            e.damage(this.cfg.trailDamage * clubFactor(p), src);
            e.setFireTicks(Math.max(e.getFireTicks(), 60));
        }
    }

    /** Der Traeger verbrennt sich nicht an den eigenen Rissen. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onOwnMagma(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.HOT_FLOOR || !(event.getEntity() instanceof Player p)) return;
        Block b = p.getLocation().add(0, -0.2, 0).getBlock();
        if (this.clubCracks.ownedBy(b, p.getUniqueId())) event.setCancelled(true);
    }

    /** Keule des Satans: jeder Hieb setzt das Ziel in Brand. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSwordHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player p) || !(event.getEntity() instanceof LivingEntity target)) return;
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (!this.items.is(p.getInventory().getItemInMainHand(), RewardType.SWORD)) return;
        target.setFireTicks(Math.max(target.getFireTicks(), this.cfg.swordBurnTicks));
        target.getWorld().spawnParticle(Particle.FLAME, target.getLocation().add(0, target.getHeight() * 0.6, 0), 12,
                0.25, 0.3, 0.25, 0.03);
        target.getWorld().playSound(target.getLocation(), "minecraft:item.firecharge.use", SoundCategory.PLAYERS, 0.5f, 1.3f);
    }

    // =====================================================================
    // Herz des Satans
    // =====================================================================

    /** Haelt der Spieler das (echte) Herz in einer Hand? */
    public boolean holdsHeart(Player p) {
        for (ItemStack s : new ItemStack[] {p.getInventory().getItemInMainHand(), p.getInventory().getItemInOffHand()}) {
            if (this.items.is(s, RewardType.HEART) && this.registry.isGenuine(RewardType.HEART, this.items.idOf(s))) return true;
        }
        return false;
    }

    /** BL5: Haelt der Spieler das (echte) Auge des Ophanim in einer Hand? */
    public boolean holdsEye(Player p) {
        for (ItemStack s : new ItemStack[] {p.getInventory().getItemInMainHand(), p.getInventory().getItemInOffHand()}) {
            if (this.items.is(s, RewardType.EYE) && this.registry.isGenuine(RewardType.EYE, this.items.idOf(s))) return true;
        }
        return false;
    }

    /** Bosse, Statuen, Diener und eigene Tiere haben keine Angst. Der Warden flieht seit SH32 ab Level 150. */
    private boolean fearless(Entity e, Player bearer) {
        if (e instanceof Wither || e instanceof EnderDragon || e instanceof ElderGuardian) return true;
        String ns = this.keyPendingWings.getNamespace();                      // Namensraum des Plugins
        for (NamespacedKey k : e.getPersistentDataContainer().getKeys()) {
            if (k.getNamespace().equals(ns)) return true;                      // Statuen, Diener, Boss-Koerper
        }
        if (e instanceof Tameable t && t.isTamed() && t.getOwner() != null && t.getOwner().getUniqueId().equals(bearer.getUniqueId())) return true;
        return e.getPassengers().contains(bearer) || bearer.getVehicle() == e || (e instanceof Mob m && m.isLeashed());
    }

    /** SH32: ab welchem Erfahrungslevel diese Mobart vor dem Herz flieht. */
    public int heartLevelFor(org.bukkit.entity.EntityType type, boolean hostile) {
        Integer l = this.cfg.heartLevels.get(type);
        if (l != null) return l;
        return hostile ? this.cfg.heartDefaultHostileLevel : this.cfg.heartDefaultPeacefulLevel;
    }

    /** SH32: Flieht dieser Mob vor dem Traeger? Nur wenn der Traeger das Level dafuer hat. */
    private boolean scaredByHeart(Mob m, Player bearer) {
        if (fearless(m, bearer)) return false;
        int need = heartLevelFor(m.getType(), m instanceof org.bukkit.entity.Enemy);
        if (need > 0 && satanPair(bearer)) need = (int) Math.round(need * this.cfg.pairHeartLevelFactor);   // 0.90: Keule + Herz
        return bearer.getLevel() >= need;
    }

    /** Alle Mobs in der Naehe fliehen vor dem Traeger (SH32: nur die, fuer die sein Level reicht). */
    private void heartTick() {
        double r = this.cfg.heartFleeRadius;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!holdsHeart(p) || p.isDead()) continue;
            Location pl = p.getLocation();
            for (Mob m : p.getWorld().getNearbyEntitiesByType(Mob.class, pl, r)) {
                if (!scaredByHeart(m, p)) continue;
                if (m.getTarget() != null && m.getTarget().getUniqueId().equals(p.getUniqueId())) m.setTarget(null);
                Vector away = m.getLocation().toVector().subtract(pl.toVector()).setY(0);
                if (away.lengthSquared() < 0.01) away = new Vector(Math.random() - 0.5, 0, Math.random() - 0.5);
                Location dest = m.getLocation().add(away.normalize().multiply(r * 0.8));
                m.getPathfinder().moveTo(dest, 1.35);
            }
            if (this.age % 40 == 0) {
                p.getWorld().spawnParticle(Particle.SMOKE, pl.clone().add(0, 1.0, 0), 6, 0.3, 0.4, 0.3, 0.01);
                p.getWorld().spawnParticle(Particle.FLAME, pl.clone().add(0, 1.0, 0), 1, 0.3, 0.4, 0.3, 0.005);
            }
        }
    }

    /** Wer das Herz traegt, wird von Mobs in der Naehe nicht angegriffen. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (!(event.getTarget() instanceof Player p) || !(event.getEntity() instanceof Mob m)) return;
        if (!holdsHeart(p) || !scaredByHeart(m, p)) return;
        event.setCancelled(true);
    }

    /**
     * Sicherheitsnetz: Hat ein Mob den Traeger schon im Visier (vor dem Wechsel in die Hand, Mobs mit Gehirn wie
     * Piglins), verpufft sein Angriff trotzdem. Das gilt auch fuer Pfeile und Feuerbaelle von Mobs und Creeper.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMobHitsBearer(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player p)) return;
        Entity attacker = event.getDamager();
        if (attacker instanceof org.bukkit.entity.Projectile proj && proj.getShooter() instanceof Entity shooter) attacker = shooter;
        if (!(attacker instanceof Mob m) || !holdsHeart(p) || !scaredByHeart(m, p)) return;
        event.setCancelled(true);
        if (m.getTarget() != null && m.getTarget().getUniqueId().equals(p.getUniqueId())) m.setTarget(null);
    }

    // =====================================================================
    // BL1: Statue des Ophaniel - Frieden im Umkreis
    // =====================================================================

    /** Liegt der Ort im Frieden einer aufgestellten Statue des Ophaniel? */
    private boolean inPeace(Location l) {
        return this.bossStatues.zoneAt(RewardType.OPHANIEL_STATUE, l, this.cfg.ophanielPeaceRadius) != null;
    }

    /** Bosse, Wesen des Plugins (Statuen, Diener) und gezaehmte Tiere bleiben, wie sie sind. */
    private boolean unpeaceable(Entity e) {
        if (e instanceof Wither || e instanceof EnderDragon || e instanceof Warden || e instanceof ElderGuardian) return true;
        String ns = this.keyPendingWings.getNamespace();
        for (NamespacedKey k : e.getPersistentDataContainer().getKeys()) if (k.getNamespace().equals(ns)) return true;
        return e instanceof Tameable t && t.isTamed();
    }

    /** Im Frieden nimmt kein Mob ein Ziel ins Visier: weder wenn er selbst darin steht noch wenn sein Ziel darin steht. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPeaceTarget(EntityTargetLivingEntityEvent event) {
        if (!(event.getEntity() instanceof Mob m) || event.getTarget() == null || unpeaceable(m)) return;
        if (!this.bossStatues.anyStanding(RewardType.OPHANIEL_STATUE)) return;
        if (inPeace(m.getLocation()) || inPeace(event.getTarget().getLocation())) event.setCancelled(true);
    }

    /** Sicherheitsnetz: Angriffe von Mobs (auch Pfeile und Feuerbaelle) verpuffen im Frieden. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPeaceHit(EntityDamageByEntityEvent event) {
        Entity attacker = event.getDamager();
        if (attacker instanceof org.bukkit.entity.Projectile proj && proj.getShooter() instanceof Entity shooter) attacker = shooter;
        if (!(attacker instanceof Mob m) || unpeaceable(m)) return;
        if (!this.bossStatues.anyStanding(RewardType.OPHANIEL_STATUE)) return;
        if (inPeace(m.getLocation()) || inPeace(event.getEntity().getLocation())) {
            event.setCancelled(true);
            m.setTarget(null);
        }
    }

    /** Creeper explodieren im Frieden nicht. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPeaceExplode(org.bukkit.event.entity.ExplosionPrimeEvent event) {
        if (!(event.getEntity() instanceof org.bukkit.entity.Creeper c) || unpeaceable(c)) return;
        if (!this.bossStatues.anyStanding(RewardType.OPHANIEL_STATUE) || !inPeace(c.getLocation())) return;
        event.setCancelled(true);
        c.setIgnited(false);
        c.setTarget(null);
    }

    /** Alle 0,25 s: Mobs im Frieden lassen ihre Ziele los. Ab und zu ein goldener Schimmer am Rand des Umkreises. */
    private void peaceTick() {
        double r = this.cfg.ophanielPeaceRadius;
        if (r <= 0) return;
        for (Location at : this.bossStatues.standingOf(RewardType.OPHANIEL_STATUE)) {
            if (!at.isChunkLoaded()) continue;
            boolean near = false;
            for (Player p : at.getWorld().getPlayers()) if (p.getLocation().distanceSquared(at) < 48 * 48) near = true;
            if (!near) continue;
            for (Mob m : at.getWorld().getNearbyEntitiesByType(Mob.class, at, r)) {
                if (unpeaceable(m)) continue;
                if (m.getTarget() != null) m.setTarget(null);
                if (m instanceof org.bukkit.entity.Creeper c && c.isIgnited()) c.setIgnited(false);
            }
            if (this.age % 40 == 2) {
                World w = at.getWorld();
                for (int i = 0; i < 20; i++) {
                    double a = Math.PI * 2 * (i + (this.age / 40) * 0.5) / 20;
                    w.spawnParticle(Particle.END_ROD, at.clone().add(Math.cos(a) * r, 0.3, Math.sin(a) * r), 1, 0, 0.1, 0, 0.005);
                }
            }
        }
    }

    // =====================================================================
    // BL2, SH30, SH31: Statue des Satans - lockt Feinde an, verscheucht Friedliche
    // =====================================================================

    /** SH30/SH31: eine aufgestellte Statue des Satans und die Teufelstrophaeen in ihrem Umkreis (jede Sekunde neu gesucht). */
    private record SatanZone(Location at, float yaw, List<Location> trophies) {}

    private List<SatanZone> satanZones = List.of();
    private NamespacedKey keyDeco, keyDecoLocked;

    /** Jede Sekunde: Statuen des Satans und die Teufelstrophaeen in ihrem Umkreis (Fluchtradius) sammeln. */
    private void refreshSatanZones() {
        if (!this.bossStatues.anyStanding(RewardType.SATAN_STATUE)) {
            this.satanZones = List.of();
            return;
        }
        if (this.keyDeco == null) {
            this.keyDeco = new NamespacedKey(this.plugin, "deco");
            this.keyDecoLocked = new NamespacedKey(this.plugin, "deco_locked");
        }
        double r = this.cfg.satanFleeRadius;
        List<SatanZone> out = new ArrayList<>();
        for (BossStatues.Spot s : this.bossStatues.spotsOf(RewardType.SATAN_STATUE)) {
            List<Location> trophies = new ArrayList<>();
            if (r > 0 && this.cfg.satanTrophyRadius > 0 && s.at().isChunkLoaded()) {
                for (org.bukkit.entity.Interaction i : s.at().getWorld().getNearbyEntitiesByType(org.bukkit.entity.Interaction.class, s.at(), r)) {
                    if (i.isValid() && isDevilTrophy(i) && i.getLocation().distanceSquared(s.at()) <= r * r) trophies.add(i.getLocation());
                }
            }
            out.add(new SatanZone(s.at(), s.yaw(), List.copyOf(trophies)));
        }
        this.satanZones = out;
    }

    /** Aufgestellte Teufelstrophaee (Deko-Statue eines Teufels, auch Behemoth), nicht die festen Statuen im Portalrahmen. */
    private boolean isDevilTrophy(Entity e) {
        var pdc = e.getPersistentDataContainer();
        String kind = pdc.get(this.keyDeco, PersistentDataType.STRING);
        if (kind == null || pdc.getOrDefault(this.keyDecoLocked, PersistentDataType.BOOLEAN, false)) return false;
        return de.patrick.forgottenruins.statue.StatueKind.byId(kind) == de.patrick.forgottenruins.statue.StatueKind.TEUFEL;
    }

    /**
     * Mitte der Schreckenszone, in der der Ort liegt: die Statue (Fluchtradius) oder eine Teufelstrophaee in ihrem
     * Umkreis (SH31, Trophaeenradius). Sonst null. Daraus fliehen friedliche Mobs und jagende Statuen.
     */
    private Location dreadAt(Location l) {
        Location statue = this.bossStatues.zoneAt(RewardType.SATAN_STATUE, l, this.cfg.satanFleeRadius);
        if (statue != null || l == null) return statue;
        double tr = this.cfg.satanTrophyRadius;
        Location best = null;
        double bestD = tr * tr;
        for (SatanZone z : this.satanZones) {
            for (Location t : z.trophies()) {
                if (t.getWorld() != l.getWorld()) continue;
                double d = t.distanceSquared(l);
                if (d <= bestD) {
                    bestD = d;
                    best = t;
                }
            }
        }
        return best == null ? null : best.clone();
    }

    /** Radius der Schreckenszone mit dieser Mitte (Statue oder Trophaee). */
    private double dreadRadius(Location center) {
        for (SatanZone z : this.satanZones) {
            for (Location t : z.trophies()) {
                if (t.getWorld() == center.getWorld() && t.distanceSquared(center) < 0.01) return this.cfg.satanTrophyRadius;
            }
        }
        return this.cfg.satanFleeRadius;
    }

    /** SH30: Statue, die einen feindlichen Mob an diesem Ort anlockt (Lockradius um sie oder Trophaeenradius um ihre Trophaeen). */
    private SatanZone lureAt(Location l) {
        if (l == null || l.getWorld() == null) return null;
        SatanZone best = null;
        double bestD = Double.MAX_VALUE;
        double lure = this.cfg.satanLureRadius, tr = this.cfg.satanTrophyRadius;
        for (SatanZone z : this.satanZones) {
            if (z.at().getWorld() != l.getWorld()) continue;
            double d = z.at().distanceSquared(l);
            boolean in = d <= lure * lure;
            if (!in) {
                for (Location t : z.trophies()) {
                    if (t.distanceSquared(l) <= tr * tr) {
                        in = true;
                        break;
                    }
                }
            }
            if (in && d < bestD) {
                bestD = d;
                best = z;
            }
        }
        return best;
    }

    /** Wer nicht reagiert: Bosse und Wesen des Plugins (Statuen regelt StatueManager selbst), gezaehmte und angeleinte Tiere. */
    private boolean undreadable(Entity e) {
        return unpeaceable(e) || e instanceof Mob m && m.isLeashed() || !e.getPassengers().isEmpty() || e.getVehicle() != null;
    }

    private static boolean hostile(Entity e) {
        return e instanceof org.bukkit.entity.Enemy;
    }

    /** Angelockte Feinde ignorieren Spieler (und alle anderen Ziele); friedliche Mobs in der Zone nehmen auch kein Ziel. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDreadTarget(EntityTargetLivingEntityEvent event) {
        if (!(event.getEntity() instanceof Mob m) || event.getTarget() == null || undreadable(m)) return;
        if (this.satanZones.isEmpty()) return;
        if (hostile(m) ? lureAt(m.getLocation()) != null : dreadAt(m.getLocation()) != null) event.setCancelled(true);
    }

    /** Sicherheitsnetz: Angriffe angelockter Feinde (auch Pfeile und Feuerbaelle) verpuffen. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDreadHit(EntityDamageByEntityEvent event) {
        if (this.satanZones.isEmpty()) return;
        Entity attacker = event.getDamager();
        if (attacker instanceof org.bukkit.entity.Projectile proj && proj.getShooter() instanceof Entity shooter) attacker = shooter;
        if (!(attacker instanceof Mob m) || !hostile(m) || undreadable(m)) return;
        if (lureAt(m.getLocation()) != null) {
            event.setCancelled(true);
            m.setTarget(null);
        }
    }

    /** Angelockte Creeper explodieren nicht. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDreadExplode(org.bukkit.event.entity.ExplosionPrimeEvent event) {
        if (this.satanZones.isEmpty() || !(event.getEntity() instanceof org.bukkit.entity.Creeper c) || undreadable(c)) return;
        if (lureAt(c.getLocation()) == null) return;
        event.setCancelled(true);
        c.setIgnited(false);
        c.setTarget(null);
    }

    /**
     * Alle 0,25 s: Feinde im Lockradius laufen zur Statue und bleiben vor ihr stehen, friedliche Mobs rennen aus der
     * Schreckenszone (Statue und Teufelstrophaeen). Ab und zu Rauch und Glut am Rand der Zonen.
     */
    private void dreadTick() {
        if (this.satanZones.isEmpty()) return;
        double flee = this.cfg.satanFleeRadius, lure = this.cfg.satanLureRadius, tr = this.cfg.satanTrophyRadius;
        double reach = Math.max(flee, lure);
        Set<UUID> done = new HashSet<>();
        for (SatanZone z : this.satanZones) {
            Location at = z.at();
            if (!at.isChunkLoaded()) continue;
            World w = at.getWorld();
            boolean near = false;
            double watch = 64 + reach;
            for (Player p : w.getPlayers()) if (p.getLocation().distanceSquared(at) < watch * watch) near = true;
            if (!near) continue;
            List<Mob> mobs = new ArrayList<>();
            if (reach > 0) mobs.addAll(w.getNearbyEntitiesByType(Mob.class, at, reach));
            if (tr > 0) for (Location t : z.trophies()) mobs.addAll(w.getNearbyEntitiesByType(Mob.class, t, tr));
            for (Mob m : mobs) {
                if (!m.isValid() || !done.add(m.getUniqueId()) || undreadable(m)) continue;
                if (hostile(m)) {
                    SatanZone target = lureAt(m.getLocation());
                    if (target != null) lure(m, target);
                    continue;
                }
                Location c = dreadAt(m.getLocation());
                if (c == null) continue;
                if (m.getTarget() != null) m.setTarget(null);
                Vector away = m.getLocation().toVector().subtract(c.toVector()).setY(0);
                if (away.lengthSquared() < 0.01) away = new Vector(Math.random() - 0.5, 0, Math.random() - 0.5);
                double dist = Math.sqrt(m.getLocation().toVector().subtract(c.toVector()).setY(0).lengthSquared());
                Location dest = m.getLocation().add(away.normalize().multiply(dreadRadius(c) + 4 - dist));
                m.getPathfinder().moveTo(dest, 1.4);
            }
            if (this.age % 40 == 4) {
                ring(at, flee, 16);
                for (Location t : z.trophies()) ring(t, tr, 10);
            }
        }
    }

    private void ring(Location c, double r, int n) {
        if (r <= 0) return;
        World w = c.getWorld();
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * (i + (this.age / 40) * 0.5) / n;
            Location l = c.clone().add(Math.cos(a) * r, 0.3, Math.sin(a) * r);
            w.spawnParticle(Particle.SMOKE, l, 1, 0, 0.1, 0, 0.005);
            if (i % 4 == 0) w.spawnParticle(Particle.SMALL_FLAME, l, 1, 0, 0.05, 0, 0.002);
        }
    }

    /**
     * SH30: Feind zur Statue fuehren. Jeder Mob hat einen festen Platz vor ihr (aus seiner Kennung): bis 70 Grad zu
     * beiden Seiten der Blickrichtung, in bis zu drei Reihen. Dort angekommen bleibt er stehen und schaut zur Statue.
     */
    private void lure(Mob m, SatanZone z) {
        if (m.getTarget() != null) m.setTarget(null);
        if (m instanceof org.bukkit.entity.Creeper c && c.isIgnited()) c.setIgnited(false);
        Location at = z.at();
        int h = m.getUniqueId().hashCode();
        double spread = (((h & 0xFF) / 255.0) * 2 - 1) * Math.toRadians(70);
        int row = Math.floorMod(h >>> 8, 3);
        double dist = this.cfg.satanStandDistance + row * 1.2;
        double a = Math.toRadians(z.yaw()) + spread;
        Location spot = at.clone().add(-Math.sin(a) * dist, 0, Math.cos(a) * dist);   // Blickrichtung wie bei Spielern
        Location here = m.getLocation();
        double dx = here.getX() - spot.getX(), dz = here.getZ() - spot.getZ();
        double toStatue = Math.hypot(here.getX() - at.getX(), here.getZ() - at.getZ());
        boolean arrived = dx * dx + dz * dz <= 1.5 * 1.5 || toStatue <= dist + 0.5;
        if (!arrived) {
            if (this.age % 20 == 4 || !m.getPathfinder().hasPath()) m.getPathfinder().moveTo(spot, 1.0);
            return;
        }
        m.getPathfinder().stopPathfinding();
        m.lookAt(at.clone().add(0, 3, 0));
    }

    // =====================================================================
    // BL7-BL9: Skins am Amboss
    // =====================================================================

    /**
     * Amboss: links eine normale Elytra bzw. ein Helm, rechts der Skin. Das Ergebnis traegt den Skin, behaelt alles
     * andere und ist ab jetzt die Belohnung. Der Skin wird verbraucht und laesst sich nicht wieder abnehmen. Laeuft
     * nach dem allgemeinen Ambossschutz, der Belohnungen als zweites Item sonst sperrt.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSkinAnvil(org.bukkit.event.inventory.PrepareAnvilEvent event) {
        ItemStack base = event.getInventory().getFirstItem(), skin = event.getInventory().getSecondItem();
        if (!this.items.isLooseSkin(skin)) return;
        RewardType type = this.items.typeOf(skin);
        String id = this.items.idOf(skin);
        if (!this.items.fits(type, base) || !this.registry.isGenuine(type, id)) {
            event.setResult(null);
            return;
        }
        ItemStack result = this.items.applySkin(type, id, base);
        String name = event.getView().getRenameText();
        if (name != null && !name.isBlank()) {
            result.setData(io.papermc.paper.datacomponent.DataComponentTypes.CUSTOM_NAME, Component.text(name));
        }
        event.setResult(result);
        event.getView().setRepairItemCountCost(1);
        event.getView().setRepairCost(this.cfg.skinCostLevels);
    }

    /** Ergebnis genommen: Belohnung sofort beim Spieler verbuchen (die Kennung wandert vom Skin auf das Item). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSkinTaken(org.bukkit.event.inventory.InventoryClickEvent event) {
        if (!(event.getInventory() instanceof org.bukkit.inventory.AnvilInventory) || event.getRawSlot() != 2) return;
        if (!(event.getWhoClicked() instanceof Player p)) return;
        ItemStack r = event.getCurrentItem();
        RewardType t = this.items.typeOf(r);
        if (t == null || !t.isSkin() || r.getType() == Material.PAPER) return;
        this.registry.seen(t, RewardRegistry.playerHolder(p.getUniqueId()), p.getName());
        Location at = p.getLocation();
        p.getWorld().playSound(at, "minecraft:block.smithing_table.use", SoundCategory.PLAYERS, 1.0f, 0.8f);
        p.getWorld().spawnParticle(t == RewardType.WINGS ? Particle.END_ROD : Particle.FLAME, at.clone().add(0, 1.2, 0), 20, 0.4, 0.5, 0.4, 0.03);
    }

    /** Helm mit Schaedel zerbricht: Der Schaedel ueberdauert und kehrt als Skin in die Belohnungstruhe zurueck. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onSkinBreak(org.bukkit.event.player.PlayerItemBreakEvent event) {
        ItemStack s = event.getBrokenItem();
        RewardType t = this.items.typeOf(s);
        if (t == null || !t.isSkin()) return;
        String id = this.items.idOf(s);
        if (!this.registry.isGenuine(t, id)) return;
        returnHome(t, id, event.getPlayer());
    }

    /** BL7: Wer mit den Schwingen gleitet, wird laufend etwas nach vorn beschleunigt (bis zur Hoechstgeschwindigkeit). */
    private void wingsTick() {
        if (this.cfg.wingsBoost <= 0) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!p.isGliding()) continue;
            ItemStack chest = p.getInventory().getChestplate();
            if (chest == null || chest.getType() != Material.ELYTRA || !this.items.is(chest, RewardType.WINGS)) continue;
            if (!this.registry.isGenuine(RewardType.WINGS, this.items.idOf(chest))) continue;
            Vector v = p.getVelocity();
            if (v.length() >= this.cfg.wingsMaxSpeed) continue;
            p.setVelocity(v.add(p.getLocation().getDirection().multiply(this.cfg.wingsBoost * 2)));
            if (this.age % 6 == 0) p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 0.6, 0), 1, 0.3, 0.2, 0.3, 0.01);
        }
    }

    // =====================================================================
    // Schwingen des Ophanim
    // =====================================================================

    /** Aufruf aus dem Himmel (Absturz): mit angelegten Schwingen traegt ein Aufwind den Spieler zurueck. */
    private boolean rescue(Player p) {
        if (this.effects.lifting(p)) return true;
        ItemStack chest = p.getInventory().getChestplate();
        if (!this.items.is(chest, RewardType.WINGS) || !this.registry.isGenuine(RewardType.WINGS, this.items.idOf(chest))) return false;
        this.effects.startLift(p, this.dims);
        return true;
    }

    /**
     * Tod: Die Schwingen bleiben immer erhalten (zurueck beim Wiederbeleben). Beim Absturz aus dem Himmel ist sonst
     * alles verloren, die uebrigen Belohnungen kehren dann in die Belohnungstruhe zurueck. Laeuft vor dem
     * Absturz-Handler der Dimensionen (HIGHEST), der die Beute leert.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        Player p = event.getPlayer();
        boolean falling = this.dims.isFalling(p.getUniqueId());
        if (falling) {
            // keepInventory wird gleich abgeschaltet und die Beute geleert: die Belohnungen direkt aus dem Inventar holen
            Inventory inv = p.getInventory();
            for (int i = 0; i < inv.getSize(); i++) {
                ItemStack s = inv.getItem(i);
                RewardType t = this.items.typeOf(s);
                if (t == null) continue;
                inv.setItem(i, null);
                removeFromDrops(event.getDrops(), this.items.idOf(s));
                if (!this.registry.isGenuine(t, this.items.idOf(s))) continue;
                returnHome(t, this.items.idOf(s), p, s);                   // mit Skin: das ganze Item kehrt zurueck
            }
        }
        // BL7: Die Schwingen bleiben beim Tod nicht mehr erhalten; sie fallen wie alles andere (geschuetzt) auf den Boden.
    }

    private void removeFromDrops(List<ItemStack> drops, String id) {
        if (id == null) return;
        drops.removeIf(d -> id.equals(this.items.idOf(d)));
    }

    private void keepForRespawn(Player p, ItemStack wings) {
        p.getPersistentDataContainer().set(this.keyPendingWings, PersistentDataType.BYTE_ARRAY, wings.serializeAsBytes());
        this.registry.seen(RewardType.WINGS, RewardRegistry.playerHolder(p.getUniqueId()), p.getName());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player p = event.getPlayer();
        Bukkit.getScheduler().runTask(this.plugin, () -> giveBackWings(p));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        if (!p.isDead()) Bukkit.getScheduler().runTask(this.plugin, () -> giveBackWings(p));
    }

    private void giveBackWings(Player p) {
        if (!p.isOnline() || p.isDead()) return;
        byte[] bytes = p.getPersistentDataContainer().get(this.keyPendingWings, PersistentDataType.BYTE_ARRAY);
        if (bytes == null) return;
        p.getPersistentDataContainer().remove(this.keyPendingWings);
        ItemStack wings;
        try {
            wings = ItemStack.deserializeBytes(bytes);
        } catch (RuntimeException e) {
            this.plugin.getLogger().warning("Schwingen von " + p.getName() + " nicht lesbar: " + e.getMessage());
            return;
        }
        if (!this.registry.isGenuine(RewardType.WINGS, this.items.idOf(wings))) return;
        ItemStack chest = p.getInventory().getChestplate();
        if (chest == null || chest.isEmpty()) p.getInventory().setChestplate(wings);
        else if (!p.getInventory().addItem(wings).isEmpty()) drop(p.getLocation(), wings);
        p.sendActionBar(Component.translatable("message.forgotten_ruins.reward.kept").color(GOLD));
        p.playSound(p.getLocation(), "minecraft:item.armor.equip_elytra", SoundCategory.PLAYERS, 1.0f, 1.2f);
    }

    // =====================================================================
    // Schutz vor Verlust
    // =====================================================================

    /** Liegen gelassen: brennt nicht, verschwindet nicht, leuchtet. */
    private void protect(Item i) {
        i.setInvulnerable(true);
        i.setUnlimitedLifetime(true);
        i.setGlowing(true);
        this.drops.add(i.getUniqueId());
    }

    /** Belohnung als geschuetztes Item fallen lassen. */
    void drop(Location at, ItemStack stack) {
        Item i = at.getWorld().dropItem(at, stack);
        protect(i);
        RewardType t = this.items.typeOf(stack);
        if (t != null) this.registry.seen(t, RewardRegistry.dropHolder(i.getUniqueId()), "liegt bei " + where(at));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent event) {
        Item i = event.getEntity();
        RewardType t = this.items.typeOf(i.getItemStack());
        if (t == null) return;
        if (!this.registry.isGenuine(t, this.items.idOf(i.getItemStack()))) {
            Bukkit.getScheduler().runTask(this.plugin, () -> crumble(i));
            return;
        }
        protect(i);
        this.registry.seen(t, RewardRegistry.dropHolder(i.getUniqueId()), "liegt bei " + where(i.getLocation()));
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity e : event.getEntities()) {
            if (!(e instanceof Item i)) continue;
            RewardType t = this.items.typeOf(i.getItemStack());
            if (t == null) continue;
            if (!this.registry.isGenuine(t, this.items.idOf(i.getItemStack()))) {
                Bukkit.getScheduler().runTask(this.plugin, () -> crumble(i));
                continue;
            }
            protect(i);
        }
    }

    private void crumble(Item i) {
        if (!i.isValid()) return;
        Location l = i.getLocation();
        i.remove();
        l.getWorld().spawnParticle(Particle.ASH, l, 20, 0.2, 0.2, 0.2, 0);
        l.getWorld().playSound(l, "minecraft:block.sand.break", SoundCategory.BLOCKS, 0.8f, 0.6f);
    }

    /** Ins Nichts gefallen: zurueck in die Belohnungstruhe, bevor das Spiel das Item loescht. */
    private void checkDrops() {
        if (this.drops.isEmpty()) return;
        for (Iterator<UUID> it = this.drops.iterator(); it.hasNext(); ) {
            Entity e = Bukkit.getEntity(it.next());
            if (!(e instanceof Item i) || !i.isValid()) {
                it.remove();
                continue;
            }
            if (i.getY() >= i.getWorld().getMinHeight()) continue;
            RewardType t = this.items.typeOf(i.getItemStack());
            String id = this.items.idOf(i.getItemStack());
            i.remove();
            it.remove();
            if (t != null && this.registry.isGenuine(t, id)) returnHome(t, id, null, i.getItemStack());
        }
    }

    /**
     * Belohnung in die Truhe am Todesort ihres Bosses zuruecklegen (dieselbe Kennung). Fehlt die Truhe, entsteht
     * dort eine neue; ist der Ort unbekannt, liegt die Belohnung am Ankunftspunkt der Dimension.
     */
    public void returnHome(RewardType type, String id, Player lastHolder) {
        returnHome(type, id, lastHolder, null);
    }

    /** Wie oben; {@code actual} ist das echte Stueck (z. B. Elytra mit Skin), sonst entsteht ein neues Exemplar. */
    public void returnHome(RewardType type, String id, Player lastHolder, ItemStack actual) {
        ItemStack stack = actual != null && !actual.isEmpty() ? actual.clone() : this.items.create(type, id);
        Location home = this.registry.home(type.side());
        String placed = null;
        if (home != null) {
            Block b = home.getBlock();
            if (b.getType() != Material.CHEST && b.getType() != Material.TRAPPED_CHEST && b.isReplaceable()) b.setType(Material.CHEST, false);
            if (b.getState() instanceof Container c && c.getInventory().addItem(stack).isEmpty()) {
                placed = "Belohnungstruhe (" + type.side().displayName() + ")";
                this.registry.seen(type, RewardRegistry.blockHolder(b.getLocation()), placed);
                b.getWorld().spawnParticle(type.side() == DimensionKind.HEAVEN ? Particle.END_ROD : Particle.FLAME,
                        b.getLocation().add(0.5, 1.0, 0.5), 25, 0.3, 0.5, 0.3, 0.03);
            } else {
                drop(home.clone().add(0.5, 1.2, 0.5), stack);
                placed = where(home);
            }
        } else {
            Location a = this.dims.arrival(type.side());
            if (a == null) a = Bukkit.getWorlds().getFirst().getSpawnLocation();
            drop(a.clone().add(0, 1.0, 0), stack);
            placed = where(a);
        }
        this.registry.saveIfDirty();
        this.plugin.getLogger().info(type.displayName() + " ist zurückgekehrt: " + placed);
        Component msg = Component.translatable("message.forgotten_ruins.reward.returned", Component.translatable(type.nameKey())).color(GOLD);
        if (lastHolder != null && lastHolder.isOnline()) lastHolder.sendMessage(msg);
    }

    private static String where(Location l) {
        return l.getWorld().getName() + " " + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ();
    }

    // =====================================================================
    // Schutz vor Vervielfaeltigung
    // =====================================================================

    /** Faelschung oder altes Exemplar in der Hand: zerfaellt. True, wenn das Item echt ist. */
    boolean checkGenuine(Player p, ItemStack stack) {
        RewardType t = this.items.typeOf(stack);
        if (t == null) return true;
        if (this.registry.isGenuine(t, this.items.idOf(stack))) return true;
        stack.setAmount(0);
        crumbleMessage(p, t);
        return false;
    }

    private void crumbleMessage(Player p, RewardType t) {
        if (p == null) return;
        p.sendMessage(Component.translatable("message.forgotten_ruins.reward.fake", Component.translatable(t.nameKey()))
                .color(NamedTextColor.GRAY));
        p.playSound(p.getLocation(), "minecraft:block.sand.break", SoundCategory.PLAYERS, 0.8f, 0.6f);
        p.getWorld().spawnParticle(Particle.ASH, p.getLocation().add(0, 1, 0), 20, 0.3, 0.4, 0.3, 0);
    }

    /** Einmal je Sekunde: Inventare, Endertruhen und Cursor aller Spieler. */
    private void scanPlayers() {
        Map<String, String> pass = new HashMap<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            ItemStack helmet = p.getInventory().getHelmet();
            if (this.items.isLooseSkin(helmet)) {                          // BL8: Schaedel aus 0.16.0 auf dem Kopf -> ins Inventar
                p.getInventory().setHelmet(null);
                this.items.stripOldSkull(helmet);
                if (!p.getInventory().addItem(helmet).isEmpty()) drop(p.getLocation(), helmet);
            }
            String holder = RewardRegistry.playerHolder(p.getUniqueId());
            scan(p.getInventory(), holder, p.getName(), p, pass);
            scan(p.getEnderChest(), holder, p.getName(), p, pass);
            ItemStack cursor = p.getItemOnCursor();
            RewardType t = this.items.typeOf(cursor);
            if (t != null && !judge(t, this.items.idOf(cursor), holder, p.getName(), pass)) {
                p.setItemOnCursor(null);
                crumbleMessage(p, t);
            }
        }
    }

    /** Ein Inventar pruefen: Faelschungen und Kopien entfernen, den Fundort der echten merken. */
    private void scan(Inventory inv, String holder, String holderName, Player notify, Map<String, String> pass) {
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack s = inv.getItem(i);
            RewardType t = this.items.typeOf(s);
            if (t == null) continue;
            if (judge(t, this.items.idOf(s), holder, holderName, pass)) {
                if (this.items.stripOldSkull(s)) inv.setItem(i, s);           // BL8: Schaedel aus 0.16.0 wird zum Skin
                if (t == RewardType.EYE && !this.items.eyeAttributesCurrent(s)) {
                    this.items.eyeAttributes(s);                          // Ladeanzeige an die Abklingzeit anpassen
                    inv.setItem(i, s);
                }
                continue;
            }
            inv.setItem(i, null);
            crumbleMessage(notify, t);
        }
    }

    /**
     * Ist dieses Exemplar das echte? Nein, wenn die Kennung nicht stimmt, wenn es in diesem Durchgang schon einmal
     * gesehen wurde, oder wenn es am zuletzt bekannten Ort noch liegt (dann ist dieses hier kopiert).
     */
    private boolean judge(RewardType t, String id, String holder, String holderName, Map<String, String> pass) {
        if (!this.registry.isGenuine(t, id)) return false;
        if (pass != null && pass.containsKey(id)) return false;
        RewardRegistry.Entry e = this.registry.entry(t);
        if (e.holder != null && !e.holder.equals(holder) && Boolean.TRUE.equals(stillAt(e.holder, id))) return false;
        if (pass != null) pass.put(id, holder);
        this.registry.seen(t, holder, holderName);
        return true;
    }

    /** Liegt das Exemplar noch am gemerkten Ort? Null, wenn das gerade nicht pruefbar ist (offline, nicht geladen). */
    private Boolean stillAt(String holder, String id) {
        int colon = holder.indexOf(':');
        if (colon < 0) return null;
        String kind = holder.substring(0, colon), rest = holder.substring(colon + 1);
        try {
            switch (kind) {
                case "player" -> {
                    Player p = Bukkit.getPlayer(UUID.fromString(rest));
                    if (p == null) return null;
                    return contains(p.getInventory(), id) || contains(p.getEnderChest(), id) || id.equals(this.items.idOf(p.getItemOnCursor()));
                }
                case "block" -> {
                    Location l = RewardRegistry.parseBlock(rest);
                    if (l == null || !l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4)) return null;
                    BlockState st = l.getBlock().getState(false);
                    return st instanceof Container c && contains(c.getInventory(), id);
                }
                case "entity" -> {
                    Entity e = Bukkit.getEntity(UUID.fromString(rest));
                    if (e == null) return null;
                    return e.isValid() && e instanceof InventoryHolder h && contains(h.getInventory(), id);
                }
                case "deco" -> {
                    return this.bossStatues.standing(UUID.fromString(rest), id);
                }
                case "drop" -> {
                    Entity e = Bukkit.getEntity(UUID.fromString(rest));
                    if (e == null) return null;
                    return e.isValid() && e instanceof Item i && id.equals(this.items.idOf(i.getItemStack()));
                }
                default -> {
                    return null;
                }
            }
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private boolean contains(Inventory inv, String id) {
        for (ItemStack s : inv.getContents()) if (s != null && id.equals(this.items.idOf(s))) return true;
        return false;
    }

    /** Behaelter oeffnen und schliessen: pruefen und den Fundort merken. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        scanContainer(event.getView().getTopInventory(), event.getPlayer() instanceof Player p ? p : null);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        scanContainer(event.getView().getTopInventory(), event.getPlayer() instanceof Player p ? p : null);
    }

    private void scanContainer(Inventory top, Player viewer) {
        String holder = holderOf(top);
        if (holder == null) return;
        boolean any = false;
        for (ItemStack s : top.getContents()) if (this.items.typeOf(s) != null) { any = true; break; }
        if (!any) return;
        Location l = top.getLocation();
        scan(top, holder, l != null ? "Behälter bei " + where(l) : "Behälter", viewer, null);
    }

    private static String holderOf(Inventory inv) {
        InventoryHolder h = inv.getHolder(false);
        if (h instanceof Player p) return RewardRegistry.playerHolder(p.getUniqueId());
        if (h instanceof Entity e) return "entity:" + e.getUniqueId();
        Location l = inv.getLocation();
        if (l != null && l.getWorld() != null) return RewardRegistry.blockHolder(l);
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        ItemStack s = event.getItem().getItemStack();
        RewardType t = this.items.typeOf(s);
        if (t == null) return;
        if (!this.registry.isGenuine(t, this.items.idOf(s))) {
            event.setCancelled(true);
            crumble(event.getItem());
            return;
        }
        if (!(event.getEntity() instanceof Player p)) {
            event.setCancelled(true);                                      // Mobs (Fuechse, Zombies) heben sie nicht auf
            return;
        }
        this.drops.remove(event.getItem().getUniqueId());
        this.registry.seen(t, RewardRegistry.playerHolder(p.getUniqueId()), p.getName());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHopper(InventoryPickupItemEvent event) {
        ItemStack s = event.getItem().getItemStack();
        RewardType t = this.items.typeOf(s);
        if (t == null) return;
        String holder = holderOf(event.getInventory());
        if (holder != null) this.registry.seen(t, holder, "Trichter");
    }

    // =====================================================================
    // Befehle
    // =====================================================================

    /** /fr give reward: neues Exemplar ausgeben. Ein bisheriges zerfaellt, sobald das Plugin es sieht. */
    public ItemStack reissue(RewardType type) {
        String id = this.registry.issue(type);
        this.registry.saveIfDirty();
        return this.items.create(type, id);
    }

    /**
     * 0.89: Auge des Ophanim in der Haupthand und Ring des Ophaniel in der zweiten Hand (beide echt). Dann wehrt der
     * Ring oefter ab und das Auge macht mehr Schaden.
     */
    public boolean holyPair(Player p) {
        if (p == null) return false;
        ItemStack main = p.getInventory().getItemInMainHand(), off = p.getInventory().getItemInOffHand();
        return this.items.is(main, RewardType.EYE) && this.registry.isGenuine(RewardType.EYE, this.items.idOf(main))
                && this.items.is(off, RewardType.RING) && this.registry.isGenuine(RewardType.RING, this.items.idOf(off));
    }

    /**
     * 0.90: Keule des Satans in der Haupthand und Herz des Satans in der zweiten Hand (beide echt). Dann macht die
     * Keule mehr Schaden und das Herz schuechtert Mobs schon mit weniger Erfahrungsleveln ein.
     */
    public boolean satanPair(Player p) {
        if (p == null) return false;
        ItemStack main = p.getInventory().getItemInMainHand(), off = p.getInventory().getItemInOffHand();
        return this.items.is(main, RewardType.SWORD) && this.registry.isGenuine(RewardType.SWORD, this.items.idOf(main))
                && this.items.is(off, RewardType.HEART) && this.registry.isGenuine(RewardType.HEART, this.items.idOf(off));
    }

    private double clubFactor(Player p) {
        return satanPair(p) ? this.cfg.pairClubDamageFactor : 1.0;
    }

    /** 0.90: Schlag mit der Keule (Nahkampf) bei Keule + Herz verstaerken. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClubPairHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player p) || event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (this.pairDamageDone || !satanPair(p)) return;
        event.setDamage(event.getDamage() * this.cfg.pairClubDamageFactor);
    }

    /** Waehrend der Sprungschlag selbst Schaden austeilt (bereits verstaerkt). */
    private boolean pairDamageDone;

    /** Testbefehl /fr give skullhelmet (0.86): Netherithelm mit dem Schaedel des Satans, wie nach dem Amboss. */
    public ItemStack reissueSkullHelmet() {
        String id = this.registry.issue(RewardType.SKULL);
        this.registry.saveIfDirty();
        return this.items.applySkin(RewardType.SKULL, id, ItemStack.of(Material.NETHERITE_HELMET));
    }

    /** /fr reward restore: neues Exemplar in die Belohnungstruhe (fuer verlorene Stuecke). */
    public void restore(RewardType type) {
        String id = this.registry.issue(type);
        returnHome(type, id, null);
    }

    /** /fr reward revoke: als nie vergeben markieren (die naechste Belohnungstruhe enthaelt sie wieder). */
    public void revoke(RewardType type) {
        this.registry.revoke(type);
        this.registry.saveIfDirty();
    }

    public String describe(RewardType type) {
        return this.registry.describe().get(type);
    }

    public String effectsSummary() {
        return this.effects.summary() + ", " + this.drops.size() + " liegende Belohnungen";
    }

    public int refreshStatues() {
        return this.bossStatues.refreshAll();
    }

    /** Fuer /fr cooldowns: Abklingzeiten von Auge und Schwert zuruecksetzen. */
    public void resetCooldowns(Player p) {
        this.eyeReady.remove(p.getUniqueId());
        this.swordReady.remove(p.getUniqueId());
        this.waveReady.remove(p.getUniqueId());
        p.setCooldown(RewardItems.EYE_GROUP, 0);
        p.setCooldown(RewardItems.SWORD_GROUP, 0);
    }

    /** Fuer andere Teile des Plugins: Liste der Belohnungen einer Seite. */
    public static List<RewardType> ofSide(DimensionKind side) {
        List<RewardType> out = new ArrayList<>();
        for (RewardType t : RewardType.values()) if (t.side() == side) out.add(t);
        return out;
    }
}
