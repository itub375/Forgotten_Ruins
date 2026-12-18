package de.patrick.forgottenruins.servant;

import de.patrick.forgottenruins.Balance;
import de.patrick.forgottenruins.statue.StatueKind;
import de.patrick.forgottenruins.statue.StatueManager;
import de.patrick.forgottenruins.statue.StatueModels;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.util.TriState;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Phase 6.3: verwaltet alle Diener. Erzeugt sie, tickt sie und ihre Effekte und kuemmert sich um Schaden und Tod.
 * <p>
 * Diener werden nicht gespeichert: Wird ihr Chunk entladen oder der Server beendet, verschwinden sie. Sie gehoeren
 * immer zu einer laufenden Welle (Phase 6.4), und ein abgebrochener Kampf wird ohnehin zurueckgesetzt.
 * Fuer 6.4 gibt es Gruppen ({@link #spawn(Location, StatueKind, int, Player, String)}, {@link #count(String)},
 * {@link #removeGroup(String)}) und Benachrichtigungen beim Tod ({@link #onDeath(Consumer)}).
 */
public final class ServantManager implements Listener {

    private final JavaPlugin plugin;
    private final StatueManager statues;
    private final Balance balance;
    private final ServantEffects effects;
    private final Map<UUID, Servant> servants = new LinkedHashMap<>();
    private final List<Consumer<Servant>> deathListeners = new ArrayList<>();

    final NamespacedKey keyKind, keyVariant, keyTarget, keyGroup, keyPart;

    public ServantManager(JavaPlugin plugin, StatueManager statues, Balance balance) {
        this.plugin = plugin;
        this.statues = statues;
        this.balance = balance;
        this.effects = new ServantEffects(this);
        this.keyKind = new NamespacedKey(plugin, "servant_kind");
        this.keyVariant = new NamespacedKey(plugin, "servant_variant");
        this.keyTarget = new NamespacedKey(plugin, "servant_target");
        this.keyGroup = new NamespacedKey(plugin, "servant_group");
        this.keyPart = new NamespacedKey(plugin, "servant_part_of");
    }

    Balance balance() {
        return this.balance;
    }

    /** Reichweite der Lichtbaelle der Diener-Engel (balance.yml servants.angel.light-balls.range). */
    public double lightBallRange() {
        return this.balance.lightBallServantRange;
    }

    /** Werte eines normalen Dieners dieser Figur (balance.yml). */
    public ServantOptions defaultOptions(StatueKind kind, int variant) {
        return ServantOptions.servant(this.balance, kind, variant);
    }

    public StatueModels models() {
        return this.statues.models();
    }

    public ServantEffects effects() {
        return this.effects;
    }

    public boolean itemFlip() {
        return this.statues.itemFlip;
    }

    public Servant get(UUID id) {
        return this.servants.get(id);
    }

    public Collection<Servant> servants() {
        return this.servants.values();
    }

    public String effectSummary() {
        return this.effects.summary();
    }

    // =====================================================================
    // Erzeugen
    // =====================================================================

    /**
     * Neuer Diener.
     * @param target Spieler, den er angreift; null = der naechste Spieler im Ueberlebensmodus
     * @param group  Kennung der Welle bzw. Arena (Phase 6.4), darf null sein
     */
    public Servant spawn(Location at, StatueKind kind, int variant, Player target, String group) {
        int v = Math.floorMod(variant, this.statues.models().variantCount(kind));
        return spawn(at, kind, v, target, group, ServantOptions.servant(this.balance, kind, v));
    }

    /**
     * Diener mit eigenen Einstellungen, z. B. der Platzhalter-Boss aus Phase 6.4 (gross, mehrere Faehigkeiten).
     */
    public Servant spawn(Location at, StatueKind kind, int variant, Player target, String group, ServantOptions opts) {
        int v = Math.floorMod(variant, this.statues.models().variantCount(kind));
        Zombie body = at.getWorld().spawn(at, Zombie.class, z -> {
            PersistentDataContainer pdc = z.getPersistentDataContainer();
            pdc.set(this.keyKind, PersistentDataType.STRING, kind.id());
            pdc.set(this.keyVariant, PersistentDataType.INTEGER, v);
            if (group != null) pdc.set(this.keyGroup, PersistentDataType.STRING, group);
            if (target != null) pdc.set(this.keyTarget, PersistentDataType.STRING, target.getUniqueId().toString());
            prepareBody(z, kind, v, opts);
        });
        org.bukkit.Bukkit.getMobGoals().removeAllGoals(body);
        body.setTarget(null);
        Servant s = new Servant(this, body, kind, v, opts);
        this.servants.put(body.getUniqueId(), s);
        s.spawnDisplays();
        appear(body, kind);
        return s;
    }

    private void prepareBody(Zombie z, StatueKind kind, int variant, ServantOptions opts) {
        z.setAdult();
        z.setSilent(true);
        z.setPersistent(false);                         // nicht speichern, siehe Klassenbeschreibung
        z.setRemoveWhenFarAway(false);
        z.setCanPickupItems(false);
        z.setCanBreakDoors(false);
        z.setShouldBurnInDay(false);
        z.setDespawnInPeacefulOverride(TriState.FALSE);
        z.setInvisible(true);
        z.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false));
        z.getEquipment().clear();
        z.customName(opts.name());
        z.setCustomNameVisible(false);
        set(z, Attribute.MAX_HEALTH, opts.health());
        z.setHealth(opts.health());
        // Phase 4: eigenes Tempo je Figur (servants.figures.<seite>.v<n>.speed-factor), z. B. Engel V4/V5 und Teufel V4 langsam
        double speed = this.balance.servantSpeed * (opts.boss() ? 1.0 : ServantOptions.figureValue(kind, variant, "speed-factor", 1.0));
        set(z, Attribute.MOVEMENT_SPEED, speed);
        set(z, Attribute.FOLLOW_RANGE, Math.max(32.0, opts.followRange() + 8));
        set(z, Attribute.KNOCKBACK_RESISTANCE, opts.boss() ? 1.0 : 0.3);
        // Trefferbox mitwachsen lassen (normale Diener: Zombiegroesse mal hitboxes.servants.body-scale, G5)
        double hitbox = opts.scale() / Math.max(0.1, this.balance.servantScale) * this.balance.servantBodyScale;
        if (Math.abs(hitbox - 1.0) > 0.01) set(z, Attribute.SCALE, hitbox);
        set(z, Attribute.SPAWN_REINFORCEMENTS, 0.0);
        set(z, Attribute.ARMOR, 4.0);
        set(z, Attribute.STEP_HEIGHT, 1.0);
        z.setCollidable(true);
    }

    private static void set(LivingEntity e, Attribute attr, double value) {
        AttributeInstance inst = e.getAttribute(attr);
        if (inst != null) inst.setBaseValue(value);
    }

    /** Erscheinen: Engel in einem Lichtblitz, Teufel aus Glut und Rauch. */
    private static void appear(Zombie body, StatueKind kind) {
        Location at = body.getLocation();
        World w = at.getWorld();
        if (kind == StatueKind.ENGEL) {
            w.spawnParticle(Particle.END_ROD, at.clone().add(0, 1.0, 0), 30, 0.3, 1.0, 0.3, 0.06);
            w.spawnParticle(Particle.FLASH, at.clone().add(0, 1.2, 0), 1, 0, 0, 0, 0, Color.fromRGB(255, 240, 200));
            w.playSound(at, "minecraft:block.amethyst_block.resonate", SoundCategory.HOSTILE, 1.2f, 1.4f);
            w.playSound(at, "minecraft:block.beacon.activate", SoundCategory.HOSTILE, 0.6f, 1.8f);
        } else {
            w.spawnParticle(Particle.FLAME, at.clone().add(0, 0.3, 0), 30, 0.5, 0.2, 0.5, 0.04);
            w.spawnParticle(Particle.LARGE_SMOKE, at.clone().add(0, 1.0, 0), 20, 0.4, 0.8, 0.4, 0.02);
            w.spawnParticle(Particle.LAVA, at.clone().add(0, 0.3, 0), 6, 0.4, 0.1, 0.4, 0);
            w.playSound(at, "minecraft:entity.blaze.shoot", SoundCategory.HOSTILE, 1.0f, 0.5f);
            w.playSound(at, "minecraft:block.soul_sand.break", SoundCategory.HOSTILE, 1.0f, 0.5f);
        }
    }

    /**
     * DI7: Figuren, die an einer Stelle erscheinen duerfen (Liste in balance.yml, z. B. [0, 1, 2, 3, 4, 5] oder [v3, v4]),
     * nur solche mit Modell. Fehlt die Liste, alle vorhandenen. Nie leer.
     */
    public List<Integer> figurePool(String path, StatueKind kind) {
        int count = Math.max(1, this.statues.models().servantVariantCount(kind));
        List<Integer> out = new ArrayList<>();
        List<?> raw = de.patrick.forgottenruins.BalanceFile.root().getList(path);
        if (raw != null) {
            for (Object o : raw) {
                String t = String.valueOf(o).trim().toLowerCase(java.util.Locale.ROOT);
                if (t.startsWith("v")) t = t.substring(1);
                try {
                    int v = Integer.parseInt(t);
                    if (v >= 0 && v < count && !out.contains(v)) out.add(v);
                } catch (NumberFormatException ignored) {
                    // ungueltiger Eintrag
                }
            }
        }
        if (out.isEmpty()) for (int v = 0; v < count; v++) out.add(v);
        return out;
    }

    /**
     * 0.82 (Wunsch 08.12.): ausgeglichene Mischung. Unter {@code mixPath} steht je Figur (Name wie „morax“ oder „v4“)
     * {@code weight} (wie oft im Verhaeltnis, Standard 1), {@code max} (hoechstens so viele je Welle – Zahl oder Liste je
     * Welle) und {@code alive-max} (hoechstens so viele gleichzeitig am Leben, fuer Nachschub und Beschwoerung).
     * Erlaubt sind nur Figuren aus {@code poolPath}. Ist alles ausgereizt, kommt die Figur mit dem hoechsten Gewicht.
     * @param wave  Welle (1, 2, …) fuer {@code max}; 0 = ohne Wellengrenze
     * @param alive schon lebende Figuren je Variante (fuer {@code alive-max}); null = ohne
     */
    public List<Integer> mixFigures(String mixPath, String poolPath, StatueKind kind, int n, int wave,
                                    Map<Integer, Integer> alive) {
        List<Integer> pool = figurePool(poolPath, kind);
        var sec = de.patrick.forgottenruins.BalanceFile.root().getConfigurationSection(mixPath);
        Map<Integer, Double> weight = new java.util.HashMap<>();
        Map<Integer, Integer> cap = new java.util.HashMap<>(), aliveCap = new java.util.HashMap<>();
        boolean shares = false;
        for (int v : pool) {
            weight.put(v, 1.0);
            if (sec == null) continue;
            var f = figureSection(sec, kind, v);
            if (f == null) continue;
            // 0.83: „share“ (Anteil, z. B. 0.3 = 30 %) ersetzt das Gewicht
            weight.put(v, Math.max(0, f.isSet("share") ? f.getDouble("share") : f.getDouble("weight", 1.0)));
            if (f.isSet("share")) shares = true;
            if (wave > 0) {
                List<Integer> list = f.getIntegerList("max");
                if (!list.isEmpty()) cap.put(v, list.get(Math.min(list.size(), wave) - 1));
                else if (f.isInt("max")) cap.put(v, f.getInt("max"));
            }
            if (alive != null && f.isInt("alive-max")) aliveCap.put(v, f.getInt("alive-max"));
        }
        java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
        if (shares && alive == null && n > 0) {
            // 0.83 (Tabelle 09.12.): feste Aufteilung nach Anteil – jede Figur bekommt Anteil x n, gerundet
            // (groesste Reste zuerst, damit die Summe genau n ist); keine Obergrenzen
            double total = 0;
            for (int v : pool) total += weight.get(v);
            if (total > 0) {
                List<Integer> out = new ArrayList<>();
                List<double[]> rest = new ArrayList<>();
                for (int v : pool) {
                    double exact = n * weight.get(v) / total;
                    int k = (int) Math.floor(exact + 1e-9);
                    for (int i = 0; i < k; i++) out.add(v);
                    rest.add(new double[] {exact - k + r.nextDouble() * 1e-6, v});
                }
                rest.sort((a, b) -> Double.compare(b[0], a[0]));
                for (int i = 0; out.size() < n && i < rest.size(); i++) out.add((int) rest.get(i)[1]);
                java.util.Collections.shuffle(out);
                return out;
            }
        }
        Map<Integer, Integer> used = new java.util.HashMap<>();
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double total = 0;
            List<Integer> cand = new ArrayList<>();
            for (int v : pool) {
                int u = used.getOrDefault(v, 0);
                if (cap.containsKey(v) && u >= cap.get(v)) continue;
                if (aliveCap.containsKey(v) && u + (alive == null ? 0 : alive.getOrDefault(v, 0)) >= aliveCap.get(v)) continue;
                if (weight.get(v) <= 0) continue;
                cand.add(v);
                total += weight.get(v);
            }
            int pick;
            if (cand.isEmpty()) {
                // alles ausgereizt: die haeufigste Figur ohne Grenze, sonst die mit dem hoechsten Gewicht
                pick = pool.getFirst();
                double best = -1;
                for (int v : pool) {
                    double wv = weight.get(v) + (cap.containsKey(v) || aliveCap.containsKey(v) ? 0 : 1000);
                    if (wv > best) { best = wv; pick = v; }
                }
            } else {
                double x = r.nextDouble(total);
                pick = cand.getLast();
                for (int v : cand) {
                    x -= weight.get(v);
                    if (x < 0) { pick = v; break; }
                }
            }
            used.merge(pick, 1, Integer::sum);
            out.add(pick);
        }
        java.util.Collections.shuffle(out);
        return out;
    }

    /** Eintrag einer Figur in einer Mischung: unter ihrem Namen („morax“) oder „v4“ / „4“. */
    private static org.bukkit.configuration.ConfigurationSection figureSection(
            org.bukkit.configuration.ConfigurationSection sec, StatueKind kind, int v) {
        String name = de.patrick.forgottenruins.statue.Figures.name(kind, v).toLowerCase(java.util.Locale.ROOT);
        for (String key : sec.getKeys(false)) {
            String k = key.trim().toLowerCase(java.util.Locale.ROOT);
            if (k.equals(name) || k.equals("v" + v) || k.equals(String.valueOf(v))) return sec.getConfigurationSection(key);
        }
        return null;
    }

    /** 0.82: lebende Diener einer Gruppe je Variante (fuer {@code alive-max}). */
    public Map<Integer, Integer> aliveByVariant(String group) {
        Map<Integer, Integer> out = new java.util.HashMap<>();
        for (Servant s : this.servants.values()) {
            if (!s.body().isValid() || s.body().isDead() || !group.equals(s.group())) continue;
            out.merge(s.variant(), 1, Integer::sum);
        }
        return out;
    }

    /** DI7: zufaellige Figur aus {@link #figurePool}. */
    public int pickFigure(String path, StatueKind kind) {
        List<Integer> pool = figurePool(path, kind);
        return pool.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(pool.size()));
    }

    // =====================================================================
    // Gruppen (fuer die Wellen in Phase 6.4)
    // =====================================================================

    /** AR4 (0.60): naechster moeglicher Schuss je Gruppe der Balkon-Engel (Servertick), damit sie nacheinander schiessen. */
    private final Map<String, Integer> postShotAt = new java.util.HashMap<>();

    /** AR4: darf ein Balkon-Engel dieser Gruppe jetzt schiessen? */
    // 0.65 (Wunsch 9/10): Posten-Engel halten inne (Schuesse bzw. Chor), waehrend Ophaniel zurueckkehrt
    private final Set<String> holdShots = new java.util.HashSet<>(), holdSongs = new java.util.HashSet<>();

    /** Schuss-Engel und/oder Chor einer Gruppe anhalten bzw. wieder freigeben. */
    public void holdPosts(String group, boolean shots, boolean songs) {
        if (shots) this.holdShots.add(group); else this.holdShots.remove(group);
        if (songs) this.holdSongs.add(group); else this.holdSongs.remove(group);
    }

    boolean songsHeld(String group) {
        return this.holdSongs.contains(group);
    }

    /** Chor der Gruppe beginnt sofort ein Lied (auch wenn gerade niemand zu heilen ist). */
    public void choirStartNow(String group) {
        this.holdSongs.remove(group);
        Choir c = this.choirs.get(group);
        if (c != null) c.startNow();
        else this.forceSoon.add(group);
    }

    private final Set<String> forceSoon = new java.util.HashSet<>();

    boolean postShotReady(String group) {
        if (group == null) return true;
        if (this.holdShots.contains(group)) return false;
        return org.bukkit.Bukkit.getCurrentTick() >= this.postShotAt.getOrDefault(group, 0);
    }

    /** AR4: ein Balkon-Engel hat geschossen; die anderen warten mindestens gapTicks. */
    void postShot(String group, int gapTicks) {
        if (group == null) return;
        this.postShotAt.put(group, org.bukkit.Bukkit.getCurrentTick() + Math.max(0, gapTicks));
    }

    /** AR3 (0.60): lebende Diener einer Gruppe auf diesem Posten ("balcony", "choir"). */
    public List<Servant> posted(String group, String post) {
        List<Servant> out = new ArrayList<>();
        for (Servant s : this.servants.values()) {
            if (s.body().isValid() && !s.body().isDead() && group.equals(s.group()) && post.equals(s.post())) out.add(s);
        }
        return out;
    }

    /** Lebende Diener einer Gruppe. */
    public int count(String group) {
        int n = 0;
        for (Servant s : this.servants.values()) {
            if (s.body().isValid() && !s.body().isDead() && !s.isBoss() && group.equals(s.group())) n++;
        }
        return n;
    }

    /** Alle Diener einer Gruppe verschwinden (ohne Beute, ohne Benachrichtigung). */
    public int removeGroup(String group) {
        int n = 0;
        for (Servant s : List.copyOf(this.servants.values())) {
            if (group.equals(s.group())) {
                vanish(s);
                n++;
            }
        }
        return n;
    }

    /** Alle Diener verschwinden. */
    public int removeAll() {
        int n = this.servants.size();
        for (Servant s : List.copyOf(this.servants.values())) vanish(s);
        this.effects.clear();
        return n;
    }

    public void remove(Servant s) {
        vanish(s);
    }

    private void vanish(Servant s) {
        Location at = s.body().getLocation().add(0, 1, 0);
        at.getWorld().spawnParticle(s.kind() == StatueKind.ENGEL ? Particle.END_ROD : Particle.LARGE_SMOKE, at, 12, 0.3, 0.6, 0.3, 0.02);
        forget(s.body().getUniqueId());
        s.body().remove();
    }

    /** Wird aufgerufen, wenn ein Diener stirbt (nicht bei {@link #removeGroup}/{@link #removeAll}). */
    public void onDeath(Consumer<Servant> listener) {
        this.deathListeners.add(listener);
    }

    public Servant nearest(Location at, double maxDistance) {
        Servant best = null;
        double bestD = maxDistance * maxDistance;
        for (Servant s : this.servants.values()) {
            if (s.body().getWorld() != at.getWorld()) continue;
            double d = s.body().getLocation().distanceSquared(at);
            if (d <= bestD) { bestD = d; best = s; }
        }
        return best;
    }

    // =====================================================================
    // Tick
    // =====================================================================

    public void tick() {
        this.servants.values().removeIf(s -> {
            if (s.body().isValid() && !s.body().isDead()) return false;
            s.removeDisplays();
            return true;
        });
        for (Servant s : List.copyOf(this.servants.values())) s.tick();
        tickChoirs();
        this.effects.tick();
    }

    /** 0.60.1: ein Dirigent je Gruppe mit Chor-Engeln (alle singen gemeinsam dasselbe Lied). */
    private final Map<String, Choir> choirs = new java.util.HashMap<>();

    private void tickChoirs() {
        for (Servant s : this.servants.values()) {
            String g = s.group();
            if (g != null && "choir".equals(s.post()) && !this.choirs.containsKey(g)) {
                Choir c = new Choir(this, g);
                if (this.forceSoon.remove(g)) c.startNow();
                this.choirs.put(g, c);
            }
        }
        this.choirs.values().removeIf(c -> !c.tick());
    }

    /** Nach /fr debug itemflip */
    public void refreshAll() {
        for (Servant s : this.servants.values()) s.refresh();
    }

    public void shutdown() {
        for (Servant s : List.copyOf(this.servants.values())) {
            s.removeDisplays();
            s.body().remove();
        }
        this.servants.clear();
        this.effects.clear();
    }

    private void forget(UUID id) {
        Servant s = this.servants.remove(id);
        if (s != null) s.removeDisplays();
    }

    private boolean isServantBody(Entity e) {
        return e instanceof Zombie && e.getPersistentDataContainer().has(this.keyKind, PersistentDataType.STRING);
    }

    // =====================================================================
    // Ereignisse
    // =====================================================================

    /**
     * Teufel sind gegen Feuer und Lava immun, Engel gegen Fallschaden. Diener verletzen einander nicht.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!isServantBody(event.getEntity())) return;
        Servant s = this.servants.get(event.getEntity().getUniqueId());
        StatueKind kind = s != null ? s.kind()
                : StatueKind.byId(event.getEntity().getPersistentDataContainer().getOrDefault(this.keyKind, PersistentDataType.STRING, "engel"));
        String c = event.getCause().name();
        boolean fire = switch (c) {
            case "FIRE", "FIRE_TICK", "LAVA", "HOT_FLOOR", "CAMPFIRE" -> true;
            default -> false;
        };
        if (kind == StatueKind.TEUFEL && fire) {
            event.setCancelled(true);
            event.getEntity().setFireTicks(0);
            return;
        }
        if ((kind == StatueKind.ENGEL && c.equals("FALL")) || c.equals("SUFFOCATION") || c.equals("DROWNING")
                || (c.equals("FALL") && s != null && s.flies())) {
            event.setCancelled(true);
            return;
        }
        if (event instanceof EntityDamageByEntityEvent ev) {
            Entity src = ev.getDamageSource().getCausingEntity();
            if (src != null && isServantBody(src)) {
                // SH2/SH3 (0.49.0): Teufel pruegeln sich, machen einander aber nur einen Teil des Schadens (25 %).
                // Alles andere zwischen Dienern (Engel, Bosse, Flaechenangriffe) bleibt wirkungslos.
                Servant from = this.servants.get(src.getUniqueId());
                boolean brawl = from != null && s != null && from.brawlHitting() && !s.isBoss()
                        && from.kind() == StatueKind.TEUFEL && kind == StatueKind.TEUFEL;
                if (!brawl) {
                    event.setCancelled(true);
                    return;
                }
                event.setDamage(event.getDamage() * Math.max(0, de.patrick.forgottenruins.BalanceFile.d("servants.devil.damage-to-devils", 0.25)));
            }
            // DI1: Schutzschild eines Engels V3 – Treffer von vorne richten nur einen Teil des Schadens an
            if (s != null && s.shielded()) {
                Entity direct = ev.getDamageSource().getDirectEntity();
                Entity from = direct != null ? direct : src;
                Location origin = from != null ? from.getLocation() : ev.getDamageSource().getSourceLocation();
                if (s.shieldBlocks(origin)) {
                    event.setDamage(event.getDamage() * (1.0 - Servant.shieldReduction()));
                    s.shieldHit(origin);
                }
            }
        }
    }

    /**
     * SH2 (0.49.0): Lebensraub. Teufel heilen sich um einen Anteil des Schadens, den sie austeilen (Spieler, Mobs,
     * andere Teufel; alles, was ihnen als Verursacher zugerechnet wird). Nicht der Boss (Satan bekommt eigene Werte).
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLifesteal(EntityDamageByEntityEvent event) {
        Entity src = event.getDamageSource().getCausingEntity();
        if (src == null || src == event.getEntity()) return;
        Servant s = this.servants.get(src.getUniqueId());
        if (s == null || s.kind() != StatueKind.TEUFEL || s.isBoss() || event.getFinalDamage() <= 0) return;
        double share = de.patrick.forgottenruins.BalanceFile.d("servants.devil.lifesteal", 0.05);
        if (share <= 0) return;
        Zombie body = s.body();
        if (!body.isValid() || body.isDead()) return;
        AttributeInstance max = body.getAttribute(Attribute.MAX_HEALTH);
        double cap = max != null ? max.getValue() : body.getHealth();
        if (body.getHealth() >= cap) return;
        body.setHealth(Math.min(cap, body.getHealth() + event.getFinalDamage() * share));
        body.getWorld().spawnParticle(Particle.DUST, body.getLocation().add(0, 1.2, 0), 4, 0.3, 0.5, 0.3, 0,
                new Particle.DustOptions(Color.fromRGB(150, 10, 20), 1.0f));
    }

    /**
     * SH3: Darf ein Teufel dieses Wesen in einer Rauferei angreifen? Alle Mobs und andere Teufel-Diener, aber nichts,
     * was dem Plugin gehoert (Bosse, Statuen, Fliegen des Zauberbuchs, Engel).
     */
    /** 0.52.2: Ziel zum Umherlaufen in der Arena (nicht am Rand) fuer Teufel ohne Ziel; vom Bosskampf gesetzt. */
    public java.util.function.Function<org.bukkit.Location, org.bukkit.Location> arenaWander;

    boolean brawlTarget(org.bukkit.entity.Mob m) {
        Servant other = this.servants.get(m.getUniqueId());
        if (other != null) return other.kind() == StatueKind.TEUFEL && !other.isBoss();
        if (isServantBody(m)) return false;
        String ns = this.keyKind.getNamespace();
        for (NamespacedKey k : m.getPersistentDataContainer().getKeys()) if (k.getNamespace().equals(ns)) return false;
        if (m instanceof Zombie z && z.isInvisible() && z.isSilent()) return false;       // Koerper von Statuen und Bossen
        return !m.isInvulnerable();
    }

    /** Getroffen: kurz rot aufleuchten, eigenes Geraeusch (der Koerper ist stumm). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        Servant s = this.servants.get(event.getEntity().getUniqueId());
        if (s == null || event.getFinalDamage() <= 0) return;
        s.flash();
        s.markHurt();                                                    // 0.29.5: fuer Raphaels Schild
        // DI2: ein Treffer eines Spielers bricht das Lied des Engels V4 ab
        if (event instanceof EntityDamageByEntityEvent ev && ev.getDamageSource().getCausingEntity() instanceof Player p) {
            s.struckByPlayer(p);
        }
        Location at = s.body().getLocation().add(0, 1, 0);
        if (s.kind() == StatueKind.ENGEL) {
            at.getWorld().playSound(at, "minecraft:block.amethyst_block.hit", SoundCategory.HOSTILE, 1.2f, 0.9f);
            at.getWorld().playSound(at, "minecraft:entity.allay.hurt", SoundCategory.HOSTILE, 0.8f, 0.6f);
        } else {
            at.getWorld().playSound(at, "minecraft:entity.blaze.hurt", SoundCategory.HOSTILE, 1.0f, 0.6f);
        }
    }

    /** Tod: keine Zombie-Beute, nur etwas Erfahrung, wenn ein Spieler ihn besiegt hat. */
    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        if (!isServantBody(event.getEntity())) return;
        event.getDrops().clear();
        Servant dying = this.servants.get(event.getEntity().getUniqueId());
        int exp = dying != null ? dying.options().experience() : this.balance.servantExperience;
        event.setDroppedExp(event.getEntity().getKiller() != null ? exp : 0);
        Location at = event.getEntity().getLocation().add(0, 1, 0);
        World w = at.getWorld();
        Servant s = this.servants.get(event.getEntity().getUniqueId());
        boolean angel = s != null ? s.kind() == StatueKind.ENGEL
                : "engel".equals(event.getEntity().getPersistentDataContainer().get(this.keyKind, PersistentDataType.STRING));
        if (angel) {
            w.spawnParticle(Particle.END_ROD, at, 40, 0.4, 0.9, 0.4, 0.08);
            w.spawnParticle(Particle.FLASH, at, 1, 0, 0, 0, 0, Color.WHITE);
            w.playSound(at, "minecraft:block.amethyst_cluster.break", SoundCategory.HOSTILE, 1.4f, 0.8f);
            w.playSound(at, "minecraft:entity.allay.death", SoundCategory.HOSTILE, 1.0f, 0.6f);
        } else {
            w.spawnParticle(Particle.LARGE_SMOKE, at, 30, 0.4, 0.8, 0.4, 0.03);
            w.spawnParticle(Particle.LAVA, at, 8, 0.4, 0.5, 0.4, 0);
            w.spawnParticle(Particle.FLAME, at, 20, 0.4, 0.8, 0.4, 0.04);
            w.playSound(at, "minecraft:entity.blaze.death", SoundCategory.HOSTILE, 1.2f, 0.6f);
        }
        if (s != null) {
            for (Consumer<Servant> l : this.deathListeners) {
                try {
                    l.accept(s);
                } catch (RuntimeException e) {
                    this.plugin.getLogger().warning("Fehler nach dem Tod eines Dieners: " + e);
                }
            }
        }
        forget(event.getEntity().getUniqueId());
    }

    /** Der Zombie-Koerper sucht sich nie selbst ein Ziel; das macht der Diener. */
    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetEvent event) {
        if (isServantBody(event.getEntity())) event.setCancelled(true);
    }

    /** Teufel brennen nie. Engel brennen nicht in der Sonne, wohl aber durch Feuerwaffen. */
    @EventHandler(ignoreCancelled = true)
    public void onCombust(EntityCombustEvent event) {
        if (!isServantBody(event.getEntity())) return;
        boolean devil = "teufel".equals(event.getEntity().getPersistentDataContainer().get(this.keyKind, PersistentDataType.STRING));
        if (devil || !(event instanceof EntityCombustByEntityEvent)) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {
        if (isServantBody(event.getEntity())) event.setCancelled(true);
    }

    @EventHandler
    public void onEntitiesUnload(EntitiesUnloadEvent event) {
        // Diener sind nicht persistent: sie werden mit dem Chunk verworfen, hier gehen nur ihre Displays mit.
        for (Entity e : event.getEntities()) {
            if (isServantBody(e)) forget(e.getUniqueId());
        }
    }

    @EventHandler
    public void onRemove(EntityRemoveEvent event) {
        if (isServantBody(event.getEntity())) forget(event.getEntity().getUniqueId());
    }

    /** Uebrig gebliebene Koerper oder Displays (z. B. nach einem Absturz des Servers) entfernen. */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        List<Entity> loaded = List.copyOf(event.getEntities());
        this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
            for (Entity e : loaded) {
                if (!e.isValid()) continue;
                if (isServantBody(e) && !this.servants.containsKey(e.getUniqueId())) e.remove();
                else if (e instanceof ItemDisplay && e.getPersistentDataContainer().has(this.keyPart, PersistentDataType.STRING)) {
                    String owner = e.getPersistentDataContainer().get(this.keyPart, PersistentDataType.STRING);
                    if (!this.servants.containsKey(UUID.fromString(owner))) e.remove();
                }
            }
        });
    }

    /** Beim Start: Reste aus einem frueheren Lauf entfernen. */
    public void cleanupLoaded() {
        for (World w : this.plugin.getServer().getWorlds()) {
            for (Entity e : w.getEntities()) {
                if (isServantBody(e)) e.remove();
                else if (e instanceof ItemDisplay && e.getPersistentDataContainer().has(this.keyPart, PersistentDataType.STRING)) e.remove();
            }
        }
    }
}
