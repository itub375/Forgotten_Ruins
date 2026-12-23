package de.patrick.forgottenruins.statue;

import de.patrick.forgottenruins.site.Site;
import de.patrick.forgottenruins.site.SiteManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.util.TriState;
import org.bukkit.SoundCategory;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.Tag;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.inventory.ItemStack;
import de.patrick.forgottenruins.Balance;
import de.patrick.forgottenruins.item.CustomItems;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Kennt alle geladenen Statuen, tickt sie und verbindet Sicht, Blinzeln und Bewegung. */
public final class StatueManager implements Listener {

    private final JavaPlugin plugin;
    private final StatueModels models;
    private final BlinkTracker blinks = new BlinkTracker();
    private final Map<UUID, Statue> statues = new LinkedHashMap<>();
    private int age;

    /** Ausgleich fuer die 180-Grad-Drehung des Item-Display-Renderers. Umschaltbar mit /fr debug itemflip. */
    public boolean itemFlip = true;
    /** Phase 6.7: Traeger des Herzens des Satans (Teufelsstatuen greifen ihn nicht an, Engelsstatuen erwachen frueher). */
    private java.util.function.Predicate<Player> heartBearer = p -> false;
    private double heartAngelFactor = 1.0;

    final NamespacedKey keyKind, keyVariant, keyWeathered, keyPose, keyTarget, keyTestMode, keyPart, keyYaw, keySite, keySocket, keyDecay,
            keySize, keyHome, keySmallSlot, keyHang, keyHangHome;
    private SiteManager sites;
    private Balance balance;
    private CustomItems items;
    private StatueAbilities abilities;
    /** Ab diesem Abstand zu einer wachen Statue wird es still. */
    public static final double SILENCE_RADIUS = 10.0;

    public StatueManager(JavaPlugin plugin, StatueModels models) {
        this.plugin = plugin;
        this.models = models;
        this.keyKind = new NamespacedKey(plugin, "kind");
        this.keyVariant = new NamespacedKey(plugin, "variant");
        this.keyWeathered = new NamespacedKey(plugin, "weathered");
        this.keyPose = new NamespacedKey(plugin, "pose");
        this.keyTarget = new NamespacedKey(plugin, "target");
        this.keyTestMode = new NamespacedKey(plugin, "test_mode");
        this.keyPart = new NamespacedKey(plugin, "part_of");
        this.keyYaw = new NamespacedKey(plugin, "yaw");
        this.keySite = new NamespacedKey(plugin, "site");
        this.keySocket = new NamespacedKey(plugin, "socket");
        this.keyDecay = new NamespacedKey(plugin, "decay_until");
        this.keySize = new NamespacedKey(plugin, "size");
        this.keyHome = new NamespacedKey(plugin, "home");
        this.keySmallSlot = new NamespacedKey(plugin, "small_slot");
        this.keyHang = new NamespacedKey(plugin, "hanging");             // 0.41: haengt kopfueber (Nether-Kirche)
        this.keyHangHome = new NamespacedKey(plugin, "hang_home");       // 0.41: haengt sich nach der Jagd wieder auf
    }

    public Balance balance() {
        return this.balance;
    }

    JavaPlugin plugin() {
        return this.plugin;
    }

    /** M1: letzte Beruehrung durch eine kleine Statue je Spieler (Spielzeit-Tick). */
    private final Map<UUID, Long> smallTouches = new HashMap<>();

    /** Darf eine kleine Statue diesen Spieler jetzt treffen? Wenn ja, beginnt die gemeinsame Abklingzeit. */
    boolean claimSmallTouch(Player p, int cooldownTicks) {
        long now = p.getWorld().getGameTime();
        Long last = this.smallTouches.get(p.getUniqueId());
        if (last != null && now - last < cooldownTicks && now >= last) return false;
        this.smallTouches.put(p.getUniqueId(), now);
        return true;
    }

    public StatueAbilities abilities() {
        return this.abilities;
    }

    public void setItems(Balance balance, CustomItems items) {
        this.balance = balance;
        this.items = items;
        this.abilities = new StatueAbilities(this.plugin, this, balance);
    }

    public void setSites(SiteManager sites) {
        this.sites = sites;
    }

    /** Phase 6.7: Herz des Satans einhaengen. {@code angelFactor}: so viel kuerzer ist der Countdown der Engelsstatuen. */
    public void setHeartBearer(java.util.function.Predicate<Player> bearer, double angelFactor) {
        this.heartBearer = bearer == null ? p -> false : bearer;
        this.heartAngelFactor = angelFactor;
    }

    /** Traegt der Spieler das Herz des Satans? */
    public boolean bearsHeart(Player p) {
        return p != null && this.heartBearer.test(p);
    }

