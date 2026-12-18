package de.patrick.forgottenruins;

import de.patrick.forgottenruins.dimension.DimensionManager;
import de.patrick.forgottenruins.gate.GateManager;
import de.patrick.forgottenruins.item.CustomItems;
import de.patrick.forgottenruins.item.DecoStatues;
import de.patrick.forgottenruins.item.ItemListener;
import de.patrick.forgottenruins.pack.ResourcePackService;
import de.patrick.forgottenruins.site.RuinLoot;
import de.patrick.forgottenruins.site.SiteManager;
import de.patrick.forgottenruins.statue.StatueManager;
import de.patrick.forgottenruins.statue.StatueModels;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.List;

/**
 * Forgotten Ruins als Paper-Plugin (Phase 2): Kirchen und Waldaltaere aus dem mitgebrachten Datapack,
 * mittlere Statuen mit allen Mechaniken der Mod, Nachfuellen und Respawn, Pflicht-Ressourcenpaket,
 * Kampf mit Spitzhacke und Zerfallstrank, eigene Beute, Verzauberungen und Gegenstaende.
 */
public final class ForgottenRuinsPlugin extends JavaPlugin {

    private de.patrick.forgottenruins.lab.DamageLab lab;
    private StatueManager statues;
    private SiteManager sites;
    private ResourcePackService pack;
    private ItemListener itemListener;
    private de.patrick.forgottenruins.item.HolyEnchantments holyEnchantments;
    private DimensionManager dimensions;
    private GateManager gates;
    private de.patrick.forgottenruins.dimension.CathedralManager cathedrals;
    private de.patrick.forgottenruins.dimension.SpectatorManager spectators;
    private de.patrick.forgottenruins.servant.ServantManager servants;
    private de.patrick.forgottenruins.dimension.DimensionLife life;
    private de.patrick.forgottenruins.boss.BossManager bosses;
    private de.patrick.forgottenruins.reward.RewardManager rewards;
    private de.patrick.forgottenruins.codex.CodexManager codex;
    private de.patrick.forgottenruins.hitbox.ModelHitboxes hitboxes;
    private TestMode testers;
    private de.patrick.forgottenruins.follower.Followers followers;
    /** 0.34: Nether-Orte ueber die Weltgenerierung. */
    private de.patrick.forgottenruins.site.WorldgenSites netherSites, overworldSites;

    private BalanceFile balanceFile;
    /** 0.13: Himmel und Hoelle wurden beim Update auf neue, groessere Welten umgestellt. */
    private boolean dimensionsRenewed;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        // G2: alle Spielwerte in balance.yml (beim ersten Start mit eigenen Werten aus der alten config.yml)
        this.balanceFile = new BalanceFile(this);
        this.balanceFile.start(getConfig());
        de.patrick.forgottenruins.statue.Figures.setLogger(getLogger());
        migrateConfig();

