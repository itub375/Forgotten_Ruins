package de.patrick.forgottenruins.site;

import de.patrick.forgottenruins.statue.Figures;
import de.patrick.forgottenruins.statue.Statue;
import de.patrick.forgottenruins.statue.StatueKind;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Lightable;
import org.bukkit.entity.Player;
import org.bukkit.loot.LootTable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Ein Ort in der Welt: Kirche oder Waldaltar. Haelt die Statuen auf den Sockeln, startet Countdowns,
 * verteilt Ziele, fuellt Truhen nach und setzt sich nach einem Minecraft-Tag zurueck.
 */
public final class Site {

    /** Countdown, wenn balance.yml fehlt (Altar). Kirche und Friedhof haben eigene Werte (M2, M3). */
    public static final int COUNTDOWN_TICKS = 60 * 20;
    public static final long DAY = 24000L;
    public static final int MIDNIGHT_TICK = 18000;
    public static final int TOLLS = 12, TOLL_INTERVAL = 40;
    public static final float TOLL_VOLUME = 6.0f;
    public static final int MISSING_GRACE_SECONDS = 30;

    private final SiteManager manager;
    public final SiteType type;
    public final SiteData data;
    public final Placement placement;
    private final List<Integer> candleOrder;
    private final int[] missingSeconds;
    private final int[] smallMissingSeconds;
    /** Kleine Statuen: wie lange (Ticks) ist ein Spieler schon ununterbrochen in der Kirche? */
    private final java.util.Map<UUID, Integer> insideTicks = new java.util.HashMap<>();
    private int age;
    /** MB2 (0.25): Michael auf seinem Sockel in der Bosshalle; im Nether-Kloster seit 0.38 Behemoth (MB5). */
    private de.patrick.forgottenruins.boss.MichaelFigure michael;
    /** 0.26 (MB1): laufender Kampf gegen den Mini-Boss (0.39: Michael oder Behemoth), null wenn er ruht. */
    private de.patrick.forgottenruins.boss.MiniBoss michaelFight;
    /** So viele Ticks ist schon kein Kaempfer mehr in der Halle. */
    private int michaelEmpty;
    /** TP11 (0.69): Michaels Tod laeuft (etwa 8 s), danach Sieg; null sonst. */
    private de.patrick.forgottenruins.boss.MiniBossDeath michaelDeath;   // TP11 Michael, TP10 (0.71) Behemoth
    /** Nach dem Test-Tod erscheint Michael erst ab diesem Alter wieder auf dem Sockel. */
    private int michaelHold;
    /** Test: Dauer eines Haltungswechsels (Ticks). */
    private static final int BLEND_TICKS = 10;
    /** Test (/fr michael posen): naechste Haltung in so vielen Ticks, 0 = aus. */
    private int michaelCycle;
    private boolean bedCache;
    private long bedCheckedAt = Long.MIN_VALUE;