    /** Verschont eine Statue dieser Figur den Spieler? (Teufelsstatuen den Traeger des Herzens.) */
    public boolean spares(StatueKind kind, Player p) {
        return kind == StatueKind.TEUFEL && bearsHeart(p);
    }

    /** Anteil des normalen Countdowns, wenn ein Traeger des Herzens eine Engelsstatue weckt. */
    public double heartAngelFactor() {
        return this.heartAngelFactor;
    }

    // ---------------------------------------------------------------- Paket H: Auge des Ophanim, Statue des Satans

    /** BL5: Traeger des Auges des Ophanim (Teufelsstatuen erwachen frueher). */
    private java.util.function.Predicate<Player> eyeBearer = p -> false;
    private double eyeDevilFactor = 1.0;
    /** BL2: Mitte der Fluchtzone (aufgestellte Statue des Satans), in der ein Ort liegt; null ausserhalb. */
    private java.util.function.Function<org.bukkit.Location, org.bukkit.Location> repeller = l -> null;
    private double repelRadius;

    public void setEyeBearer(java.util.function.Predicate<Player> bearer, double devilFactor) {
        this.eyeBearer = bearer == null ? p -> false : bearer;
        this.eyeDevilFactor = devilFactor;
    }

    /** Haelt der Spieler das Auge des Ophanim in einer Hand? */
    public boolean bearsEye(Player p) {
        return p != null && this.eyeBearer.test(p);
    }

    /** Anteil des normalen Countdowns, wenn ein Traeger des Auges eine Teufelsstatue weckt. */
    public double eyeDevilFactor() {
        return this.eyeDevilFactor;
    }

    public void setRepeller(java.util.function.Function<org.bukkit.Location, org.bukkit.Location> repeller, double radius) {
        this.repeller = repeller == null ? l -> null : repeller;
        this.repelRadius = radius;
    }

    /** Liegt der Ort in der Zone einer aufgestellten Statue des Satans? Dann deren Standort, sonst null. */
    public org.bukkit.Location repelledAt(org.bukkit.Location l) {
        return l == null ? null : this.repeller.apply(l);
    }

    public double repelRadius() {
        return this.repelRadius;
    }

    /** SH31 (0.58): Radius je Zonenmitte (Statue des Satans oder Teufelstrophaee in ihrem Umkreis). */
    private java.util.function.ToDoubleFunction<org.bukkit.Location> repelRadiusOf;

    public void setRepelRadiusOf(java.util.function.ToDoubleFunction<org.bukkit.Location> f) {
        this.repelRadiusOf = f;
    }

    /** Radius der Zone mit dieser Mitte (aus {@link #repelledAt}). */
    public double repelRadius(org.bukkit.Location center) {
        return this.repelRadiusOf == null || center == null ? this.repelRadius : this.repelRadiusOf.applyAsDouble(center);
    }

    public Statue get(UUID id) {
        return this.statues.get(id);
    }

    public StatueModels models() {
        return this.models;
    }

    public BlinkTracker blinks() {
        return this.blinks;
    }

    public Collection<Statue> statues() {
        return this.statues.values();
    }

    // =====================================================================
    // Erzeugen und Wiederaufbauen
    // =====================================================================

    /** Neue Statue. Testmodus = jagt den naechsten Spieler im Ueberlebensmodus im Umkreis von 16 Bloecken. */
    public Statue summon(Location at, StatueKind kind, int variant, boolean weathered, boolean testMode) {
        return spawn(at, kind, variant, weathered, testMode, null, -1);
    }

    /** Kleine Statue ohne Ort (Test): jagt den naechsten Spieler im Ueberlebensmodus, kehrt danach hierher zurueck. */
    public Statue summonSmall(Location at, StatueKind kind, int variant) {
        return spawnSmall(at, kind, variant, true, null, -1);
    }

    /** Kleine Statue fuer einen Platz einer Kirche (ruht, bis jemand 10 s in der Kirche ist und nahe kommt). */
    public Statue spawnSmallForSite(Location at, StatueKind kind, int variant, String siteId, int slot) {
        return spawnSmall(at, kind, variant, false, siteId, slot);
    }

