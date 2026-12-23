package de.patrick.forgottenruins.reward;

import org.bukkit.configuration.file.FileConfiguration;

/** Werte aus dem Abschnitt {@code items.rewards} der balance.yml (Phase 6.7). Bei /fr reload neu gelesen. */
public class RewardConfig {

    public int wingsRescueTicks;
    /** BL7: Schub je Tick beim Gleiten mit den Schwingen und Hoechstgeschwindigkeit (Bloecke pro Tick). */
    public double wingsBoost, wingsMaxSpeed;
    /** BL9: Erfahrungsstufen fuer das Anbringen eines Skins am Amboss. */
    public int skinCostLevels;
    public double wingsRescueSpeed;

    public double eyeDamage, eyeRadius, eyeSpeed, eyeRange;
    public int eyeCooldownTicks;
    /** BL4: Rechtsklick mit dem Auge, heilige Druckwelle. */
    public double waveDamage, waveRadius, waveKnockback, waveSpeed;
    public int waveCooldownTicks;
    /** BL5: Auge in der Hand, so viel vom Countdown bleibt Teufelsstatuen. */
    public double eyeDevilCountdownFactor;

    public double swordDamage, swordAttackSpeed;
    public int swordBurnTicks;
    public int trailLength, trailTicks;
    public double trailDamage;
    public int swordCooldownTicks;
    /** 0.58.2: Keule des Satans. Hauptangriff = Magma-Riss nach vorn, Rechtsklick = Sprung mit Magma-Stern. */
    public int clubMainCooldownTicks, clubCrackTicks;
    public int slamRays, slamLength;
    public double slamCrater, slamRadius, slamDamage, slamJump, slamKnockback;

    public double heartFleeRadius;
    public double heartAngelCountdownFactor;
    /**
     * SH32 (0.58): ab welchem Erfahrungslevel eine Mobart vor dem Traeger des Herzens flieht. Mobs, die nicht in der
     * Tabelle stehen: feindliche ab {@link #heartDefaultHostileLevel}, alle anderen ab {@link #heartDefaultPeacefulLevel}.
     */
    public final java.util.Map<org.bukkit.entity.EntityType, Integer> heartLevels = new java.util.HashMap<>();
    public int heartDefaultHostileLevel, heartDefaultPeacefulLevel;

    public double ophanielStatueScale, satanStatueScale;
    /** 0.91: Groesse (= Hoehe in Bloecken) der Sockel unter den Boss-Statuen, 0 = kein Sockel. */
    public double ophanielSockelScale, satanSockelScale;
    /** BL10: Ring des Ophaniel. */
    public int ringLightLevel;
    public double ringDeflectDegrees, ringDeflectRange, ringDeflectChance, ringDebuffFactor;
    /** 0.89: Auge (Haupthand) + Ring (zweite Hand). */
    public double pairDeflectChance, pairEyeDamageFactor;
    /** 0.90: Keule (Haupthand) + Herz (zweite Hand). */
    public double pairClubDamageFactor, pairHeartLevelFactor;
    /** 0.87: kreisender Ring um den Traeger. */
    public boolean ringHalo, ringHaloSelf;
    public double ringHaloDiameter, ringHaloTiltMin, ringHaloTiltMax, ringHaloSpin, ringHaloPrecession, ringHaloFlareSpin;
    public int ringHaloTiltPeriodTicks, ringHaloFlareTicks;
    /** TP6 (0.86): Helm mit Schaedel des Satans - in Lava heilen statt brennen und schwimmen. */
    public double skullHealAmount, skullSwimSpeed, skullSprintSpeed, skullSinkSpeed;
    public int skullHealIntervalTicks;
    public boolean skullLavaVision;
    /** BL1: Umkreis, in dem eine aufgestellte Statue des Ophaniel Mobs friedlich macht. */
    public double ophanielPeaceRadius;
    /** BL2: Umkreis, aus dem eine aufgestellte Statue des Satans die Statuen vertreibt. */
    public double satanFleeRadius;
    /** SH30: aus diesem Umkreis kommen feindliche Mobs zur Statue; so weit vor ihr bleiben sie stehen. */
    public double satanLureRadius, satanStandDistance;
    /** SH31: Umkreis um eine Teufelstrophaee, die im Umkreis der Statue steht. */
    public double satanTrophyRadius;