    Site(SiteManager manager, SiteType type, SiteData data) {
        this.manager = manager;
        this.type = type;
        this.data = data;
        Layout l = manager.layout(type, data);
        this.placement = new Placement(data.ox, data.oy, data.oz, data.rot, l.sizeX, l.sizeZ, l.sizeY, data.flip);
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < l.candles.size(); i++) order.add(i);
        Collections.shuffle(order, new Random(data.id.hashCode()));
        this.candleOrder = order;
        this.missingSeconds = new int[l.sockets.size()];
        this.smallMissingSeconds = new int[l.smalls.size()];
        this.leash = new int[l.sockets.size()];
        if (data.mazeChests == null) data.mazeChests = new ArrayList<>();
        if (data.smalls == null) data.smalls = new ArrayList<>();
        while (data.smalls.size() < l.smalls.size()) data.smalls.add(new SiteData.SocketData());
    }

    public Layout layout() {
        return this.manager.layout(this.type, this.data);
    }

    public World world() {
        return Bukkit.getWorld(UUID.fromString(this.data.world));
    }

    /** GR3: Welt des Ortes (gespeichert, bei alten Orten aus der Welt). */
    public Realm realm() {
        return Realm.of(this.data.realm, world());
    }

    /** GR1: Schluessel unter {@code sites.figures} fuer diesen Ortstyp. */
    public static String figurePlace(SiteType type) {
        return switch (type) {
            case CHURCH -> Figures.CHURCH;
            case GRAVEYARD -> Figures.GRAVEYARD;
            case MONASTERY -> Figures.MONASTERY;
            default -> Figures.SHRINE;
        };
    }

    /**
     * Figur auf diesem Sockel: Altar und Friedhof wuerfeln sie beim Anlegen, die Kirche nimmt sie aus dem Bauplan.
     * GR2: In der Oberwelt sind es immer Engel, im Nether immer Teufel (auch bei aelteren Orten).
     */
    public StatueKind socketKind(Layout.Socket ls) {
        StatueKind k;
        if (this.type.randomKind() && this.data.shrineKind != null) k = StatueKind.byId(this.data.shrineKind);
        else k = StatueKind.byId(ls == null || ls.kind() == null ? "engel" : ls.kind());
        return Figures.forRealm(realm(), k);
    }

    public Block heart() {
        return this.placement.block(world(), layout().heart);
    }

    /** 0.41 (NE8): haengt der Ort kopfueber an einer Hoehlendecke? */
    public boolean flipped() {
        return this.placement.flip();
    }

    /**
     * 0.41: Fuesse eines Spielers (Welt-y), umgerechnet in die aufrecht stehende Vorlage. Kopfueber steht man auf der
     * Decke eines Raumes; gerechnet wird, als stuende man aufrecht auf seinem Boden. Aufrecht unveraendert.
     */
    double uprightFeet(double y) {
        return flipped() ? 2.0 * this.data.oy + layout().sizeY - y - 1.8 : y;
    }

    /** 0.41: Welt-y eines Blocks der Vorlage, umgerechnet wie {@link #uprightFeet}. */
    int uprightBlock(int y) {
        return flipped() ? 2 * this.data.oy + layout().sizeY - 1 - y : y;
    }

    public Block socketBlock(int i) {
        return this.placement.block(world(), layout().sockets.get(i).block());
    }

    /** Herz und alle Sockel liegen in geladenen Chunks. */
    public boolean isLoaded() {
        World w = world();
        if (w == null) return false;
        if (!isLoaded(w, layout().heart)) return false;
        for (Layout.Socket s : layout().sockets) if (!isLoaded(w, s.block())) return false;
        return true;
    }

    private boolean isLoaded(World w, Layout.Vec v) {
        Block b = this.placement.block(w, v);   // getBlockAt laedt nichts, rechnet nur Koordinaten
        return w.isChunkLoaded(b.getX() >> 4, b.getZ() >> 4);
    }

    private long now() {
        return world().getFullTime();
    }

    // =====================================================================
    // Tick (nur wenn geladen)
    // =====================================================================

    void tick() {
        this.age++;
        World w = world();
        if (!this.data.terrainDone && this.age % 100 == 1) terrainDone();   // 0.36: alte Orte ohne Gelaendeanpassung
        else if (this.data.terrainDone && wantsAnnex() && this.age % 100 == 2) {
            Bukkit.getScheduler().runTask(this.manager.plugin(), () -> {   // Kirchen aus 0.8.x bekommen ihren Friedhof nach
                if (this.data.annex == null) this.manager.attachGraveyard(this);
            });
        }
        if (this.data.terrainDone && this.age % 100 == 3) decorate(w);

        if (this.data.state == SiteData.State.COUNTDOWN && this.type != SiteType.MONASTERY) {   // Kloster, Festung: mazeTick
            this.data.countdown--;
            updateCandlesForCountdown();
            if (this.data.countdown % 20 == 0 && this.type != SiteType.SHRINE) collectParticipants(w);
            if (this.data.countdown <= 0) startHunt(w);
            this.manager.markDirty();
        }
        if (this.type == SiteType.CHURCH && this.data.state == SiteData.State.HUNTING) {
            checkMidnight(w);
            if (this.age % 20 == 10) churchFatigue(w);
        }
        if (this.type == SiteType.MONASTERY && this.data.state == SiteData.State.HUNTING) checkMidnight(w);

        if (this.michael != null) this.michael.tick();                   // 0.25.1: Ueberblendung ueber das Skelett
        if (this.type == SiteType.MONASTERY) michaelTick(w);              // 0.26: Kampf
        if (this.michaelCycle > 0 && this.michael != null && --this.michaelCycle == 0) cycleMichael();

        if (this.age % 20 != 0) return;

        if (this.type == SiteType.MONASTERY) ensureMichael(w);
        for (int i = 0; i < this.data.sockets.size(); i++) ensureStatue(w, i);
        for (int i = 0; i < layout().smalls.size(); i++) ensureSmall(w, i);
        if (!layout().smalls.isEmpty()) wakeSmalls(w);

        switch (this.data.state) {
            case IDLE -> {
                if (this.type == SiteType.MONASTERY) break;               // 0.99.6: eigene Regeln je Bereich, mazeTick
                if (this.type == SiteType.SHRINE && this.data.redeemed) break;
                List<Player> entering = switch (this.type) {
                    case CHURCH -> cellarPlayers(w);
                    case SHRINE -> shrineIntruders(w);
                    case GRAVEYARD -> areaPlayers(w);
                    case MONASTERY -> mazePlayers(w);
                };
                entering.removeIf(this::sparedByAll);                // Herz des Satans: nur Teufel da -> nichts regt sich
                entering = stayed(this.dwell, entering, triggerTicks(basePath()));   // 0.99.6: erst nach trigger-seconds
                if (this.type == SiteType.SHRINE && entering.size() > 1) entering = new ArrayList<>(entering.subList(0, 1));
                if (!entering.isEmpty() && hasStatueOnSocket()) {
                    this.data.participants.clear();
                    for (Player p : entering) this.data.participants.add(p.getUniqueId().toString());
                    this.data.state = SiteData.State.COUNTDOWN;
                    this.data.countdown = countdownTicks();
                    this.dwell.clear();
                    this.hastened = false;
                    hastenForHeart(entering);
                    if (this.type == SiteType.CHURCH) {
                        w.playSound(heart().getLocation(), "forgotten_ruins:church.stir", SoundCategory.AMBIENT, 1.0f, 0.7f);
                    } else if (this.type == SiteType.GRAVEYARD) {
                        w.playSound(socketBlock(0).getLocation(), "forgotten_ruins:church.stir", SoundCategory.AMBIENT, 0.7f, 1.0f);
                    }
                    this.manager.markDirty();
                }
            }
            case HUNTING -> {
                if (this.type == SiteType.MONASTERY) break;               // eigene Regeln: mazeTick
                boolean allBack = true;
                for (SiteData.SocketData s : this.data.sockets) if (s.target != null) allBack = false;
                if (allBack) {
                    this.data.state = SiteData.State.IDLE;
                    this.data.participants.clear();
                    relightCandles(w);
                    this.manager.markDirty();
                }
            }
            default -> { }
        }

        if (this.type == SiteType.MONASTERY) mazeTick(w);
        if (this.age % 200 == 0) maybeRefill(w);
    }

    // =====================================================================
    // Statuen auf den Sockeln
    // =====================================================================

    private boolean hasStatueOnSocket() {
        for (SiteData.SocketData s : this.data.sockets) if (s.statue != null) return true;
        return false;
    }

    private void ensureStatue(World w, int i) {
        SiteData.SocketData s = this.data.sockets.get(i);
        if (this.type == SiteType.SHRINE && this.data.redeemed) return;
        Block socket = socketBlock(i);
        if (!socket.getChunk().isEntitiesLoaded()) return;
        if (s.statue == null) {
            if (s.respawnAt > now()) return;
            if (s.respawnAt > 0 && hasBed(w)) return;             // Bett-Regel: kein Respawn nach dem Toeten
            spawnStatue(w, i);
            return;
        }
        Statue st = this.manager.statues().get(UUID.fromString(s.statue));
        if (st != null || s.target != null) {
            this.missingSeconds[i] = 0;                            // geladen, oder auf der Jagd irgendwo unterwegs
        } else if (++this.missingSeconds[i] >= MISSING_GRACE_SECONDS) {
            spawnStatue(w, i);                                     // verschollen (z. B. per Befehl entfernt)
        }
    }

    private void spawnStatue(World w, int i) {
        Layout.Socket ls = layout().sockets.get(i);
        Location at = this.placement.stand(w, ls);
        StatueKind kind;
        int variant;
        boolean weathered;
        kind = socketKind(ls);                                             // GR2
        if (this.type.randomKind()) {
            // Figur gewechselt (aeltere Orte vor der Welt-Regel): Variante neu wuerfeln, damit es sie auch gibt
            if (!kind.id().equals(this.data.shrineKind)) {
                this.data.shrineKind = kind.id();
                this.data.shrineVariant = Figures.pick(figurePlace(this.type), kind, this.manager.statues().models());
            }
            variant = this.data.shrineVariant;
            weathered = true;
        } else {
            int fixed = i < layout().socketVariants.size() ? layout().socketVariants.get(i) : -1;   // 0.23.1: feste Figur
            variant = fixed >= 0 && Figures.exists(kind, fixed, this.manager.statues().models())
                    ? fixed : Figures.pick(figurePlace(this.type), kind, this.manager.statues().models());   // GR1
            weathered = false;
        }
        // KO5: Labyrinth-Statuen kennen ihren Sockel und kehren nach der Jagd dorthin zurueck
        Statue st = this.manager.statues().spawnForSite(flipped() ? at.clone().subtract(0, 2.0, 0) : at, kind, variant, weathered,
                this.data.id, i, this.type == SiteType.MONASTERY);
        if (flipped()) st.hangFrom(at);                                    // 0.41 (NE11): haengt kopfueber unter dem Sockel
        SiteData.SocketData s = this.data.sockets.get(i);
        s.statue = st.body().getUniqueId().toString();
        s.target = null;
        s.respawnAt = 0;
        this.missingSeconds[i] = 0;
        this.manager.markDirty();
    }

    // =====================================================================
    // Michael (MB2, 0.25 Schritt 1: Statue auf dem Sockel, Haltungen per Befehl)
    // =====================================================================

    private void ensureMichael(World w) {
        Layout.Socket ls = layout().boss;
        if (ls == null) return;
        Block b = this.placement.block(w, ls.block());
        if (!b.getChunk().isEntitiesLoaded()) return;
        if (this.data.michaelDefeated || this.michaelFight != null) return;   // 0.26
        if (this.michaelDeath != null || this.age < this.michaelHold) return;   // TP11: Tod bzw. Test-Ueberrest
        if (this.michael != null && this.michael.isValid()) return;
        if (this.michael != null) this.michael.remove();
        this.michael = null;
        var models = this.manager.statues().models();
        if (isBehemoth()) {                                               // 0.38 (MB5): im Nether-Kloster wacht Behemoth
            this.michael = de.patrick.forgottenruins.boss.BehemothFigure.create(models,
                    de.patrick.forgottenruins.BalanceFile.d("behemoth.scale", 1.0));
        } else {
            var model = de.patrick.forgottenruins.boss.MichaelFigure.model(models);
            if (model != null) this.michael = new de.patrick.forgottenruins.boss.MichaelFigure(model, models.rig("michael"),
                    de.patrick.forgottenruins.statue.StatueModels.Finish.NORMAL,
                    de.patrick.forgottenruins.BalanceFile.d("michael.scale", 1.0));
        }
        if (this.michael == null) return;
        Location at = this.placement.stand(w, ls);
        this.michael.spawn(at, at.getYaw(), guardPose(), this.manager.statues().itemFlip);
        this.michaelCycle = 0;
    }

    /** 0.39: Behemoth statt Michael (Nether-Kloster)? */
    private boolean isBehemoth() {
        return realm() == Realm.NETHER;
    }

    /** Name des Mini-Bosses dieses Klosters. */
    public String miniBossName() {
        return isBehemoth() ? "Behemoth" : "Michael";
    }

    private net.kyori.adventure.text.format.TextColor miniBossColor() {
        return net.kyori.adventure.text.format.TextColor.color(isBehemoth() ? 0xE0502C : 0xF2E6B0);
    }

    private int guardPose() {
        return isBehemoth() ? de.patrick.forgottenruins.boss.BehemothFigure.POSE_GUARD : de.patrick.forgottenruins.boss.MichaelFigure.POSE_GUARD;
    }

    private List<String> poseNames() {
        return isBehemoth() ? de.patrick.forgottenruins.boss.BehemothFigure.POSE_NAMES : de.patrick.forgottenruins.boss.MichaelFigure.POSE_NAMES;
    }

    // ---- 0.26 (MB1/MB2): Kampf

    /** Im Kasten {x0,x1,y0,y1,z0,z1} des Bauplans? */
    private boolean inBox(int[] box, Location l) {
        if (box == null || l.getWorld() != world()) return false;
        int[] p = local(l);
        boolean in = p[0] >= box[0] && p[0] <= box[1] && p[1] >= box[2] && p[1] <= box[3] && p[2] >= box[4] && p[2] <= box[5];
        // 0.55 (Festung): Hof ist kein Rechteck; Kasten und Maske der Hofsaeulen
        if (in && layout().hallMask != null && (box == layout().hall || box == layout().arena)) in = layout().hallMask.contains(p[0], p[2]);
        return in;
    }

    /** Bosshalle mit Empore. */
    public boolean inHall(Location l) {
        return inBox(layout().hall, l);
    }

    private List<Player> hallFighters(World w, boolean arenaOnly) {
        List<Player> out = new ArrayList<>();
        for (Player p : w.getPlayers()) {
            if (p.isDead() || !huntable(p)) continue;
            if (arenaOnly ? inBox(layout().arena, p.getLocation()) : inHall(p.getLocation())) out.add(p);
        }
        return out;
    }

    private void michaelTick(World w) {
        if (layout().hall == null || layout().boss == null) return;
        if (this.michaelDeath != null) {                                    // TP11: Todesanimation, danach Sieg
            if (this.michaelDeath.tick()) finishMichaelDeath(w, false);
            return;
        }
        if (this.michaelFight != null) {
            this.michaelFight.tick();
            if (!this.michaelFight.body().isValid() && !this.michaelFight.body().isDead()) {
                failMichael(w, false);                                     // Koerper weg (Chunk, Befehl): wie Niederlage
                return;
            }
            if (hallFighters(w, false).isEmpty()) {
                if (++this.michaelEmpty >= de.patrick.forgottenruins.BalanceFile.ticks((isBehemoth() ? "behemoth" : "michael") + ".fail-seconds", 3)) failMichael(w, true);
            } else {
                this.michaelEmpty = 0;
            }
            return;
        }
        if (this.data.gateClosed && this.age % 20 == 7) {                   // nach Absturz/Neustart mitten im Kampf
            setGate(w, false);
            this.manager.markDirty();
        }
        if (this.data.michaelDefeated || this.age % 5 != 0) return;
        if (this.michael == null || !this.michael.isValid() || this.michael.blending()) return;
        List<Player> on = hallFighters(w, true);
        if (!on.isEmpty()) startMichael(w, on);
    }

    /** Ein Spieler betritt die Treppe: Fallgitter faellt, Michael erwacht. */
    public boolean startMichael(World w, List<Player> who) {
        if (this.michaelFight != null || this.data.michaelDefeated || this.michael == null || !this.michael.isValid()) return false;
        this.michaelCycle = 0;
        setGate(w, true);
        Layout.Socket ls = layout().boss;
        Location home = this.placement.stand(w, ls);
        var arena = new de.patrick.forgottenruins.boss.MichaelBoss.Arena() {
            @Override public boolean inHall(Location l) { return Site.this.inHall(l); }
            @Override public List<Player> fighters() { return hallFighters(world(), false); }
            @Override public Location home() { return Site.this.placement.stand(world(), layout().boss); }
            @Override public void protect(Block b, boolean on) { Site.this.manager.protect(b, on); }   // 0.39: Magma-Risse
        };
        boolean flip = this.manager.statues().itemFlip;
        this.michaelFight = isBehemoth()
                ? new de.patrick.forgottenruins.boss.BehemothBoss(arena, this.michael, de.patrick.forgottenruins.boss.BehemothBoss.Config.load(),
                        flip, this.manager.keyMichael(), this.data.id)
                : new de.patrick.forgottenruins.boss.MichaelBoss(arena, this.michael, de.patrick.forgottenruins.boss.MichaelBoss.Config.load(),
                        flip, this.manager.keyMichael(), this.data.id);
        this.michaelEmpty = 0;
        for (Player p : hallFighters(w, false)) {
            p.showTitle(net.kyori.adventure.title.Title.title(Component.text(miniBossName(), miniBossColor()),
                    Component.text("erwacht", net.kyori.adventure.text.format.NamedTextColor.GRAY)));
        }
        this.manager.markDirty();
        return true;
    }

    /**
     * Michael ist tot: Gitter auf, nie wieder. TP11 (0.69): Michael spielt erst seinen Tod (etwa 8 s), das Schwert
     * bleibt als Beutetruhe stecken; Gitter, Titel und Erfolge kommen am Ende ({@link #finishMichaelDeath}).
     * Behemoth (TP10 offen) faellt wie bisher sofort und hinterlaesst eine Truhe.
     */
    public void onMichaelDeath() {
        if (this.michaelFight == null) return;
        World w = world();
        Location fell = this.michaelFight.body().getLocation();
        if (this.manager.remnants() != null && this.michael != null && this.michael.isValid()
                && de.patrick.forgottenruins.BalanceFile.b((isBehemoth() ? "behemoth" : "michael") + ".death-animation", true)) {
            this.michaelFight.remove();                                      // Leiste weg, Koerper weg (er ist tot)
            this.michaelFight = null;
            this.michaelCycle = 0;
            this.data.michaelDefeated = true;                                // auch bei Absturz mitten im Tod kein neuer Kampf
            this.manager.markDirty();
            this.michaelDeath = newDeath(false);
            return;
        }
        this.michaelFight.die();
        this.michaelFight = null;
        rewardChest(w, fell);                                                // MB3 (0.27), MB5 (0.40): auch Behemoth
        if (this.michael != null) this.michael.remove();
        this.michael = null;
        this.data.michaelDefeated = true;
        victory(w);
    }

    /** TP11: Test – Michael stirbt auf seinem Sockel (ohne Kampf, Ueberrest ohne Beute, verschwindet wieder). */
    public boolean testMichaelDeath() {
        if (this.michaelDeath != null || this.michaelFight != null || this.manager.remnants() == null) return false;
        if (this.michael == null || !this.michael.isValid()) return false;
        this.michaelCycle = 0;
        this.michaelDeath = newDeath(true);
        return true;
    }

    /** TP10/TP11: Todesanimation des Mini-Bosses an seiner Figur. */
    private de.patrick.forgottenruins.boss.MiniBossDeath newDeath(boolean test) {
        boolean flip = this.manager.statues().itemFlip;
        if (isBehemoth())
            return new de.patrick.forgottenruins.boss.BehemothDeath(this.manager.plugin(), this.michael,
                    de.patrick.forgottenruins.BalanceFile.d("behemoth.scale", 1.0), flip, test, () -> hallFighters(world(), false));
        return new de.patrick.forgottenruins.boss.MichaelDeath(this.manager.plugin(), this.michael,
                de.patrick.forgottenruins.BalanceFile.d("michael.scale", 1.0), flip, test);
    }

    /** TP11: Tod vorbei (oder abgebrochen beim Abschalten): Schwert wird zur Beutetruhe, dann der Sieg. */
    private void finishMichaelDeath(World w, boolean shuttingDown) {
        var d = this.michaelDeath;
        this.michaelDeath = null;
        if (d == null) return;
        d.handOver(shuttingDown);
        this.michael = null;
        boolean test = d.test();
        var loot = this.manager.loot();
        boolean hell = isBehemoth();
        java.util.function.Consumer<org.bukkit.inventory.Inventory> filler = test ? null : inv -> {
            boolean map = loot != null && (hell ? loot.behemothRewards(inv) : loot.michaelRewards(inv));
            if (loot == null) this.manager.plugin().getLogger().warning(miniBossName() + ": keine Beute (RuinLoot fehlt)");
            else if (!map) this.manager.plugin().getLogger().info(miniBossName() + ": Beute ohne Karte zum "
                    + (hell ? "Höllentor" : "Himmelstor") + " (Tor nicht gefunden)");
        };
        this.manager.remnants().spawn(d.modelAt(), d.remnantBase(), d.remnantModel(), d.remnantMatrix(), d.remnantWidth(),
                d.remnantHeight(), hell ? "Behemoths Vermächtnis" : "Michaels Vermächtnis", filler, test);
        if (test) {
            this.michaelHold = this.age + de.patrick.forgottenruins.BalanceFile.ticks("bosses.remnant.test-seconds", 120);
            return;
        }
        if (w != null) victory(w);
    }

    /** Sieg ueber den Mini-Boss: Gitter auf, Erfolge, Titel. */
    private void victory(World w) {
        setGate(w, false);
        List<Player> winners = new ArrayList<>();
        for (Player p : w.getPlayers()) if (inHall(p.getLocation())) winners.add(p);
        if (this.manager.miniBossDefeated != null) this.manager.miniBossDefeated.accept(this, winners);   // CO3 (0.44)
        for (Player p : w.getPlayers()) {
            if (!inHall(p.getLocation())) continue;
            p.showTitle(net.kyori.adventure.title.Title.title(Component.text(miniBossName() + " ist besiegt", miniBossColor()),
                    Component.empty()));
        }
        this.manager.markDirty();
    }

    /**
     * MB3 (0.27): Belohnungstruhe dort, wo Michael zerfallen ist (wie bei Ophaniel und Satan). Steht dort etwas,
     * nimmt sie den naechsten freien Platz darueber bzw. daneben.
     */
    private void rewardChest(World w, Location fell) {
        Block spot = null;
        Block base = fell.getBlock();
        search:
        for (int dy = 0; dy <= 3; dy++) {
            for (int[] d : new int[][] {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}}) {
                Block b = base.getRelative(d[0], dy, d[1]);
                if ((b.getType().isAir() || b.isReplaceable()) && !b.isLiquid() && b.getRelative(0, -1, 0).getType().isSolid()
                        && inHall(b.getLocation())) {
                    spot = b;
                    break search;
                }
            }
        }
        if (spot == null) spot = base;
        spot.setType(Material.CHEST, false);
        if (spot.getBlockData() instanceof Directional dir) {
            int[] f = this.placement.direction(layout().boss.fx(), layout().boss.fz());     // Deckel zur Treppe hin
            dir.setFacing(face(f[0], f[1]));
            spot.setBlockData(dir, false);
        }
        if (!(spot.getState() instanceof Chest chest)) return;
        boolean hell = isBehemoth();
        chest.customName(Component.text(hell ? "Behemoths Vermächtnis" : "Michaels Vermächtnis", miniBossColor()));
        chest.update(true, false);
        Chest fresh = (Chest) spot.getState();
        var loot = this.manager.loot();
        boolean map = loot != null && (hell ? loot.behemothRewards(fresh.getBlockInventory()) : loot.michaelRewards(fresh.getBlockInventory()));
        if (loot == null) this.manager.plugin().getLogger().warning(miniBossName() + ": keine Beute (RuinLoot fehlt)");
        else if (!map) this.manager.plugin().getLogger().info(miniBossName() + ": Truhe ohne Karte zum "
                + (hell ? "Höllentor" : "Himmelstor") + " (Tor nicht gefunden)");
        Location c = spot.getLocation().add(0.5, 0.5, 0.5);
        if (hell) {
            w.playSound(c, "minecraft:block.respawn_anchor.charge", SoundCategory.BLOCKS, 2.0f, 0.6f);
            w.spawnParticle(org.bukkit.Particle.FLAME, c.clone().add(0, 0.6, 0), 30, 0.4, 0.4, 0.4, 0.03);
            w.spawnParticle(org.bukkit.Particle.LAVA, c.clone().add(0, 0.6, 0), 8, 0.4, 0.3, 0.4, 0);
        } else {
            w.playSound(c, "minecraft:block.amethyst_block.resonate", SoundCategory.BLOCKS, 2.0f, 0.8f);
            w.spawnParticle(org.bukkit.Particle.END_ROD, c.clone().add(0, 0.6, 0), 40, 0.4, 0.4, 0.4, 0.05);
        }
    }

    /**
     * Niederlage (alle Kaempfer tot oder weg): Gitter auf, Michael geht unversehrt zurueck auf den Sockel,
     * die Statuen des Klosters setzen sich zurueck.
     */
    public void failMichael(World w, boolean resetStatues) {
        if (this.michaelFight != null) this.michaelFight.remove();
        this.michaelFight = null;
        if (this.michael != null) this.michael.remove();                  // erscheint gleich wieder in Wachhaltung
        this.michael = null;
        this.michaelEmpty = 0;
        setGate(w, false);
        if (resetStatues) resetStatues(w);
        this.manager.markDirty();
    }

    /** Alle Statuen des Klosters zurueck: getoetete und jagende verschwinden, alle erscheinen neu auf ihren Sockeln. */
    private void resetStatues(World w) {
        for (int i = 0; i < this.data.sockets.size(); i++) {
            SiteData.SocketData s = this.data.sockets.get(i);
            if (s.statue != null) {
                Statue st = this.manager.statues().get(UUID.fromString(s.statue));
                if (st != null) st.body().remove();
            }
            s.statue = null;
            s.target = null;
            s.respawnAt = 0;
            this.missingSeconds[i] = 0;
        }
        this.data.state = SiteData.State.IDLE;
        this.data.participants.clear();
        this.data.countdown = 0;
        this.zoneDwell.clear();
        this.zoneCount.clear();
        this.armed.clear();
        this.culprits.clear();
        relightCandles(w);
    }

    /** Fallgitter schliessen (Eisenstangen, geschuetzt) bzw. oeffnen. */
    private void setGate(World w, boolean closed) {
        List<Layout.Vec> gate = layout().gate;
        if (gate.isEmpty()) return;
        Block a = this.placement.block(w, gate.getFirst()), z = this.placement.block(w, gate.getLast());
        boolean alongX = a.getX() != z.getX();
        org.bukkit.block.data.BlockData bars = Material.IRON_BARS.createBlockData(alongX ? "[east=true,west=true]" : "[north=true,south=true]");
        for (Layout.Vec v : gate) {
            Block b = this.placement.block(w, v);
            if (closed) {
                if (b.getType().isAir() || b.getType() == Material.COBWEB) b.setBlockData(bars, false);
                this.manager.protect(b, true);
            } else {
                this.manager.protect(b, false);
                if (b.getType() == Material.IRON_BARS) b.setType(Material.AIR, false);
            }
        }
        Location mid = this.placement.block(w, gate.get(gate.size() / 2)).getLocation().add(0.5, 0.5, 0.5);
        w.playSound(mid, closed ? "minecraft:block.iron_door.close" : "minecraft:block.iron_door.open", SoundCategory.BLOCKS, 2.0f, 0.5f);
        w.playSound(mid, "minecraft:block.chain.place", SoundCategory.BLOCKS, 2.0f, 0.6f);
        this.data.gateClosed = closed;
    }

    public boolean michaelFighting() {
        return this.michaelFight != null;
    }

    public de.patrick.forgottenruins.boss.MiniBoss michaelFight() {
        return this.michaelFight;
    }

    /** Test: Sieg zuruecknehmen, Michael steht wieder auf dem Sockel. */
    public void unlockMichael() {
        if (this.michaelFight != null) failMichael(world(), false);
        this.michaelHold = 0;
        this.data.michaelDefeated = false;
        this.manager.markDirty();
    }

    /** Hat dieser Ort einen Michael-Sockel? */
    public boolean hasMichael() {
        return this.type == SiteType.MONASTERY && layout().boss != null && realm() != Realm.NETHER;   // 0.33
    }

    /** Hat dieser Ort einen Behemoth-Sockel (Nether-Kloster)? */
    public boolean hasBehemoth() {
        return this.type == SiteType.MONASTERY && layout().boss != null && realm() == Realm.NETHER;
    }

    /** TP14 (0.70): Riss-Stufe 0..4 zeigen; im Kampf werden seine HP gesetzt, sonst nur die Figur auf dem Sockel. */
    public boolean behemothWound(int stage) {
        if (!isBehemoth()) return false;
        if (this.michaelFight instanceof de.patrick.forgottenruins.boss.BehemothBoss b) {
            b.testWound(stage);
            return true;
        }
        if (this.michael == null || !this.michael.isValid()) return false;
        this.michael.finish(de.patrick.forgottenruins.statue.StatueModels.Finish.wound(stage));
        return true;
    }

    /** TP13 (0.72): Michaels Riss-Stufe 0..4 zeigen; im Kampf werden seine HP gesetzt (ab Stufe 2 bricht der Fluegel
     *  ab), sonst zeigt nur die Figur auf dem Sockel die Stufe. */
    public boolean michaelWound(int stage) {
        if (isBehemoth() || !hasMichael()) return false;
        if (this.michaelFight instanceof de.patrick.forgottenruins.boss.MichaelBoss m) {
            m.testWound(stage);
            return true;
        }
        if (this.michael == null || !this.michael.isValid()) return false;
        this.michael.finish(de.patrick.forgottenruins.statue.StatueModels.Finish.wound(stage));
        return true;
    }

    /** 0.38: Test fuer Behemoth, gleiche Figur-Verwaltung wie Michael. */
    public boolean behemothPose(int pose) {
        return isBehemoth() && michaelPose(pose);
    }

    /** Test: Michael in diese Haltung (-1 = alle nacheinander, alle 2 s). Liefert false, wenn er (noch) nicht steht. */
    public boolean michaelPose(int pose) {
        if (this.michael == null || !this.michael.isValid()) return false;
        if (pose < 0) {
            this.michaelCycle = 1;
            return true;
        }
        this.michaelCycle = 0;
        boolean flip = this.manager.statues().itemFlip;
        if (this.michaelFight != null) return false;                      // 0.39: nicht mitten im Kampf
        this.michael.pose(pose, BLEND_TICKS, flip);
        this.michael.eyes(pose != guardPose());
        return true;
    }

    private void cycleMichael() {
        if (this.michaelFight != null) {
            this.michaelCycle = 0;
            return;
        }
        int next = (this.michael.pose() + 1) % poseNames().size();
        boolean flip = this.manager.statues().itemFlip;
        this.michael.pose(next, BLEND_TICKS, flip);
        this.michael.eyes(next != guardPose());
        World w = world();
        Location l = this.placement.stand(w, layout().boss);
        for (Player p : w.getPlayers()) {
            if (p.getLocation().distanceSquared(l) < 48 * 48) {
                p.sendActionBar(net.kyori.adventure.text.Component.text(miniBossName() + ": " + poseNames().get(next)));
            }
        }
        this.michaelCycle = 40;
    }

    /** Beim Abschalten: Displays entfernen (sie sind nicht dauerhaft, aber bei /reload blieben sie sonst stehen). */
    public void removeFigures() {
        if (this.michaelDeath != null) finishMichaelDeath(world(), true);   // TP11: Abschalten mitten im Tod
        if (this.michaelFight != null) {
            World w = world();
            this.michaelFight.remove();
            this.michaelFight = null;
            if (w != null) setGate(w, false);                              // Abschalten mitten im Kampf: Gitter auf
        }
        if (this.michael != null) this.michael.remove();
        this.michael = null;
    }

    // =====================================================================
    // Kleine Statuen (Phase 4)
    // =====================================================================

    private void ensureSmall(World w, int i) {
        SiteData.SocketData s = this.data.smalls.get(i);
        Layout.Socket ls = layout().smalls.get(i);
        Block spot = this.placement.block(w, ls.block());
        if (!spot.getChunk().isEntitiesLoaded()) return;
        if (s.statue == null) {
            if (s.respawnAt > now()) return;
            if (s.respawnAt > 0 && hasBed(w)) return;             // Bett-Regel
            spawnSmall(w, i);
            return;
        }
        if (this.manager.statues().get(UUID.fromString(s.statue)) != null) {
            this.smallMissingSeconds[i] = 0;
        } else if (++this.smallMissingSeconds[i] >= MISSING_GRACE_SECONDS) {
            spawnSmall(w, i);                                      // verschollen
        }
    }

    private void spawnSmall(World w, int i) {
        Layout.Socket ls = layout().smalls.get(i);
        StatueKind kind = socketKind(ls);                                   // GR2: Putten in der Oberwelt, Kobolde im Nether
        int variant = ThreadLocalRandom.current().nextInt(this.manager.statues().models().variantCount(kind, true));
        Location at = this.placement.stand(w, ls);
        Statue st = this.manager.statues().spawnSmallForSite(flipped() ? at.clone().subtract(0, 1.8, 0) : at, kind, variant, this.data.id, i);
        if (flipped()) st.hangFrom(at);                                    // 0.41 (NE11)
        SiteData.SocketData s = this.data.smalls.get(i);
        s.statue = st.body().getUniqueId().toString();
        s.respawnAt = 0;
        this.smallMissingSeconds[i] = 0;
        this.manager.markDirty();
    }

    /**
     * Wer 5 s auf dem Gelaende ist ({@code sites.<ort>.small.activation-seconds}), weckt kleine Statuen, denen er nahe kommt (12 Bloecke, hoechstens 4 hoeher oder tiefer,
     * also nur auf demselben Stockwerk). Laeuft alle Sekunde.
     */
    private void wakeSmalls(World w) {
        int need = (int) Math.round(small("activation-seconds", 5) * 20);
        double radius = small("wake-radius", 12);
        java.util.Set<UUID> present = new java.util.HashSet<>();
        List<Player> armed = new ArrayList<>();
        for (Player p : w.getPlayers()) {
            if (!huntable(p) || !inArea(p.getLocation())) continue;
            present.add(p.getUniqueId());
            int t = this.insideTicks.merge(p.getUniqueId(), 20, Integer::sum);
            if (t >= need) armed.add(p);
        }
        this.insideTicks.keySet().retainAll(present);
        if (armed.isEmpty()) return;
        for (SiteData.SocketData s : this.data.smalls) {
            if (s.statue == null) continue;
            Statue st = this.manager.statues().get(UUID.fromString(s.statue));
            if (st == null || st.targetId() != null || !st.isHome()) continue;
            Location at = st.body().getLocation();
            // 0.41: kopfueber zaehlt das Stockwerk in der aufrechten Vorlage (Fuesse der Statue an der Sockelunterseite)
            double feet = st.isHanging() ? 2.0 * this.data.oy + layout().sizeY - (at.getY() + st.body().getHeight()) : at.getY();
            Player best = null;
            double bestD = radius * radius;
            for (Player p : armed) {
                // kopfueber steht man auf der Decke des Raumes: bis 16 Bloecke ueber dem (aufrechten) Boden der Statue
                double up = uprightFeet(p.getY()) - feet;
                if (flipped() ? up < -1 || up > 16 : Math.abs(up) > 4) continue;
                if (flipped()) {                                          // Abstand waagrecht (sie haengt hoch oben)
                    double dx = p.getX() - at.getX(), dz = p.getZ() - at.getZ();
                    if (dx * dx + dz * dz <= bestD) { bestD = dx * dx + dz * dz; best = p; }
                    continue;
                }
                double d = p.getLocation().distanceSquared(at);
                if (d <= bestD) { bestD = d; best = p; }
            }
            if (best != null) st.awaken(best);
        }
    }

    /** 0.99.6: Wert der kleinen Statuen dieses Ortes, sonst der allgemeine. */
    private double small(String key, double def) {
        return de.patrick.forgottenruins.BalanceFile.d(basePath() + ".small." + key, de.patrick.forgottenruins.BalanceFile.d("statues.small." + key, def));
    }

    // =====================================================================
    // 0.99.6: Werte je Ort (balance.yml), Ausloesezeit, Reichweite der Jagd
    // =====================================================================

    /** Nether-Festung (Variante des Klosters)? */
    public boolean isFortress() {
        return this.type == SiteType.MONASTERY && this.data.variant == SiteType.FORTRESS_VARIANT;
    }

    /** Abschnitt dieses Ortes in balance.yml: sites.shrine, graveyard, church, monastery oder fortress. */
    public String basePath() {
        return "sites." + (isFortress() ? "fortress" : this.type.id());
    }

    /** Wie {@link #basePath}, im Kloster getrennt nach oben und Labyrinth. */
    public String placePath(int socket) {
        if (this.type != SiteType.MONASTERY || isFortress()) return basePath();
        return zonePath(socket >= 0 && socket < layout().sockets.size() ? socketZone(socket) : 0);
    }

    private String zonePath(int zone) {
        if (isFortress()) return basePath();
        return basePath() + (zone == ZONE_UPPER ? ".upper" : ".maze");
    }

    /** Abschnitt der Beute: loot.places.shrine, graveyard, church, monastery oder fortress. */
    public String lootPath() {
        return "loot.places." + (isFortress() ? "fortress" : this.type.id());
    }

    /** Zahl der richtigen Beutetruhen (ohne Zimmertruhen und Faesser). */
    public int lootChestCount() {
        int n = 0;
        for (Layout.ChestSpot c : chestSpots()) if (!c.loot().equals(MONASTERY_ROOM_LOOT) && !c.loot().equals(MONASTERY_BARREL_LOOT)) n++;
        return n;
    }

    private static int triggerTicks(String path) {
        return (int) Math.round(de.patrick.forgottenruins.BalanceFile.d(path + ".trigger-seconds", 0) * 20);
    }

    /** So lange (Ticks) ist jeder Spieler schon im Ausloeser. */
    private final Map<UUID, Integer> dwell = new HashMap<>();

    /** Laeuft jede Sekunde: Verweildauer fortschreiben; zurueck kommen die, die lange genug da sind. */
    private static List<Player> stayed(Map<UUID, Integer> times, List<Player> here, int need) {
        java.util.Set<UUID> ids = new java.util.HashSet<>();
        List<Player> out = new ArrayList<>();
        for (Player p : here) {
            ids.add(p.getUniqueId());
            Integer before = times.get(p.getUniqueId());
            int t = before == null ? 0 : before + 20;
            times.put(p.getUniqueId(), t);
            if (t >= need) out.add(p);
        }
        times.keySet().retainAll(ids);
        return out;
    }

    /** Waagrechter Abstand zum Rand der Anlage (0 = darin). */
    private double edgeDistance(Location l) {
        double dx = Math.max(0, Math.max(this.data.ox - l.getX(), l.getX() - (this.data.ox + this.placement.worldSizeX())));
        double dz = Math.max(0, Math.max(this.data.oz - l.getZ(), l.getZ() - (this.data.oz + this.placement.worldSizeZ())));
        return Math.hypot(dx, dz);
    }

    /** Darf die Statue dieses Sockels jemanden an dieser Stelle jagen? ({@code hunt-radius}; Labyrinth: nur darin) */
    public boolean mayHunt(int socket, Location l) {
        if (l.getWorld() != world()) return false;
        if (this.type != SiteType.MONASTERY) {
            double r = de.patrick.forgottenruins.BalanceFile.d(basePath() + ".hunt-radius", 500);
            Vector c = center();
            return Math.hypot(l.getX() - c.getX() - 0.5, l.getZ() - c.getZ() - 0.5) <= r;
        }
        return mayHuntZone(socketZone(socket), l);
    }

    private boolean mayHuntZone(int zone, Location l) {
        if (l.getWorld() != world()) return false;
        if (isFortress()) return edgeDistance(l) <= de.patrick.forgottenruins.BalanceFile.d("sites.fortress.hunt-radius", 100);
        if (zone != ZONE_UPPER) return inMaze(l);
        if (inArea(l) && !inUpper(l)) return false;                        // Labyrinth und Bosshalle: nicht ihr Revier
        return edgeDistance(l) <= de.patrick.forgottenruins.BalanceFile.d("sites.monastery.upper.hunt-radius", 100);
    }

    /**
     * Jede Sekunde vom {@link SiteManager}, auch wenn der Ort selbst nicht geladen ist: Ist das Ziel ausserhalb der
     * Reichweite, zerfaellt die Statue dort und steht wieder auf ihrem Sockel. Im geladenen Kloster regelt das mazeTick.
     */
    void rangeTick() {
        if (this.data.state != SiteData.State.HUNTING || world() == null) return;
        if (this.type == SiteType.MONASTERY && isLoaded()) return;
        for (int i = 0; i < this.data.sockets.size(); i++) {
            SiteData.SocketData s = this.data.sockets.get(i);
            if (s.target == null) continue;
            Player t = Bukkit.getPlayer(UUID.fromString(s.target));
            if (t == null || !huntable(t) || mayHunt(i, t.getLocation())) {  // offline: die Statue wartet wie bisher
                this.leash[i] = 0;
                continue;
            }
            if (++this.leash[i] < 3) continue;
            this.leash[i] = 0;
            Statue st = s.statue == null ? null : this.manager.statues().get(UUID.fromString(s.statue));
            if (st != null) st.vanish();
            s.statue = null;                                               // steht neu auf dem Sockel, sobald der Ort geladen ist
            s.target = null;
            s.respawnAt = 0;
            released(t);
            this.manager.markDirty();
        }
    }

    private static void released(Player p) {
        p.sendActionBar(Component.text("Die Statue lässt von dir ab.", net.kyori.adventure.text.format.NamedTextColor.GRAY));
    }

    /**
     * Friedhof: Wer dort einen Block abbaut oder eine Truhe oeffnet, stoert die Totenruhe. Die Statue erwacht sofort,
     * die kleinen Statuen ebenso ({@code sites.graveyard.desecration}).
     */
    void onDesecrated(Player p) {
        if (this.type != SiteType.GRAVEYARD || !huntable(p) || !de.patrick.forgottenruins.BalanceFile.b("sites.graveyard.desecration", true)) return;
        this.insideTicks.put(p.getUniqueId(), 1 << 20);
        if (sparedByAll(p) || !wakeByDecay(p)) return;
        p.sendActionBar(Component.text("Du hast die Totenruhe gestört!", net.kyori.adventure.text.format.NamedTextColor.DARK_RED));
        Statue.whisperBehind(p);
    }

    /** Ruhende Statue wurde getroffen (Trank, Spitzhacke): Sie jagt sofort diesen Spieler. */
    public void wakeStatue(Statue st, Player p) {
        int i = st.socket();
        if (st.targetId() != null || !huntable(p)) return;
        if (!isCurrent(st.body().getUniqueId().toString(), i)) {
            st.awaken(p);
            return;
        }
        if (this.type != SiteType.MONASTERY && this.data.state != SiteData.State.HUNTING) {
            wakeByDecay(p);                                                // der ganze Ort erwacht
            return;
        }
        if (this.type == SiteType.MONASTERY) {
            int zone = socketZone(i);
            this.zoneCount.remove(zone);
            this.armed.add(zone);
            this.culprits.computeIfAbsent(zone, k -> new java.util.HashSet<>()).add(p.getUniqueId());
            this.data.state = SiteData.State.HUNTING;
        }
        this.data.sockets.get(i).target = p.getUniqueId().toString();
        this.leash[i] = 0;
        st.awaken(p);
        this.manager.markDirty();
    }

    /** /fr site skip: laufenden Countdown auf 3 s. */
    public void skipCountdown() {
        this.data.countdown = Math.min(this.data.countdown, 60);
        this.zoneCount.replaceAll((z, c) -> Math.min(c, 3));
    }

    /** Liegt der Ort im Bereich der Struktur? */
    public boolean inArea(Location l) {
        int x0 = this.data.ox, y0 = this.data.oy, z0 = this.data.oz;
        return l.getWorld() == world() && l.getX() >= x0 && l.getX() < x0 + this.placement.worldSizeX()
                && l.getY() >= y0 && l.getY() < y0 + layout().sizeY
                && l.getZ() >= z0 && l.getZ() < z0 + this.placement.worldSizeZ();
    }

    /** 0.30 (NE5): wie {@link #inArea}, aber {@code margin} Bloecke weiter ringsum und unten, {@code above} nach oben. */
    public boolean nearArea(Location l, int margin, int above) {
        int x0 = this.data.ox, y0 = this.data.oy, z0 = this.data.oz;
        if (flipped()) {                                                   // 0.41: kopfueber zaehlt der Raum darunter
            int below = above;
            above = margin;
            margin = Math.max(margin, below);
            return l.getWorld() == world() && l.getX() >= x0 - above && l.getX() < x0 + this.placement.worldSizeX() + above
                    && l.getY() >= y0 - margin && l.getY() < y0 + layout().sizeY + above
                    && l.getZ() >= z0 - above && l.getZ() < z0 + this.placement.worldSizeZ() + above;
        }
        return l.getWorld() == world() && l.getX() >= x0 - margin && l.getX() < x0 + this.placement.worldSizeX() + margin
                && l.getY() >= y0 - margin && l.getY() < y0 + layout().sizeY + above
                && l.getZ() >= z0 - margin && l.getZ() < z0 + this.placement.worldSizeZ() + margin;
    }

    public boolean isCurrentSmall(String statueId, int slot) {
        return slot >= 0 && slot < this.data.smalls.size() && statueId.equals(this.data.smalls.get(slot).statue);
    }

    /** Eine kleine Statue dieses Ortes wurde getoetet: nach einem Tag kommt eine neue. */
    void onSmallKilled(int slot) {
        if (slot < 0 || slot >= this.data.smalls.size()) return;
        SiteData.SocketData s = this.data.smalls.get(slot);
        s.statue = null;
        s.respawnAt = now() + respawnTicks();
        this.manager.markDirty();
    }

    public boolean isCurrent(String statueId, int socket) {
        return socket >= 0 && socket < this.data.sockets.size() && statueId.equals(this.data.sockets.get(socket).statue);
    }

    public String targetOf(int socket) {
        return socket >= 0 && socket < this.data.sockets.size() ? this.data.sockets.get(socket).target : null;
    }

    // =====================================================================
    // Countdown und Jagd
    // =====================================================================

    private List<Player> cellarPlayers(World w) {
        Block h = heart();
        Layout l = layout();
        double r = l.intIn("cellar", "radius", 30);
        // M2: nur die unterste Ebene (Standard 1 bis 3 Bloecke ueber dem Herz, vorher 1 bis 8)
        var bal = this.manager.statues().balance();
        int minDy = bal != null ? bal.churchTriggerMin : l.intIn("cellar", "min_dy", 1);
        int maxDy = bal != null ? bal.churchTriggerMax : l.intIn("cellar", "max_dy", 8);
        if (flipped()) maxDy += 6;                                         // 0.41: kopfueber steht man auf der Kellerdecke
        List<Player> out = new ArrayList<>();
        for (Player p : w.getPlayers()) {
            if (!huntable(p)) continue;
            double dy = uprightFeet(p.getY()) - uprightBlock(h.getY());          // 0.41: kopfueber gespiegelt
            double dx = p.getX() - (h.getX() + 0.5), dz = p.getZ() - (h.getZ() + 0.5);
            if (dy >= minDy && dy <= maxDy && dx * dx + dz * dz <= r * r) out.add(p);
        }
        return out;
    }

    private List<Player> shrineIntruders(World w) {
        Block s = socketBlock(0);
        Layout l = layout();
        double r = de.patrick.forgottenruins.BalanceFile.d("sites.shrine.trigger-radius", l.intIn("trigger", "radius", 20));
        int maxDy = l.intIn("trigger", "max_dy", 12);
        List<Player> out = new ArrayList<>();
        for (Player p : w.getPlayers()) {
            if (!huntable(p)) continue;
            if (Math.abs(p.getY() - s.getY()) > maxDy) continue;
            if (p.getLocation().distanceSquared(s.getLocation().add(0.5, 0, 0.5)) <= r * r) out.add(p);
        }
        return out;
    }

    /** Friedhof: wer das Gelaende betritt. */
    private List<Player> areaPlayers(World w) {
        List<Player> out = new ArrayList<>();
        for (Player p : w.getPlayers()) if (huntable(p) && inArea(p.getLocation())) out.add(p);
        return out;
    }

    private void collectParticipants(World w) {
        List<Player> found = switch (this.type) {
            case CHURCH -> cellarPlayers(w);
            default -> areaPlayers(w);
        };
        for (Player p : found) {
            String id = p.getUniqueId().toString();
            if (!this.data.participants.contains(id)) this.data.participants.add(id);
        }
        hastenForHeart(found);
    }

    // ---------------------------------------------------------------- Herz des Satans (Phase 6.7)

    /** Countdown schon einmal wegen des Herzens verkuerzt (nur im Speicher; nach einem Neustart hoechstens noch einmal). */
    private boolean hastened;

    /** Figuren der Statuen, die gerade auf den Sockeln stehen. */
    private List<StatueKind> socketKinds() {
        List<StatueKind> out = new ArrayList<>();
        for (SiteData.SocketData s : this.data.sockets) {
            if (s.statue == null) continue;
            Statue st = this.manager.statues().get(UUID.fromString(s.statue));
            if (st != null) out.add(st.kind());
        }
        return out;
    }

    /** Verschonen alle Statuen hier diesen Spieler (nur Teufel, und er traegt das Herz)? */
    private boolean sparedByAll(Player p) {
        List<StatueKind> kinds = socketKinds();
        if (kinds.isEmpty()) return false;
        for (StatueKind k : kinds) if (!this.manager.statues().spares(k, p)) return false;
        return true;
    }

    /**
     * Traegt einer der Spieler das Herz und steht hier eine Engelsstatue, erwacht sie frueher (Standard: nach 30 statt
     * 60 s). BL5: Ebenso das Auge des Ophanim bei Teufelsstatuen. Treffen beide zu, gilt der kuerzere Countdown.
     */
    private void hastenForHeart(List<Player> players) {
        if (this.hastened || this.data.state != SiteData.State.COUNTDOWN) return;
        double factor = hasteFactor(players);
        if (factor >= 1.0) return;
        this.hastened = true;
        int cut = (int) Math.round(countdownTicks() * (1.0 - factor));
        this.data.countdown = Math.max(20, this.data.countdown - cut);
        this.manager.markDirty();
    }

    /** Anteil des Countdowns, der fuer diese Spieler gilt (1 = normal). */
    private double hasteFactor(List<Player> players) {
        boolean heart = false, eye = false;
        for (Player p : players) {
            if (this.manager.statues().bearsHeart(p)) heart = true;
            if (this.manager.statues().bearsEye(p)) eye = true;
        }
        List<StatueKind> kinds = socketKinds();
        double factor = 1.0;
        if (heart && kinds.contains(StatueKind.ENGEL)) factor = Math.min(factor, this.manager.statues().heartAngelFactor());
        if (eye && kinds.contains(StatueKind.TEUFEL)) factor = Math.min(factor, this.manager.statues().eyeDevilFactor());
        return factor;
    }

    private static boolean huntable(Player p) {
        return !p.isDead() && (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE);
    }

    private void startHunt(World w) {
        List<UUID> targets = new ArrayList<>();
        for (String id : this.data.participants) {
            Player p = Bukkit.getPlayer(UUID.fromString(id));
            if (p != null && huntable(p) && mayHunt(0, p.getLocation())) targets.add(p.getUniqueId());   // 0.99.6: nur in Reichweite
        }
        if (targets.isEmpty()) {
            this.data.state = SiteData.State.IDLE;
            relightCandles(w);
            return;
        }
        for (int i = 0; i < this.data.sockets.size(); i++) {
            SiteData.SocketData s = this.data.sockets.get(i);
            if (s.statue == null) continue;
            Statue st = this.manager.statues().get(UUID.fromString(s.statue));
            if (st == null) continue;
            UUID t = targets.get(Math.min(i, targets.size() - 1));   // Engel -> 1. Spieler, Teufel -> 2. (oder beide den einen)
            if (this.manager.statues().spares(st.kind(), Bukkit.getPlayer(t))) {
                t = null;                                          // Herz des Satans: der Teufel nimmt sich einen anderen
                for (UUID other : targets) {
                    if (!this.manager.statues().spares(st.kind(), Bukkit.getPlayer(other))) { t = other; break; }
                }
                if (t == null) continue;                           // ... oder bleibt auf dem Sockel
            }
            s.target = t.toString();
            st.awaken(Bukkit.getPlayer(t));
        }
        this.data.state = SiteData.State.HUNTING;
        this.manager.markDirty();
    }

    /** Laenge des laufenden Countdowns im Kloster bzw. in der Festung (Sekunden). */
    private int zoneTotal = 1;

    /** Countdown dieses Ortes (Kirche 2 min, Friedhof 30 s, Altar 60 s; Werte in balance.yml unter sites). */
    public int countdownTicks() {
        var bal = this.manager.statues().balance();
        if (bal == null) return COUNTDOWN_TICKS;
        return switch (this.type) {
            case CHURCH -> bal.churchCountdownTicks;
            case GRAVEYARD -> bal.graveyardCountdownTicks;
            case SHRINE -> bal.shrineCountdownTicks;
            case MONASTERY -> Math.max(20, this.zoneTotal * 20);            // 0.99.6: der Bereich, der gerade zaehlt
        };
    }

    private int greedTicks() {
        var bal = this.manager.statues().balance();
        return bal == null ? 5 * 20 : bal.shrineGreedTicks;
    }

    private long respawnTicks() {
        var bal = this.manager.statues().balance();
        return bal == null ? DAY : bal.statueRespawnTicks;
    }

    /**
     * M4: Eine ruhende Statue dieses Ortes wurde von einem Wurftrank des Zerfalls getroffen. Der Ort erwacht sofort,
     * der Werfer (und wer schon im Countdown war) wird gejagt.
     * @return true, wenn die Jagd dadurch begonnen hat
     */
    public boolean wakeByDecay(Player thrower) {
        if (this.data.state == SiteData.State.HUNTING) return false;
        if (this.type == SiteType.SHRINE && this.data.redeemed) return false;
        if (thrower == null || !huntable(thrower) || !hasStatueOnSocket()) return false;
        if (this.data.state == SiteData.State.IDLE) this.data.participants.clear();
        String id = thrower.getUniqueId().toString();
        if (!this.data.participants.contains(id)) this.data.participants.add(0, id);
        this.data.state = SiteData.State.COUNTDOWN;
        this.data.countdown = 0;
        World w = world();
        for (int k = 0; k < this.candleOrder.size(); k++) setCandle(w, this.candleOrder.get(k), false, true);
        startHunt(w);
        this.manager.markDirty();
        return this.data.state == SiteData.State.HUNTING;
    }

    /** Altar: Truhe geoeffnet oder abgebaut. Der Countdown springt auf 5 Sekunden, fast alle Kerzen gehen aus. */
    public void onShrineChestTouched(Player p) {
        if (this.type != SiteType.SHRINE || this.data.redeemed) return;
        if (this.data.state == SiteData.State.HUNTING) return;
        World w = world();
        if (this.data.state == SiteData.State.IDLE) {
            if (!huntable(p) || !hasStatueOnSocket() || sparedByAll(p)) return;
            this.data.participants.clear();
            this.data.participants.add(p.getUniqueId().toString());
            this.data.state = SiteData.State.COUNTDOWN;
            this.hastened = false;
        }
        int greed = greedTicks();
        this.data.countdown = Math.min(this.data.countdown > 0 ? this.data.countdown : greed, greed);
        int keep = Math.max(1, layout().candles.size() / 6);
        for (int k = 0; k < this.candleOrder.size() - keep; k++) setCandle(w, this.candleOrder.get(k), false, true);
        Statue.whisperBehind(p);
        this.manager.markDirty();
    }

    // =====================================================================
    // Kloster (KO3, KO5): Labyrinth, Katz und Maus
    // =====================================================================

    /** Sekunden, die das Ziel einer Labyrinth-Statue schon nicht mehr auf ihrer Ebene ist. */
    private final int[] leash;

    /** Bauplan-Koordinaten (x, y, z) einer Weltposition. */
    private int[] local(Location l) {
        int[] xz = this.placement.local(l.getBlockX(), l.getBlockZ());
        return new int[] {xz[0], l.getBlockY() - this.data.oy, xz[1]};
    }

    /** Steht diese Position im Labyrinth (beide Ebenen, Vorkammer, Schacht)? */
    public boolean inMaze(Location l) {
        int[] t = layout().trigger;
        if (t == null || l.getWorld() != world()) return false;
        int[] p = local(l);
        boolean in = p[0] >= t[0] && p[0] <= t[1] && p[2] >= t[2] && p[2] <= t[3] && p[1] >= t[4] && p[1] <= t[5];
        if (in && layout().areaMask != null) in = layout().areaMask.contains(p[0], p[2]);   // 0.55: Festungsgelaende
        return in;
    }

    /** Ebene des Labyrinths (0, 1), auf der diese Position liegt, -1 = keine. */
    public int mazeLevel(Location l) {
        Layout.Maze m = layout().maze;
        if (m == null && !layout().levels.isEmpty()) {                     // 0.55 (Festung): Ebenen statt Labyrinth
            return inMaze(l) ? layout().levelAt(l.getY() - this.data.oy) : -1;
        }
        if (m == null || !inMaze(l)) return -1;
        return m.levelAt(l.getY() - this.data.oy);
    }

    /** Ebene, auf der ein Sockel steht. */
    public int socketLevel(int socket) {
        Layout.Maze m = layout().maze;
        if (m == null && !layout().levels.isEmpty()) return layout().levelAt(layout().sockets.get(socket).block().y() + 1);   // 0.55
        return m == null ? -1 : m.levelAt(layout().sockets.get(socket).block().y() + 1);
    }

    /** Bereich „oben im Kloster“ (alles ueber den Kellern) fuer die Zonen der Jagd. */
    public static final int ZONE_UPPER = 100;

    /** 0.23: Steht diese Position oben im Kloster (in der Anlage, auf oder ueber dem Erdgeschoss)? */
    public boolean inUpper(Location l) {
        int y0 = layout().upperY0;
        return y0 != Integer.MAX_VALUE && inArea(l) && l.getBlockY() - this.data.oy >= y0;
    }

    /** Zone eines Sockels: Labyrinth-Ebene (0, 1), {@link #ZONE_UPPER} oben im Kloster, -1 = keine. */
    public int socketZone(int socket) {
        int level = socketLevel(socket);
        if (level >= 0) return level;
        return layout().sockets.get(socket).block().y() + 1 >= layout().upperY0 ? ZONE_UPPER : -1;
    }

    /** Zone eines Spielers (wie {@link #socketZone}). */
    public int zoneOf(Location l) {
        int level = mazeLevel(l);
        if (level >= 0) return level;
        return inUpper(l) ? ZONE_UPPER : -1;
    }

    /**
     * /fr site maze: beide Ebenen als Plan im Chat (nur Kloster). Jedes Feld ist dasselbe Zeichen in einer anderen Farbe,
     * damit die Zeilen trotz der Minecraft-Schrift buendig bleiben.
     */
    public Component mazePlan() {
        Layout l = layout();
        if (this.type != SiteType.MONASTERY || l.maze == null || (this.data.mazeSeed == 0 && !l.maze.isBaked())) return null;
        net.kyori.adventure.text.TextComponent.Builder out = Component.text()
                .append(Component.text("Labyrinth (Bauplan: Norden oben). ", net.kyori.adventure.text.format.NamedTextColor.GRAY))
                .append(Component.text("Truhe ", net.kyori.adventure.text.format.NamedTextColor.GOLD))
                .append(Component.text("Statue ", net.kyori.adventure.text.format.NamedTextColor.AQUA))
                .append(Component.text("Eingang ", net.kyori.adventure.text.format.NamedTextColor.GREEN))
                .append(Component.text("Ausgang", net.kyori.adventure.text.format.NamedTextColor.RED));
        for (int lv = 0; lv < l.maze.floors().length; lv++) {
            MazeGenerator g = MazeCarver.generate(l, this.data.mazeSeed, lv, this.data.mazeLoops >= 0 ? this.data.mazeLoops : SiteConfig.mazeLoops());
            java.util.Map<Integer, net.kyori.adventure.text.format.NamedTextColor> marks = new java.util.HashMap<>();
            for (int[] p : MazeCarver.plazas(l, lv)) marks.put(MazeGenerator.key(p[0], p[1]), net.kyori.adventure.text.format.NamedTextColor.AQUA);
            for (Layout.Socket so : l.sockets) {                      // 0.23: Statuen in der Kammermitte
                if (l.maze.levelAt(so.block().y() + 1) != lv) continue;
                int si = (so.block().x() - l.maze.x0() - 1) / l.maze.pitch(), sj = (so.block().z() - l.maze.z0() - 1) / l.maze.pitch();
                for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) marks.put(MazeGenerator.key(si + a, sj + b), net.kyori.adventure.text.format.NamedTextColor.AQUA);
            }
            for (Layout.Opening o : l.maze.openings()) {
                if (o.level() == lv) marks.put(MazeGenerator.key(o.i(), o.j()), o.role().equals("entry")
                        ? net.kyori.adventure.text.format.NamedTextColor.GREEN : net.kyori.adventure.text.format.NamedTextColor.RED);
            }
            for (Layout.ChestSpot c : l.chests) {                 // 0.23: Labyrinth-Truhen stehen im Bauplan
                if (!l.maze.isBaked() || this.data.mazeSeed != 0 || l.maze.levelAt(c.pos().y()) != lv) continue;
                marks.put(MazeGenerator.key((c.pos().x() - l.maze.x0() - 1) / l.maze.pitch(), (c.pos().z() - l.maze.z0() - 1) / l.maze.pitch()),
                        net.kyori.adventure.text.format.NamedTextColor.GOLD);
            }
            for (SiteData.ChestData c : this.data.mazeChests) {
                if (l.maze.levelAt(c.y) != lv) continue;
                marks.put(MazeGenerator.key((c.x - l.maze.x0() - 1) / l.maze.pitch(), (c.z - l.maze.z0() - 1) / l.maze.pitch()),
                        net.kyori.adventure.text.format.NamedTextColor.GOLD);
            }
            String[] rows = g.ascii(null, ' ').split("\n");
            out.append(Component.newline()).append(Component.text("Ebene " + (lv + 1) + ":", net.kyori.adventure.text.format.NamedTextColor.GRAY));
            for (int r = 0; r < rows.length; r++) {
                out.append(Component.newline());
                StringBuilder run = new StringBuilder();
                net.kyori.adventure.text.format.NamedTextColor runColor = null;
                for (int c = 0; c < rows[r].length(); c++) {
                    net.kyori.adventure.text.format.NamedTextColor col = rows[r].charAt(c) == '#'
                            ? net.kyori.adventure.text.format.NamedTextColor.DARK_GRAY : net.kyori.adventure.text.format.NamedTextColor.GRAY;
                    if (r % 2 == 1 && c % 2 == 1) {
                        var m = marks.get(MazeGenerator.key(c / 2, r / 2));
                        if (m != null) col = m;
                    }
                    if (col != runColor && run.length() > 0) {
                        out.append(Component.text(run.toString(), runColor));
                        run.setLength(0);
                    }
                    runColor = col;
                    run.append('█');
                }
                if (run.length() > 0) out.append(Component.text(run.toString(), runColor));
            }
        }
        out.append(Component.newline()).append(Component.text("Drehung des Klosters in der Welt: " + this.data.rot * 90 + "°",
                net.kyori.adventure.text.format.NamedTextColor.GRAY));
        return out.build();
    }

    private List<Player> mazePlayers(World w) {
        List<Player> out = new ArrayList<>();
        for (Player p : w.getPlayers()) if (huntable(p) && inMaze(p.getLocation())) out.add(p);
        return out;
    }

    /** 0.99.6, je Bereich (Labyrinth-Ebene, oben, Festungs-Ebene): Verweildauer, Countdown (s), erwacht, Ausloeser. */
    private final Map<Integer, Map<UUID, Integer>> zoneDwell = new HashMap<>();
    private final Map<Integer, Integer> zoneCount = new HashMap<>();
    private final java.util.Set<Integer> armed = new java.util.TreeSet<>();
    private final Map<Integer, java.util.Set<UUID>> culprits = new HashMap<>();

    /**
     * Jede Sekunde im Kloster und in der Festung. 0.99.6: Jeder Bereich (Labyrinth-Ebene 1 und 2, oben im Kloster, jede
     * Ebene der Festung) hat seinen eigenen Ausloeser und Countdown ({@code sites.monastery.upper}, {@code .maze},
     * {@code sites.fortress}).
     * <ul>
     *   <li>Bann: Wer im Labyrinth steht, hat Abbaulaehmung (sonst graebt man sich einfach durch die Waende).</li>
     *   <li>Wer {@code trigger-seconds} im Bereich bleibt, startet dessen Countdown. Danach erwachen seine Statuen und
     *       jagen jeden, der dort ist oder ihn ausgeloest hat und noch in Reichweite ist ({@link #mayHunt}).</li>
     *   <li>Ist das Ziel laenger ausser Reichweite, laesst die Statue ab und kehrt ungesehen zum Sockel zurueck.</li>
     *   <li>Ist niemand mehr in Reichweite, ruht der Bereich wieder.</li>
     * </ul>
     */
    private void mazeTick(World w) {
        var bal = this.manager.statues().balance();
        int amp = bal == null ? 2 : bal.mazeFatigueAmplifier;
        if (amp >= 0) {
            for (Player p : mazePlayers(w)) {
                var cur = p.getPotionEffect(org.bukkit.potion.PotionEffectType.MINING_FATIGUE);
                if (cur != null && cur.getAmplifier() >= amp && cur.getDuration() > 30) continue;
                p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.MINING_FATIGUE, 50, amp, true, false, true));
            }
        }
        Map<Integer, List<Player>> here = new HashMap<>();
        for (Player p : w.getPlayers()) {
            if (!huntable(p)) continue;
            int z = zoneOf(p.getLocation());
            if (z >= 0) here.computeIfAbsent(z, k -> new ArrayList<>()).add(p);
        }
        Map<Integer, List<Integer>> zones = new java.util.TreeMap<>();
        for (int i = 0; i < this.data.sockets.size(); i++) {
            int z = socketZone(i);
            if (z >= 0) zones.computeIfAbsent(z, k -> new ArrayList<>()).add(i);
        }
        for (Map.Entry<Integer, List<Integer>> e : zones.entrySet()) zoneTick(w, e.getKey(), e.getValue(), here.getOrDefault(e.getKey(), List.of()));
        syncZones(w);
    }

    private void zoneTick(World w, int zone, List<Integer> sockets, List<Player> inside) {
        String path = zonePath(zone);
        boolean standing = false, hunting = false;
        for (int i : sockets) {
            standing |= this.data.sockets.get(i).statue != null;
            hunting |= this.data.sockets.get(i).target != null;
        }
        if (hunting) this.armed.add(zone);                                 // auch nach einem Neustart mitten in der Jagd
        if (!this.armed.contains(zone)) {
            Map<UUID, Integer> times = this.zoneDwell.computeIfAbsent(zone, k -> new HashMap<>());
            List<Player> able = new ArrayList<>(inside);
            able.removeIf(this::sparedByAll);
            Integer left = this.zoneCount.get(zone);
            if (left == null) {
                List<Player> ready = stayed(times, able, triggerTicks(path));
                if (ready.isEmpty() || !standing) return;
                int total = Math.max(1, (int) Math.round(de.patrick.forgottenruins.BalanceFile.d(path + ".countdown-seconds", 20) * hasteFactor(ready)));
                this.zoneCount.put(zone, total);
                this.zoneTotal = total;
                java.util.Set<UUID> who = this.culprits.computeIfAbsent(zone, k -> new java.util.HashSet<>());
                for (Player p : ready) who.add(p.getUniqueId());
                times.clear();
                w.playSound(socketBlock(sockets.get(0)).getLocation(), "forgotten_ruins:church.stir", SoundCategory.AMBIENT, 1.0f, 0.7f);
                return;
            }
            if (--left > 0) {
                this.zoneCount.put(zone, left);
                return;
            }
            this.zoneCount.remove(zone);
            this.armed.add(zone);
        }
        // erwacht: wer dort ist, und wer den Bereich ausgeloest hat und noch in Reichweite ist
        List<Player> prey = new ArrayList<>(inside);
        for (UUID id : this.culprits.getOrDefault(zone, java.util.Set.of())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && huntable(p) && !prey.contains(p) && mayHuntZone(zone, p.getLocation())) prey.add(p);
        }
        int limit = Math.max(1, de.patrick.forgottenruins.BalanceFile.i("sites.monastery.maze.leash-seconds", 2));
        boolean any = false;
        for (int i : sockets) {
            SiteData.SocketData s = this.data.sockets.get(i);
            if (s.statue == null) continue;
            Statue st = this.manager.statues().get(UUID.fromString(s.statue));
            if (s.target == null) {
                if (st == null || !st.isHome()) continue;                   // noch auf dem Rueckweg
                Player best = null;
                double bestD = Double.MAX_VALUE;
                for (Player p : prey) {
                    if (this.manager.statues().spares(st.kind(), p)) continue;
                    double d = p.getLocation().distanceSquared(st.body().getLocation());
                    if (d < bestD) { bestD = d; best = p; }
                }
                if (best == null) continue;
                s.target = best.getUniqueId().toString();
                st.awaken(best);
                this.leash[i] = 0;
                this.manager.markDirty();
                any = true;
                continue;
            }
            Player t = Bukkit.getPlayer(UUID.fromString(s.target));
            boolean close = t != null && huntable(t) && mayHuntZone(zone, t.getLocation());
            this.leash[i] = close ? 0 : this.leash[i] + 1;
            if (this.leash[i] >= (t == null ? 15 : limit)) {
                s.target = null;                                           // laesst ab, zurueck zum Sockel
                if (st != null) st.callOff();
                if (t != null) released(t);
                this.leash[i] = 0;
                this.manager.markDirty();
                continue;
            }
            any = true;
        }
        if (!any && prey.isEmpty()) {
            this.armed.remove(zone);
            this.culprits.remove(zone);
            this.zoneDwell.remove(zone);
        }
    }

    /** Zustand des ganzen Ortes aus seinen Bereichen (Kerzen, Glocke, /fr site). */
    private void syncZones(World w) {
        SiteData.State now = !this.armed.isEmpty() ? SiteData.State.HUNTING
                : !this.zoneCount.isEmpty() ? SiteData.State.COUNTDOWN : SiteData.State.IDLE;
        this.data.countdown = now == SiteData.State.COUNTDOWN ? 20 * Collections.min(this.zoneCount.values()) : 0;
        if (now != SiteData.State.IDLE) updateCandlesForCountdown();
        if (now == this.data.state) return;
        this.data.state = now;
        if (now == SiteData.State.IDLE) {
            this.data.participants.clear();
            relightCandles(w);
        }
        this.manager.markDirty();
    }

    // =====================================================================
    // Ziel tot, Statue getoetet
    // =====================================================================

    /** Ein Spieler ist gestorben: Statuen, die ihn gejagt haben, helfen der anderen oder zerfallen. */
    void onPlayerDied(UUID dead) {
        String d = dead.toString();
        for (int i = 0; i < this.data.sockets.size(); i++) {
            SiteData.SocketData s = this.data.sockets.get(i);
            if (!d.equals(s.target)) continue;
            String help = null;
            for (int j = 0; j < this.data.sockets.size(); j++) {
                SiteData.SocketData o = this.data.sockets.get(j);
                if (j == i || o.target == null || d.equals(o.target)) continue;
                Player op = Bukkit.getPlayer(UUID.fromString(o.target));
                if (op == null || !op.isDead()) { help = o.target; break; }
            }
            Statue st = s.statue == null ? null : this.manager.statues().get(UUID.fromString(s.statue));
            if (help != null) {
                s.target = help;                                   // dem anderen helfen
                if (st != null) st.setTarget(Bukkit.getPlayer(UUID.fromString(help)), UUID.fromString(help));
            } else {
                if (st != null) st.vanish();                       // zerfaellt ...
                s.statue = null;                                   // ... und steht gleich neu auf dem Sockel
                s.target = null;
                s.respawnAt = 0;
            }
        }
        this.manager.markDirty();
    }

    /** Eine Statue dieses Ortes wurde getoetet. */
    void onStatueKilled(int socket, Location where) {
        if (socket < 0 || socket >= this.data.sockets.size()) return;
        SiteData.SocketData s = this.data.sockets.get(socket);
        s.statue = null;
        s.target = null;
        World w = world();
        if (this.type == SiteType.SHRINE) {
            this.data.redeemed = true;                             // fuer immer erloest
            this.data.state = SiteData.State.IDLE;
            Location l = socketBlock(0).getLocation().add(0.5, 1, 0.5);
            w.playSound(l, "minecraft:block.bell.use", SoundCategory.BLOCKS, 2.0f, 0.8f);
            w.playSound(l, "minecraft:block.bell.resonate", SoundCategory.BLOCKS, 1.5f, 1.0f);
            relightCandles(w);
            for (Player p : w.getPlayers()) {
                if (p.getLocation().distanceSquared(l) < 48 * 48) {
                    p.sendActionBar(Component.translatable("message.forgotten_ruins.shrine.redeemed"));
                }
            }
        } else {
            s.respawnAt = now() + respawnTicks();                  // nach einem Minecraft-Tag kommt eine neue
        }
        this.manager.markDirty();
    }

    // =====================================================================
    // Kerzen
    // =====================================================================

    private void updateCandlesForCountdown() {
        int n = this.candleOrder.size();
        if (n == 0) return;
        double elapsed = 1.0 - Math.max(0, this.data.countdown) / (double) countdownTicks();
        int out = (int) Math.floor(elapsed * n);
        World w = world();
        for (int k = 0; k < Math.min(out, n); k++) setCandle(w, this.candleOrder.get(k), false, false);
    }

    void relightCandles(World w) {
        for (int k = 0; k < this.candleOrder.size(); k++) setCandle(w, k, true, false);
    }

    private void setCandle(World w, int index, boolean lit, boolean quiet) {
        Block b = this.placement.block(w, layout().candles.get(index));
        if (!(b.getBlockData() instanceof Lightable light) || light.isLit() == lit) return;
        if (!Tag.CANDLES.isTagged(b.getType())) return;
        light.setLit(lit);
        b.setBlockData(light);
        if (!lit) {
            Location l = b.getLocation().add(0.5, 0.6, 0.5);
            w.spawnParticle(Particle.SMOKE, l, 4, 0.1, 0.05, 0.1, 0.01);
            if (!quiet) w.playSound(l, "minecraft:block.candle.extinguish", SoundCategory.BLOCKS, 1.0f, 0.8f);
        }
    }

    /** Solange in der Kirche gejagt wird, haben alle darin Abbaulaehmung (Phase 3). */
    private void churchFatigue(World w) {
        var abilities = this.manager.statues().abilities();
        var balance = this.manager.statues().balance();
        if (abilities == null || balance == null || !balance.fatigueEnabled) return;
        for (Player p : w.getPlayers()) {
            if (huntable(p) && inArea(p.getLocation())) abilities.fatigue(p);
        }
    }

    // =====================================================================
    // Mitternachtsglocke
    // =====================================================================

    private void checkMidnight(World w) {
        if (layout().bell == null) return;
        long time = w.getTime();
        long day = w.getFullTime() / DAY;
        if (time < MIDNIGHT_TICK || time > MIDNIGHT_TICK + 600 || this.data.lastBellDay == day) return;
        this.data.lastBellDay = day;
        this.manager.markDirty();
        Location bell = this.placement.block(w, layout().bell).getLocation().add(0.5, 0.5, 0.5);
        final int[] count = {0};
        Bukkit.getScheduler().runTaskTimer(this.manager.plugin(), task -> {
            w.playSound(bell, "minecraft:block.bell.use", SoundCategory.BLOCKS, TOLL_VOLUME, 0.6f);
            if (++count[0] >= TOLLS) task.cancel();
        }, 0L, TOLL_INTERVAL);
    }

    // =====================================================================
    // Nachfuellen, Bett-Regel, Trockenlegen
    // =====================================================================

    private void maybeRefill(World w) {
        // G3: Kirchen und Friedhoefe werden nicht mehr taeglich zurueckgesetzt (balance.yml: sites.daily-refill)
        var bal = this.manager.statues().balance();
        if (this.type != SiteType.SHRINE && (bal == null || !bal.dailyRefill)) return;
        if (this.data.state != SiteData.State.IDLE) return;
        if (now() - this.data.lastRefill < DAY) return;
        if (hasBed(w)) return;
        refill(w);
    }

    /** Truhen leeren und neu mit Beute bestuecken, fehlende Truhen ersetzen. Kerzen wieder an. */
    public void refill(World w) {
        for (Layout.ChestSpot c : chestSpots()) {
            Block b = chestBlock(w, c);                                  // 0.99: kopfueber heruntergefallen
            if (b.getType() != Material.CHEST) {
                b.setType(Material.CHEST, false);
                if (b.getBlockData() instanceof Directional dir) {
                    int[] d = this.placement.direction(c.fx(), c.fz());
                    dir.setFacing(face(d[0], d[1]));
                    b.setBlockData(dir, false);
                }
            }
            if (b.getState() instanceof Chest chest) {
                chest.getSnapshotInventory().clear();
                LootTable table = Bukkit.getLootTable(NamespacedKey.fromString(c.loot()));
                chest.setLootTable(table, ThreadLocalRandom.current().nextLong());
                chest.update(true, false);
            }
        }
        for (Layout.ChestSpot t : layout().torches) {             // heruntergeworfene Seelenfackeln ersetzen
            Block b = this.placement.block(w, t.pos());
            if (!b.getType().isAir()) continue;
            int[] d = this.placement.direction(t.fx(), t.fz());
            BlockFace f = face(d[0], d[1]);
            if (!b.getRelative(f.getOppositeFace()).getType().isOccluding()) continue;   // 0.98: nur mit Halt an der Wand
            b.setType(Material.SOUL_WALL_TORCH, false);
            if (b.getBlockData() instanceof Directional dir) {
                dir.setFacing(f);
                b.setBlockData(dir, false);
            }
        }
        if (layout().plate != null) {                              // Altarplatte ueber der Truhe
            Block plate = this.placement.block(w, layout().plate);
            if (plate.getType().isAir()) plate.setType(realm() == Realm.NETHER                // 0.30: Nether-Materialsatz
                    ? Material.CRACKED_POLISHED_BLACKSTONE_BRICKS : Material.CRACKED_STONE_BRICKS, false);
        }
        if (realm() == Realm.NETHER || this.type == SiteType.MONASTERY) fillBarrels(w);   // 0.99: Nether, 0.99.2: Kloster
        relightCandles(w);
        this.data.decayPotions = 0;
        if (this.data.lootApples != null) this.data.lootApples.clear();
        if (this.data.lootDiamonds != null) this.data.lootDiamonds.clear();
        this.data.holyBookRolled = false;
        this.data.chainMapRolled = false;
        this.data.maps = 0;
        this.data.codexPages = 0;                                   // CO2 (0.44)
        this.data.lootChests = 0;
        this.data.pageTarget = 0;
        this.data.scriptoriumStocked = false;                       // KO6 (0.44): Pulte beim naechsten Besuch neu belegen
        this.data.lastRefill = now();
        this.manager.markDirty();
    }

    /**
     * Kloster (Test, /fr site maze neu): Labyrinth mit neuem Startwert neu aufbauen, Truhen neu setzen und befuellen.
     * @return der Startwert
     */
    public long remaze(World w, long seed) {
        MazeCarver c = new MazeCarver(layout(), this.placement, seed, SiteConfig.mazeChests(), SiteConfig.mazeLoops());
        if (realm() == Realm.NETHER) {                                    // 0.33: Nether-Kloster im Schwarzstein-Satz
            Block h = heart();
            c.palette(new NetherPalette(NetherPalette.themeAt(w, h.getX(), h.getY(), h.getZ()), SiteConfig.keepBlocks()));
        }
        while (!c.carve(w)) { /* eine Ebene je Aufruf */ }
        this.data.mazeSeed = seed;
        this.data.mazeLoops = c.loops();
        this.data.mazeChests = new ArrayList<>(c.chests);
        refill(w);
        this.manager.markDirty();
        return seed;
    }

    /** KO6 (0.44): Pulte des Scriptoriums (Kloster, aus dem Bauplan), sonst leer. */
    public List<Block> lecterns(World w) {
        List<Block> out = new ArrayList<>();
        com.google.gson.JsonObject raw = layout().raw;
        if (raw == null || !raw.has("lecterns")) return out;
        for (com.google.gson.JsonElement e : raw.getAsJsonArray("lecterns")) {
            com.google.gson.JsonArray a = e.getAsJsonArray();
            out.add(this.placement.block(w, new Layout.Vec(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt())));
        }
        return out;
    }

    // =====================================================================
    // 0.99: Truhen kopfueber, Faesser im Nether
    // =====================================================================

    /** Beute der Faesser im Nether (meist wertlos). */
    public static final String BARREL_LOOT = "forgotten_ruins:chests/nether_barrel";

    private volatile TemplateIndex templateIndex;
    private volatile List<Layout.Vec> barrels;

    /** Vorlage dieses Ortes (null, wenn das Datapack fehlt). */
    private TemplateIndex templateIndex() {
        TemplateIndex ix = this.templateIndex;
        if (ix != null) return ix;
        StructureTemplate t = StructureTemplate.of(this.manager.plugin(), this.type, this.data.variant, layout());
        if (t == null) return null;
        ix = TemplateIndex.of(t, this.type == SiteType.MONASTERY);
        this.templateIndex = ix;
        return ix;
    }

    /**
     * Block einer Truhe. Kopfueber haengt der Boden der Kirche oben, eine Truhe darauf liess sich nicht oeffnen (Block
     * darueber). Beim Bau faellt sie deshalb auf die Innenseite des Daches ({@link TemplateIndex#landing}); hier dieselbe
     * Stelle.
     */
    public Block chestBlock(World w, Layout.ChestSpot c) {
        return this.placement.block(w, chestPos(c));
    }

    Layout.Vec chestPos(Layout.ChestSpot c) {
        if (!flipped()) return c.pos();
        TemplateIndex ix = templateIndex();
        if (ix == null) return c.pos();
        int y = ix.landing(c.pos().x(), c.pos().y(), c.pos().z());
        return y == c.pos().y() ? c.pos() : new Layout.Vec(c.pos().x(), y, c.pos().z());
    }

    /** Faesser der Vorlage (Bauplan), einmal gesucht. */
    private List<Layout.Vec> barrels() {
        List<Layout.Vec> out = this.barrels;
        if (out != null) return out;
        TemplateIndex ix = templateIndex();
        out = new ArrayList<>();
        if (ix != null) {
            for (StructureTemplate.Cell c : ix.t.cells) {
                if (c.data() != null && c.data().getMaterial() == Material.BARREL) out.add(new Layout.Vec(c.x(), c.y(), c.z()));
            }
        }
        this.barrels = out;
        return out;
    }

    /** 0.99.2: Faesser des Klosters in der Oberwelt (Kerzen, Vorraete, Alltagskram). */
    public static final String MONASTERY_BARREL_LOOT = "forgotten_ruins:chests/forgotten_monastery_barrel";
    /** 0.99.2: einfache Truhen in den Zimmern des Klosters (keine Extras wie Karten oder Codex-Seiten). */
    public static final String MONASTERY_ROOM_LOOT = "forgotten_ruins:chests/forgotten_monastery_room";

    /** Faesser im Nether (0.99.2: und im Kloster der Oberwelt) mit ein wenig (meist wertloser) Beute fuellen. Nur in geladenen Chunks. */
    private void fillBarrels(World w) {
        LootTable table = Bukkit.getLootTable(NamespacedKey.fromString(realm() == Realm.NETHER ? BARREL_LOOT : MONASTERY_BARREL_LOOT));
        if (table == null) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (Layout.Vec v : barrels()) {
            Block b = this.placement.block(w, v);
            if (!w.isChunkLoaded(b.getX() >> 4, b.getZ() >> 4)) continue;
            if (b.getState() instanceof org.bukkit.block.Barrel barrel) {
                barrel.getSnapshotInventory().clear();
                barrel.setLootTable(table, r.nextLong());
                barrel.update(true, false);
            }
        }
    }

    /** Truhen des Ortes: aus dem Bauplan und (Kloster) die Truhen in den Sackgassen des Labyrinths. */
    public List<Layout.ChestSpot> chestSpots() {
        if (this.data.mazeChests == null || this.data.mazeChests.isEmpty()) return layout().chests;
        List<Layout.ChestSpot> out = new ArrayList<>();
        Layout.Maze m = layout().maze;
        for (Layout.ChestSpot c : layout().chests) {          // feste Labyrinth-Truhen der Vorlage gibt es nach dem Neuwuerfeln nicht mehr
            if (m != null && m.isBaked() && m.levelAt(c.pos().y()) >= 0) continue;
            out.add(c);
        }
        for (SiteData.ChestData c : this.data.mazeChests) {
            out.add(new Layout.ChestSpot(new Layout.Vec(c.x, c.y, c.z), c.loot, c.fx, c.fz));
        }
        return out;
    }

    private static BlockFace face(int dx, int dz) {
        if (dx > 0) return BlockFace.EAST;
        if (dx < 0) return BlockFace.WEST;
        if (dz > 0) return BlockFace.SOUTH;
        return BlockFace.NORTH;
    }

    /** Steht im Bereich des Ortes ein Bett? (wird hoechstens alle 10 Sekunden neu geprueft) */
    public boolean hasBed(World w) {
        if (now() - this.bedCheckedAt < 200) return this.bedCache;
        this.bedCheckedAt = now();
        Block corner = w.getBlockAt(this.data.ox, this.data.oy, this.data.oz);
        int sx = this.placement.worldSizeX(), sz = this.placement.worldSizeZ(), sy = layout().sizeY;
        for (int x = 0; x < sx; x++) {
            for (int z = 0; z < sz; z++) {
                int bx = corner.getX() + x, bz = corner.getZ() + z;
                if (!w.isChunkLoaded(bx >> 4, bz >> 4)) continue;
                for (int y = 0; y < sy; y++) {
                    if (Tag.BEDS.isTagged(w.getBlockAt(bx, corner.getY() + y, bz).getType())) {
                        return this.bedCache = true;
                    }
                }
            }
        }
        return this.bedCache = false;
    }

    /** Gelaende gilt als fertig (neue Orte bringen es fertig mit); danach Friedhof und Schmuck. */
    private void terrainDone() {
        this.data.terrainDone = true;
        this.data.drained = true;
        this.manager.markDirty();
        if (wantsAnnex()) {
            Bukkit.getScheduler().runTask(this.manager.plugin(), () -> {
                if (this.data.annex == null) this.manager.attachGraveyard(this);
            });
        }
    }

    /** Kirche ohne angebauten Friedhof. 0.31 (NE2): im Nether bekommt die Kirche keinen. */
    private boolean wantsAnnex() {
        return this.type == SiteType.CHURCH && this.data.annex == null && realm() != Realm.NETHER;
    }

    /** S5 und S6 nachruesten (auch bei Orten aus aelteren Versionen). */
    private void decorate(World w) {
        if (this.type == SiteType.MONASTERY && !this.data.bossPainting) hangBossPainting(w);   // GE3 (0.47)
        if (this.type == SiteType.MONASTERY && !this.data.groundTrees && realm() != Realm.NETHER) plantGroundTrees(w);   // 0.48
        if (!this.data.snowDone && realm() == Realm.OVERWORLD && (this.data.groundTrees || this.type != SiteType.MONASTERY)) snowCover(w);   // 0.48.1
        if (!this.data.churchAltarsRemoved) {
            if (this.type == SiteType.CHURCH && this.data.altarDone) {
                int n = SiteDecor.removeChurchAltars(this);
                if (n > 0) this.manager.plugin().getLogger().info("Altäre in der Kirche zurückgebaut: " + this.data.id + " (" + n + " Blöcke)");
            }
            this.data.churchAltarsRemoved = true;
            this.manager.markDirty();
        }
        if (!this.data.altarDone) {
            int n = SiteDecor.altars(this);
            this.data.altarDone = true;
            this.manager.markDirty();
            if (n > 0) this.manager.plugin().getLogger().fine("Altäre geschmückt: " + this.data.id + " (" + n + " Blöcke)");
        }
        if (this.type == SiteType.CHURCH && !this.data.sideDoor && this.data.annex != null) {
            Site g = this.manager.site(this.data.annex);
            if (g == null || !g.data.terrainDone) return;                 // Friedhof noch nicht fertig
            Block hedge = this.placement.block(w, new Layout.Vec(SiteDecor.HEDGE_X, 0, SiteDecor.DOOR_Z));
            if (!w.isChunkLoaded(hedge.getX() >> 4, hedge.getZ() >> 4)) return;
            this.manager.afterAnnex(this, g);
        }
    }

    /**
     * GE3 (0.47): Wandgemaelde hinter dem Mini-Boss – im Kloster der Oberwelt das Himmelstor (hinter Michael), im
     * Nether-Kloster das Hoellentor (hinter Behemoth). Mittig hinter dem Sockel an der Rueckwand der Bosshalle.
     * Wird einmal gehaengt; Spieler ausser im Kreativmodus koennen es nicht abschlagen.
     * <p>
     * 0.48: 9 x 7 Bloecke, Unterkante 2 Bloecke ueber dem Hallenboden ({@code monastery.painting.above-floor}), links
     * und rechts je eine Laterne an einem Wandhalter (im Nether Seelenlaternen).
     */
    private void hangBossPainting(World w) {
        Layout.Socket ls = layout().boss;
        if (ls == null || this.placement.flip()) {
            this.data.bossPainting = true;
            this.manager.markDirty();
            return;
        }
        Block socket = this.placement.block(w, ls.block());
        if (!socket.getChunk().isEntitiesLoaded()) return;
        String name = isBehemoth() ? "hoellentor" : "himmelstor";
        org.bukkit.Art art = de.patrick.forgottenruins.codex.Paintings.art(name);
        if (art == null) return;                                          // Datapack noch nicht geladen
        int pw = art.getBlockWidth(), ph = art.getBlockHeight();
        Layout.Vec sv = ls.block();
        int bx = -ls.fx(), bz = -ls.fz();                                 // hinter den Boss (Bauplan)
        int lx = bz, lz = bx;                                             // quer dazu
        int[] hall = layout().hall;
        int y0 = hall != null
                ? hall[2] + de.patrick.forgottenruins.BalanceFile.i("monastery.painting.above-floor", 2)   // 0.48: ueber dem Hallenboden
                : sv.y() + 1;
        // Rueckwand suchen: erster feste Block hinter dem Sockel auf Bildhoehe
        int wall = -1;
        for (int k = 1; k <= 12; k++) {
            Block b = this.placement.block(w, new Layout.Vec(sv.x() + bx * k, y0, sv.z() + bz * k));
            if (b.getType().isSolid()) { wall = k; break; }
        }
        if (wall < 2) {
            this.data.bossPainting = true;                                // keine Wand gefunden: nicht weiter suchen
            this.manager.markDirty();
            this.manager.plugin().getLogger().info("Gemälde " + name + ": keine Rückwand hinter " + miniBossName() + " (" + this.data.id + ")");
            return;
        }
        int half = (pw - 1) / 2;
        for (int d = -half; d < pw - half; d++) {
            for (int dy = 0; dy < ph; dy++) {
                int x = sv.x() + bx * wall + lx * d, z = sv.z() + bz * wall + lz * d;
                Block back = this.placement.block(w, new Layout.Vec(x, y0 + dy, z));
                Block front = this.placement.block(w, new Layout.Vec(x - bx, y0 + dy, z - bz));
                if (!back.getType().isSolid() || !front.getType().isAir()) {
                    this.data.bossPainting = true;
                    this.manager.markDirty();
                    this.manager.plugin().getLogger().info("Gemälde " + name + ": kein Platz (" + pw + " x " + ph + ") hinter "
                            + miniBossName() + " (" + this.data.id + ")");
                    return;
                }
            }
        }
        // Ankerblock wie Minecraft rechnet: Mitte (ungerade Breite, hier 5); in der Hoehe der zweite Block von unten
        // (Hoehe 3: Mitte, Hoehe 4: Bild reicht vom Anker 1 nach unten und 2 nach oben)
        Block anchor = this.placement.block(w, new Layout.Vec(sv.x() + bx * (wall - 1), y0 + (ph - 1) / 2, sv.z() + bz * (wall - 1)));
        int[] dir = this.placement.direction(ls.fx(), ls.fz());
        BlockFace face = dir[0] > 0 ? BlockFace.EAST : dir[0] < 0 ? BlockFace.WEST : dir[1] > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
        org.bukkit.entity.Painting painting = w.spawn(anchor.getLocation(), org.bukkit.entity.Painting.class, p -> {
            p.setArt(art, true);
            p.setFacingDirection(face, true);
            p.setInvulnerable(true);
            p.setPersistent(true);
        });
        // 0.48: Kreuzstumpf ueber dem Bild (das Kreuz in der Wand ragt sonst einen Block heraus) mit Wandstein verdecken
        Block stub = this.placement.block(w, new Layout.Vec(sv.x() + bx * wall, y0 + ph, sv.z() + bz * wall));
        Block ref = this.placement.block(w, new Layout.Vec(sv.x() + bx * wall + lx * 2, y0 + ph, sv.z() + bz * wall + lz * 2));
        if (stub.getType().isSolid() && ref.getType().isSolid() && stub.getType() != ref.getType()) stub.setType(ref.getType(), false);
        int lamps = paintingLanterns(w, sv, bx, bz, lx, lz, wall, y0, pw, ph);
        this.data.bossPainting = true;
        this.manager.markDirty();
        this.manager.plugin().getLogger().info("Gemälde " + name + " (" + pw + " x " + ph + ", " + lamps + " Laternen) hinter " + miniBossName() + " aufgehängt bei "
                + painting.getLocation().getBlockX() + " " + painting.getLocation().getBlockY() + " " + painting.getLocation().getBlockZ()
                + " (" + this.data.id + ")");
    }

    /**
     * 0.48: Laternen links und rechts neben dem Gemaelde: ein Wandhalter (Block aus dem Stein der Rueckwand, ragt einen
     * Block in die Halle) im oberen Drittel des Bildes, darunter haengt die Laterne. Im Nether Seelenlaternen. Setzt nur
     * in Luft; gibt die Zahl der gesetzten Laternen zurueck.
     */
    private int paintingLanterns(World w, Layout.Vec sv, int bx, int bz, int lx, int lz, int wall, int y0, int pw, int ph) {
        int half = (pw - 1) / 2;
        int yHold = y0 + ph - 3;                                          // Halter: drittletzte Bildreihe von oben
        org.bukkit.block.data.BlockData lantern = Bukkit.createBlockData(
                (realm() == Realm.NETHER ? "minecraft:soul_lantern" : "minecraft:lantern") + "[hanging=true]");
        int n = 0;
        for (int side : new int[]{-1, 1}) {
            int d = side < 0 ? -half - 1 : pw - half;                     // erste Spalte neben dem Bild
            int x = sv.x() + bx * (wall - 1) + lx * d, z = sv.z() + bz * (wall - 1) + lz * d;
            Block wallBlock = this.placement.block(w, new Layout.Vec(x + bx, yHold, z + bz));
            Block holder = this.placement.block(w, new Layout.Vec(x, yHold, z));
            Block lamp = this.placement.block(w, new Layout.Vec(x, yHold - 1, z));
            if (!wallBlock.getType().isSolid() || !holder.getType().isAir() || !lamp.getType().isAir()) continue;
            holder.setType(wallBlock.getType(), false);
            lamp.setBlockData(lantern, false);
            n++;
        }
        return n;
    }

    /**
     * 0.48: Verwilderung – zusaetzliche Baeume auf dem Klostergelaende (Oberwelt), nicht im Garten-Innenhof. Gepflanzt
     * wird nur auf Gras auf Hoehe des Klosterbodens, mit Abstand zu Mauern, Daechern und Wegen, damit keine Krone etwas
     * anschneidet. Baumart nach Biom (Fichte in der Taiga, sonst Eiche, Birke, Azalee gemischt). Einmal je Kloster,
     * sobald das ganze Gelaende geladen ist; findet sich kein Platz, bleiben es eben weniger.
     */
    private void plantGroundTrees(World w) {
        Layout l = layout();
        int count = de.patrick.forgottenruins.BalanceFile.i("monastery.trees.count", 12);
        int margin = de.patrick.forgottenruins.BalanceFile.i("monastery.trees.margin", 6);
        if (count <= 0 || this.placement.flip()) {
            this.data.groundTrees = true;
            this.manager.markDirty();
            return;
        }
        // erst, wenn alle Chunks des Gelaendes geladen sind (sonst wuerde nur ein Teil bepflanzt)
        for (int x = -margin; x <= l.sizeX + margin + 15; x += 16) {
            for (int z = -margin; z <= l.sizeZ + margin + 15; z += 16) {
                Block b = this.placement.block(w, new Layout.Vec(Math.min(x, l.sizeX + margin), 0, Math.min(z, l.sizeZ + margin)));
                if (!w.isChunkLoaded(b.getX() >> 4, b.getZ() >> 4)) return;
            }
        }
        int minDist = de.patrick.forgottenruins.BalanceFile.i("monastery.trees.min-distance", 6);
        int clearance = de.patrick.forgottenruins.BalanceFile.i("monastery.trees.clearance", 2);
        int floorY = l.intIn("terrain", "floor_y", 1);
        int[] court = l.courtyard;
        Random rng = new Random(this.data.id.hashCode() * 31L + 48);
        List<int[]> planted = new ArrayList<>();
        int[] why = new int[5];                                           // 0.48.1: Gruende fuers Auslassen (Log)
        java.util.Map<Material, Integer> seen = new java.util.HashMap<>();
        for (int attempt = 0; attempt < 900 && planted.size() < count; attempt++) {
            int x = rng.nextInt(l.sizeX + 2 * margin) - margin, z = rng.nextInt(l.sizeZ + 2 * margin) - margin;
            if (court != null && x >= court[0] - 2 && x <= court[1] + 2 && z >= court[4] - 2 && z <= court[5] + 2) continue;
            boolean near = false;
            for (int[] t : planted) if ((t[0] - x) * (t[0] - x) + (t[1] - z) * (t[1] - z) < minDist * minDist) { near = true; break; }
            if (near) continue;
            int r = treeSpot(w, x, floorY, z, clearance, seen);
            if (r != 0) {
                why[r]++;
                continue;
            }
            Block ground = this.placement.block(w, new Layout.Vec(x, floorY - 1, z));
            // 0.48.1: Baum selbst aus Bloecken bauen statt World.generateTree (unabhaengig vom Weltgenerator)
            if (buildTree(ground, treeKind(ground, rng), rng)) planted.add(new int[] {x, z});
            else why[4]++;
        }
        this.data.groundTrees = true;
        this.manager.markDirty();
        this.manager.plugin().getLogger().info("Kloster " + this.data.id + ": " + planted.size() + " Bäume auf dem Gelände gepflanzt"
                + " (ausgelassen: " + why[1] + " kein Erdboden, " + why[2] + " zu nah an Bauten, " + why[4] + " Bau gescheitert; Boden y "
                + this.placement.block(w, new Layout.Vec(0, floorY - 1, 0)).getY() + "; häufigste Hindernisse: " + top(seen, 5) + ")");
    }

    /**
     * 0.48.1b: Pflanzplatz pruefen. Unter dem Stamm Erde/Gras (alles aus dem Erd-Tag), darueber und ringsum (clearance)
     * bis 8 hoch nur Luft, Pflanzen und Baeume. Wege und Pflaster am Stammfuss stoeren nicht mehr (der Boden der Klosterwiese
     * ist bunt gemischt). Gibt 0 (frei), 1 (kein Erdboden) oder 2 (Bauwerk zu nah) zurueck; Hindernisse landen in {@code seen}.
     */
    private int treeSpot(World w, int x, int floorY, int z, int clearance, java.util.Map<Material, Integer> seen) {
        Material g = this.placement.block(w, new Layout.Vec(x, floorY - 1, z)).getType();
        if (!Tag.DIRT.isTagged(g)) {
            seen.merge(g, 1, Integer::sum);
            return 1;
        }
        for (int dx = -clearance; dx <= clearance; dx++) {
            for (int dz = -clearance; dz <= clearance; dz++) {
                for (int dy = 0; dy < 8; dy++) {
                    Block b = this.placement.block(w, new Layout.Vec(x + dx, floorY + dy, z + dz));
                    Material m = b.getType();
                    if (m.isAir() || b.isReplaceable() || Tag.LEAVES.isTagged(m) || Tag.LOGS.isTagged(m) || Tag.FLOWERS.isTagged(m)
                            || m == Material.MOSS_CARPET || m == Material.AZALEA || m == Material.FLOWERING_AZALEA
                            || m == Material.SWEET_BERRY_BUSH || m == Material.SNOW) continue;
                    seen.merge(m, 1, Integer::sum);
                    return 2;
                }
            }
        }
        return 0;
    }

    private static String top(java.util.Map<Material, Integer> m, int n) {
        return m.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(n)
                .map(e -> e.getKey().getKey().getKey() + " " + e.getValue()).collect(java.util.stream.Collectors.joining(", "));
    }

    /** 0.48: Baumart nach Biom; ueberall etwas Azalee, das sieht verwildert aus. 0 Eiche, 1 Birke, 2 Fichte, 3 Azalee, 4 Kirsche. */
    private static int treeKind(Block ground, Random rng) {
        String biome = ground.getBiome().getKey().getKey();
        double r = rng.nextDouble();
        if (biome.contains("taiga") || biome.contains("snowy") || biome.contains("grove")) return r < 0.8 ? 2 : 0;
        if (biome.contains("birch")) return r < 0.75 ? 1 : 0;
        if (biome.contains("cherry")) return r < 0.7 ? 4 : 0;
        if (r < 0.55) return 0;
        if (r < 0.75) return 1;
        return 3;
    }

    /**
     * 0.48.1: Baum aus Bloecken bauen (Stamm und Krone), Laub dauerhaft (verrottet nicht). Laub und Stamm nur in Luft und
     * ersetzbare Pflanzen. Gibt false zurueck, wenn der Stamm nicht frei ist.
     */
    private static boolean buildTree(Block ground, int kind, Random rng) {
        Material log = switch (kind) {
            case 1 -> Material.BIRCH_LOG;
            case 2 -> Material.SPRUCE_LOG;
            case 4 -> Material.CHERRY_LOG;
            default -> Material.OAK_LOG;
        };
        int h = switch (kind) {
            case 1 -> 5 + rng.nextInt(3);
            case 2 -> 7 + rng.nextInt(3);
            case 3 -> 3 + rng.nextInt(2);
            default -> 4 + rng.nextInt(3);
        };
        for (int y = 1; y <= h; y++) {
            Block b = ground.getRelative(0, y, 0);
            if (!b.getType().isAir() && !b.isReplaceable()) return false;
        }
        if (kind == 3) ground.setType(Material.ROOTED_DIRT, false);
        else if (ground.getType() == Material.GRASS_BLOCK) ground.setType(Material.DIRT, false);
        for (int y = 1; y <= h; y++) ground.getRelative(0, y, 0).setType(log, false);
        if (kind == 2) {                                                   // Fichte: Kegel
            int top = h + 1;
            leaf(ground.getRelative(0, top, 0), Material.SPRUCE_LEAVES, rng, 1.0);
            for (int y = h; y >= 3; y--) {
                int r = (h - y) % 2 == 0 ? Math.min(3, 1 + (h - y) / 2) : Math.max(1, (h - y) / 2);
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (dx == 0 && dz == 0) continue;
                        if (Math.abs(dx) + Math.abs(dz) > r + (r > 1 ? 1 : 0)) continue;
                        leaf(ground.getRelative(dx, y, dz), Material.SPRUCE_LEAVES, rng, 0.92);
                    }
                }
            }
            return true;
        }
        Material[] leaves = switch (kind) {
            case 1 -> new Material[] {Material.BIRCH_LEAVES};
            case 3 -> new Material[] {Material.AZALEA_LEAVES, Material.AZALEA_LEAVES, Material.FLOWERING_AZALEA_LEAVES};
            case 4 -> new Material[] {Material.CHERRY_LEAVES};
            default -> new Material[] {Material.OAK_LEAVES};
        };
        int cr = kind == 3 ? 2 : 2;
        for (int y = h - 2; y <= h + 1; y++) {                            // Krone: zwei breite, zwei schmale Lagen
            int r = y >= h ? 1 : cr;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx == 0 && dz == 0 && y <= h) continue;
                    boolean corner = Math.abs(dx) == r && Math.abs(dz) == r;
                    if (corner && (y == h + 1 || rng.nextDouble() < 0.6)) continue;
                    leaf(ground.getRelative(dx, y, dz), leaves[rng.nextInt(leaves.length)], rng, 0.95);
                }
            }
        }
        return true;
    }

    private static void leaf(Block b, Material m, Random rng, double chance) {
        if (rng.nextDouble() > chance || (!b.getType().isAir() && !b.isReplaceable())) return;
        org.bukkit.block.data.BlockData d = m.createBlockData();
        if (d instanceof org.bukkit.block.data.type.Leaves lv) lv.setPersistent(true);
        b.setBlockData(d, false);
    }

    /**
     * 0.48.1: Schnee. Steht ein Ort (ganz oder teilweise) in einem kalten Biom, legt das Plugin wie der Weltgenerator eine
     * Schneeschicht auf alles, was oben frei liegt (Boden, Laub, Mauerkronen), auch auf die Boeschung ringsum
     * ({@code sites.snow-margin}). Gras darunter wird verschneit. Einmal je Ort, sobald alles geladen ist.
     */
    private void snowCover(World w) {
        int margin = de.patrick.forgottenruins.BalanceFile.i("sites.snow-margin", 12);
        int[] r = this.placement.rect();
        int x0 = r[0] - margin, z0 = r[1] - margin, x1 = r[2] + margin, z1 = r[3] + margin;
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) if (!w.isChunkLoaded(cx, cz)) return;
        }
        org.bukkit.block.data.BlockData snow = Material.SNOW.createBlockData();
        int n = 0;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                Block top = w.getHighestBlockAt(x, z, org.bukkit.HeightMap.MOTION_BLOCKING);
                Block above = top.getRelative(BlockFace.UP);
                if (above.getTemperature() >= 0.15) continue;                 // nur dort, wo es schneit
                if (!above.getType().isAir() && !(above.isReplaceable() && above.getType() != Material.WATER)) continue;
                if (top.getType() == Material.WATER || top.getType() == Material.LAVA || top.getType() == Material.SNOW) continue;
                if (!snow.isSupported(above)) continue;
                above.setBlockData(snow, false);
                if (top.getBlockData() instanceof org.bukkit.block.data.Snowable sn) {
                    sn.setSnowy(true);
                    top.setBlockData(sn, false);
                }
                n++;
            }
        }
        this.data.snowDone = true;
        this.manager.markDirty();
        if (n > 0) this.manager.plugin().getLogger().info(this.data.id + ": " + n + " Schneeschichten (kaltes Biom)");
    }

    /** Fuer /fr site decor: Altaere und Seiteneingang erneut setzen (setzt nur in Luft, doppelt schadet nicht). */
    public void redoDecor() {
        this.data.altarDone = false;
        this.data.sideDoor = false;
        this.data.groundTrees = false;                                    // 0.48.1: Kloster-Baeume erneut (nur in freie Stellen)
        this.data.snowDone = false;                                       // 0.48.1: Schnee erneut
    }

    /** Name der Statue fuer /fr site (NA1). */
    private String statueLabel(String uuid) {
        Statue st = this.manager.statues().get(UUID.fromString(uuid));
        return st == null ? "Statue (nicht geladen)" : Figures.label(st.kind(), st.variant());
    }

    /** 0.48: Anbau einer Kirche als verwahrloster Obstgarten (Friedhof-Variante 5) statt eines Friedhofs. */
    public boolean isOrchard() {
        return this.type == SiteType.GRAVEYARD && this.data.variant == SiteType.ORCHARD_VARIANT
                && this.data.layoutVersion >= SiteManager.GRAVEYARD_LAYOUT_VERSION;
    }

    /** 0.48: deutscher Name (Obstgarten statt Friedhof). */
    public String displayName() {
        if (this.type == SiteType.MONASTERY && this.data.variant == SiteType.FORTRESS_VARIANT) return "Festung";   // 0.55
        return isOrchard() ? "Obstgarten" : this.type.displayName();
    }

    /** Fuer /fr site: kurzer Zustand. */
    public String describe() {
        Block h = heart();
        StringBuilder sb = new StringBuilder((isOrchard() ? "orchard" : this.type.name().toLowerCase()) + " bei " + h.getX() + " " + h.getY() + " " + h.getZ()
                + " (" + realm().displayName() + ", Drehung " + this.data.rot * 90 + "°) Zustand " + this.data.state);
        if (this.type.randomKind() && this.data.shrineKind != null) {
            StatueKind k = StatueKind.byId(this.data.shrineKind);
            sb.append(", Figur ").append(Figures.label(k, this.data.shrineVariant));
        }
        if (this.data.state == SiteData.State.COUNTDOWN) sb.append(" ").append(this.data.countdown / 20).append(" s");
        if (this.data.redeemed) sb.append(", erlöst");
        for (int i = 0; i < this.data.sockets.size(); i++) {
            SiteData.SocketData s = this.data.sockets.get(i);
            Player t = s.target == null ? null : Bukkit.getPlayer(UUID.fromString(s.target));
            sb.append("\n  Sockel ").append(i).append(": ")
                    .append(s.statue == null ? (s.respawnAt > now() ? "leer, neu in " + (s.respawnAt - now()) / 20 + " s" : "leer") : statueLabel(s.statue))
                    .append(s.target == null ? "" : ", jagt " + (t != null ? t.getName() : s.target));
        }
        if (!this.data.smalls.isEmpty()) {
            int standing = 0, hunting = 0, dead = 0;
            for (SiteData.SocketData s : this.data.smalls) {
                Statue st = s.statue == null ? null : this.manager.statues().get(UUID.fromString(s.statue));
                if (s.statue == null) dead++;
                else if (st != null && st.targetId() != null) hunting++;
                else standing++;
            }
            sb.append("\n  Kleine: ").append(standing).append(" auf dem Platz, ").append(hunting).append(" jagen, ")
                    .append(dead).append(" getötet");
            int best = 0;
            for (int t : this.insideTicks.values()) best = Math.max(best, t);
            if (best > 0) sb.append(" (in der Kirche seit ").append(best / 20).append(" s)");
        }
        var bal = this.manager.statues().balance();
        if (this.type != SiteType.SHRINE && (bal == null || !bal.dailyRefill)) {
            sb.append("\n  Kein tägliches Nachfüllen (sites.daily-refill), Truhen bleiben leer. /fr site refill füllt sie neu.");
        } else {
            long next = this.data.lastRefill + DAY - now();
            sb.append("\n  Nachfüllen in ").append(Math.max(0, next / 20)).append(" s").append(hasBed(world()) ? " (Bett blockiert)" : "");
        }
        sb.append("\n  Karten vergeben: ").append(this.data.maps);
        if (this.type == SiteType.MONASTERY && layout().maze != null) {
            sb.append("\n  Labyrinth: ").append(layout().maze.floors().length).append(" Ebenen, ")
                    .append(layout().maze.isBaked() && this.data.mazeSeed == 0
                            ? layout().chests.stream().filter(c -> layout().maze.levelAt(c.pos().y()) >= 0).count()
                            : this.data.mazeChests == null ? 0 : this.data.mazeChests.size()).append(" Truhen in Sackgassen")
                    .append(this.data.mazeSeed != 0 ? " (eigenes Labyrinth, Startwert " + this.data.mazeSeed + ")"
                            : layout().maze.isBaked() ? " (wie in der Vorlage)" : " (noch nicht ausgebrochen)");
            for (int i = 0; i < this.data.sockets.size(); i++) {
                sb.append(i == 0 ? "\n  Ebenen der Sockel: " : ", ").append(i).append("→").append(socketLevel(i) + 1);
            }
        }
        return sb.toString();
    }

    public Vector center() {
        return heart().getLocation().toVector();
    }
}
