package de.patrick.forgottenruins;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.List;

/**
 * Zahlen fuer Statuen, Diener, Gegenstaende und Beute aus balance.yml (Roadmap G2).
 * Die Felder werden bei /fr reload neu gesetzt ({@link #load}); alle Teilsysteme teilen sich dieses eine Objekt
 * und sehen die neuen Werte deshalb sofort.
 */
public final class Balance {

    /** So lange macht ein Wurftrank des Zerfalls eine Statue verwundbar. */
    public int decayTicks;
    /** Spitzhacke gegen Statuen: Multiplikator * Angriffsschaden + Effizienzstufe. */
    public double pickaxeMultiplier;
    /** Andere Waffen gegen mittlere Statuen: Anteil am normalen Schaden. */
    public double otherWeaponFactor;
    /** Drop mittlerer Statuen: Anteil Trophaee, der Rest ist die Waffe. */
    public double totemDropChance;
    /** MB4 (0.27): mittlere Statuen lassen mit dieser Chance einen Trank des Zerfalls fallen (die Waffe gibt es nicht mehr). */
    public double statueDecayDropChance;
    /** Leben der mittleren Statuen. */
    public double statueHealth;
    /** M4: Wurftrank des Zerfalls weckt eine ruhende Statue sofort. */
    public boolean decayWakesInstantly;
    /** Paket 1J (0.57): Verfolgte koennen keine Netherportale benutzen (SH27). */
    public boolean huntedPortalBlock;
    /** SH28: Teufelsstatuen nehmen die Beute eines getoeteten Spielers in eine Truhe an ihrem Sockel. */
    public boolean devilLootTheft;
    public int devilLootSearchRadius;
    /** SH29: alle so viele besiegte Teufelsstatuen erscheint ein echter Teufel (0 = aus), nach so vielen Ticks. */
    public int realDevilEvery, realDevilDelayTicks;
    public double realDevilDistance;
    /** M5: nach so viel Schaden unter Zerfall teleportiert sich die Statue, in diesem Umkreis um den Angreifer. */
    public double decayTeleportDamage, decayTeleportRadius;

    public double decayChanceUpper;
    public int decayMaxPerChurch;
    public double decayChanceShrine;
    public double holyBellChance;

    public int holyBellTicks;
    /** Stumpfes Schwert des Engels: Angriffsschaden und -geschwindigkeit. */
    public double angelSwordDamage, angelSwordSpeed;
    /** I1: Faktor auf den Schaden gegen feindliche bzw. friedliche Mobs. */
    public double angelSwordHostileFactor, angelSwordPeacefulFactor;
    /** I2: Schwert und Axt nur mit Statuen reparierbar. */
    public boolean repairOnlyWithStatues;
    /** Verzauberungen, die Schwert und Axt nie bekommen (z. B. minecraft:mending). */
    public java.util.Set<String> blockedEnchantments;

    // Totems (Trophaeen in einer Hand)
    public int totemUses;
    public int angelTotemCooldownTicks, devilTotemCooldownTicks, devilTotemFireResTicks;
    public double angelTotemMinDamage, angelTotemFallReduction, devilTotemFireReduction;

    // Beute: Obergrenzen je Ebene (Loot-Tabelle) und Ort
    public final java.util.Map<String, int[]> lootCaps = new java.util.HashMap<>();
    public double holyBookChance;
    /** CO2 (0.44): Codex-Seiten. Chance je Truhe, Hoechstzahl je Ort (Altar, Friedhof, Kirche), Scriptorium, Gewicht. */
    public double codexPageChance, codexUnknownWeight;
    public int codexMaxShrine, codexMaxGraveyard, codexMaxChurch, codexMaxMonastery, codexScriptoriumMin, codexScriptoriumMax;
    /** CO3 (0.44): XP je Aufgabe in Stufe 1, Faktor je weitere Stufe. */
    public int codexTaskXp;
    public double codexTaskXpFactor;
    /** CO5 (0.45): Bildstil der Codex-Seiten (tinte, holzschnitt, pixel). */
    public String codexImageStyle = "tinte";
    /** L1: hoechstens so viele Karten pro Ort. */
    public int mapsPerSite;
    /** KL3: Chance je Ort (und Nachfuellen) auf eine Karte zum naechstgroesseren Ort; Kirchen: Karte zum Tor. */
    public double chainMapChance, gateMapChance;