    public RewardConfig(FileConfiguration c) {
        load(c);
    }

    public void load(FileConfiguration c) {
        this.wingsRescueTicks = (int) Math.round(c.getDouble("items.rewards.wings.rescue-seconds", 8) * 20);
        this.wingsRescueSpeed = c.getDouble("items.rewards.wings.rescue-speed", 1.1);
        this.wingsBoost = Math.max(0, c.getDouble("items.rewards.wings.glide-boost", 0.012));
        this.wingsMaxSpeed = Math.max(0.1, c.getDouble("items.rewards.wings.max-speed", 1.8));
        this.skinCostLevels = Math.max(1, Math.min(39, c.getInt("items.rewards.skin-cost-levels", 5)));

        this.eyeDamage = c.getDouble("items.rewards.eye.damage", 6);
        this.eyeRadius = c.getDouble("items.rewards.eye.radius", 2.5);
        this.eyeSpeed = Math.max(0.1, c.getDouble("items.rewards.eye.speed", 0.7));
        this.eyeRange = c.getDouble("items.rewards.eye.range", 40);
        this.eyeCooldownTicks = (int) Math.round(c.getDouble("items.rewards.eye.cooldown-seconds", 3) * 20);
        this.waveDamage = c.getDouble("items.rewards.eye.wave.damage", 5);
        this.waveRadius = Math.max(1, c.getDouble("items.rewards.eye.wave.radius", 6));
        this.waveKnockback = c.getDouble("items.rewards.eye.wave.knockback", 1.4);
        this.waveSpeed = Math.max(0.1, c.getDouble("items.rewards.eye.wave.speed", 0.6));
        this.waveCooldownTicks = (int) Math.round(c.getDouble("items.rewards.eye.wave.cooldown-seconds", 10) * 20);
        this.eyeDevilCountdownFactor = Math.max(0.05, Math.min(1.0, c.getDouble("items.rewards.eye.devil-countdown-factor", 0.5)));

        this.swordDamage = c.getDouble("items.rewards.sword.damage", 9);
        this.swordAttackSpeed = c.getDouble("items.rewards.sword.attack-speed", 1.6);
        this.swordBurnTicks = (int) Math.round(c.getDouble("items.rewards.sword.burn-seconds", 6) * 20);
        this.trailLength = Math.max(1, c.getInt("items.rewards.sword.trail-length", 14));
        this.trailTicks = (int) Math.round(c.getDouble("items.rewards.sword.trail-seconds", 3) * 20);
        this.trailDamage = c.getDouble("items.rewards.sword.trail-damage", 3);
        this.swordCooldownTicks = (int) Math.round(c.getDouble("items.rewards.sword.cooldown-seconds", 5) * 20);
        this.clubMainCooldownTicks = (int) Math.round(Math.max(0, c.getDouble("items.rewards.sword.main-cooldown-seconds", 1.5)) * 20);
        this.clubCrackTicks = (int) Math.round(Math.max(0.5, c.getDouble("items.rewards.sword.crack-seconds", 4)) * 20);
        this.slamRays = Math.max(1, c.getInt("items.rewards.sword.slam.rays", 5));
        this.slamLength = Math.max(1, c.getInt("items.rewards.sword.slam.length", 5));
        this.slamCrater = Math.max(0, c.getDouble("items.rewards.sword.slam.crater", 1.5));
        this.slamRadius = Math.max(0, c.getDouble("items.rewards.sword.slam.radius", 3.5));
        this.slamDamage = Math.max(0, c.getDouble("items.rewards.sword.slam.damage", 8));
        this.slamJump = Math.max(0, c.getDouble("items.rewards.sword.slam.jump", 0.9));
        this.slamKnockback = Math.max(0, c.getDouble("items.rewards.sword.slam.knockback", 1.0));

        this.heartFleeRadius = c.getDouble("items.rewards.heart.flee-radius", 12);
        this.heartAngelCountdownFactor = Math.max(0.05, Math.min(1.0, c.getDouble("items.rewards.heart.angel-countdown-factor", 0.5)));

        this.ophanielStatueScale = Math.max(0.1, c.getDouble("items.rewards.statue-scale.ophaniel", 1.0));
        this.satanStatueScale = Math.max(0.1, c.getDouble("items.rewards.statue-scale.satan", 1.0));
        this.ophanielSockelScale = Math.max(0, c.getDouble("items.rewards.statue-sockel.ophaniel", 1.6));
        this.satanSockelScale = Math.max(0, c.getDouble("items.rewards.statue-sockel.satan", 1.8));
        this.ringLightLevel = c.getInt("items.rewards.ring.light-level", 15);
        this.ringDeflectDegrees = Math.max(0, c.getDouble("items.rewards.ring.deflect-degrees", 20));
        this.ringDeflectRange = Math.max(0, c.getDouble("items.rewards.ring.deflect-range", 5));
        // AR6 (0.61): jedes Geschoss wird nur mit dieser Chance abgelenkt (einmal gewuerfelt pro Geschoss)
        this.ringDeflectChance = Math.max(0, Math.min(1, c.getDouble("items.rewards.ring.deflect-chance", 0.5)));
        this.pairDeflectChance = Math.max(0, Math.min(1, c.getDouble("items.rewards.eye-and-ring.deflect-chance", 0.75)));
        this.pairEyeDamageFactor = Math.max(0, c.getDouble("items.rewards.eye-and-ring.eye-damage-factor", 1.5));
        this.pairClubDamageFactor = Math.max(0, c.getDouble("items.rewards.club-and-heart.club-damage-factor", 1.5));
        this.pairHeartLevelFactor = Math.max(0, Math.min(1, c.getDouble("items.rewards.club-and-heart.heart-level-factor", 0.75)));
        this.ringHalo = c.getBoolean("items.rewards.ring.halo.enabled", true);
        this.ringHaloSelf = c.getBoolean("items.rewards.ring.halo.self-visible", true);
        this.ringHaloDiameter = Math.max(0.5, c.getDouble("items.rewards.ring.halo.diameter", 1.6));
        this.ringHaloTiltMin = c.getDouble("items.rewards.ring.halo.tilt-min", 15);
        this.ringHaloTiltMax = Math.max(this.ringHaloTiltMin, c.getDouble("items.rewards.ring.halo.tilt-max", 45));
        this.ringHaloTiltPeriodTicks = (int) Math.round(c.getDouble("items.rewards.ring.halo.tilt-period-seconds", 6) * 20);
        this.ringHaloFlareSpin = Math.max(1, c.getDouble("items.rewards.ring.halo.deflect-spin-factor", 6));
        this.ringHaloFlareTicks = (int) Math.round(c.getDouble("items.rewards.ring.halo.deflect-seconds", 1.5) * 20);
        this.ringHaloSpin = c.getDouble("items.rewards.ring.halo.spin-speed", 4);
        this.ringHaloPrecession = c.getDouble("items.rewards.ring.halo.wobble-speed", 1.5);
        this.ringDebuffFactor = Math.max(0.05, Math.min(1.0, c.getDouble("items.rewards.ring.debuff-factor", 0.5)));
        this.ophanielPeaceRadius = Math.max(0, c.getDouble("items.rewards.ophaniel-statue.peace-radius", 12));
        this.satanFleeRadius = Math.max(0, c.getDouble("items.rewards.satan-statue.flee-radius", 12));
        // SH30/SH31 (0.58): Feinde anlocken, Teufelstrophaeen im Umkreis erweitern die Wirkung
        this.satanLureRadius = Math.max(0, c.getDouble("items.rewards.satan-statue.lure-radius", 24));
        this.satanStandDistance = Math.max(1, c.getDouble("items.rewards.satan-statue.stand-distance", 3));
        this.satanTrophyRadius = Math.max(0, c.getDouble("items.rewards.satan-statue.trophy-radius", 6));
        this.skullHealAmount = Math.max(0, c.getDouble("items.rewards.skull.lava-heal", 2));
        this.skullHealIntervalTicks = Math.max(1, (int) Math.round(c.getDouble("items.rewards.skull.lava-heal-interval-seconds", 1) * 20));
        this.skullSwimSpeed = Math.max(0, c.getDouble("items.rewards.skull.swim-speed", 0.16));
        this.skullSprintSpeed = Math.max(0, c.getDouble("items.rewards.skull.sprint-swim-speed", 0.26));
        this.skullSinkSpeed = Math.max(0, c.getDouble("items.rewards.skull.sink-speed", 0.03));
        this.skullLavaVision = c.getBoolean("items.rewards.skull.lava-vision", true);
        loadHeartLevels(c);
    }