    private Statue spawnSmall(Location at, StatueKind kind, int variant, boolean testMode, String siteId, int slot) {
        int v = Math.floorMod(variant, this.models.variantCount(kind, true));
        Zombie body = at.getWorld().spawn(at, Zombie.class, z -> {
            PersistentDataContainer pdc = z.getPersistentDataContainer();
            pdc.set(this.keyKind, PersistentDataType.STRING, kind.id());
            pdc.set(this.keyVariant, PersistentDataType.INTEGER, v);
            pdc.set(this.keyWeathered, PersistentDataType.BOOLEAN, false);
            pdc.set(this.keyPose, PersistentDataType.INTEGER, 0);
            pdc.set(this.keyYaw, PersistentDataType.FLOAT, at.getYaw());
            pdc.set(this.keyTestMode, PersistentDataType.BOOLEAN, testMode);
            pdc.set(this.keySize, PersistentDataType.STRING, "small");
            pdc.set(this.keyHome, PersistentDataType.STRING, at.getX() + ";" + at.getY() + ";" + at.getZ() + ";" + at.getYaw());
            if (siteId != null) {
                pdc.set(this.keySite, PersistentDataType.STRING, siteId);
                pdc.set(this.keySmallSlot, PersistentDataType.INTEGER, slot);
            }
            prepareBody(z);
            double hp = this.balance == null ? 20 : this.balance.smallHealth;
            set(z, Attribute.MAX_HEALTH, hp);
            z.setHealth(hp);
            set(z, Attribute.SCALE, this.balance == null ? 0.85 : this.balance.smallScale);
        });
        return withHealth(adopt(body, true), 20);
    }

    /** Statue fuer einen Sockel einer Kirche bzw. eines Altars (ruht, bis der Ort sie weckt). */
    public Statue spawnForSite(Location at, StatueKind kind, int variant, boolean weathered, String siteId, int socket) {
        return spawn(at, kind, variant, weathered, false, siteId, socket, false);
    }

    /** KO5: mit {@code homeBound} merkt sich die Statue ihren Sockel und kehrt nach der Jagd dorthin zurueck (Kloster). */
    public Statue spawnForSite(Location at, StatueKind kind, int variant, boolean weathered, String siteId, int socket, boolean homeBound) {
        return spawn(at, kind, variant, weathered, false, siteId, socket, homeBound);
    }

    private Statue spawn(Location at, StatueKind kind, int variant, boolean weathered, boolean testMode, String siteId, int socket) {
        return spawn(at, kind, variant, weathered, testMode, siteId, socket, false);
    }

    private Statue spawn(Location at, StatueKind kind, int variant, boolean weathered, boolean testMode, String siteId, int socket,
                         boolean homeBound) {
        int v = Math.floorMod(variant, this.models.variantCount(kind));
        Zombie body = at.getWorld().spawn(at, Zombie.class, z -> {
            PersistentDataContainer pdc = z.getPersistentDataContainer();
            pdc.set(this.keyKind, PersistentDataType.STRING, kind.id());
            pdc.set(this.keyVariant, PersistentDataType.INTEGER, v);
            pdc.set(this.keyWeathered, PersistentDataType.BOOLEAN, weathered);
            pdc.set(this.keyPose, PersistentDataType.INTEGER, 0);
            pdc.set(this.keyYaw, PersistentDataType.FLOAT, at.getYaw());
            pdc.set(this.keyTestMode, PersistentDataType.BOOLEAN, testMode);
            if (siteId != null) {
                pdc.set(this.keySite, PersistentDataType.STRING, siteId);
                pdc.set(this.keySocket, PersistentDataType.INTEGER, socket);
            }
            if (homeBound) pdc.set(this.keyHome, PersistentDataType.STRING, at.getX() + ";" + at.getY() + ";" + at.getZ() + ";" + at.getYaw());
            prepareBody(z);
        });
        return withHealth(adopt(body, true), Statue.MAX_HEALTH);
    }

    /** 0.99.6: Leben je nach Ort. */
    private static Statue withHealth(Statue s, double def) {
        if (s == null) return null;
        double hp = Math.max(1, s.val("health", def));
        set(s.body(), Attribute.MAX_HEALTH, hp);
        s.body().setHealth(hp);
        return s;
    }