    // Verzauberungen Schutz Gabriels und Beelzebubs Fliegen
    public double gabrielPotionFactor, gabrielHealAmount;
    public int gabrielHealIntervalTicks, gabrielCombatTicks;
    public double beelzebubDamage;
    public int beelzebubTicks;
    /** I5: so viele Fliegen erscheinen beim Treffer. */
    public int beelzebubFlies;
    public int devilAxeFireTicks;
    private double[] bloodsucker;

    // Faehigkeiten der mittleren Statuen
    public boolean fatigueEnabled;
    public int fatigueAmplifier;
    public double fatigueRadius;
    public boolean skeletonsEnabled;
    public int skeletonMinTicks, skeletonMaxTicks, skeletonMaxAlive, skeletonMaxPerCall;
    public boolean lightBallsEnabled;
    public int lightBallMinTicks, lightBallMaxTicks;
    public double lightBallDamage, lightBallRange, lightBallSpeed;
    public boolean presenceEnabled;

    // Kleine Statuen
    public double smallHealth, smallScale, smallTouchDamage, smallTouchReach, smallGiveUpDistance, smallWakeRadius;
    public double smallOtherWeaponFactor, smallDecayDropChance, smallDecayMultiplier;
    public int smallTouchCooldownTicks, smallActivationTicks;

    // Orte (Roadmap G3, M2, M3)
    public boolean dailyRefill;
    public long statueRespawnTicks;
    public int churchCountdownTicks, graveyardCountdownTicks, shrineCountdownTicks, shrineGreedTicks;
    public int churchTriggerMin, churchTriggerMax;
    /** Kloster (KO5): Countdown, Leine der Labyrinth-Statuen (Sekunden), Bann im Labyrinth (Abbaulaehmung, -1 = aus). */
    public int monasteryCountdownTicks, mazeLeashSeconds, mazeFatigueAmplifier;

    // Diener (lebendige Engel und Teufel der Bosskaempfe)
    public double servantHealth, servantSpeed, servantScale, servantFollowRange;
    public int servantExperience;
    public double lightBallServantDamage, lightBallServantSpeed, lightBallServantRange, angelKeepMin, angelKeepMax;
    public int lightBallServantMinTicks, lightBallServantMaxTicks;
    public double shockwaveDamage, shockwaveRadius, shockwaveKnockback, shockwaveTrigger;
    public int shockwaveMinTicks, shockwaveMaxTicks;
    public double swordDamage, swordReach;
    public int swordCooldownTicks;
    public double clawDamage, clawReach;
    public int clawCooldownTicks;
    public double fireRingDamage, fireRingRadius, fireRingSpeed, fireRingTrigger;
    public int fireRingFireTicks, fireRingMinTicks, fireRingMaxTicks;
    public double fireTrailDamage, fireTrailContactDamage, fireTrailLength, fireTrailSpeed, fireTrailMinDistance, fireTrailMaxDistance;
    public int fireTrailTicks, fireTrailFireTicks, fireTrailMinTicks, fireTrailMaxTicks;

    // Trefferboxen (G5)
    public boolean modelBoxes;
    public double statueBodyScale, servantBodyScale;

    public Balance(FileConfiguration root) {
        load(root);
    }