        StatueModels models;
        try {
            models = StatueModels.load(getResource("statues.json"));
        } catch (IOException e) {
            getLogger().severe("statues.json konnte nicht gelesen werden: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.pack = new ResourcePackService(this);
        try {
            this.pack.start();
        } catch (IOException e) {
            getLogger().severe("Ressourcenpaket konnte nicht bereitgestellt werden: " + e.getMessage());
        }

        this.statues = new StatueManager(this, models);
        try {
            this.sites = new SiteManager(this, this.statues);
        } catch (IOException e) {
            getLogger().severe("Kirchen/Altaere konnten nicht geladen werden: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        this.statues.setSites(this.sites);

        Balance balance = new Balance(BalanceFile.root());
        CustomItems items = new CustomItems(this, balance);
        this.statues.setItems(balance, items);
        RuinLoot loot = new RuinLoot(this.sites, items, balance);
        this.sites.setLoot(loot);
        this.itemListener = new ItemListener(this, items, balance);
        DecoStatues decos = new DecoStatues(this, items, this.statues);

        getServer().getPluginManager().registerEvents(this.statues, this);
        getServer().getPluginManager().registerEvents(this.sites, this);
        getServer().getPluginManager().registerEvents(this.itemListener, this);
        getServer().getPluginManager().registerEvents(new ShootThrough(), this);   // 0.59.3: Bruestungsmauern durchschiessbar
        getServer().getPluginManager().registerEvents(decos, this);
        this.holyEnchantments = new de.patrick.forgottenruins.item.HolyEnchantments(this, balance);
        getServer().getPluginManager().registerEvents(this.holyEnchantments, this);
        getServer().getPluginManager().registerEvents(this.statues.abilities(), this);
        // 0.36: Einstellungen der Platzwahl; die Datapack-Strukturen baut der Weltgenerator nirgends selbst
        de.patrick.forgottenruins.site.SiteConfig siteConfig = new de.patrick.forgottenruins.site.SiteConfig(this);
        this.sites.setConfig(siteConfig);
        getServer().getPluginManager().registerEvents(siteConfig, this);
        // 0.12.0-d: /locate und Karten ohne Chunk-Suche im Hauptthread
        de.patrick.forgottenruins.site.SiteLocator locator = new de.patrick.forgottenruins.site.SiteLocator(this, this.sites);
        this.sites.setLocator(locator);
        getServer().getPluginManager().registerEvents(locator, this);
        // 0.34: Nether-Orte entstehen mit der Weltgenerierung (Plan vorab, Bau je Chunk)
        this.netherSites = de.patrick.forgottenruins.site.WorldgenSites.start(this, this.sites, locator);
        this.sites.setNether(this.netherSites);
        // 0.35: Oberwelt ebenso (Kirche mit Friedhof, Friedhof, Altar, Kloster)
        this.overworldSites = de.patrick.forgottenruins.site.WorldgenSites.startOverworld(this, this.sites, locator);
        this.sites.setOverworld(this.overworldSites);
        // Phase 6.0: Himmel und Hoelle als eigene Welten
        this.dimensions = new DimensionManager(this);
        guard("Dimensionen (Start)", this.dimensions::start);
        if (this.dimensionsRenewed) {
            getLogger().warning("Himmel und Hölle sind ab 0.13 600 x 600 groß und wurden neu erzeugt (Welten "
                    + de.patrick.forgottenruins.dimension.DimensionKind.HEAVEN.defaultWorldName() + " und "
                    + de.patrick.forgottenruins.dimension.DimensionKind.HELL.defaultWorldName() + "). Kathedralen und Rückkehrportale "
                    + "werden dort neu gebaut, besiegte Bosse bleiben besiegt. Die alten Welten werden nicht mehr geladen.");
        }
        getServer().getPluginManager().registerEvents(this.dimensions, this);
        // Phase 6.1: Himmelstor und Hoellentor
        this.gates = new GateManager(this, this.dimensions, items, decos);
        guard("Tore (Start)", this.gates::start);
        loot.setGates(this.gates);
        getServer().getPluginManager().registerEvents(this.gates, this);
        // Phase 6.2: Kathedralen, Wasser- und Lavafaelle
        this.cathedrals = new de.patrick.forgottenruins.dimension.CathedralManager(this, this.dimensions, decos);
        guard("Kathedralen (Start)", this.cathedrals::start);
        getServer().getPluginManager().registerEvents(this.cathedrals, this);
        // Phase 6.3: Diener (lebendige Engel und Teufel fuer die Wellen der Bosskaempfe)
        this.servants = new de.patrick.forgottenruins.servant.ServantManager(this, this.statues, balance);
        getServer().getPluginManager().registerEvents(this.servants, this);
        this.servants.cleanupLoaded();
        // Paket 1J (0.57): Teufelsstatuen nehmen die Beute (SH28), echter Teufel nach jeder 5. Statue (SH29)
        de.patrick.forgottenruins.statue.DevilStatues devils =
                new de.patrick.forgottenruins.statue.DevilStatues(this, this.statues, this.sites, this.servants, balance);
        getServer().getPluginManager().registerEvents(devils, this);
        FrCommand.devils = devils;
        // Phase 6.4: Bosskaempfe (Arena, Phasen, Wellen, Bossleiste, Sieg)
        this.bosses = new de.patrick.forgottenruins.boss.BossManager(this, this.dimensions, this.cathedrals, this.gates, this.servants);
        if (this.sites != null) this.sites.setRemnants(this.bosses.remnants());   // TP11 (0.69): Michaels Schwert
        guard("Bosskämpfe (Start)", this.bosses::start);
        getServer().getPluginManager().registerEvents(this.bosses, this);
        // 0.13 (H6-H8): Diener draussen, Zaehlung fuer die Kathedralentore, Schafe/Bienen bzw. Skelette
        this.life = new de.patrick.forgottenruins.dimension.DimensionLife(this, this.dimensions, this.cathedrals, this.servants);
        // Paket 1C (SH9/SH10): Zuschauer auf den Raengen des Kolosseums, Jubel und Buhrufe
        this.spectators = new de.patrick.forgottenruins.dimension.SpectatorManager(this, this.dimensions, this.cathedrals, this.servants);
        getServer().getPluginManager().registerEvents(this.spectators, this);
        // Phase 6.7: Belohnungen (Statuen, Schwingen, Auge, Schwert, Herz), je eine pro Server
        this.rewards = new de.patrick.forgottenruins.reward.RewardManager(this, items, this.statues, this.dimensions, this.bosses);
        guard("Belohnungen (Start)", this.rewards::start);
        getServer().getPluginManager().registerEvents(this.rewards, this);

        // Phase 6.1: Codex, ein Buch je Spieler (Inhalt in codex.json)
        this.codex = new de.patrick.forgottenruins.codex.CodexManager(this, new de.patrick.forgottenruins.codex.CodexStore(this),
                new de.patrick.forgottenruins.codex.CodexBook(this, items));
        // 0.45 (CO5, Prototyp): Bilder zu den Seiten aus codex_images.json, Stil aus balance.yml
        this.codex.book().setImages(new de.patrick.forgottenruins.codex.CodexImages(() -> balance.codexImageStyle)
                .load(getResource("codex_images.json")));
        guard("Codex (Start)", this.codex::start);
        getServer().getPluginManager().registerEvents(this.codex, this);
        // AR7 (0.61): Codex nachbauen (Engelsstatue · Buch · Teufelsstatue)
        de.patrick.forgottenruins.codex.CodexRecipe codexRecipe = new de.patrick.forgottenruins.codex.CodexRecipe(this, this.codex, items);
        // TP1b (0.77): Der Codex ist nicht mehr herstellbar (nur noch bei den Anhaengern); Rezept bleibt abgemeldet
        guard("Codex (Rezept entfernen)", codexRecipe::unregister);
        // CO2/KO6 (0.44): Seiten als Items in Truhen, Scriptorium und Boss-Truhen; CO3: Aufgaben mit Erfolgen
        de.patrick.forgottenruins.codex.PageItems pageItems = new de.patrick.forgottenruins.codex.PageItems(this, items);
        de.patrick.forgottenruins.codex.CodexLoot codexLoot = new de.patrick.forgottenruins.codex.CodexLoot(this.sites, pageItems,
                this.codex.store(), balance);
        de.patrick.forgottenruins.codex.CodexTasks codexTasks = new de.patrick.forgottenruins.codex.CodexTasks(this.sites,
                this.codex.store(), items, balance);
        codexTasks.setWorlds(this.gates, this.dimensions, this.cathedrals);
        this.codex.setParts(pageItems, codexLoot, codexTasks);
        loot.setCodex(codexLoot);
        getServer().getPluginManager().registerEvents(codexLoot, this);
        // 0.44.1: Seiten zu Ophaniels/Satans Belohnungen nicht mehr in der Truhe, sondern fuer jeden Spieler
        // ueber den Sieg-Erfolg oder beim Betreten der Arena nach dem Sieg (CodexTasks.bossPages)
        codexTasks.setBosses(this.bosses);
        codexTasks.setPageGranter(this.codex::addGate);
        this.sites.miniBossDefeated = codexTasks::onMiniBoss;
        this.bosses.onWin = codexTasks::onBossWin;

        // TP1 (0.76): Anhaenger (Kreuzritter, Satanisten) mit ihren Buchstaenden
        de.patrick.forgottenruins.follower.BookStands bookStands = new de.patrick.forgottenruins.follower.BookStands(this, items);
        guard("Buchstand (Rezept)", bookStands::registerRecipe);
        bookStands.setCodex(this.codex);
        getServer().getPluginManager().registerEvents(bookStands, this);
        bookStands.scanLoaded();
        getServer().getPluginManager().registerEvents(new de.patrick.forgottenruins.follower.CodexSkins(this, this.codex), this);
        this.followers = new de.patrick.forgottenruins.follower.Followers(this, bookStands, items, this.statues, this.sites,
                this.servants, this.codex);
        getServer().getPluginManager().registerEvents(this.followers, this);
        this.followers.adoptLoaded();
        FrCommand.followers = this.followers;

        // /fr reload und /fr set: neue Werte an alle Teilsysteme
        this.balanceFile.onReload(() -> balance.load(BalanceFile.root()));
        this.balanceFile.onReload(() -> { if (this.bosses != null) this.bosses.reloadConfig(); });
        this.balanceFile.onReload(() -> { if (this.rewards != null) this.rewards.reloadConfig(); });
        // G5: Nahkampf-Treffer auf die sichtbare Figur (auch neben dem echten Koerper)
        this.hitboxes = new de.patrick.forgottenruins.hitbox.ModelHitboxes(this, this.statues, this.servants, this.bosses);
        getServer().getPluginManager().registerEvents(this.hitboxes, this);
        // G1: Testmodus (unverwundbar) fuer Spieler
        this.testers = new TestMode(this);
        getServer().getPluginManager().registerEvents(this.testers, this);
        // 0.84: Schadens-Labor (/fr labor)
        this.lab = new de.patrick.forgottenruins.lab.DamageLab(this, this.bosses, this.servants, this.statues, this.dimensions, this.cathedrals);
        getServer().getPluginManager().registerEvents(this.lab, this);
        // H5: Bei geschlossenen Kathedralentoren setzt der Schutz niemanden hinaus, der im Testmodus ist oder kaempft
        this.cathedrals.setInteriorExempt(p -> {
            if (this.testers.isTester(p)) return true;
            var k = this.dimensions.kindOf(p.getWorld());
            return k != null && this.bosses.fightActive(k);
        });

        this.statues.adoptLoaded();
        this.sites.scanLoadedChunks();
        // Jedes Teilsystem einzeln abgesichert: ein Fehler in einem (z. B. beim Bau einer Kathedrale)
        // haelt die anderen (Statuen, Portale) nicht mehr an, und das Log nennt, wo er passiert ist.
        getServer().getScheduler().runTaskTimer(this, () -> {
            tickGuarded("Orte", this.sites::tick);
            tickGuarded("Statuen", this.statues::tick);
            tickGuarded("Gegenstaende", this.itemListener::tick);
            tickGuarded("Verzauberungen", this.holyEnchantments::tick);
            tickGuarded("Dimensionen", this.dimensions::tick);
            tickGuarded("Tore", this.gates::tick);
            tickGuarded("Kathedralen", this.cathedrals::tick);
            tickGuarded("Diener", this.servants::tick);
            tickGuarded("Leben in den Dimensionen", this.life::tick);
            tickGuarded("Zuschauer", this.spectators::tick);
            tickGuarded("Bosskämpfe", this.bosses::tick);
            tickGuarded("Belohnungen", this.rewards::tick);
            tickGuarded("Codex", this.codex::tick);
            tickGuarded("Trefferboxen", this.hitboxes::tick);
            tickGuarded("Anhänger", this.followers::tick);
        }, 1L, 1L);

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(FrCommand.build(this.statues, this.sites, this.pack, items, this.itemListener, decos, this.dimensions, this.gates, this.cathedrals,
                        this.servants, this.bosses, this.rewards, this.balanceFile, this.hitboxes, this.testers, this.life, this.codex),
                        "Forgotten Ruins: Testbefehle", List.of("forgottenruins")));
    }

    private final java.util.Map<String, Integer> tickErrors = new java.util.HashMap<>();

    /** Start eines Teilsystems: ein Fehler wird gemeldet, der Rest des Plugins startet trotzdem. */
    private void guard(String name, Runnable r) {
        try {
            r.run();
        } catch (RuntimeException e) {
            getLogger().log(java.util.logging.Level.SEVERE, "Fehler beim Start von " + name + ": " + e, e);
        }
    }

    /** Tick eines Teilsystems: der erste Fehler mit Stacktrace, danach nur jeder tausendste als Zaehler. */
    private void tickGuarded(String name, Runnable r) {
        try {
            r.run();
        } catch (RuntimeException e) {
            int n = this.tickErrors.merge(name, 1, Integer::sum);
            if (n == 1) getLogger().log(java.util.logging.Level.SEVERE, "Fehler im Tick von " + name + ": " + e, e);
            else if (n % 1000 == 0) getLogger().severe("Tick von " + name + ": schon " + n + " Fehler (" + e + ")");
        }
    }

    /** Stand der mitgelieferten config.yml. */
    private static final int CONFIG_VERSION = 15;

    /**
     * Aeltere config.yml anheben: geaenderte Standardwerte aus 0.9.1 uebernehmen (Lichtball langsamer, hoechstens
     * 2 Skelette, Glocke 60 s), alte Schluessel entfernen und neue Abschnitte (Totems, Verzauberungen, Obergrenzen)
     * mit ihren Standardwerten ergaenzen.
     */
    private void migrateConfig() {
        org.bukkit.configuration.file.FileConfiguration cfg = getConfig();
        int version = cfg.getInt("config-version", 1);
        if (version >= CONFIG_VERSION) return;
        if (version < 2) {
            cfg.set("abilities.angel-light-balls.speed", 0.15);
            cfg.set("abilities.devil-skeletons.max-alive", 2);
            cfg.set("balance.holy-bell-seconds", 60);
            cfg.set("balance.trophy-cooldown-seconds", null);
        }
        // Stand 3 (Phase 6.0): neuer Abschnitt "dimensions", Stand 4 (6.1): "gates", Stand 5 (6.3): "servants", Stand 6 (6.4): "bosses", Stand 7 (6.5): "bosses.ophaniel", Stand 8 (6.6): "bosses.satan".
        // Stand 8 setzt den Schadensfaktor des Satans auf 1 (die Werte sind jetzt direkt die Schadenszahlen).
        if (version < 8) cfg.set("bosses.satan.damage-multiplier", null);
        // Stand 9 (6.6b): neue, groessere Satan-Figur, daher neue Standardgroesse
        if (version < 9) cfg.set("bosses.satan.scale", null);
        // Stand 10 (6.7): neuer Abschnitt "rewards" (kommt ueber copyDefaults dazu)
        // Stand 11 (0.12): alle Spielwerte sind nach balance.yml umgezogen (selbst geaenderte wurden dorthin
        // uebernommen, siehe BalanceFile). Vorher eine Sicherung der alten Datei.
        if (version < 11) {
            try {
                java.nio.file.Files.copy(getDataFolder().toPath().resolve("config.yml"),
                        getDataFolder().toPath().resolve("config-" + version + ".bak.yml"),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                getLogger().warning("Sicherung der alten config.yml fehlgeschlagen: " + e.getMessage());
            }
            for (String section : BalanceFile.OLD_SECTIONS) cfg.set(section, null);
            cfg.set("gates.map-chance", null);
        }
        // Stand 12 (0.12.0-b): structures.plugin-placement und Werte je Ort (kommen ueber copyDefaults dazu)
        // Alle kommen ueber copyDefaults dazu.
        // Stand 13 (0.12.0-d): groesserer Suchradius und mehr erlaubte Hoehenspanne (zu viele Orte wurden verworfen).
        // Nur angehoben, wo noch der alte Standardwert steht.
        if (version == 12) {
            int[][] old = {{20, 10}, {16, 8}, {12, 6}}, neu = {{24, 12}, {24, 10}, {20, 8}};
            String[] keys = {"church", "graveyard", "shrine"};
            for (int i = 0; i < 3; i++) {
                String k = "structures." + keys[i] + ".";
                if (cfg.getInt(k + "search-radius", old[i][0]) == old[i][0]) cfg.set(k + "search-radius", neu[i][0]);
                if (cfg.getDouble(k + "max-height-range", old[i][1]) == old[i][1]) cfg.set(k + "max-height-range", neu[i][1]);
            }
        }
        // Stand 14 (0.13, H1/H2): Himmel und Hoelle 600 x 600, Insel Radius 270. Die Form aendert sich, deshalb
        // entstehen beide Welten neu unter neuem Namen (die alten bleiben ungenutzt im Spielstand liegen).
        // Nur, wo noch die alten Standardwerte stehen.
        if (version < 14) {
            for (de.patrick.forgottenruins.dimension.DimensionKind k : de.patrick.forgottenruins.dimension.DimensionKind.values()) {
                String base = k.configPath() + ".";
                boolean heaven = k == de.patrick.forgottenruins.dimension.DimensionKind.HEAVEN;
                if (cfg.getString(base + "world-name", k.legacyWorldName()).equals(k.legacyWorldName())) {
                    cfg.set(base + "world-name", k.defaultWorldName());
                    this.dimensionsRenewed = true;
                }
                if (cfg.getInt(base + "size", heaven ? 320 : 300) == (heaven ? 320 : 300)) cfg.set(base + "size", 600);
                if (heaven && cfg.getInt(base + "island-radius", 135) == 135) cfg.set(base + "island-radius", 270);
            }
        }
        // Stand 15 (0.36): alter Planer, Vorlauf und Wasserfilter des Weltgenerators sind entfernt, ihre Schalter entfallen
        if (version < 15) {
            for (String k : new String[] {"plugin-placement", "player-range", "prebuild", "prebuild-radius", "prebuild-radius-nether",
                    "monastery.nether-search-radius", "monastery.nether-search-step"}) cfg.set("structures." + k, null);
        }
        cfg.set("config-version", CONFIG_VERSION);
        cfg.options().copyDefaults(true);
        saveConfig();
        getLogger().info("config.yml auf Stand " + CONFIG_VERSION + " gebracht (neue Standardwerte und Abschnitte ergänzt).");
    }

    @Override
    public void onDisable() {
        if (this.lab != null) this.lab.shutdown();
        if (this.sites != null) this.sites.removeFigures();
        if (this.sites != null) this.sites.saveNow();
        if (this.netherSites != null) this.netherSites.shutdown();
        if (this.overworldSites != null) this.overworldSites.shutdown();
        if (this.gates != null) this.gates.shutdown();
        if (this.cathedrals != null) this.cathedrals.save();
        if (this.rewards != null) this.rewards.shutdown();
        if (this.codex != null) this.codex.shutdown();
        if (this.bosses != null) this.bosses.shutdown();
        if (this.spectators != null) this.spectators.shutdown();
        if (this.followers != null) this.followers.shutdown();
        if (this.servants != null) this.servants.shutdown();
        if (this.statues != null) this.statues.shutdown();
        if (this.pack != null) this.pack.stop();
    }
}