    /** Standardtabelle SH32 (24.11.2026), gilt fuer alles, was in der balance.yml fehlt. */
    private static final Object[][] DEFAULT_HEART_LEVELS = {
            {0, new String[] {"villager", "wandering_trader"}},
            {1, new String[] {"spider", "cave_spider", "silverfish", "endermite"}},
            {3, new String[] {"slime", "magma_cube"}},
            {5, new String[] {"creeper"}},
            {10, new String[] {"zombie", "husk", "drowned", "zombie_villager", "zombified_piglin"}},
            {15, new String[] {"piglin", "hoglin", "zoglin"}},
            {20, new String[] {"skeleton", "stray", "bogged", "parched", "phantom"}},
            {25, new String[] {"witch", "pillager", "vindicator", "enderman"}},
            {30, new String[] {"ghast", "blaze", "guardian", "breeze"}},
            {40, new String[] {"ravager", "evoker", "vex", "illusioner"}},
            {50, new String[] {"iron_golem", "snow_golem"}},
            {75, new String[] {"piglin_brute", "shulker"}},
            {100, new String[] {"wither_skeleton"}},
            {150, new String[] {"warden"}},
    };

    /** Tabelle {@code items.rewards.heart.levels}: Schluessel = Level, Wert = Liste von Mobarten (Namen wie in /summon). */
    private void loadHeartLevels(FileConfiguration c) {
        this.heartLevels.clear();
        for (Object[] row : DEFAULT_HEART_LEVELS) {
            for (String n : (String[]) row[1]) putHeartLevel(n, (Integer) row[0], false);
        }
        org.bukkit.configuration.ConfigurationSection sec = c.getConfigurationSection("items.rewards.heart.levels");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                int level;
                try {
                    level = Math.max(0, Integer.parseInt(key.trim()));
                } catch (NumberFormatException e) {
                    org.bukkit.Bukkit.getLogger().warning("[ForgottenRuins] items.rewards.heart.levels: '" + key + "' ist keine Zahl");
                    continue;
                }
                for (String n : sec.getStringList(key)) putHeartLevel(n, level, true);
            }
        }
        this.heartDefaultHostileLevel = Math.max(0, c.getInt("items.rewards.heart.default-hostile-level", 50));
        this.heartDefaultPeacefulLevel = Math.max(0, c.getInt("items.rewards.heart.default-peaceful-level", 0));
    }

    private void putHeartLevel(String name, int level, boolean warn) {
        String n = name.trim().toLowerCase(java.util.Locale.ROOT);
        if (n.startsWith("minecraft:")) n = n.substring(10);
        org.bukkit.entity.EntityType t = org.bukkit.Registry.ENTITY_TYPE.get(org.bukkit.NamespacedKey.minecraft(n));
        if (t == null) {
            if (warn) org.bukkit.Bukkit.getLogger().warning("[ForgottenRuins] items.rewards.heart.levels: unbekannter Mob '" + name + "'");
            return;
        }
        this.heartLevels.put(t, level);
    }
}