    /** Alle Werte (neu) lesen. Fehlende nehmen den Standard (aus dem Jar bzw. hier im Code). */
    public void load(FileConfiguration root) {
        if (root == null) root = new YamlConfiguration();
        ConfigurationSection m = section(root, "statues.medium");
        this.statueHealth = Math.max(1, m.getDouble("health", 80));
        this.decayTicks = (int) Math.round(m.getDouble("decay-seconds", 120) * 20);
        this.pickaxeMultiplier = m.getDouble("pickaxe-multiplier", 1.5);
        this.otherWeaponFactor = m.getDouble("other-weapon-factor", 0.25);
        this.totemDropChance = m.getDouble("trophy-drop-chance", 0.50);
        if (this.totemDropChance == 0.40) this.totemDropChance = 0.50;     // 0.27 (MB4): alter Standard -> neuer Standard
        this.statueDecayDropChance = m.getDouble("decay-potion-drop-chance", 0.75);   // 0.27 (MB4): statt der Waffe
        this.decayWakesInstantly = m.getBoolean("decay-wakes-instantly", true);
        this.decayTeleportDamage = m.getDouble("decay-teleport.damage", 4);
        this.decayTeleportRadius = m.getDouble("decay-teleport.radius", 7);
        this.huntedPortalBlock = root.getBoolean("statues.hunted-portal-block", true);
        ConfigurationSection dv = section(root, "statues.devil");
        this.devilLootTheft = dv.getBoolean("loot-theft.enabled", true);
        this.devilLootSearchRadius = Math.max(1, dv.getInt("loot-theft.search-radius", 4));
        this.realDevilEvery = Math.max(0, dv.getInt("real-devil.every", 5));
        this.realDevilDelayTicks = (int) Math.round(Math.max(0, dv.getDouble("real-devil.delay-seconds", 2)) * 20);
        this.realDevilDistance = dv.getDouble("real-devil.distance", 2.5);

        ConfigurationSection it = section(root, "items");
        this.holyBellTicks = (int) Math.round(it.getDouble("holy-bell.seconds", 60) * 20);
        this.angelSwordDamage = it.getDouble("angel-sword.damage", 7);
        this.angelSwordSpeed = it.getDouble("angel-sword.speed", 1.0);
        this.angelSwordHostileFactor = it.getDouble("angel-sword.hostile-factor", 2.0);
        this.angelSwordPeacefulFactor = it.getDouble("angel-sword.peaceful-factor", 0.5);
        this.repairOnlyWithStatues = it.getBoolean("repair-only-with-statues", true);
        List<String> blocked = it.getStringList("blocked-enchantments");
        if (!it.contains("blocked-enchantments")) blocked = List.of("minecraft:mending");
        this.blockedEnchantments = new java.util.HashSet<>(blocked);
        this.devilAxeFireTicks = (int) Math.round(it.getDouble("devil-axe.fire-seconds", 4) * 20);

        ConfigurationSection t = section(root, "items.totems");
        this.totemUses = Math.max(1, t.getInt("uses", 3));
        this.angelTotemCooldownTicks = (int) Math.round(t.getDouble("angel.cooldown-seconds", 180) * 20);
        this.angelTotemMinDamage = t.getDouble("angel.min-damage", 4);
        this.angelTotemFallReduction = t.getDouble("angel.fall-reduction", 0.30);
        this.devilTotemCooldownTicks = (int) Math.round(t.getDouble("devil.cooldown-seconds", 240) * 20);
        this.devilTotemFireResTicks = (int) Math.round(t.getDouble("devil.fire-resistance-seconds", 30) * 20);
        this.devilTotemFireReduction = t.getDouble("devil.fire-reduction", 0.25);

        ConfigurationSection l = section(root, "loot");
        this.decayChanceUpper = l.getDouble("decay-potion-chance-church", 0.20);
        this.decayMaxPerChurch = l.getInt("decay-potion-max-per-church", 2);
        this.decayChanceShrine = l.getDouble("decay-potion-chance-shrine", 0.15);
        this.holyBellChance = l.getDouble("holy-bell-chance", 0.05);
        this.holyBookChance = l.getDouble("holy-enchantment-chance", 0.10);
        this.mapsPerSite = l.getInt("maps.max-per-site", 1);
        this.chainMapChance = l.getDouble("maps.chain-chance", 0.50);
        this.gateMapChance = l.getDouble("maps.gate-chance", 0.10);
        this.lootCaps.clear();
        ConfigurationSection caps = l.getConfigurationSection("caps");
        if (caps == null) {
            this.lootCaps.put("forgotten_ruins:chests/ruined_chapel_catacombs", new int[] {2, 5});
            this.lootCaps.put("forgotten_ruins:chests/ruined_chapel_crypt", new int[] {1, 2});
            this.lootCaps.put("forgotten_ruins:chests/ruined_chapel", new int[] {1, 1});
            this.lootCaps.put("forgotten_ruins:chests/forgotten_graveyard", new int[] {1, 1});
            this.lootCaps.put("forgotten_ruins:chests/forgotten_monastery", new int[] {1, 2});
            this.lootCaps.put("forgotten_ruins:chests/forgotten_monastery_maze", new int[] {2, 4});
        } else {
            for (String key : caps.getKeys(false)) {
                ConfigurationSection c = caps.getConfigurationSection(key);
                if (c == null) continue;
                this.lootCaps.put("forgotten_ruins:chests/" + key, new int[] {c.getInt("golden-apples", -1), c.getInt("diamonds", -1)});
            }
        }

        ConfigurationSection cx = section(root, "codex");
        this.codexPageChance = cx.getDouble("pages.chance-per-chest", 0.5);
        this.codexMaxShrine = Math.max(0, cx.getInt("pages.max-per-site.shrine", 1));
        this.codexMaxGraveyard = Math.max(0, cx.getInt("pages.max-per-site.graveyard", 1));
        this.codexMaxChurch = Math.max(0, cx.getInt("pages.max-per-site.church", 2));
        this.codexMaxMonastery = Math.max(0, cx.getInt("pages.max-per-site.monastery", 3));   // 0.99.2: auch in Truhen
        this.codexScriptoriumMin = Math.max(0, cx.getInt("pages.scriptorium.min", 2));
        this.codexScriptoriumMax = Math.max(this.codexScriptoriumMin, cx.getInt("pages.scriptorium.max", 4));
        this.codexUnknownWeight = Math.max(1.0, cx.getDouble("pages.unknown-weight", 3.0));
        this.codexTaskXp = Math.max(0, cx.getInt("tasks.xp", 50));
        this.codexTaskXpFactor = Math.max(1.0, cx.getDouble("tasks.xp-factor", 2.0));
        this.codexImageStyle = cx.getString("images.style", "tinte");

        ConfigurationSection e = section(root, "enchantments");
        this.gabrielPotionFactor = e.getDouble("gabriel.potion-factor", 0.5);
        this.gabrielHealAmount = e.getDouble("gabriel.heal-amount", 2);
        this.gabrielHealIntervalTicks = Math.max(1, (int) Math.round(e.getDouble("gabriel.heal-interval-seconds", 2) * 20));
        this.gabrielCombatTicks = (int) Math.round(e.getDouble("gabriel.combat-seconds", 6) * 20);
        this.beelzebubDamage = e.getDouble("beelzebub.damage", 0.5);            // I5: je Stich einer Fliege
        this.beelzebubTicks = Math.max(20, (int) Math.round(e.getDouble("beelzebub.seconds", 10) * 20));   // so lange leben sie
        this.beelzebubFlies = Math.max(1, e.getInt("beelzebub.flies", 4));
        List<Double> bs = e.getDoubleList("bloodsucker-percent");
        if (bs.isEmpty()) bs = List.of(2.5, 5.0, 10.0, 15.0, 20.0);
        this.bloodsucker = bs.stream().mapToDouble(Double::doubleValue).toArray();

        ConfigurationSection a = section(root, "statues.medium.abilities");
        this.fatigueEnabled = a.getBoolean("mining-fatigue.enabled", true);
        this.fatigueAmplifier = Math.max(0, a.getInt("mining-fatigue.level", 1) - 1);
        this.fatigueRadius = a.getDouble("mining-fatigue.radius", 32);
        this.skeletonsEnabled = a.getBoolean("devil-skeletons.enabled", true);
        this.skeletonMinTicks = (int) Math.round(a.getDouble("devil-skeletons.min-seconds", 20) * 20);
        this.skeletonMaxTicks = Math.max(this.skeletonMinTicks, (int) Math.round(a.getDouble("devil-skeletons.max-seconds", 30) * 20));
        this.skeletonMaxAlive = a.getInt("devil-skeletons.max-alive", 2);
        this.skeletonMaxPerCall = Math.max(1, a.getInt("devil-skeletons.per-call", 2));
        this.lightBallsEnabled = a.getBoolean("angel-light-balls.enabled", true);
        this.lightBallMinTicks = (int) Math.round(a.getDouble("angel-light-balls.min-seconds", 5) * 20);
        this.lightBallMaxTicks = Math.max(this.lightBallMinTicks, (int) Math.round(a.getDouble("angel-light-balls.max-seconds", 8) * 20));
        this.lightBallDamage = a.getDouble("angel-light-balls.damage", 4);
        this.lightBallRange = a.getDouble("angel-light-balls.range", 24);
        this.lightBallSpeed = a.getDouble("angel-light-balls.speed", 0.15);
        this.presenceEnabled = a.getBoolean("presence", true);

        ConfigurationSection k = section(root, "statues.small");
        this.smallHealth = k.getDouble("health", 20);
        this.smallScale = k.getDouble("hitbox-scale", 0.85);
        this.smallTouchDamage = k.getDouble("touch-damage", 3);
        this.smallTouchReach = k.getDouble("touch-reach", 0.5);
        this.smallTouchCooldownTicks = (int) Math.round(k.getDouble("touch-cooldown-seconds", 3) * 20);
        this.smallGiveUpDistance = k.getDouble("give-up-distance", 20);
        this.smallActivationTicks = (int) Math.round(k.getDouble("activation-seconds", 10) * 20);
        this.smallWakeRadius = k.getDouble("wake-radius", 12);
        this.smallOtherWeaponFactor = k.getDouble("other-weapon-factor", 0.5);
        this.smallDecayDropChance = k.getDouble("decay-potion-drop-chance", 0.25);
        this.smallDecayMultiplier = k.getDouble("decay-damage-multiplier", 2.0);

        ConfigurationSection s = section(root, "sites");
        this.dailyRefill = s.getBoolean("daily-refill", false);
        this.statueRespawnTicks = Math.max(0, Math.round(s.getDouble("statue-respawn-days", 1) * 24000));
        this.churchCountdownTicks = seconds(s, "church.countdown-seconds", 120);
        this.churchTriggerMin = s.getInt("church.trigger-min-height", 1);
        this.churchTriggerMax = Math.max(this.churchTriggerMin, s.getInt("church.trigger-max-height", 3));
        this.graveyardCountdownTicks = seconds(s, "graveyard.countdown-seconds", 30);
        this.shrineCountdownTicks = seconds(s, "shrine.countdown-seconds", 60);
        this.shrineGreedTicks = seconds(s, "shrine.greed-seconds", 5);
        this.monasteryCountdownTicks = seconds(s, "monastery.countdown-seconds", 60);
        this.mazeLeashSeconds = Math.max(1, s.getInt("monastery.leash-seconds", 15));
        this.mazeFatigueAmplifier = s.getInt("monastery.maze-mining-fatigue", 3) - 1;

        ConfigurationSection d = section(root, "servants");
        this.servantHealth = Math.max(1, d.getDouble("health", 50));
        this.servantSpeed = d.getDouble("speed", 0.27);
        this.servantScale = d.getDouble("scale", 0.8);
        this.servantFollowRange = d.getDouble("follow-range", 40);
        this.servantExperience = d.getInt("experience", 5);
        this.lightBallServantDamage = d.getDouble("angel.light-balls.damage", 5);
        this.lightBallServantSpeed = d.getDouble("angel.light-balls.speed", 0.4);
        this.lightBallServantRange = d.getDouble("angel.light-balls.range", 22);
        this.lightBallServantMinTicks = seconds(d, "angel.light-balls.min-seconds", 2.5);
        this.lightBallServantMaxTicks = Math.max(this.lightBallServantMinTicks, seconds(d, "angel.light-balls.max-seconds", 4));
        this.angelKeepMin = d.getDouble("angel.light-balls.keep-distance-min", 9);
        this.angelKeepMax = Math.max(this.angelKeepMin + 1, d.getDouble("angel.light-balls.keep-distance-max", 16));
        this.shockwaveDamage = d.getDouble("angel.shockwave.damage", 3);
        this.shockwaveRadius = d.getDouble("angel.shockwave.radius", 5.5);
        this.shockwaveKnockback = d.getDouble("angel.shockwave.knockback", 1.4);
        this.shockwaveTrigger = d.getDouble("angel.shockwave.trigger-distance", 3.5);
        this.shockwaveMinTicks = seconds(d, "angel.shockwave.min-seconds", 5);
        this.shockwaveMaxTicks = Math.max(this.shockwaveMinTicks, seconds(d, "angel.shockwave.max-seconds", 7));
        this.swordDamage = d.getDouble("angel.sword.damage", 7);
        this.swordReach = d.getDouble("angel.sword.reach", 2.8);
        this.swordCooldownTicks = seconds(d, "angel.sword.cooldown-seconds", 1.4);
        this.clawDamage = d.getDouble("devil.claws.damage", 6);
        this.clawReach = d.getDouble("devil.claws.reach", 2.6);
        this.clawCooldownTicks = seconds(d, "devil.claws.cooldown-seconds", 1.1);
        this.fireRingDamage = d.getDouble("devil.fire-ring.damage", 5);
        this.fireRingRadius = d.getDouble("devil.fire-ring.radius", 7.5);
        this.fireRingSpeed = d.getDouble("devil.fire-ring.speed", 0.28);
        this.fireRingTrigger = d.getDouble("devil.fire-ring.trigger-distance", 5);
        this.fireRingFireTicks = seconds(d, "devil.fire-ring.burn-seconds", 4);
        this.fireRingMinTicks = seconds(d, "devil.fire-ring.min-seconds", 6);
        this.fireRingMaxTicks = Math.max(this.fireRingMinTicks, seconds(d, "devil.fire-ring.max-seconds", 8));
        this.fireTrailContactDamage = d.getDouble("devil.fire-trail.contact-damage", 5);
        this.fireTrailDamage = d.getDouble("devil.fire-trail.trail-damage", 2);
        this.fireTrailLength = d.getDouble("devil.fire-trail.length", 12);
        this.fireTrailSpeed = d.getDouble("devil.fire-trail.speed", 0.7);
        this.fireTrailMinDistance = d.getDouble("devil.fire-trail.min-distance", 4);
        this.fireTrailMaxDistance = d.getDouble("devil.fire-trail.max-distance", 16);
        this.fireTrailTicks = seconds(d, "devil.fire-trail.trail-seconds", 4);
        this.fireTrailFireTicks = seconds(d, "devil.fire-trail.burn-seconds", 4);
        this.fireTrailMinTicks = seconds(d, "devil.fire-trail.min-seconds", 5);
        this.fireTrailMaxTicks = Math.max(this.fireTrailMinTicks, seconds(d, "devil.fire-trail.max-seconds", 7));

        ConfigurationSection h = section(root, "hitboxes");
        this.modelBoxes = h.getBoolean("model-boxes", true);
        this.statueBodyScale = Math.max(0.3, h.getDouble("statues.body-scale", 1.0));
        this.servantBodyScale = Math.max(0.3, h.getDouble("servants.body-scale", 1.1));
    }

    /** Abschnitt oder ein leerer (dann gelten die Standardwerte). */
    private static ConfigurationSection section(FileConfiguration root, String path) {
        ConfigurationSection s = root.getConfigurationSection(path);
        return s != null ? s : new YamlConfiguration().createSection(path);
    }

    private static int seconds(ConfigurationSection s, String path, double def) {
        return Math.max(1, (int) Math.round(s.getDouble(path, def) * 20));
    }

    /** Blutsauger: Anteil des Schadens, der als Leben zurueckkommt (Stufe 1..). */
    public double bloodsuckerFraction(int level) {
        if (level <= 0) return 0;
        return this.bloodsucker[Math.min(level, this.bloodsucker.length) - 1] / 100.0;
    }

    /** Ausholen und Nachlauf einer Diener-Faehigkeit (Ticks), Pfad z. B. "angel.sword". */
    public static int servantTicks(String ability, String which, int def) {
        return Math.max(1, BalanceFile.i("servants." + ability + "." + which, def));
    }
}
