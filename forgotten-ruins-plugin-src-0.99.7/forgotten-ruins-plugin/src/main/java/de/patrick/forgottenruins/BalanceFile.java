package de.patrick.forgottenruins;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/**
 * Die Balancing-Datei {@code plugins/ForgottenRuins/balance.yml} (Roadmap G2): alle Spielwerte fuer Statuen, Diener,
 * Bosse, Gegenstaende und Beute an einer Stelle, geordnet nach Bereichen.
 * <p>
 * Fehlende Werte nehmen den Standard aus der mitgelieferten balance.yml im Plugin-Jar. {@code /fr reload} liest die
 * Datei neu und gibt die Werte an alle Teilsysteme weiter ({@link #onReload}); {@code /fr set} aendert einen Wert,
 * speichert die Datei und laedt neu. Beim ersten Start mit dieser Datei werden selbst geaenderte Werte aus der alten
 * config.yml uebernommen ({@link #migrateFrom}).
 */
public final class BalanceFile {

    public static final String FILE = "balance.yml";
    private static BalanceFile instance;

    private final JavaPlugin plugin;
    private final File file;
    private final YamlConfiguration defaults;
    private YamlConfiguration cfg;
    private final List<Runnable> listeners = new ArrayList<>();

    public BalanceFile(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), FILE);
        this.defaults = readResource(plugin, FILE);
        instance = this;
    }

    /** Die geladene Datei (fuer Stellen, die keinen eigenen Verweis haben). */
    public static BalanceFile get() {
        return instance;
    }

    /** Wurzel aller Werte (mit den Standardwerten des Jars als Rueckfall). */
    public static FileConfiguration root() {
        return instance == null ? new YamlConfiguration() : instance.cfg;
    }

    // =====================================================================
    // Bequeme Abfragen (fuer neue Werte ohne eigenes Feld). Lesen immer frisch, wirken also sofort nach /fr reload.
    // =====================================================================

    public static double d(String path, double def) {
        FileConfiguration c = root();
        return c.isSet(path) || c.getDefaults() != null && c.getDefaults().isSet(path) ? c.getDouble(path, def) : def;
    }

    public static int i(String path, int def) {
        return (int) Math.round(d(path, def));
    }

    /** Sekunden aus der Datei als Ticks (mindestens 1). */
    public static int ticks(String path, double defSeconds) {
        return Math.max(1, (int) Math.round(d(path, defSeconds) * 20));
    }

    public static boolean b(String path, boolean def) {
        FileConfiguration c = root();
        return c.isSet(path) || c.getDefaults() != null && c.getDefaults().isSet(path) ? c.getBoolean(path, def) : def;
    }

    // =====================================================================
    // Laden, Speichern, Neu laden
    // =====================================================================

    /** Beim Start: Datei anlegen (aus dem Jar oder aus der alten config.yml), dann laden. */
    public void start(FileConfiguration oldConfig) {
        if (!this.file.exists()) {
            this.plugin.saveResource(FILE, false);
            if (oldConfig != null) {
                YamlConfiguration fresh = loadFile();
                int moved = migrateFrom(oldConfig, fresh);
                if (moved > 0) {
                    save(fresh);
                    this.plugin.getLogger().info("balance.yml angelegt, " + moved + " selbst geänderte Werte aus der config.yml übernommen.");
                } else {
                    this.plugin.getLogger().info("balance.yml angelegt (alle Spielwerte stehen jetzt dort).");
                }
            }
        }
        upgrade();
        load();
    }

    /**
     * Aeltere balance.yml anheben (balance-version). Geaenderte Standardwerte werden nur uebernommen, wo noch der alte
     * Standard steht; eigene Werte bleiben.
     */
    private void upgrade() {
        if (!this.file.exists()) return;
        YamlConfiguration onDisk = loadFile();
        int version = onDisk.getInt("balance-version", 1);
        if (version >= 26) return;
        List<String> notes = new ArrayList<>();
        if (version < 2) {
            // 2 (Paket G, D2): Lichtengel halten mehr Abstand
            String base = "servants.angel.light-balls.";
            if (onDisk.getDouble(base + "keep-distance-min", 6) == 6) onDisk.set(base + "keep-distance-min", 9);
            if (onDisk.getDouble(base + "keep-distance-max", 12) == 12) onDisk.set(base + "keep-distance-max", 16);
            // 2 (Paket G, I5): Beelzebubs Fliegen sind jetzt echte Fliegen (Schaden je Stich, Lebensdauer)
            String fl = "enchantments.beelzebub.";
            if (onDisk.getDouble(fl + "damage", 6) == 6) onDisk.set(fl + "damage", 0.5);
            if (onDisk.getDouble(fl + "seconds", 6) == 6) onDisk.set(fl + "seconds", 10);
            notes.add("Lichtengel halten mehr Abstand, Beelzebubs Fliegen neu");
        }
        if (version < 3) {
            // 3 (Paket H, BL3): Boss-Statuen in Originalgroesse
            String sc = "items.rewards.statue-scale.";
            if (onDisk.getDouble(sc + "ophaniel", 0.4) == 0.4) onDisk.set(sc + "ophaniel", 1.0);
            if (onDisk.getDouble(sc + "satan", 0.75) == 0.75) onDisk.set(sc + "satan", 1.35);
            notes.add("Boss-Statuen in Originalgröße");
        }
        if (version < 4) {
            // 4 (0.20, Roadmap Phase 1): Trophaeenchance 40 % (KL4), Kartenkette statt der alten Kartenchancen (KL3)
            if (onDisk.getDouble("statues.medium.trophy-drop-chance", 0.30) == 0.30) onDisk.set("statues.medium.trophy-drop-chance", 0.40);
            for (String old : List.of("shrine-to-church", "treasure-to-shrine", "graveyard-to-church")) onDisk.set("loot.maps." + old, null);
            notes.add("Trophäenchance 40 %, Kartenkette");
        }
        // 5 (0.29.1): Diener V3–V5 nach dem ersten Test. Nur Werte, die noch auf dem Standard von 0.29.0 stehen.
        String sv = "servants.";
        if (version < 5) {
        bump(onDisk, sv + "angel.teleport.min-seconds", 4, 10);
        bump(onDisk, sv + "angel.teleport.max-seconds", 6, 10);
        bump(onDisk, sv + "angel.whirl.spin-degrees", 36, 30);
        bump(onDisk, sv + "angel.halberd.windup-ticks", 9, 13);
        bump(onDisk, sv + "angel.halberd.recover-ticks", 10, 12);
        bump(onDisk, sv + "devil.plunge.speed", 0.95, 0.9);
        bump(onDisk, sv + "devil.plunge.recover-ticks", 20, 2);
        if (onDisk.isSet(sv + "devil.plunge.overshoot")) onDisk.set(sv + "devil.plunge.overshoot", null);
        notes.add("Diener V3–V5 nachgebessert");
        }
        // 6 (0.29.3): Camael greift die Hellebarde am Schaftende, sie reicht weiter
        if (version < 6) {
            bump(onDisk, sv + "angel.halberd.reach", 3.4, 3.8);
            notes.add("Hellebarde reicht weiter");
        }
        // 7 (0.29.5): Gabriels Heil-Lied erreicht alle Engel im Kampf
        if (version < 7) {
            bump(onDisk, sv + "angel.heal-song.radius", 10, 24);
            notes.add("Heil-Lied 24 Blöcke");
        }
        // 8 (0.29.6): Wellen 6 und 12 Diener, je Art gleich viele, in zwei Reihen
        if (version < 8) {
        bump(onDisk, "bosses.wave-1.base", 3, 6);
        bump(onDisk, "bosses.wave-2.base", 6, 12);
        bump(onDisk, "bosses.wave-1.per-extra-player", 1, 0);
        bump(onDisk, "bosses.wave-2.per-extra-player", 2, 0);
        notes.add("Wellen 6/12 in zwei Reihen");
        }
        if (version < 9) {
            // 9 (0.49.0, SH1): Beelzebub heisst Satan. Eigene Werte ziehen mit um. Das Zauberbuch
            // (enchantments.beelzebub) behaelt seinen Namen.
            int moved = moveSection(onDisk, "bosses.beelzebub", "bosses.satan")
                    + moveSection(onDisk, "items.rewards.beelzebub-statue", "items.rewards.satan-statue")
                    + moveSection(onDisk, "items.rewards.statue-scale.beelzebub", "items.rewards.statue-scale.satan");
            notes.add("Beelzebub heißt jetzt Satan (" + moved + " Werte umgezogen)");
        }
        if (version < 10) {
            // 10 (0.51.0, SH11): neue Satan-Figur, ein Riese von 7,5 Bloecken. Trefferbox und Statue ziehen mit.
            if (onDisk.getDouble("hitboxes.satan.body-factor", 1.5) == 1.5) onDisk.set("hitboxes.satan.body-factor", 2.7);
            if (onDisk.getDouble("hitboxes.satan.model.height", 4.4) == 4.4) onDisk.set("hitboxes.satan.model.height", 7.6);
            if (onDisk.getDouble("items.rewards.statue-scale.satan", 1.35) == 1.35) onDisk.set("items.rewards.statue-scale.satan", 1.0);
            notes.add("neue Satan-Figur: Trefferbox und Statue angepasst");
        }
        if (version < 11) {
            // 11 (0.52.2-0.52.4): Satan laeuft schneller, Raenge lauter, erster Intro-Satz in zwei Zeilen
            if (onDisk.getDouble("bosses.satan.arena.speed", 0.26) == 0.26) onDisk.set("bosses.satan.arena.speed", 0.32);
            if (onDisk.getDouble("spectators.ambience.murmur-volume", 0.6) == 0.6) onDisk.set("spectators.ambience.murmur-volume", 1.0);
            if (onDisk.getDouble("spectators.ambience.shout-volume", 0.7) == 0.7) onDisk.set("spectators.ambience.shout-volume", 1.0);
            List<String> lines = new ArrayList<>(onDisk.getStringList("bosses.satan.intro.lines"));
            int i = lines.indexOf("Willkommen in meiner Arena, törichte Narren!");
            if (i >= 0) {
                lines.set(i, "Willkommen in meiner Arena,|ihr törichten Narren!");
                onDisk.set("bosses.satan.intro.lines", lines);
            }
            notes.add("Satan schneller, Ränge lauter, Intro-Satz in zwei Zeilen");
        }
        if (version < 12) {
            // 12 (0.53.0, Paket 1F): Satans acht Angriffe; die Werte des einfachen Schlags aus 1E fallen weg
            for (String k : List.of("club-reach", "club-front", "club-radius", "club-damage", "club-cooldown-seconds")) {
                onDisk.set("bosses.satan.arena." + k, null);
            }
            int added = 0;
            try (java.io.InputStream in = this.plugin.getResource(FILE)) {
                if (in != null) {
                    YamlConfiguration jar = YamlConfiguration.loadConfiguration(
                            new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
                    ConfigurationSection a = jar.getConfigurationSection("bosses.satan.attacks");
                    if (a != null) {
                        for (String k : a.getKeys(true)) {
                            if (a.isConfigurationSection(k) || onDisk.isSet("bosses.satan.attacks." + k)) continue;
                            onDisk.set("bosses.satan.attacks." + k, a.get(k));
                            added++;
                        }
                    }
                }
            } catch (java.io.IOException ignored) {
                // Standardwerte gelten trotzdem (aus dem Jar)
            }
            notes.add("Satans Angriffe (" + added + " Werte unter bosses.satan.attacks)");
        }
        if (version < 13) {
            // 13 (0.53.1): Rede vor dem Sprung
            try (java.io.InputStream in = this.plugin.getResource(FILE)) {
                if (in != null && !onDisk.isSet("bosses.satan.pre-jump")) {
                    YamlConfiguration jar = YamlConfiguration.loadConfiguration(
                            new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
                    ConfigurationSection a = jar.getConfigurationSection("bosses.satan.pre-jump");
                    if (a != null) {
                        for (String k : a.getKeys(true)) {
                            if (!a.isConfigurationSection(k)) onDisk.set("bosses.satan.pre-jump." + k, a.get(k));
                        }
                    }
                }
            } catch (java.io.IOException ignored) {
                // Standardwerte gelten trotzdem (aus dem Jar)
            }
            notes.add("Satans Rede vor dem Sprung (bosses.satan.pre-jump)");
        }
        if (version < 14) {
            // 14 (0.54.0, SH19): Nether-Kirchen nur noch kopfueber (vorher 70 %)
            if (Math.abs(onDisk.getDouble("sites.church.nether-upside-down", 0.70) - 0.70) < 1e-9) {
                onDisk.set("sites.church.nether-upside-down", 1.0);
                notes.add("Nether-Kirchen nur noch kopfüber (sites.church.nether-upside-down 1.0)");
            }
        }
        if (version < 15) {
            // 15 (0.57.0, Paket 1J): Teufelsstatuen (Portalsperre, Beute in die Truhe, echter Teufel)
            if (!onDisk.isSet("statues.hunted-portal-block")) onDisk.set("statues.hunted-portal-block", true);
            if (!onDisk.isSet("statues.devil")) {
                onDisk.set("statues.devil.loot-theft.enabled", true);
                onDisk.set("statues.devil.loot-theft.search-radius", 4);
                onDisk.set("statues.devil.real-devil.every", 5);
                onDisk.set("statues.devil.real-devil.delay-seconds", 2);
                onDisk.set("statues.devil.real-devil.distance", 2.5);
            }
            notes.add("Teufelsstatuen: Portalsperre, Beute-Truhe, echter Teufel (statues.devil)");
        }
        if (version < 16) {
            // 16 (0.58.0, Paket 1K): Satan-Statue lockt Feinde an, Teufelstrophaeen, Herz nach Level
            String st = "items.rewards.satan-statue.";
            if (!onDisk.isSet(st + "lure-radius")) onDisk.set(st + "lure-radius", 24);
            if (!onDisk.isSet(st + "stand-distance")) onDisk.set(st + "stand-distance", 3);
            if (!onDisk.isSet(st + "trophy-radius")) onDisk.set(st + "trophy-radius", 6);
            String h = "items.rewards.heart.";
            try (java.io.InputStream in = this.plugin.getResource(FILE)) {
                if (in != null && !onDisk.isSet(h + "levels")) {
                    YamlConfiguration jar = YamlConfiguration.loadConfiguration(
                            new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
                    ConfigurationSection a = jar.getConfigurationSection(h + "levels");
                    if (a != null) for (String k : a.getKeys(false)) onDisk.set(h + "levels." + k, a.getStringList(k));
                }
            } catch (java.io.IOException ignored) {
                // Standardtabelle gilt trotzdem (im Plugin)
            }
            if (!onDisk.isSet(h + "default-hostile-level")) onDisk.set(h + "default-hostile-level", 50);
            if (!onDisk.isSet(h + "default-peaceful-level")) onDisk.set(h + "default-peaceful-level", 0);
            notes.add("Satan-Statue lockt Feinde an, Teufelstrophäen, Herz nach Level (items.rewards.heart.levels)");
        }
        if (version < 17) {
            // 17 (0.58.2): Keule des Satans: Magma-Riss als Hauptangriff, Sprungschlag mit Magma-Stern
            String sw = "items.rewards.sword.";
            Object[][] add = {{"main-cooldown-seconds", 1.5}, {"crack-seconds", 4}, {"slam.jump", 0.9}, {"slam.rays", 5},
                    {"slam.length", 8}, {"slam.crater", 1.5}, {"slam.radius", 3.5}, {"slam.damage", 8}, {"slam.knockback", 1.0}};
            for (Object[] kv : add) if (!onDisk.isSet(sw + kv[0])) onDisk.set(sw + kv[0], kv[1]);
            notes.add("Keule des Satans: Magma-Riss und Sprungschlag (items.rewards.sword)");
        }
        if (version < 18) {
            // 18 (0.60, AR3): Uriel und Gabriel nicht mehr in den Wellen am Boden (Posten auf Balkonen und Empore)
            List<Integer> wf = onDisk.getIntegerList("bosses.wave-figures");
            if (wf.equals(List.of(0, 1, 2, 3, 4, 5))) onDisk.set("bosses.wave-figures", List.of(1, 2, 3, 5));
            notes.add("Ophaniel-Kampf: Engel auf Balkonen und Empore (bosses.ophaniel.posts)");
        }
        if (version < 19) {
            // 19 (0.60.1): neue Anzahl der Posten-Engel, Balkon-Engel schiessen oefter und schneller, Chor singt gemeinsam
            String po = "bosses.ophaniel.posts.";
            if (onDisk.getIntegerList(po + "balcony").equals(List.of(2, 4, 6, 8, 10))) onDisk.set(po + "balcony", List.of(4, 4, 8, 12, 12));
            if (onDisk.getIntegerList(po + "choir").equals(List.of(0, 3, 5, 7, 9))) onDisk.set(po + "choir", List.of(0, 4, 8, 12, 16));
            if (onDisk.getDouble(po + "light-balls.min-seconds", 5) == 5) onDisk.set(po + "light-balls.min-seconds", 3);
            if (onDisk.getDouble(po + "light-balls.max-seconds", 8) == 8) onDisk.set(po + "light-balls.max-seconds", 5);
            if (onDisk.getDouble(po + "light-balls.group-gap-seconds", 0.8) == 0.8) onDisk.set(po + "light-balls.group-gap-seconds", 0.5);
            notes.add("Ophaniel: mehr Engel auf Balkonen und Empore, gemeinsamer Chor");
        }
        if (version < 20) {
            // 20 (0.78/0.79, Paket A): Satan – 4 Wellen (8/12/16/20, +20 % je Spieler), Phasen, keine Heilung zwischendurch
            String sw = "bosses.satan.waves.";
            if (onDisk.getIntegerList(sw + "sizes").equals(List.of(4, 5, 6, 7, 8, 10))) onDisk.set(sw + "sizes", List.of(8, 12, 16, 20));
            onDisk.set(sw + "per-extra-player", null);
            String sa = "bosses.satan.attacks.";
            bump(onDisk, sa + "drop.first-seconds", 12, 6);
            bump(onDisk, sa + "beschwoerung.first-seconds", 20, 10);
            bump(onDisk, sa + "saugen.first-seconds", 8, 5);
            bump(onDisk, sa + "saugen.min-distance", 6, 3.5);
            bump(onDisk, sa + "feuerstrahl.min-distance", 4, 2);
            for (String k : new String[] {"weight", "below", "cooldown-seconds", "amount"}) onDisk.set(sa + "heilen." + k, null);
            notes.add("Satan: 4 Wellen, 3 Phasen (bosses.satan.phases)");
        }
        if (version < 21) {
            // 21 (0.80, Paket B): Arena-Teufel nehmen Spieler aus groesserer Entfernung ins Visier, Beschwoerung staerker
            bump(onDisk, "servants.devil.arena.player-lock", 12, 40);
            bump(onDisk, "servants.devil.arena.player-lose", 20, 60);
            String sb = "bosses.satan.attacks.beschwoerung.";
            bump(onDisk, sb + "devils", 2, 3);
            bump(onDisk, sb + "max-alive", 4, 10);
            notes.add("Arena-Teufel: Zielwahl und Verstaerkung in Satans Phasen");
        }
        if (version < 22) {
            // 22 (0.82.1): neue Intro-Schrift aus dem Intro-Editor (Texte, Zeiten, Stil) – ersetzt die alten Reden
            String[] keys = {"lines", "line-seconds", "style", "line-styles", "command", "command-seconds", "command-style"};
            for (String speech : new String[] {"bosses.satan.intro", "bosses.satan.pre-jump", "bosses.ophaniel.intro"}) {
                for (String k : keys) {
                    String path = speech + "." + k;
                    onDisk.set(path, this.defaults.isSet(path) ? this.defaults.get(path) : null);
                }
            }
            notes.add("neue Intro-Schrift (Satan, Satan vor dem Sprung, Ophaniel)");
        }
        if (version < 23) {
            // 23 (0.83): Mehrspieler-Tabelle von Patrick (09.12.)
            bump(onDisk, "bosses.satan.health", 400, 700);
            bump(onDisk, "michael.health", 200, 400);
            bump(onDisk, "behemoth.health", 250, 400);
            bump(onDisk, "bosses.wave-1.base", 6, 8);
            bump(onDisk, "bosses.ophaniel.intro.angels", 8, 6);
            bump(onDisk, "bosses.satan.waves.per-extra-player-factor", 0.2, 0.25);
            onDisk.set("bosses.ophaniel.intro.angels-by-players", null);
            // Aufteilung und Skalierung komplett aus den neuen Standardwerten
            for (String path : new String[] {"bosses.satan.mix", "bosses.wave-mix", "bosses.player-scaling"}) {
                onDisk.set(path, null);
                if (this.defaults.isConfigurationSection(path)) {
                    for (var e : this.defaults.getConfigurationSection(path).getValues(true).entrySet()) {
                        if (!(e.getValue() instanceof org.bukkit.configuration.ConfigurationSection)) {
                            onDisk.set(path + "." + e.getKey(), e.getValue());
                        }
                    }
                }
            }
            notes.add("Mehrspieler-Skalierung nach Patricks Tabelle");
        }
        if (version < 24) {
            // 24 (0.95): Zeilen nur fuer unten brauchen ein „|“ vorn (sonst zeigt das Spiel sie als grossen Titel)
            String path = "bosses.satan.intro.lines";
            List<String> lines = new ArrayList<>(onDisk.getStringList(path));
            int i = lines.indexOf("Möget ihr geschlachtet werden!");
            if (i >= 0) {
                lines.set(i, "|Möget ihr geschlachtet werden!");
                onDisk.set(path, lines);
                notes.add("Satan-Intro: „Möget ihr geschlachtet werden!“ wieder in der unteren Zeile");
            }
            // neue Musik Phase 1 und 3 (Sounds V3): andere Laengen
            String ml = "bosses.ophaniel.music.length-seconds";
            List<Double> len = onDisk.getDoubleList(ml);
            if (len.equals(List.of(814.58, 814.58, 814.58))) {
                onDisk.set(ml, List.of(617.0, 814.58, 727.0));
                notes.add("Ophaniel-Musik Phase 1 und 3 neu");
            }
        }
        if (version < 25) upgradePlaces(onDisk, notes);
        if (version < 26) {
            // 26 (0.99.7): Netherit in Truhen und Bekehrung am Buchstand einstellbar
            for (String place : new String[] {"shrine", "graveyard", "church", "monastery", "fortress"}) {
                for (String k : new String[] {"netherite-ingot-chance", "netherite-upgrade-chance"}) {
                    if (!onDisk.isSet("loot.places." + place + "." + k)) fromDefaults(onDisk, "loot.places." + place + "." + k);
                }
            }
            if (!onDisk.isSet("anhaenger.stand-chance")) fromDefaults(onDisk, "anhaenger.stand-chance");
            notes.add("Netherit in Truhen (loot.places) und Bekehrung am Buchstand (anhaenger.stand-chance) einstellbar");
        }
        // Neue Abschnitte und Schluessel kommen aus den Standardwerten; hier nur Hinweis
        onDisk.set("balance-version", 26);
        save(onDisk);
        this.plugin.getLogger().info("balance.yml auf Stand 26 gebracht (" + String.join("; ", notes) + ").");
    }

    /**
     * 25 (0.99.6): Statuen-Werte und Beute je Ort. Die von Patrick am 23.12.2026 festgelegten Werte gelten ab jetzt auch in
     * aelteren Dateien; eigene allgemeine Statuen-Werte (Leben, Schadensfaktoren, Trophaee) wandern an alle Orte mit.
     */
    private void upgradePlaces(YamlConfiguration c, List<String> notes) {
        String[] own = {"health", "decay-seconds", "pickaxe-multiplier", "other-weapon-factor", "trophy-drop-chance"};
        String[] ownSmall = {"health", "touch-damage", "touch-cooldown-seconds", "wake-radius", "other-weapon-factor"};
        for (String path : new String[] {"loot.places", "loot.caps", "loot.maps.chain-chance", "sites.shrine.trigger-radius",
                "sites.shrine.trigger-seconds", "sites.shrine.hunt-radius", "sites.shrine.statue", "sites.graveyard.trigger-seconds",
                "sites.graveyard.hunt-radius", "sites.graveyard.desecration", "sites.graveyard.statue", "sites.graveyard.small",
                "sites.church.trigger-seconds", "sites.church.hunt-radius", "sites.church.statue", "sites.church.small",
                "sites.monastery.upper", "sites.monastery.maze", "sites.fortress", "statues.loot-theft",
                "statues.medium.pickaxe-base-factor", "statues.medium.far-distance", "statues.medium.far-seconds",
                "statues.medium.walk-speed", "statues.medium.decay-potion-drop-chance", "statues.small.activation-seconds",
                "statues.small.decay-potion-drop-chance", "anhaenger.kreuzritter.chance", "anhaenger.satanist.chance",
                "anhaenger.lectern-chance"}) {
            fromDefaults(c, path);
        }
        for (String place : new String[] {"shrine", "graveyard", "church", "monastery.upper", "monastery.maze", "fortress"}) {
            for (String k : own) if (c.isSet("statues.medium." + k)) c.set("sites." + place + ".statue." + k, c.get("statues.medium." + k));
            if (this.defaults.isConfigurationSection("sites." + place + ".small")) {
                for (String k : ownSmall) if (c.isSet("statues.small." + k)) c.set("sites." + place + ".small." + k, c.get("statues.small." + k));
            }
        }
        for (String old : new String[] {"sites.monastery.countdown-seconds", "sites.monastery.leash-seconds", "loot.decay-potion-chance-church",
                "loot.decay-potion-max-per-church", "loot.decay-potion-chance-shrine", "codex.pages.chance-per-chest",
                "codex.pages.max-per-site", "paintings", "statues.devil.loot-theft", "statues.medium.daylight-flee.retreat-seconds",
                "statues.medium.daylight-flee.speed"}) {
            c.set(old, null);
        }
        notes.add("Statuen-Werte und Beute je Ort (sites.<ort>.statue, loot.places)");
    }

    /** Wert oder ganzen Abschnitt aus den Standardwerten in die Datei schreiben. */
    private void fromDefaults(YamlConfiguration c, String path) {
        if (!this.defaults.isConfigurationSection(path)) {
            c.set(path, this.defaults.get(path));
            return;
        }
        ConfigurationSection s = this.defaults.getConfigurationSection(path);
        for (String k : s.getKeys(true)) if (!s.isConfigurationSection(k)) c.set(path + "." + k, s.get(k));
    }

    /** Abschnitt oder Wert umbenennen (alle Blaetter ziehen um, der alte Pfad verschwindet). Gibt die Zahl der Werte zurueck. */
    static int moveSection(YamlConfiguration c, String from, String to) {
        if (!c.contains(from)) return 0;
        int n = 0;
        if (c.isConfigurationSection(from)) {
            ConfigurationSection s = c.getConfigurationSection(from);
            for (String k : s.getKeys(true)) {
                if (s.isConfigurationSection(k)) continue;
                c.set(to + "." + k, s.get(k));
                n++;
            }
        } else {
            c.set(to, c.get(from));
            n = 1;
        }
        c.set(from, null);
        return n;
    }

    /** Wert nur aendern, wenn er gesetzt ist und noch auf dem alten Standard steht. */
    private static void bump(YamlConfiguration c, String path, double oldDefault, double newDefault) {
        if (c.isSet(path) && Math.abs(c.getDouble(path) - oldDefault) < 1.0E-9) c.set(path, newDefault);
    }

    /** Datei neu lesen und alle Teilsysteme benachrichtigen. Gibt eine Fehlermeldung zurueck oder null. */
    public String reload() {
        String error = load();
        for (Runnable r : this.listeners) {
            try {
                r.run();
            } catch (RuntimeException e) {
                this.plugin.getLogger().log(java.util.logging.Level.WARNING, "Fehler beim Übernehmen der neuen Werte: " + e, e);
                if (error == null) error = "Fehler beim Übernehmen: " + e.getMessage();
            }
        }
        return error;
    }

    /** Teilsystem, das bei /fr reload und /fr set neue Werte uebernimmt. */
    public void onReload(Runnable r) {
        this.listeners.add(r);
    }

    private String load() {
        YamlConfiguration c = new YamlConfiguration();
        c.options().parseComments(true);
        String error = null;
        try {
            if (this.file.exists()) c.load(this.file);
        } catch (IOException | InvalidConfigurationException e) {
            error = "balance.yml ist fehlerhaft, es gelten die alten Werte: " + e.getMessage();
            this.plugin.getLogger().warning(error);
            if (this.cfg != null) return error;
        }
        c.setDefaults(this.defaults);
        c.options().copyDefaults(true);           // getKeys() kennt dann auch Standard-Abschnitte (z. B. loot.caps)
        this.cfg = c;
        return error;
    }

    private YamlConfiguration loadFile() {
        YamlConfiguration c = new YamlConfiguration();
        c.options().parseComments(true);
        try {
            c.load(this.file);
        } catch (IOException | InvalidConfigurationException e) {
            this.plugin.getLogger().warning("balance.yml konnte nicht gelesen werden: " + e.getMessage());
        }
        return c;
    }

    private void save(YamlConfiguration c) {
        try {
            c.save(this.file);
        } catch (IOException e) {
            this.plugin.getLogger().warning("balance.yml konnte nicht gespeichert werden: " + e.getMessage());
        }
    }

    // =====================================================================
    // /fr get, /fr set
    // =====================================================================

    /** Alle einstellbaren Pfade (Blaetter der Standarddatei), sortiert. */
    public List<String> paths() {
        TreeSet<String> out = new TreeSet<>();
        for (String k : this.defaults.getKeys(true)) if (!this.defaults.isConfigurationSection(k)) out.add(k);
        if (this.cfg != null) for (String k : this.cfg.getKeys(true)) if (!this.cfg.isConfigurationSection(k)) out.add(k);
        return new ArrayList<>(out);
    }

    /** Aktueller Wert als Text, null wenn es den Pfad nicht gibt. */
    public String describe(String path) {
        if (this.cfg == null || !this.cfg.contains(path)) return null;
        Object v = this.cfg.get(path);
        if (v instanceof ConfigurationSection s) return "{" + String.join(", ", s.getKeys(false)) + "}";
        Object def = this.defaults.get(path);
        String own = String.valueOf(v);
        return def != null && !String.valueOf(def).equals(own) ? own + " (Standard " + def + ")" : own;
    }

    /**
     * Wert setzen, Datei speichern, neu laden. Zahlen, true/false und Listen in eckigen Klammern ([1, 2, 3])
     * werden erkannt. Gibt eine Fehlermeldung zurueck oder null.
     */
    public String set(String path, String raw) {
        if (!this.defaults.contains(path) && (this.cfg == null || !this.cfg.contains(path))) {
            return "Unbekannter Pfad: " + path;
        }
        if (this.defaults.isConfigurationSection(path)) return path + " ist ein Abschnitt, kein einzelner Wert.";
        Object value = parse(raw);
        YamlConfiguration onDisk = loadFile();
        onDisk.set(path, value);
        save(onDisk);
        return reload();
    }

    private static Object parse(String raw) {
        String s = raw.trim();
        if (s.equalsIgnoreCase("true") || s.equalsIgnoreCase("false")) return Boolean.parseBoolean(s);
        if (s.startsWith("[") && s.endsWith("]")) {
            List<Object> list = new ArrayList<>();
            for (String part : s.substring(1, s.length() - 1).split(",")) {
                if (!part.isBlank()) list.add(parse(part));
            }
            return list;
        }
        try {
            if (s.matches("-?\\d+")) return Integer.parseInt(s);
            return Double.parseDouble(s.replace(',', '.'));
        } catch (NumberFormatException e) {
            return s;
        }
    }

    // =====================================================================
    // Uebernahme aus der alten config.yml (bis 0.10.0)
    // =====================================================================

    /** Alte Abschnitte der config.yml und ihr neuer Platz in balance.yml. Reihenfolge: genauere Pfade zuerst. */
    private static final String[][] MOVES = {
            {"balance.loot.caps", "loot.caps"},
            {"balance.loot.holy-bell-chance", "loot.holy-bell-chance"},
            {"balance.loot.holy-enchantment-chance", "loot.holy-enchantment-chance"},
            {"balance.decay-seconds", "statues.medium.decay-seconds"},
            {"balance.pickaxe-multiplier", "statues.medium.pickaxe-multiplier"},
            {"balance.other-weapon-factor", "statues.medium.other-weapon-factor"},
            {"balance.totem-drop-chance", "statues.medium.trophy-drop-chance"},
            {"balance.holy-bell-seconds", "items.holy-bell.seconds"},
            {"balance.angel-sword-damage", "items.angel-sword.damage"},
            {"balance.angel-sword-speed", "items.angel-sword.speed"},
            {"balance.blocked-enchantments", "items.blocked-enchantments"},
            {"balance.devil-axe-fire-seconds", "items.devil-axe.fire-seconds"},
            {"balance.bloodsucker-percent", "enchantments.bloodsucker-percent"},
            {"totems", "items.totems"},
            {"enchantments.gabriel", "enchantments.gabriel"},
            {"enchantments.beelzebub", "enchantments.beelzebub"},
            {"abilities", "statues.medium.abilities"},
            {"small-statues", "statues.small"},
            {"servants", "servants"},
            {"bosses", "bosses"},
            {"rewards", "items.rewards"},
            {"gates.map-chance", "loot.maps.gate-chance"},
    };

    /** Abschnitte, die nach der Uebernahme aus der config.yml verschwinden. */
    public static final List<String> OLD_SECTIONS = List.of("balance", "totems", "enchantments", "abilities", "small-statues",
            "servants", "bosses", "rewards");

    /**
     * Werte aus der alten config.yml uebernehmen, aber nur die, die jemand selbst geaendert hat (anders als der
     * Standard von 0.10.0). So greifen neue Standardwerte (z. B. Trophaee 30 % statt 85 %), eigene Einstellungen
     * bleiben trotzdem erhalten.
     */
    private int migrateFrom(FileConfiguration old, YamlConfiguration target) {
        return migrate(old, readResource(this.plugin, "legacy/config-0.10.yml"), target);
    }

    /** Kern der Uebernahme (ohne Plugin, damit er sich pruefen laesst). */
    static int migrate(FileConfiguration old, YamlConfiguration legacy, YamlConfiguration target) {
        int moved = 0;
        java.util.Set<String> done = new java.util.HashSet<>();
        for (String[] m : MOVES) {
            String from = m[0], to = m[1];
            List<String> leaves = new ArrayList<>();
            if (old.isConfigurationSection(from)) {
                for (String k : old.getConfigurationSection(from).getKeys(true)) {
                    String full = from + "." + k;
                    if (!old.isConfigurationSection(full)) leaves.add(k);
                }
            } else if (old.contains(from)) {
                leaves.add("");
            }
            for (String k : leaves) {
                String src = k.isEmpty() ? from : from + "." + k;
                if (!done.add(src)) continue;
                Object v = old.get(src);
                Object def = legacy.get(src);
                if (v == null || def != null && same(v, def)) continue;
                target.set(k.isEmpty() ? to : to + "." + k, v);
                moved++;
            }
        }
        return moved;
    }

    private static boolean same(Object a, Object b) {
        if (a instanceof Number x && b instanceof Number y) return Math.abs(x.doubleValue() - y.doubleValue()) < 1.0E-9;
        if (a instanceof List<?> x && b instanceof List<?> y) {
            if (x.size() != y.size()) return false;
            for (int i = 0; i < x.size(); i++) if (!same(x.get(i), y.get(i))) return false;
            return true;
        }
        return String.valueOf(a).toLowerCase(Locale.ROOT).equals(String.valueOf(b).toLowerCase(Locale.ROOT));
    }

    private static YamlConfiguration readResource(JavaPlugin plugin, String name) {
        YamlConfiguration c = new YamlConfiguration();
        try (InputStream in = plugin.getResource(name)) {
            if (in != null) c.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException | InvalidConfigurationException e) {
            plugin.getLogger().warning(name + " im Jar ist fehlerhaft: " + e.getMessage());
        }
        return c;
    }

    /** Fuer Tests: alle Werte eines Abschnitts als flache Liste. */
    public Map<String, Object> flat(String section) {
        Map<String, Object> out = new java.util.LinkedHashMap<>();
        ConfigurationSection s = this.cfg.getConfigurationSection(section);
        if (s == null) return out;
        for (String k : s.getKeys(true)) if (!s.isConfigurationSection(k)) out.put(section + "." + k, s.get(k));
        return out;
    }
}