    /** Einmalige Einstellungen des unsichtbaren Koerpers. */
    private void prepareBody(Zombie z) {
        z.setAdult();
        z.setSilent(true);
        z.setPersistent(true);
        z.setRemoveWhenFarAway(false);
        z.setCanPickupItems(false);
        z.setCanBreakDoors(false);
        z.setShouldBurnInDay(false);
        z.setDespawnInPeacefulOverride(TriState.FALSE);
        z.setInvisible(true);
        z.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false));
        EntityEquipment eq = z.getEquipment();
        eq.clear();
        set(z, Attribute.MOVEMENT_SPEED, Statue.WALK_SPEED);
        set(z, Attribute.KNOCKBACK_RESISTANCE, 1.0);
        set(z, Attribute.SPAWN_REINFORCEMENTS, 0.0);
        set(z, Attribute.FOLLOW_RANGE, 128.0);
        double hp = this.balance == null ? Statue.MAX_HEALTH : this.balance.statueHealth;
        set(z, Attribute.MAX_HEALTH, hp);
        set(z, Attribute.ARMOR, 0.0);           // Schaden regelt das Plugin (Spitzhacke, Waffenfaktor)
        set(z, Attribute.STEP_HEIGHT, 1.0);
        z.setHealth(hp);
        // G5: Koerpergroesse (mittlere Statuen bleiben Standard bei 1, damit sie durch Tueren passen)
        if (this.balance != null && Math.abs(this.balance.statueBodyScale - 1.0) > 0.01) set(z, Attribute.SCALE, this.balance.statueBodyScale);
        z.setCollidable(false);
    }

    private static void set(LivingEntity z, Attribute attr, double value) {
        AttributeInstance inst = z.getAttribute(attr);
        if (inst != null) inst.setBaseValue(value);
    }

    private boolean isStatueBody(Entity e) {
        return e instanceof Zombie && e.getPersistentDataContainer().has(this.keyKind, PersistentDataType.STRING);
    }

    /** Zombie mit Statuen-Daten uebernehmen: KI leeren, Displays aufbauen. */
    private Statue adopt(Zombie body, boolean fresh) {
        Statue existing = this.statues.get(body.getUniqueId());
        if (existing != null) return existing;
        // Veraltete Kopie? (Ort kennt inzwischen eine andere Statue, z. B. weil diese zerfiel, waehrend ihr Chunk entladen war)
        String siteId = body.getPersistentDataContainer().get(this.keySite, PersistentDataType.STRING);
        Site site = this.sites == null ? null : this.sites.site(siteId);
        int socket = body.getPersistentDataContainer().getOrDefault(this.keySocket, PersistentDataType.INTEGER, -1);
        int smallSlot = body.getPersistentDataContainer().getOrDefault(this.keySmallSlot, PersistentDataType.INTEGER, -1);
        boolean stale = site != null && (smallSlot >= 0 ? !site.isCurrentSmall(body.getUniqueId().toString(), smallSlot)
                : !site.isCurrent(body.getUniqueId().toString(), socket));
        if (!fresh && stale) {
            body.remove();
            return null;
        }
        org.bukkit.Bukkit.getMobGoals().removeAllGoals(body);
        body.setTarget(null);
        body.setInvisible(true);
        body.setCollidable(false);
        set(body, Attribute.ARMOR, 0.0);                       // Statuen aus Phase 1 hatten Ruestung 6
        Statue s = new Statue(this, body);
        if (this.balance != null) {                            // G5: Koerpergroesse aus balance.yml (auch fuer alte Statuen)
            set(body, Attribute.SCALE, s.isSmall() ? this.balance.smallScale : this.balance.statueBodyScale);
        }
        if (!fresh && site != null && smallSlot < 0) {         // Ziel kommt vom Ort (kann sich geaendert haben)
            String t = site.targetOf(socket);
            s.setTarget(null, t == null ? null : UUID.fromString(t));
        }
        this.statues.put(body.getUniqueId(), s);
        s.spawnDisplays();
        return s;
    }

    private void forget(UUID id) {
        Statue s = this.statues.remove(id);
        if (s != null) s.removeDisplays();
        if (this.abilities != null) this.abilities.forget(id);
    }

    /** Beim Start: Statuen in bereits geladenen Chunks uebernehmen, verwaiste Displays entfernen. */
    public void adoptLoaded() {
        for (World w : this.plugin.getServer().getWorlds()) {
            for (Entity e : w.getEntities()) handleLoaded(e);
        }
    }

    private void handleLoaded(Entity e) {
        if (isStatueBody(e)) adopt((Zombie) e, false);
        else if (e instanceof ItemDisplay && e.getPersistentDataContainer().has(this.keyPart, PersistentDataType.STRING)) {
            String owner = e.getPersistentDataContainer().get(this.keyPart, PersistentDataType.STRING);
            Statue s = this.statues.get(UUID.fromString(owner));
            if (s == null || !s.body().isValid()) e.remove();
        }
    }

    public void shutdown() {
        if (this.abilities != null) this.abilities.shutdown();
        for (Statue s : this.statues.values()) s.removeDisplays();
        this.statues.clear();
    }

    public void remove(Statue s) {
        forget(s.body().getUniqueId());
        s.body().remove();
    }

    public SiteManager sites() {
        return this.sites;
    }

    // =====================================================================
    // Tick
    // =====================================================================

    public void tick() {
        if (this.abilities != null) this.abilities.tick();
        this.statues.values().removeIf(s -> {
            if (s.body().isValid()) return false;
            s.removeDisplays();
            return true;
        });
        if (this.statues.isEmpty()) return;

        // 1. Wer sieht welche Statue (mit offenen Augen)?
        Map<Statue, List<Player>> seers = new HashMap<>();
        Map<Player, Integer> staring = new HashMap<>();
        Set<Player> silenced = new HashSet<>();
        boolean silenceTick = ++this.age % 10 == 0;
        for (Statue s : List.copyOf(this.statues.values())) {
            List<Player> list = new ArrayList<>();
            boolean dark = !s.glows() && Sight.isInDarkness(s.body());
            boolean awake = s.isAwake();
            int rate = awake && s.isRaging() ? 2 : 1;
            for (Player p : s.body().getWorld().getPlayers()) {
                if (awake && !s.isSmall() && silenceTick && p.getLocation().distanceSquared(s.body().getLocation()) <= SILENCE_RADIUS * SILENCE_RADIUS) {
                    silenced.add(p);
                }
                if (this.blinks.isBlinking(p)) continue;
                if (!Sight.canSee(p, s.body(), dark)) continue;
                list.add(p);
                if (awake && !s.isSmall()) staring.merge(p, rate, Math::max);   // kleine Statuen loesen kein Blinzeln aus
            }
            seers.put(s, list);
        }
        // Stille: Musik, Wetter, Umgebung und Tiere verstummen in der Naehe einer wachen Statue.
        for (Player p : silenced) {
            p.stopSound(SoundCategory.MUSIC);
            p.stopSound(SoundCategory.WEATHER);
            p.stopSound(SoundCategory.AMBIENT);
            p.stopSound(SoundCategory.NEUTRAL);
            p.stopSound(SoundCategory.RECORDS);
        }

        // 2. Blinzeln: wer zu lange eine wache Statue anstarrt, schliesst kurz die Augen.
        Set<Player> blinkedNow = new HashSet<>();
        for (Player p : this.plugin.getServer().getOnlinePlayers()) {
            Integer rate = staring.get(p);
            if (this.blinks.tick(p, rate != null, rate == null ? 1 : rate)) blinkedNow.add(p);
        }

        // 3. Statuen bewegen: gesehen = einfrieren. Hat gerade der letzte Beobachter geblinzelt -> Satz.
        for (Map.Entry<Statue, List<Player>> e : seers.entrySet()) {
            if (!e.getKey().body().isValid()) continue;
            List<Player> before = e.getValue();
            boolean seenNow = false;
            for (Player p : before) {
                if (!blinkedNow.contains(p)) { seenNow = true; break; }
            }
            boolean leap = !seenNow && !before.isEmpty();
            e.getKey().tick(seenNow, leap);
        }
    }

    // =====================================================================
    // Ereignisse
    // =====================================================================

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        // erst im naechsten Tick: waehrend des Ladens keine neuen Entitaeten in den Chunk setzen
        List<Entity> loaded = List.copyOf(event.getEntities());
        this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
            for (Entity e : loaded) {
                if (e.isValid()) handleLoaded(e);
            }
        });
    }

    @EventHandler
    public void onEntitiesUnload(EntitiesUnloadEvent event) {
        for (Entity e : event.getEntities()) {
            if (isStatueBody(e)) forget(e.getUniqueId());
        }
    }

    @EventHandler
    public void onRemove(EntityRemoveEvent event) {
        if (isStatueBody(event.getEntity()) && event.getCause() != EntityRemoveEvent.Cause.UNLOAD
                && event.getCause() != EntityRemoveEvent.Cause.PLAYER_QUIT) {
            forget(event.getEntity().getUniqueId());
        }
    }

    /**
     * Verwundbar nur durch Spieler. 0.99.6: Spitzhacken treffen immer, aber nur mit halbem Grundschaden (+ Effizienz),
     * alle anderen Waffen prallen ab. Unter Zerfall treffen Spitzhacken voll (Multiplikator * Angriffsschaden + Effizienz)
     * und die anderen Waffen mit einem Anteil. Ein Treffer weckt eine ruhende Statue sofort.
     * /kill und das Aus der Welt wirken immer.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!isStatueBody(event.getEntity())) return;
        EntityDamageEvent.DamageCause c = event.getCause();
        if (c == EntityDamageEvent.DamageCause.KILL || c == EntityDamageEvent.DamageCause.VOID
                || c == EntityDamageEvent.DamageCause.WORLD_BORDER) return;
        LivingEntity body = (LivingEntity) event.getEntity();
        Player attacker = attackingPlayer(event);
        Statue statue = this.statues.get(body.getUniqueId());
        if (attacker != null && statue != null && (statue.isSmall() || statue.isDecayed()
                || isPickaxeHit(attacker, (EntityDamageByEntityEvent) event))) {
            double factor = statue.val("other-weapon-factor", statue.isSmall() ? 0.5 : 0.25);
            double pick = statue.isSmall() || statue.isDecayed() ? statue.val("pickaxe-multiplier", this.balance.pickaxeMultiplier)
                    : statue.val("pickaxe-base-factor", 0.5);
            double dmg = statueDamage(attacker, (EntityDamageByEntityEvent) event, factor, pick);
            if (statue.isSmall() && statue.isDecayed()) dmg *= this.balance.smallDecayMultiplier;   // Zerfall: kleine nehmen mehr
            event.setDamage(dmg);
            statue.onHurt();
            if (!statue.isSmall()) {
                wake(statue, attacker);                                                            // 0.99.6
                statue.onDecayedHit(attacker, event.getFinalDamage());                             // M5
            }
            return;
        }
        event.setCancelled(true);
        if (attacker != null) {
            body.getWorld().playSound(body.getLocation().add(0, 1, 0), "forgotten_ruins:statue.immune", SoundCategory.HOSTILE, 1.0f,
                    0.6f + java.util.concurrent.ThreadLocalRandom.current().nextFloat() * 0.2f);
        }
    }

    /** Spieler hinter dem Schaden: direkt oder als Schuetze eines Geschosses. */
    static Player attackingPlayer(EntityDamageEvent event) {
        if (!(event instanceof EntityDamageByEntityEvent ev)) return null;
        if (ev.getDamager() instanceof Player p) return p;
        return ev.getDamageSource().getCausingEntity() instanceof Player p ? p : null;
    }

    /**
     * Schaden gegen eine verwundbare Statue. Nahkampf mit Spitzhacke: (Multiplikator * Angriffsschaden + Effizienz),
     * skaliert wie der Vanilla-Treffer (Aufladung, Volltreffer). Alles andere: Anteil des normalen Schadens.
     */
    /** 0.26: Schaden gegen einen verwundbaren Boss aus Stein (Michael), nach denselben Regeln wie bei Statuen. */
    public double weaponDamage(Player attacker, EntityDamageByEntityEvent event) {
        return statueDamage(attacker, event, this.balance.otherWeaponFactor, this.balance.pickaxeMultiplier);
    }

    private static boolean isPickaxeHit(Player attacker, EntityDamageByEntityEvent event) {
        return event.getDamager() == attacker && event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK
                && Tag.ITEMS_PICKAXES.isTagged(attacker.getInventory().getItemInMainHand().getType());
    }

    private double statueDamage(Player attacker, EntityDamageByEntityEvent event, double otherFactor, double pickaxeFactor) {
        double raw = event.getDamage();
        ItemStack hand = attacker.getInventory().getItemInMainHand();
        if (isPickaxeHit(attacker, event)) {
            AttributeInstance atk = attacker.getAttribute(Attribute.ATTACK_DAMAGE);
            double full = atk == null ? raw : Math.max(1.0, atk.getValue());
            int efficiency = hand.getEnchantmentLevel(Enchantment.EFFICIENCY);
            return (pickaxeFactor * full + efficiency) * (raw / full);
        }
        return raw * otherFactor;
    }

    /**
     * Wurftrank des Zerfalls: alle Statuen im Spritzbereich (wie bei Vanilla 4 Bloecke) werden verwundbar.
     * Der Trank hat keine Vanilla-Effekte; Vanilla spielt nur Splash-Partikel in seiner Farbe ab. Deshalb
     * ProjectileHitEvent statt PotionSplashEvent (das feuert ohne Effekte nicht).
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPotionHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof ThrownPotion potion)) return;
        if (this.items == null || !this.items.is(potion.getItem(), CustomItems.Type.DECAY_POTION)) return;
        Location hit = potion.getLocation();
        Set<Statue> affected = new HashSet<>();
        if (event.getHitEntity() != null) {
            Statue direct = this.statues.get(event.getHitEntity().getUniqueId());
            if (direct != null) affected.add(direct);
        }
        for (Statue st : this.statues.values()) {
            if (st.body().getWorld() != hit.getWorld()) continue;
            if (st.body().getBoundingBox().expand(4.0, 2.0, 4.0).contains(hit.toVector())) affected.add(st);
        }
        for (Statue st : affected) st.applyDecay((int) Math.round(st.val("decay-seconds", this.balance.decayTicks / 20.0) * 20));
        boolean michael = this.sites != null && this.sites.decaySplash(hit, this.balance.decayTicks);   // 0.26
        if (this.balance.decayWakesInstantly && potion.getShooter() instanceof Player thrower) wakeByDecay(affected, thrower);
        if (potion.getShooter() instanceof Player p && !michael) {         // 0.99.2: im Kampf gegen Michael/Behemoth kein Text
            p.sendActionBar(!affected.isEmpty()
                    ? Component.translatable("message.forgotten_ruins.decay.hit", Component.text(affected.size()))
                    : Component.translatable("message.forgotten_ruins.decay.miss"));
        }
    }

    /**
     * M4: Wurftrank des Zerfalls auf eine ruhende Statue weckt sie sofort. Statuen eines Ortes wecken den ganzen Ort
     * (Countdown entfaellt, der Werfer wird gejagt), Statuen ohne Ort und kleine Statuen jagen den Werfer.
     */
    private void wakeByDecay(Set<Statue> affected, Player thrower) {
        if (!Statue.isHuntable(thrower)) return;
        for (Statue st : affected) wake(st, thrower);
    }

    /** 0.99.6: ruhende Statue wecken (Wurftrank oder Treffer): Sie jagt sofort diesen Spieler. */
    private void wake(Statue st, Player by) {
        if (!Statue.isHuntable(by) || st.targetId() != null || spares(st.kind(), by)) return;
        String siteId = st.siteId();
        Site site = this.sites == null || siteId == null ? null : this.sites.site(siteId);
        if (site != null && !st.isSmall()) site.wakeStatue(st, by);
        else st.awaken(by);
    }

    /**
     * Getoetet: kein Zombie-Loot, sondern (nur wenn ein Spieler sie getoetet hat) Trophaee oder Waffe.
     * Gehoert sie zu einem Ort, erfaehrt der es (Respawn nach 1 Tag bzw. Altar erloest).
     */
    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        if (!isStatueBody(event.getEntity())) return;
        event.getDrops().clear();
        event.setDroppedExp(0);
        Location at = event.getEntity().getLocation();
        at.getWorld().playSound(at, "minecraft:block.stone.break", SoundCategory.HOSTILE, 1.5f, 0.6f);
        at.getWorld().spawnParticle(org.bukkit.Particle.BLOCK, at.clone().add(0, 1.2, 0), 60, 0.4, 0.9, 0.4, 0,
                org.bukkit.Material.STONE.createBlockData());
        PersistentDataContainer pdc = event.getEntity().getPersistentDataContainer();
        boolean small = "small".equals(pdc.get(this.keySize, PersistentDataType.STRING));
        Statue dying = this.statues.get(event.getEntity().getUniqueId());                           // 0.99.6: Werte je Ort
        if (event.getEntity().getKiller() != null && this.items != null) {
            if (small) {
                event.setDroppedExp(5);
                if (java.util.concurrent.ThreadLocalRandom.current().nextDouble()
                        < (dying == null ? this.balance.smallDecayDropChance : dying.val("decay-potion-drop-chance", 0.5))) {
                    event.getDrops().add(this.items.decayPotion());
                }
            } else {
                event.setDroppedExp(30);
                event.getDrops().addAll(rollDrops(pdc, dying));
                if (this.killListener != null) {
                    StatueKind kind = StatueKind.byId(pdc.getOrDefault(this.keyKind, PersistentDataType.STRING, "engel"));
                    this.killListener.onKilled(event.getEntity().getKiller(), kind,
                            pdc.getOrDefault(this.keyVariant, PersistentDataType.INTEGER, 0), at);
                }
            }
        }
        String site = pdc.get(this.keySite, PersistentDataType.STRING);
        if (site != null && this.sites != null) {
            if (small) this.sites.onSmallKilled(site, pdc.getOrDefault(this.keySmallSlot, PersistentDataType.INTEGER, -1));
            else this.sites.onStatueKilled(site, pdc.getOrDefault(this.keySocket, PersistentDataType.INTEGER, -1), event.getEntity().getLocation());
        }
        forget(event.getEntity().getUniqueId());
    }

    /**
     * MB4 (0.27): Trophaee (gleiche Figur, Variante, verwahrlost) mit trophy-drop-chance (50 %) und unabhaengig davon
     * ein Trank des Zerfalls mit decay-potion-drop-chance (75 %). Engelsschwert und Teufelsaxt gibt es nur noch von
     * den Mini-Bossen (Michael bzw. Behemoth).
     */
    private List<ItemStack> rollDrops(PersistentDataContainer pdc, Statue st) {
        StatueKind kind = StatueKind.byId(pdc.getOrDefault(this.keyKind, PersistentDataType.STRING, "engel"));
        java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
        List<ItemStack> out = new java.util.ArrayList<>();
        if (r.nextDouble() < (st == null ? this.balance.totemDropChance : st.val("trophy-drop-chance", 0.5))) {
            out.add(this.items.trophy(kind, pdc.getOrDefault(this.keyVariant, PersistentDataType.INTEGER, 0),
                    pdc.getOrDefault(this.keyWeathered, PersistentDataType.BOOLEAN, false)));
        }
        if (r.nextDouble() < (st == null ? this.balance.statueDecayDropChance : st.val("decay-potion-drop-chance", 0.9))) out.add(this.items.decayPotion());
        return out;
    }

    /** Figuren, deren Statuen den Spieler gerade jagen (Statuen eines Ortes, auch in entladenen Chunks, und ohne Ort). */
    public Set<StatueKind> huntersOf(Player p) {
        Set<StatueKind> hunters = this.sites == null ? new HashSet<>() : this.sites.huntersOf(p.getUniqueId());
        for (Statue s : this.statues.values()) {
            if (p.getUniqueId().equals(s.targetId())) hunters.add(s.kind());
        }
        return hunters;
    }

    /** Wer gejagt wird, kann nicht schlafen. */
    @EventHandler(ignoreCancelled = true)
    public void onBed(PlayerBedEnterEvent event) {
        Player p = event.getPlayer();
        Set<StatueKind> hunters = huntersOf(p);
        if (hunters.isEmpty()) return;
        event.setCancelled(true);
        String key = hunters.size() > 1 ? "both" : hunters.iterator().next().id();
        p.sendActionBar(Component.translatable("message.forgotten_ruins.hunted." + key));
        Statue.whisperBehind(p);
    }

    /** Letzte Portal-Meldung je Spieler (Spielzeit), damit das Stehen im Portal nicht jede Sekunde fluestert. */
    private final Map<UUID, Long> portalNotices = new HashMap<>();

    /** SH27 (0.57): Wer von einer Statue gejagt wird, kommt durch kein Netherportal. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPortal(org.bukkit.event.player.PlayerPortalEvent event) {
        if (this.balance != null && !this.balance.huntedPortalBlock) return;
        if (event.getCause() != org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.NETHER_PORTAL) return;
        Player p = event.getPlayer();
        if (!Statue.isHuntable(p)) return;
        Set<StatueKind> hunters = huntersOf(p);
        if (hunters.isEmpty()) return;
        event.setCancelled(true);
        long now = p.getWorld().getGameTime();
        Long last = this.portalNotices.get(p.getUniqueId());
        if (last != null && now - last < 100 && now >= last) return;
        this.portalNotices.put(p.getUniqueId(), now);
        String key = hunters.size() > 1 ? "both" : hunters.iterator().next().id();
        p.sendActionBar(Component.translatable("message.forgotten_ruins.hunted.portal." + key));
        Statue.whisperBehind(p);
    }

    /** Statue zu einem Koerper (oder null). */
    public Statue statueOf(Entity e) {
        return e == null ? null : this.statues.get(e.getUniqueId());
    }

    /** SH29 (0.57): ein Spieler hat eine mittlere Statue besiegt (Figur, Variante, Ort des Todes). */
    public interface KillListener { void onKilled(Player killer, StatueKind kind, int variant, Location where); }
    private KillListener killListener;

    public void setKillListener(KillListener l) {
        this.killListener = l;
    }

    @EventHandler(ignoreCancelled = true)
    public void onCombust(EntityCombustEvent event) {
        if (isStatueBody(event.getEntity())) event.setCancelled(true);
    }

    /** Kein Ertrinken zum Drowned, keine Verwandlung. */
    @EventHandler(ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {
        if (isStatueBody(event.getEntity())) event.setCancelled(true);
    }

    /** Der Zombie-Koerper soll nie selbst angreifen. */
    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetEvent event) {
        if (isStatueBody(event.getEntity())) event.setCancelled(true);
    }

    /** Testmodus-Statuen (ohne Ort): stirbt ihr Ziel auf andere Weise, hoeren sie auf. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(org.bukkit.event.entity.PlayerDeathEvent event) {
        UUID dead = event.getPlayer().getUniqueId();
        for (Statue s : this.statues.values()) {
            if (s.siteId() == null && dead.equals(s.targetId())) s.setTarget(null);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.blinks.forget(event.getPlayer().getUniqueId());
        this.smallTouches.remove(event.getPlayer().getUniqueId());
        this.portalNotices.remove(event.getPlayer().getUniqueId());
    }

    /** Naechste Statue zu einem Ort (fuer Testbefehle). */
    public Statue nearest(Location at, double maxDistance) {
        Statue best = null;
        double bestD = maxDistance * maxDistance;
        for (Statue s : this.statues.values()) {
            if (s.body().getWorld() != at.getWorld()) continue;
            double d = s.body().getLocation().distanceSquared(at);
            if (d <= bestD) { bestD = d; best = s; }
        }
        return best;
    }
}
