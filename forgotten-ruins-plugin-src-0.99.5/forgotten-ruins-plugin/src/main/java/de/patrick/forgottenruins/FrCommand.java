package de.patrick.forgottenruins;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import de.patrick.forgottenruins.dimension.DimensionKind;
import de.patrick.forgottenruins.dimension.CathedralManager;
import de.patrick.forgottenruins.dimension.DimensionManager;
import de.patrick.forgottenruins.gate.GateData;
import de.patrick.forgottenruins.gate.GateManager;
import de.patrick.forgottenruins.item.CustomItems;
import de.patrick.forgottenruins.item.DecoStatues;
import de.patrick.forgottenruins.item.ItemListener;
import de.patrick.forgottenruins.pack.ResourcePackService;
import de.patrick.forgottenruins.boss.BossFight;
import de.patrick.forgottenruins.boss.BossManager;
import de.patrick.forgottenruins.servant.Servant;
import de.patrick.forgottenruins.servant.ServantManager;
import de.patrick.forgottenruins.site.RuinLoot;
import de.patrick.forgottenruins.site.SiteType;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import de.patrick.forgottenruins.site.Site;
import de.patrick.forgottenruins.site.SiteData;
import de.patrick.forgottenruins.site.SiteManager;
import de.patrick.forgottenruins.statue.Statue;
import de.patrick.forgottenruins.statue.Figures;
import de.patrick.forgottenruins.statue.StatueKind;
import de.patrick.forgottenruins.statue.StatueManager;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/** /fr – Testbefehle. */
final class FrCommand {

    private static final int OK = com.mojang.brigadier.Command.SINGLE_SUCCESS;

    private FrCommand() {}

    /** Paket 1J (0.57): Teufelsstatuen, vom Plugin vor dem Bau der Befehle gesetzt. */
    static de.patrick.forgottenruins.statue.DevilStatues devils;
    /** TP1 (0.76): Anhaenger und Buchstaende. */
    static de.patrick.forgottenruins.follower.Followers followers;

    static LiteralCommandNode<CommandSourceStack> build(StatueManager statues, SiteManager sites, ResourcePackService pack,
                                                        CustomItems items, ItemListener itemListener, DecoStatues decos,
                                                        DimensionManager dims, GateManager gates, CathedralManager cathedrals,
                                                        ServantManager servants, BossManager bosses,
                                                        de.patrick.forgottenruins.reward.RewardManager rewards,
                                                        BalanceFile balance, de.patrick.forgottenruins.hitbox.ModelHitboxes hitboxes,
                                                        TestMode testers,
                                                        de.patrick.forgottenruins.dimension.DimensionLife life,
                                                        de.patrick.forgottenruins.codex.CodexManager codex) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("fr")
                .requires(src -> src.getSender().hasPermission("forgottenruins.admin"));

        // ===== Roadmap G2: Balancing-Datei =====
        // /fr reload  – balance.yml neu laden
        // Paket 1C (SH9/SH10): Zuschauer im Kolosseum
        root.then(Commands.literal("crowd")
                .executes(ctx -> {
                    var sp = de.patrick.forgottenruins.dimension.SpectatorManager.get();
                    return sp == null ? fail(ctx, "Zuschauer nicht geladen.") : reply(ctx, sp.status());
                })
                .then(Commands.literal("cheer").executes(ctx -> {
                    var sp = de.patrick.forgottenruins.dimension.SpectatorManager.get();
                    return sp != null && sp.cheer() ? reply(ctx, "Die Ränge jubeln.") : fail(ctx, "Keine Zuschauer da (Spieler muss am Kolosseum sein).");
                }))
                .then(Commands.literal("boo").executes(ctx -> {
                    var sp = de.patrick.forgottenruins.dimension.SpectatorManager.get();
                    return sp != null && sp.boo() ? reply(ctx, "Die Ränge buhen.") : fail(ctx, "Keine Zuschauer da (Spieler muss am Kolosseum sein).");
                }))
                .then(Commands.literal("respawn").executes(ctx -> {
                    var sp = de.patrick.forgottenruins.dimension.SpectatorManager.get();
                    if (sp == null) return fail(ctx, "Zuschauer nicht geladen.");
                    sp.respawn();
                    return reply(ctx, "Zuschauer werden neu gesetzt.");
                })));
        // TP1 (0.76): Anhaenger (Kreuzritter, Satanisten) und Buchstaende
        root.then(Commands.literal("anhaenger")
                .executes(ctx -> followers == null ? fail(ctx, "Anhänger nicht geladen.") : reply(ctx, followers.status()))
                .then(Commands.literal("kreuzritter").executes(ctx -> followerSpawn(ctx, de.patrick.forgottenruins.follower.FollowerKind.KREUZRITTER, 1))
                        .then(Commands.argument("stufe", IntegerArgumentType.integer(1, 5)).executes(ctx ->
                                followerSpawn(ctx, de.patrick.forgottenruins.follower.FollowerKind.KREUZRITTER, IntegerArgumentType.getInteger(ctx, "stufe")))))
                .then(Commands.literal("satanist").executes(ctx -> followerSpawn(ctx, de.patrick.forgottenruins.follower.FollowerKind.SATANIST, 1))
                        .then(Commands.argument("stufe", IntegerArgumentType.integer(1, 5)).executes(ctx ->
                                followerSpawn(ctx, de.patrick.forgottenruins.follower.FollowerKind.SATANIST, IntegerArgumentType.getInteger(ctx, "stufe")))))
                .then(Commands.literal("stufe").then(Commands.argument("stufe", IntegerArgumentType.integer(1, 5)).executes(ctx -> {
                    if (followers == null) return fail(ctx, "Anhänger nicht geladen.");
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                    org.bukkit.entity.Villager v = followers.nearest(p.getLocation(), 8);
                    if (v == null) return fail(ctx, "Kein Anhänger im Umkreis von 8 Blöcken.");
                    int lv = IntegerArgumentType.getInteger(ctx, "stufe");
                    followers.setLevel(v, lv);
                    return reply(ctx, "Stufe " + lv + " gesetzt (" + v.getRecipes().size() + " Angebote).");
                })))
                .then(Commands.literal("staende").executes(ctx -> {
                    if (followers == null) return fail(ctx, "Anhänger nicht geladen.");
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                    for (var k : de.patrick.forgottenruins.follower.FollowerKind.values()) p.getInventory().addItem(followers.stands().item(k));
                    return reply(ctx, "Engelsstand und Teufelsstand ins Inventar gelegt.");
                }))
                .then(Commands.literal("codex").executes(ctx -> {
                    if (followers == null) return fail(ctx, "Anhänger nicht geladen.");
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                    p.getInventory().addItem(followers.blankCodex());
                    return reply(ctx, "Unbeschriebener Codex ins Inventar gelegt.");
                }))
                .then(Commands.literal("orte").executes(ctx -> {
                    if (followers == null) return fail(ctx, "Anhänger nicht geladen.");
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                    var list = followers.sites(p.getWorld(), p.getLocation());
                    if (list.isEmpty()) return reply(ctx, "In dieser Welt sind noch keine Anhänger entstanden (Dörfer bzw. kaputte Portale neu erkunden; Chance siehe balance.yml).");
                    p.sendMessage(net.kyori.adventure.text.Component.text("Anhänger in dieser Welt (" + list.size() + "), die nächsten zuerst – anklicken zum Hinporten:",
                            net.kyori.adventure.text.format.NamedTextColor.GOLD));
                    int n = 0;
                    for (var st : list) {
                        if (++n > 15) break;
                        int d = (int) Math.hypot(st.x() - p.getLocation().getX(), st.z() - p.getLocation().getZ());
                        String line = " " + n + ". " + st.kind().standName + " bei " + st.x() + " " + st.y() + " " + st.z()
                                + " (" + d + " Blöcke" + (st.built() ? "" : ", noch nicht gebaut") + ")";
                        p.sendMessage(net.kyori.adventure.text.Component.text(line, st.built() ? net.kyori.adventure.text.format.NamedTextColor.YELLOW
                                        : net.kyori.adventure.text.format.NamedTextColor.GRAY)
                                .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/fr anhaenger tp " + n)));
                    }
                    return 1;
                }))
                .then(Commands.literal("tp").executes(ctx -> followerTp(ctx, 1))
                        .then(Commands.argument("nummer", IntegerArgumentType.integer(1, 999)).executes(ctx ->
                                followerTp(ctx, IntegerArgumentType.getInteger(ctx, "nummer")))))
                .then(Commands.literal("einbaende").executes(ctx -> {
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                    for (var k : de.patrick.forgottenruins.follower.FollowerKind.values())
                        p.getInventory().addItem(de.patrick.forgottenruins.follower.CodexSkins.item(k));
                    return reply(ctx, "Beide Codex-Einbände ins Inventar gelegt.");
                })));
        root.then(Commands.literal("reload").executes(ctx -> {
            String err = balance.reload();
            if (err != null) return fail(ctx, err);
            return reply(ctx, "balance.yml neu geladen. Laufende Bosse und Diener übernehmen neue Werte beim nächsten Erscheinen.");
        }));
        // /fr get <pfad>  und  /fr set <pfad> <wert>
        root.then(Commands.literal("get")
                .then(Commands.argument("pfad", StringArgumentType.word())
                        .suggests((ctx, b) -> suggestPaths(balance, b))
                        .executes(ctx -> {
                            String path = StringArgumentType.getString(ctx, "pfad");
                            String v = balance.describe(path);
                            if (v == null) {
                                List<String> under = balance.paths().stream().filter(x -> x.startsWith(path + ".")).toList();
                                if (under.isEmpty()) return fail(ctx, "Unbekannter Pfad: " + path);
                                StringBuilder sb = new StringBuilder(path + ":");
                                for (String x : under.subList(0, Math.min(40, under.size()))) sb.append("\n  ").append(x).append(" = ").append(balance.describe(x));
                                if (under.size() > 40) sb.append("\n  … ").append(under.size() - 40).append(" weitere");
                                return reply(ctx, sb.toString());
                            }
                            return reply(ctx, path + " = " + v);
                        })));
        root.then(Commands.literal("set")
                .then(Commands.argument("pfad", StringArgumentType.word())
                        .suggests((ctx, b) -> suggestPaths(balance, b))
                        .then(Commands.argument("wert", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    String path = StringArgumentType.getString(ctx, "pfad");
                                    String err = balance.set(path, StringArgumentType.getString(ctx, "wert"));
                                    if (err != null) return fail(ctx, err);
                                    return reply(ctx, path + " = " + balance.describe(path) + " (gespeichert, neu geladen)");
                                }))));

        // ===== Roadmap G1: Testen =====
        // /fr god [on|off]  – unverwundbar bleiben, aber im Überlebensmodus (wird angegriffen, zählt als Teilnehmer)
        root.then(Commands.literal("god")
                .executes(ctx -> {
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                    return reply(ctx, "Testmodus " + (testers.toggle(p) ? "an (kein Schaden, kein Hunger)" : "aus") + ".");
                })
                .then(Commands.literal("on").executes(ctx -> {
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                    testers.set(p, true);
                    return reply(ctx, "Testmodus an (kein Schaden, kein Hunger).");
                }))
                .then(Commands.literal("off").executes(ctx -> {
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                    testers.set(p, false);
                    return reply(ctx, "Testmodus aus.");
                })));
        // /fr test boss <ophaniel|satan>  – direkt in die Arena, Testmodus an, Kampf beginnt (zählt nicht als Sieg)
        root.then(Commands.literal("test")
                // AR17–AR19 (0.64): /fr test auftakt – Gebet am Altar, Rede, Befehl, dann Kampf (Testmodus, zählt nicht)
                .then(Commands.literal("auftakt").executes(ctx -> testPrelude(ctx, bosses, dims, cathedrals, testers)))
                // 0.68: /fr test endkampf – von ueberall direkt in den Endkampf gegen Satan (Testmodus, zaehlt nicht)
                .then(Commands.literal("endkampf").executes(ctx -> testFinal(ctx, bosses, dims, cathedrals, testers)))
                // 0.81: /fr test spawnpunkte [spieler] – Spawnstellen der Diener in der Arena dieser Dimension zeigen (60 s)
                .then(Commands.literal("spawnpunkte")
                        .executes(ctx -> showSpawns(ctx, bosses, dims, -1))
                        .then(Commands.argument("spieler", IntegerArgumentType.integer(1, 8))
                                .executes(ctx -> showSpawns(ctx, bosses, dims, IntegerArgumentType.getInteger(ctx, "spieler")))))
                .then(Commands.literal("boss")
                        .then(Commands.literal("ophaniel").executes(ctx -> testBoss(ctx, bosses, dims, cathedrals, testers, DimensionKind.HEAVEN)))
                        .then(Commands.literal("satan").executes(ctx -> testBoss(ctx, bosses, dims, cathedrals, testers, DimensionKind.HELL))))
                .then(Commands.literal("diener")
                        .then(Commands.argument("seite", StringArgumentType.word())
                                .suggests((ctx, b) -> {
                                    for (StatueKind k : StatueKind.values()) b.suggest(k.id());
                                    return b.buildFuture();
                                })
                                .then(Commands.argument("variante", IntegerArgumentType.integer(0, Figures.MAX_VARIANTS - 1))
                                        .executes(ctx -> {
                                            if (ctx.getSource().getExecutor() instanceof Player p) testers.set(p, true);
                                            return summonServant(ctx, servants, IntegerArgumentType.getInteger(ctx, "variante"));
                                        }))))
                // /fr test balkon [anzahl] | weg  – Uriel-Schuss-Engel fest auf die Balkone der Himmelskathedrale (0.59.1)
                .then(Commands.literal("balkon")
                        .executes(ctx -> testBalconies(ctx, servants, dims, cathedrals, 99))
                        .then(Commands.literal("weg").executes(ctx ->
                                reply(ctx, servants.removeGroup(BALCONY_TEST_GROUP) + " Balkon-Engel entfernt.")))
                        .then(Commands.argument("anzahl", IntegerArgumentType.integer(1, 20))
                                .executes(ctx -> testBalconies(ctx, servants, dims, cathedrals, IntegerArgumentType.getInteger(ctx, "anzahl")))))
                .then(Commands.literal("statue")
                        .then(Commands.argument("figur", StringArgumentType.word())
                                .suggests((ctx, b) -> {
                                    for (StatueKind k : StatueKind.values()) b.suggest(k.id());
                                    return b.buildFuture();
                                })
                                .then(Commands.argument("variante", IntegerArgumentType.integer(0, Figures.MAX_VARIANTS - 1))
                                        .executes(ctx -> {
                                            if (ctx.getSource().getExecutor() instanceof Player p) testers.set(p, true);
                                            return summon(ctx, statues, IntegerArgumentType.getInteger(ctx, "variante"), false);
                                        })))));
        // /fr hitbox [sekunden|off|info]  – Trefferboxen als Partikelrahmen: weiß = Körper, gelb = Figur, rot = Boss
        root.then(Commands.literal("hitbox")
                .executes(ctx -> {
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                    boolean on = !hitboxes.showing(p);
                    hitboxes.show(p, on ? 120 : 0);
                    return reply(ctx, on ? "Trefferboxen 2 min sichtbar: weiß = Körper, gelb = Figur (Nahkampf), rot = Boss. Nochmal = aus."
                            : "Trefferboxen aus.");
                })
                .then(Commands.literal("off").executes(ctx -> {
                    if (ctx.getSource().getExecutor() instanceof Player p) hitboxes.show(p, 0);
                    return reply(ctx, "Trefferboxen aus.");
                }))
                .then(Commands.literal("info").executes(ctx -> {
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                    String d = hitboxes.describeNearest(p);
                    return d == null ? fail(ctx, "Keine Figur im Umkreis von 32 Blöcken.") : reply(ctx, d + " (Breite × Höhe × Tiefe)");
                }))
                .then(Commands.argument("sekunden", IntegerArgumentType.integer(1, 3600)).executes(ctx -> {
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                    hitboxes.show(p, IntegerArgumentType.getInteger(ctx, "sekunden"));
                    return reply(ctx, "Trefferboxen " + IntegerArgumentType.getInteger(ctx, "sekunden") + " s sichtbar.");
                })));

        // /fr summon <engel|teufel> [variante] [verwahrlost]   und   /fr summon diener <engel|teufel> [variante]  (Phase 6.3)
        root.then(Commands.literal("summon")
                .then(Commands.literal("diener")
                        .then(Commands.argument("seite", StringArgumentType.word())
                                .suggests((ctx, b) -> {
                                    for (StatueKind k : StatueKind.values()) b.suggest(k.id());
                                    return b.buildFuture();
                                })
                                .executes(ctx -> summonServant(ctx, servants, -1))
                                .then(Commands.argument("variante", IntegerArgumentType.integer(0, Figures.MAX_VARIANTS - 1))
                                        .executes(ctx -> summonServant(ctx, servants, IntegerArgumentType.getInteger(ctx, "variante"))))))
                .then(Commands.argument("figur", StringArgumentType.word())
                        .suggests((ctx, b) -> {
                            for (StatueKind k : StatueKind.values()) b.suggest(k.id());
                            return b.buildFuture();
                        })
                        .executes(ctx -> summon(ctx, statues, -1, false))
                        .then(Commands.argument("variante", IntegerArgumentType.integer(0, Figures.MAX_VARIANTS - 1))
                                .executes(ctx -> summon(ctx, statues, IntegerArgumentType.getInteger(ctx, "variante"), false))
                                .then(Commands.argument("verwahrlost", BoolArgumentType.bool())
                                        .executes(ctx -> summon(ctx, statues, IntegerArgumentType.getInteger(ctx, "variante"),
                                                BoolArgumentType.getBool(ctx, "verwahrlost")))))));

        // /fr small <engel|teufel> [variante]  – kleine Statue (Testmodus), kehrt nach der Jagd hierher zurueck
        root.then(Commands.literal("small")
                .then(Commands.argument("figur", StringArgumentType.word())
                        .suggests((ctx, b) -> {
                            for (StatueKind k : StatueKind.values()) b.suggest(k.id());
                            return b.buildFuture();
                        })
                        .executes(ctx -> summonSmall(ctx, statues, -1))
                        .then(Commands.argument("variante", IntegerArgumentType.integer(0, 1))
                                .executes(ctx -> summonSmall(ctx, statues, IntegerArgumentType.getInteger(ctx, "variante"))))));

        // /fr pose <0-3>  – naechste Statue in eine Pose stellen
        root.then(Commands.literal("pose")
                .then(Commands.argument("pose", IntegerArgumentType.integer(0, 3))
                        .executes(ctx -> {
                            Statue s = nearest(ctx, statues);
                            if (s == null) return 0;
                            s.setPose(IntegerArgumentType.getInteger(ctx, "pose"));
                            return reply(ctx, "Pose " + s.pose() + " gesetzt.");
                        })));

        // /fr hunt <spieler>  – naechste Statue jagt diesen Spieler
        root.then(Commands.literal("hunt")
                .then(Commands.argument("ziel", ArgumentTypes.player())
                        .executes(ctx -> {
                            Statue s = nearest(ctx, statues);
                            if (s == null) return 0;
                            List<Player> players = ctx.getArgument("ziel", PlayerSelectorArgumentResolver.class)
                                    .resolve(ctx.getSource());
                            s.setTarget(players.getFirst());
                            return reply(ctx, s.kind().id() + " jagt jetzt " + players.getFirst().getName() + ".");
                        })));

        // /fr calm  – naechste Statue vergisst ihr Ziel
        root.then(Commands.literal("calm").executes(ctx -> {
            Statue s = nearest(ctx, statues);
            if (s == null) return 0;
            s.setTestMode(false);
            s.setTarget(null);
            return reply(ctx, "Statue ruht. Mit /fr hunt <spieler> geht die Jagd weiter.");
        }));

        // /fr remove [alle]
        root.then(Commands.literal("remove")
                .executes(ctx -> {
                    Statue s = nearest(ctx, statues);
                    if (s == null) return 0;
                    statues.remove(s);
                    return reply(ctx, "Statue entfernt.");
                })
                .then(Commands.literal("all").executes(ctx -> {
                    int n = 0;
                    for (Statue s : List.copyOf(statues.statues())) { statues.remove(s); n++; }
                    return reply(ctx, n + " Statue(n) entfernt.");
                })));

        // /fr diener [remove|ability|wave <engel|teufel> <anzahl>]  – Phase 6.3
        root.then(Commands.literal("diener")
                .executes(ctx -> {
                    StringBuilder sb = new StringBuilder("Diener: " + servants.servants().size() + " (" + servants.effectSummary() + ")");
                    for (Servant d : servants.servants()) {
                        Location l = d.body().getLocation();
                        Player t = d.target();
                        sb.append(String.format(Locale.ROOT, "\n- %s v%d (%s) bei %d %d %d, Leben %d, %s, Abklingzeit %.1f s, Ziel %s%s",
                                d.kind().id(), d.variant(), d.ability().displayName(), l.getBlockX(), l.getBlockY(), l.getBlockZ(),
                                (int) Math.ceil(d.body().getHealth()), d.stateName(), d.cooldownTicks() / 20.0,
                                t == null ? "-" : t.getName(), d.group() == null ? "" : ", Gruppe " + d.group()));
                    }
                    return reply(ctx, sb.toString());
                })
                .then(Commands.literal("remove")
                        .executes(ctx -> {
                            Servant d = servants.nearest(ctx.getSource().getLocation(), 32);
                            if (d == null) return fail(ctx, "Kein Diener im Umkreis von 32 Blöcken.");
                            servants.remove(d);
                            return reply(ctx, "Diener entfernt.");
                        })
                        .then(Commands.literal("all").executes(ctx -> reply(ctx, servants.removeAll() + " Diener entfernt."))))
                .then(Commands.literal("hp")
                        .then(Commands.argument("leben", IntegerArgumentType.integer(1, 10000)).executes(ctx -> {
                            Servant d = servants.nearest(ctx.getSource().getLocation(), 32);
                            if (d == null) return fail(ctx, "Kein Diener im Umkreis von 32 Blöcken.");
                            double max = d.body().getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
                            d.body().setHealth(Math.min(max, IntegerArgumentType.getInteger(ctx, "leben")));
                            return reply(ctx, String.format(Locale.ROOT, "Diener: Leben %.0f / %.0f", d.body().getHealth(), max));
                        })))
                .then(Commands.literal("ability").executes(ctx -> {
                    Servant d = servants.nearest(ctx.getSource().getLocation(), 32);
                    if (d == null) return fail(ctx, "Kein Diener im Umkreis von 32 Blöcken.");
                    if (d.target() == null) return fail(ctx, "Der Diener hat kein Ziel (Spieler im Überlebensmodus in der Nähe?).");
                    d.forceAbility();
                    return reply(ctx, d.ability().displayName() + " ausgelöst.");
                })
                        // Paket G: bestimmte Faehigkeit des naechsten Dieners ausloesen
                        .then(Commands.argument("faehigkeit", StringArgumentType.word())
                                .suggests((ctx, b) -> {
                                    for (Servant.Ability a : Servant.Ability.values()) b.suggest(a.name().toLowerCase(Locale.ROOT));
                                    return b.buildFuture();
                                })
                                .executes(ctx -> {
                                    Servant d = servants.nearest(ctx.getSource().getLocation(), 32);
                                    if (d == null) return fail(ctx, "Kein Diener im Umkreis von 32 Blöcken.");
                                    Servant.Ability ab;
                                    try {
                                        ab = Servant.Ability.valueOf(StringArgumentType.getString(ctx, "faehigkeit").toUpperCase(Locale.ROOT));
                                    } catch (IllegalArgumentException e) {
                                        return fail(ctx, "Unbekannte Fähigkeit.");
                                    }
                                    if (!d.forceAbility(ab)) return fail(ctx, "Geht gerade nicht (kein Ziel oder Diener beschäftigt).");
                                    return reply(ctx, ab.displayName() + " ausgelöst.");
                                })))
                .then(Commands.literal("wave")
                        .then(Commands.argument("seite", StringArgumentType.word())
                                .suggests((ctx, b) -> {
                                    for (StatueKind k : StatueKind.values()) b.suggest(k.id());
                                    return b.buildFuture();
                                })
                                .then(Commands.argument("anzahl", IntegerArgumentType.integer(1, 20))
                                        .executes(ctx -> servantWave(ctx, servants, IntegerArgumentType.getInteger(ctx, "anzahl")))))));

        // /fr boss [start|phase <1-3>|wave|reset|unlock <ophaniel|satan>|attack <faehigkeit>]  – Phase 6.4
        root.then(Commands.literal("boss")
                .executes(ctx -> {
                    StringBuilder sb = new StringBuilder();
                    for (DimensionKind k : DimensionKind.values()) {
                        BossFight f = bosses.fight(k);
                        sb.append(f.bossName()).append(" (").append(k.displayName()).append("): ")
                                .append(bosses.isDefeated(k) ? "besiegt" : f.stateName());
                        if (f.boss() != null) {
                            sb.append(String.format(Locale.ROOT, ", Leben %.0f, Angriff %s",
                                    f.boss().body().getHealth(), f.boss().currentAttack()));
                        } else if (f.state() == BossFight.State.WAVE || f.state() == BossFight.State.RETURNING) {
                            sb.append(String.format(Locale.ROOT, ", Leben %.0f (weg)", f.savedHealth()));
                        }
                        sb.append(", Teilnehmer ").append(f.participants().size()).append('\n');
                    }
                    return reply(ctx, sb.toString().trim());
                })
                // 0.65: Auftritt zu Phase 2 (Loewe stuerzt) bzw. 3 (Kugel und Ringe) ansehen
                .then(Commands.literal("auftritt").then(Commands.argument("phase", IntegerArgumentType.integer(2, 3)).executes(ctx -> {
                    BossFight f = fightHere(ctx, bosses, dims);
                    if (f == null) return 0;
                    int ph = IntegerArgumentType.getInteger(ctx, "phase");
                    if (!f.testEntrance(ph)) return fail(ctx, "Geht nur im Himmel (Phase 2 oder 3).");
                    return reply(ctx, "Auftritt zu Phase " + ph + " läuft.");
                })))
                .then(Commands.literal("start").executes(ctx -> {
                    BossFight f = fightHere(ctx, bosses, dims);
                    if (f == null) return 0;
                    if (bosses.isDefeated(f.kind())) return fail(ctx, f.bossName() + " ist schon besiegt. Erst /fr boss unlock "
                            + f.bossName().toLowerCase(Locale.ROOT) + ".");
                    if (f.state() != BossFight.State.IDLE && f.state() != BossFight.State.COUNTDOWN
                            && f.state() != BossFight.State.INTRO) return fail(ctx, "Der Kampf läuft schon.");
                    f.begin();
                    return reply(ctx, "Kampf gegen " + f.bossName() + " beginnt. Ohne Spieler im Überlebensmodus in der Arena scheitert er nach 2 s.");
                }))
                .then(Commands.literal("phase")
                        .then(Commands.argument("phase", IntegerArgumentType.integer(1, 3)).executes(ctx -> {
                            BossFight f = fightHere(ctx, bosses, dims);
                            if (f == null) return 0;
                            if (bosses.isDefeated(f.kind())) return fail(ctx, f.bossName() + " ist schon besiegt.");
                            f.jumpToPhase(IntegerArgumentType.getInteger(ctx, "phase"));
                            return reply(ctx, f.bossName() + ": " + f.stateName() + ".");
                        })))
                .then(Commands.literal("wave").executes(ctx -> {
                    BossFight f = fightHere(ctx, bosses, dims);
                    if (f == null) return 0;
                    if (!f.forceWave()) return fail(ctx, f.kind() == DimensionKind.HELL ? "Geht nur während der Wellen." : "Geht nur während Phase 1 oder 2.");
                    return reply(ctx, f.stateName() + ".");
                }))
                // SH13 (0.52): /fr boss welle <1-6> | sprung  – nur in der Hoelle
                .then(Commands.literal("welle")
                        .then(Commands.argument("welle", IntegerArgumentType.integer(1, BossFight.HELL_WAVES_MAX)).executes(ctx -> {
                            BossFight f = fightHere(ctx, bosses, dims);
                            if (f == null) return 0;
                            if (f.kind() != DimensionKind.HELL) return fail(ctx, "Nur in der Hölle.");
                            if (bosses.isDefeated(f.kind())) return fail(ctx, f.bossName() + " ist schon besiegt. Erst /fr boss unlock satan.");
                            f.skipToWave(IntegerArgumentType.getInteger(ctx, "welle"));
                            return reply(ctx, f.stateName() + ".");
                        })))
                .then(Commands.literal("sprung").executes(ctx -> {
                    BossFight f = fightHere(ctx, bosses, dims);
                    if (f == null) return 0;
                    if (f.kind() != DimensionKind.HELL) return fail(ctx, "Nur in der Hölle.");
                    if (bosses.isDefeated(f.kind())) return fail(ctx, f.bossName() + " ist schon besiegt. Erst /fr boss unlock satan.");
                    f.forceJump();
                    return reply(ctx, f.stateName() + ".");
                }))
                .then(Commands.literal("reset").executes(ctx -> {
                    BossFight f = fightHere(ctx, bosses, dims);
                    if (f == null) return 0;
                    f.fail(false);
                    return reply(ctx, "Kampf zurückgesetzt (Boss und Diener weg, Arenatore offen, Portal in der Oberwelt unverändert).");
                }))
                .then(Commands.literal("info").executes(ctx -> {
                    BossFight f = fightHere(ctx, bosses, dims);
                    if (f == null) return 0;
                    StringBuilder sb = new StringBuilder(f.bossName() + ": " + f.stateName() + (f.isTest() ? " (Test)" : ""));
                    if (f.boss() != null) {
                        var b = f.boss().body();
                        var box = b.getBoundingBox();
                        sb.append(String.format(Locale.ROOT, "\nLeben %.1f / %.0f, Angriff: %s\nAngriffe: %s\nPosition %d %d %d, Körper %.2f × %.2f × %.2f",
                                b.getHealth(), b.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue(), f.boss().currentAttack(),
                                String.join(", ", f.boss().attackNames()), b.getLocation().getBlockX(), b.getLocation().getBlockY(),
                                b.getLocation().getBlockZ(), box.getWidthX(), box.getHeight(), box.getWidthZ()));
                    }
                    return reply(ctx, sb.toString());
                }))
                .then(Commands.literal("hp")
                        .then(Commands.argument("leben", IntegerArgumentType.integer(1, 100000)).executes(ctx -> {
                            BossFight f = fightHere(ctx, bosses, dims);
                            if (f == null) return 0;
                            if (f.boss() == null) return fail(ctx, "Der Boss ist gerade nicht da (/fr boss start oder /fr test boss).");
                            var b = f.boss().body();
                            double max = b.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
                            b.setHealth(Math.min(max, IntegerArgumentType.getInteger(ctx, "leben")));
                            return reply(ctx, String.format(Locale.ROOT, "%s: Leben %.0f / %.0f (der nächste Treffer prüft die Phasengrenze).",
                                    f.bossName(), b.getHealth(), max));
                        })))
                .then(Commands.literal("endkampf").executes(ctx -> {             // 0.68: Satan sofort in der Arena (auch von der Konsole)
                    BossFight f = fightHere(ctx, bosses, dims);
                    if (f == null) return 0;
                    if (f.kind() != DimensionKind.HELL) return fail(ctx, "Nur in der Hölle (von überall: /fr test endkampf).");
                    f.setTest(true);
                    f.startFinal();
                    return reply(ctx, "Endkampf (Test): Satan steht in der Arena. Tod ansehen: /fr boss tod.");
                }))
                .then(Commands.literal("tod").executes(ctx -> {                  // TP9 (0.67): Ophaniels Tod ansehen
                    BossFight f = fightHere(ctx, bosses, dims);
                    if (f == null) return 0;
                    if (f.kind() == DimensionKind.HELL) {                      // TP8 (0.68): Satans Tod ansehen
                        if (f.boss() == null || f.state() != BossFight.State.PHASE) return fail(ctx, "Erst Satan in der Arena: /fr test endkampf.");
                        if (!f.startDeath()) return fail(ctx, "Geht gerade nicht (Satan stirbt schon?).");
                        return reply(ctx, "Satan stirbt (etwa 17 s)." + (f.isTest() ? " Testkampf: Keule ohne Beute, verschwindet nach 2 min. "
                                + "Arena wiederherstellen: /fr boss reparieren." : ""));
                    }
                    if (f.phase() < 3 || f.boss() == null) return fail(ctx, "Erst Phase 3 mit der Engelsgestalt: /fr test boss, dann /fr boss phase 3.");
                    if (!f.startDeath()) return fail(ctx, "Geht gerade nicht (läuft schon oder Ophaniel baut sich noch auf).");
                    return reply(ctx, "Ophaniel stirbt (etwa 14 s)." + (f.isTest() ? " Testkampf: Ring ohne Beute, verschwindet nach 2 min." : ""));
                }))
                .then(Commands.literal("reparieren").executes(ctx -> {            // AR21 (0.63): Kathedrale reparieren
                    BossFight f = fightHere(ctx, bosses, dims);
                    if (f == null) return 0;
                    return reply(ctx, f.restoreDamage() + " zerstörte Blöcke wiederhergestellt.");
                }))
                .then(Commands.literal("einsturz").executes(ctx -> {             // 0.66: Saeulen unter dem naechsten Seitenbalkon brechen
                    BossFight f = fightHere(ctx, bosses, dims);
                    if (f == null) return 0;
                    if (f.kind() != DimensionKind.HEAVEN) return fail(ctx, "Nur in der Himmelskathedrale.");
                    Location l = ctx.getSource().getLocation();
                    de.patrick.forgottenruins.boss.CathedralDamage d = f.damage();
                    if (d == null) return fail(ctx, "Keine Kathedrale gefunden.");
                    boolean east = l.getX() >= 0, north = l.getZ() < -14;
                    int n = d.testCollapse(east, north);
                    return reply(ctx, n + " Säulenblöcke unter dem " + (east ? "östlichen" : "westlichen") + " Seitenbalkon ("
                            + (north ? "Nord" : "Süd") + ") zerstört; was keine Stütze mehr hat, stürzt gleich ein. Reparieren: /fr boss reparieren.");
                }))
                .then(Commands.literal("unlock")
                        .then(Commands.literal("ophaniel").executes(ctx -> unlockBoss(ctx, bosses, DimensionKind.HEAVEN)))
                        .then(Commands.literal("satan").executes(ctx -> unlockBoss(ctx, bosses, DimensionKind.HELL))))
                .then(Commands.literal("attack")
                        .then(Commands.argument("angriff", StringArgumentType.word())
                                .suggests((ctx, b) -> {
                                    DimensionKind k = dims.kindOf(ctx.getSource().getLocation().getWorld());
                                    BossFight f = k == null ? null : bosses.fight(k);
                                    if (f != null && f.boss() != null) for (String n : f.boss().attackNames()) b.suggest(n);
                                    return b.buildFuture();
                                })
                                .executes(ctx -> {
                                    BossFight f = fightHere(ctx, bosses, dims);
                                    if (f == null) return 0;
                                    if (f.boss() == null) return fail(ctx, "Der Boss ist gerade nicht da (/fr boss start).");
                                    String name = StringArgumentType.getString(ctx, "angriff").toLowerCase(Locale.ROOT);
                                    if (!f.boss().attackNames().contains(name)) {
                                        return fail(ctx, "Unbekannter Angriff. Möglich: " + String.join(", ", f.boss().attackNames()));
                                    }
                                    if (!f.boss().forceAttack(name)) return fail(ctx, "Geht gerade nicht (kein Spieler im Überlebensmodus in der Arena?).");
                                    return reply(ctx, f.bossName() + ": " + f.boss().currentAttack() + ".");
                                }))));

        // /fr blink  – Blinzel-Overlay testen
        root.then(Commands.literal("blink").executes(ctx -> {
            if (!(ctx.getSource().getSender() instanceof Player p)) return 0;
            statues.blinks().blink(p);
            return OK;
        }));

        // /fr dim <heaven|hell|back|info>  – Phase 6.0: direkt in eine Dimension und zurueck
        root.then(Commands.literal("dim")
                .then(Commands.literal("heaven").executes(ctx -> dim(ctx, dims, DimensionKind.HEAVEN)))
                .then(Commands.literal("hell").executes(ctx -> dim(ctx, dims, DimensionKind.HELL)))
                .then(Commands.literal("back").executes(ctx -> {
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                    dims.sendBack(p);
                    return reply(ctx, "Zurück in die Oberwelt.");
                }))
                .then(Commands.literal("info").executes(ctx -> dimInfo(ctx, dims, cathedrals, life))));

        // /fr gate <heaven|hell> [build|open|close|reset|tp]  – Phase 6.1: Himmels- und Hoellentor
        LiteralArgumentBuilder<CommandSourceStack> gate = Commands.literal("gate");
        for (DimensionKind k : DimensionKind.values()) {
            gate.then(Commands.literal(k.id())
                    .executes(ctx -> gateInfo(ctx, gates, k)));
        }
        LiteralArgumentBuilder<CommandSourceStack> gateBuild = Commands.literal("build");
        LiteralArgumentBuilder<CommandSourceStack> gateOpen = Commands.literal("open");
        LiteralArgumentBuilder<CommandSourceStack> gateClose = Commands.literal("close");
        LiteralArgumentBuilder<CommandSourceStack> gateReset = Commands.literal("reset");
        LiteralArgumentBuilder<CommandSourceStack> gateTp = Commands.literal("tp");
        for (DimensionKind k : DimensionKind.values()) {
            gateBuild.then(Commands.literal(k.id()).executes(ctx -> {
                if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                Location l = p.getLocation();
                boolean nether = de.patrick.forgottenruins.site.Realm.of(p.getWorld()) == de.patrick.forgottenruins.site.Realm.NETHER;
                if (k == DimensionKind.HELL && !nether) return fail(ctx, "Das Höllentor steht im Nether. Dort noch einmal eingeben.");
                if (k == DimensionKind.HEAVEN && nether) return fail(ctx, "Das Himmelstor steht in der Oberwelt.");
                gates.build(k, p.getWorld(), l.getBlockX(), l.getBlockZ() - 30);
                GateData d = gates.gate(k);
                return reply(ctx, GateManager.gateName(k) + " hierher verlegt und gebaut: schwebende Insel nördlich von dir ("
                        + (k == DimensionKind.HELL ? "Schlund bei " + d.x + " " + d.y + " " + (d.z - 16) : "Portal bei " + d.x + " " + d.y + " " + (d.z - 22)) + ")"
                        + (k == DimensionKind.HEAVEN ? ", die Treppe kommt bei dir herunter." : ", ohne Treppe.")
                        + " Das alte Tor bleibt als Ruine stehen.");
            }));
            gateOpen.then(Commands.literal(k.id()).executes(ctx -> {
                gates.open(k);
                return reply(ctx, GateManager.gateName(k) + " geöffnet (ohne Statuen).");
            }));
            gateClose.then(Commands.literal(k.id()).executes(ctx -> gates.close(k, true, false)
                    ? reply(ctx, GateManager.gateName(k) + " geschlossen, Statuen zerfallen.")
                    : fail(ctx, GateManager.gateName(k) + " ist besiegt und bleibt offen (/fr gate reset).")));
            gateReset.then(Commands.literal(k.id()).executes(ctx -> {
                gates.close(k, true, true);
                return reply(ctx, GateManager.gateName(k) + " zurückgesetzt: zu, Sockel leer, nicht mehr besiegt.");
            }));
            gateTp.then(Commands.literal(k.id()).executes(ctx -> {
                if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                Location front = gates.front(k);
                if (front == null && gates.gate(k) != null && gates.gate(k).placed && gates.requestBuild(k)) {
                    return reply(ctx, GateManager.gateName(k) + " wird gerade gebaut. In ein paar Sekunden noch einmal /fr gate tp " + k.id() + ".");
                }
                if (front == null) return fail(ctx, gates.gate(k) != null && !gates.gate(k).placed
                        ? GateManager.gateName(k) + " ist noch nicht festgelegt (erste Karte: /fr give map " + k.id() + ")."
                        : "Welt des Tors nicht geladen.");
                p.teleportAsync(front);
                return reply(ctx, gates.gate(k).built ? (k == DimensionKind.HELL ? "Vor dem Schlund." : "Vor dem Portal.") : "Über der Torstelle (noch nicht gebaut, entsteht gleich).");
            }));
        }
        gate.then(gateBuild).then(gateOpen).then(gateClose).then(gateReset).then(gateTp);
        root.then(gate);

        // /fr cathedral <heaven|hell> [tp|arena|rebuild|gate open|gate close|doors [open|close]|kills <n>]  – Phase 6.2, 0.13
        LiteralArgumentBuilder<CommandSourceStack> cath = Commands.literal("cathedral");
        for (DimensionKind k : DimensionKind.values()) {
            cath.then(Commands.literal(k.id())
                    .executes(ctx -> {
                        CathedralManager.State st = cathedrals.state(k);
                        if (cathedrals.building(k)) return reply(ctx, "Kathedrale in " + k.displayName() + " wird gebaut, noch "
                                + cathedrals.remaining(k) + " Blöcke.");
                        if (st == null || st.version == 0) return fail(ctx, "Kathedrale in " + k.displayName() + " noch nicht gebaut.");
                        return reply(ctx, "Kathedrale in " + k.displayName() + ": Bauplan " + st.version + ", Arena-Boden " + st.floor
                                + ", " + st.statues.size() + " Statuen, Arenatore " + (st.gateClosed ? "zu" : "offen") + ".");
                    })
                    .then(Commands.literal("tp").executes(ctx -> {
                        if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                        CathedralManager.State st = cathedrals.state(k);
                        org.bukkit.World w = dims.world(k);
                        if (w == null || st == null || st.version == 0) return fail(ctx, "Kathedrale nicht gebaut.");
                        Location front = cathedrals.outsideFront(k);
                        front.setYaw(180f);
                        p.teleportAsync(front);
                        return reply(ctx, "Vor " + (k == DimensionKind.HELL ? "dem Kolosseum." : "der Kathedrale."));
                    }))
                    .then(Commands.literal("arena").executes(ctx -> {
                        if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                        Location c = cathedrals.arenaCenter(k);
                        if (c == null) return fail(ctx, "Kathedrale nicht gebaut.");
                        p.teleportAsync(c);
                        return reply(ctx, "In der Mitte der Arena.");
                    }))
                    .then(Commands.literal("balkon")
                            .executes(ctx -> {
                                CathedralManager.State st = cathedrals.state(k);
                                String cur = st == null || st.balconyVariant == null ? de.patrick.forgottenruins.dimension.CathedralBuilder.DEFAULT_BALCONY : st.balconyVariant;
                                return reply(ctx, "Balkon-Variante: " + cur + (st != null && st.balconyRail != null && !st.balconyRail.isEmpty()
                                        ? " (" + st.balconyRail + ")" : "") + ". " + BALCONY_HELP);
                            })
                            .then(Commands.argument("variante", StringArgumentType.word())
                                    .suggests((c, b) -> {
                                        de.patrick.forgottenruins.dimension.CathedralBuilder.BALCONY_VARIANTS.forEach(b::suggest);
                                        return b.buildFuture();
                                    })
                                    .executes(ctx -> balconyVariant(ctx, servants, cathedrals, k, StringArgumentType.getString(ctx, "variante"), ""))
                                    .then(Commands.argument("mauer", StringArgumentType.word())
                                            .suggests((c, b) -> {
                                                b.suggest("gold");
                                                b.suggest("quarz");
                                                return b.buildFuture();
                                            })
                                            .executes(ctx -> balconyVariant(ctx, servants, cathedrals, k,
                                                    StringArgumentType.getString(ctx, "variante"), StringArgumentType.getString(ctx, "mauer"))))))
                    .then(Commands.literal("plaetze").executes(ctx -> {
                        // AR1/AR2 (0.59): Standplaetze der Balkon- und Chor-Engel 15 s lang als Partikelsaeulen zeigen
                        CathedralManager.State st = cathedrals.state(k);
                        org.bukkit.World w = dims.world(k);
                        if (w == null || st == null || st.version == 0) return fail(ctx, "Kathedrale nicht gebaut.");
                        if (st.balconySpots.isEmpty() && st.choirSpots.isEmpty()) return fail(ctx, "Hier gibt es keine Balkone und keine Chor-Empore.");
                        int[] left = {15};
                        org.bukkit.Bukkit.getScheduler().runTaskTimer(cathedrals.plugin(), task -> {
                            if (--left[0] < 0) {
                                task.cancel();
                                return;
                            }
                            for (int pass = 0; pass < 2; pass++) {
                                List<double[]> spots = pass == 0 ? st.balconySpots : st.choirSpots;
                                org.bukkit.Color col = pass == 0 ? org.bukkit.Color.fromRGB(255, 200, 40) : org.bukkit.Color.fromRGB(120, 200, 255);
                                for (double[] s : spots) {
                                    for (double dy = 0; dy <= 2.0; dy += 0.25) {
                                        w.spawnParticle(org.bukkit.Particle.DUST, s[0], s[1] + dy, s[2], 1, 0, 0, 0, 0,
                                                new org.bukkit.Particle.DustOptions(col, 1.2f));
                                    }
                                }
                            }
                        }, 0L, 20L);
                        return reply(ctx, st.balconySpots.size() + " Balkonplätze (gold) und " + st.choirSpots.size()
                                + " Chorplätze (blau) für 15 s markiert.");
                    }))
                    .then(Commands.literal("rebuild").executes(ctx -> {
                        if (dims.world(k) == null) return fail(ctx, "Dimension nicht geladen.");
                        cathedrals.plan(k);
                        return reply(ctx, "Kathedrale in " + k.displayName() + " wird neu gebaut.");
                    }))
                    .then(Commands.literal("doors")
                            .executes(ctx -> reply(ctx, "Tore der Kathedrale in " + k.displayName() + ": " + doorText(cathedrals, k) + "."))
                            .then(Commands.literal("close").executes(ctx -> {
                                cathedrals.setDoors(k, true, true);
                                return reply(ctx, "Tore geschlossen, Zählung auf 0.");
                            }))
                            .then(Commands.literal("open").executes(ctx -> {
                                cathedrals.setDoors(k, false, true);
                                return reply(ctx, "Tore offen.");
                            })))
                    .then(Commands.literal("kills")
                            .then(Commands.argument("anzahl", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 1000))
                                    .executes(ctx -> {
                                        cathedrals.setKills(k, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "anzahl"));
                                        return reply(ctx, "Tore der Kathedrale in " + k.displayName() + ": " + doorText(cathedrals, k) + ".");
                                    })))
                    .then(Commands.literal("gate")
                            .then(Commands.literal("close").executes(ctx -> {
                                cathedrals.setGate(k, true);
                                return reply(ctx, "Arenatore geschlossen.");
                            }))
                            .then(Commands.literal("open").executes(ctx -> {
                                cathedrals.setGate(k, false);
                                return reply(ctx, "Arenatore offen.");
                            }))));
        }
        root.then(cath);

        // /fr pack  – Ressourcenpaket erneut schicken
        root.then(Commands.literal("pack").executes(ctx -> {
            if (ctx.getSource().getSender() instanceof Player p) pack.send(p);
            return reply(ctx, "Ressourcenpaket: " + pack.uri() + "\nSHA-1: " + pack.sha1());
        }));

        // Paket 1J (0.57): /fr teufel               – Zaehler besiegter Teufelsstatuen (SH29)
        //                  /fr teufel zaehler <n>   – Zaehler setzen (z. B. 4, dann die naechste Statue besiegen)
        //                  /fr teufel echt [figur]  – echten Teufel sofort hinter sich erscheinen lassen
        root.then(Commands.literal("teufel")
                .executes(ctx -> {
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                    if (devils == null) return fail(ctx, "Teufelsstatuen nicht geladen.");
                    return reply(ctx, "Besiegte Teufelsstatuen: " + devils.killCount(p));
                })
                .then(Commands.literal("zaehler").then(Commands.argument("anzahl", IntegerArgumentType.integer(0)).executes(ctx -> {
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                    if (devils == null) return fail(ctx, "Teufelsstatuen nicht geladen.");
                    devils.setKillCount(p, IntegerArgumentType.getInteger(ctx, "anzahl"));
                    return reply(ctx, "Zähler gesetzt: " + devils.killCount(p));
                })))
                .then(Commands.literal("echt")
                        .executes(ctx -> {
                            if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                            if (devils == null) return fail(ctx, "Teufelsstatuen nicht geladen.");
                            devils.summonBehind(p, 0);
                            return reply(ctx, "Echter Teufel (Figur 0) erscheint hinter dir.");
                        })
                        .then(Commands.argument("figur", IntegerArgumentType.integer(0, 9)).executes(ctx -> {
                            if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                            if (devils == null) return fail(ctx, "Teufelsstatuen nicht geladen.");
                            int v = IntegerArgumentType.getInteger(ctx, "figur");
                            devils.summonBehind(p, v);
                            return reply(ctx, "Echter Teufel (Figur " + v + ") erscheint hinter dir.");
                        }))));

        // /fr debug itemflip  – falls alle Koerperteile verdreht aussehen
        root.then(Commands.literal("debug").then(Commands.literal("itemflip").executes(ctx -> {
            statues.itemFlip = !statues.itemFlip;
            for (Statue s : statues.statues()) s.refresh();
            decos.refreshAll();
            servants.refreshAll();
            if (rewards != null) rewards.refreshStatues();
            return reply(ctx, "Item-Drehausgleich: " + (statues.itemFlip ? "an" : "aus"));
        })));

        // /fr site [refill|skip|respawn|reset]  – naechste Kirche bzw. naechster Altar
        // MB2 (0.25 Schritt 1): Michael im naechsten Kloster ansehen, Haltungen durchschalten
        root.then(Commands.literal("michael")
                .executes(ctx -> {
                    Site s = nearestMonastery(ctx, sites);
                    if (s == null) return 0;
                    if (!s.hasMichael()) return fail(ctx, "Der nächste Ort ist kein Kloster.");
                    String st = s.michaelFighting() ? "kämpft (" + Math.round(s.michaelFight().body().getHealth()) + " Leben"
                            + (s.michaelFight().isDecayed() ? ", verwundbar" : "") + ")"
                            : s.data.michaelDefeated ? "ist besiegt" : "wacht auf seinem Sockel";
                    return reply(ctx, "Michael " + st + ". Test: /fr michael start | reset | zerfall | attack <name> | wunde <0-4> | tod | unlock | pose <name> | posen");
                })
                // TP11 (0.69): Todesanimation. Im Kampf = echter Sieg (mit Beute), sonst auf dem Sockel zum Ansehen.
                .then(Commands.literal("tod").executes(ctx -> {
                    Site s = nearestMonastery(ctx, sites);
                    if (s == null) return 0;
                    if (!s.hasMichael()) return fail(ctx, "Der nächste Ort ist kein Kloster mit Michael.");
                    if (s.michaelFighting()) {
                        s.michaelFight().body().setHealth(0);
                        return reply(ctx, "Michael fällt – echter Sieg, das Schwert wird zu „Michaels Vermächtnis“.");
                    }
                    if (!s.testMichaelDeath()) return fail(ctx, "Michael steht nicht auf dem Sockel (besiegt? /fr michael unlock) oder sein Tod läuft schon.");
                    return reply(ctx, "Michael stirbt zum Ansehen (ohne Beute, Schwert und Schild verschwinden nach 2 min, dann steht er wieder).");
                }))
                .then(Commands.literal("wunde").then(Commands.argument("stufe", IntegerArgumentType.integer(0, 4))
                        .executes(ctx -> {                                  // TP13 (0.72): Lichtrisse und Fluegelbruch ansehen
                            int stage = IntegerArgumentType.getInteger(ctx, "stufe");
                            Site s = nearestMonastery(ctx, sites);
                            if (s == null) return 0;
                            if (!s.hasMichael() || !s.michaelWound(stage)) return fail(ctx, "Michael ist nicht da (besiegt oder Kloster nicht geladen).");
                            return reply(ctx, s.michaelFighting()
                                    ? "Michael: HP auf Riss-Stufe " + stage + " gesetzt" + (stage >= 2 ? " (der Flügel bricht ab)." : ".")
                                    : "Michael auf dem Sockel zeigt Riss-Stufe " + stage + " (bleibt bis zum Kampf bzw. /fr michael wunde 0; der Flügelbruch kommt nur im Kampf).");
                        })))
                // 0.26: Kampf zum Testen
                .then(Commands.literal("start").executes(ctx -> {
                    Site s = nearestMonastery(ctx, sites);
                    if (s == null) return 0;
                    if (!s.hasMichael()) return fail(ctx, "Im Nether-Kloster wacht Behemoth: /fr behemoth start");
                    if (s.michaelFighting()) return fail(ctx, "Der Kampf läuft schon.");
                    if (!s.startMichael(s.world(), java.util.List.of())) return fail(ctx, "Michael steht nicht (besiegt? Dann /fr michael unlock) oder das Kloster ist nicht geladen.");
                    return reply(ctx, "Michael erwacht, das Gitter ist zu. Abbrechen: /fr michael reset");
                }))
                .then(Commands.literal("reset").executes(ctx -> {
                    Site s = nearestMonastery(ctx, sites);
                    if (s == null) return 0;
                    if (!s.michaelFighting()) return fail(ctx, "Kein Kampf im Gange.");
                    s.failMichael(s.world(), true);
                    return reply(ctx, "Kampf abgebrochen wie bei einer Niederlage: Gitter auf, Michael und die Statuen sind zurückgesetzt.");
                }))
                .then(Commands.literal("unlock").executes(ctx -> {
                    Site s = nearestMonastery(ctx, sites);
                    if (s == null) return 0;
                    s.unlockMichael();
                    return reply(ctx, "Michael gilt nicht mehr als besiegt und steht gleich wieder auf dem Sockel.");
                }))
                .then(Commands.literal("zerfall").executes(ctx -> {
                    Site s = nearestMonastery(ctx, sites);
                    if (s == null) return 0;
                    if (!s.michaelFighting()) return fail(ctx, "Kein Kampf im Gange (/fr michael start).");
                    s.michaelFight().decay(20 * 60);
                    return reply(ctx, "Michael ist 60 s verwundbar, als hätte ihn ein Trank des Zerfalls getroffen.");
                }))
                .then(Commands.literal("attack").then(Commands.argument("name", StringArgumentType.word())
                        .suggests((ctx, b) -> {
                            for (String n : de.patrick.forgottenruins.boss.MichaelBoss.ATTACKS) if (n.startsWith(b.getRemainingLowerCase())) b.suggest(n);
                            return b.buildFuture();
                        })
                        .executes(ctx -> {
                            Site s = nearestMonastery(ctx, sites);
                            if (s == null) return 0;
                            if (!s.hasMichael() || !s.michaelFighting()) return fail(ctx, "Kein Kampf gegen Michael im Gange (/fr michael start).");
                            String name = StringArgumentType.getString(ctx, "name");
                            if (!s.michaelFight().force(name)) return fail(ctx, "Unbekannter Angriff. Erlaubt: "
                                    + String.join(", ", de.patrick.forgottenruins.boss.MichaelBoss.ATTACKS));
                            return reply(ctx, "Michael: " + name);
                        })))
                .then(Commands.literal("posen").executes(ctx -> {
                    Site s = nearestMonastery(ctx, sites);
                    if (s == null) return 0;
                    if (!s.hasMichael() || !s.michaelPose(-1)) return fail(ctx, "Michael steht noch nicht (Kloster nicht geladen oder kein Kloster).");
                    return reply(ctx, "Michael zeigt alle Haltungen nacheinander (alle 2 s). Beenden: /fr michael pose wacht");
                }))
                .then(Commands.literal("pose").then(Commands.argument("name", StringArgumentType.word())
                        .suggests((ctx, b) -> {
                            for (String n : de.patrick.forgottenruins.boss.MichaelFigure.POSE_NAMES) if (n.startsWith(b.getRemainingLowerCase())) b.suggest(n);
                            return b.buildFuture();
                        })
                        .executes(ctx -> {
                            String name = StringArgumentType.getString(ctx, "name");
                            int pose = de.patrick.forgottenruins.boss.MichaelFigure.poseByName(name);
                            if (pose < 0) return fail(ctx, "Unbekannte Haltung. Erlaubt: "
                                    + String.join(", ", de.patrick.forgottenruins.boss.MichaelFigure.POSE_NAMES));
                            Site s = nearestMonastery(ctx, sites);
                            if (s == null) return 0;
                            if (!s.hasMichael() || !s.michaelPose(pose)) return fail(ctx, "Michael steht noch nicht (Kloster nicht geladen oder kein Kloster).");
                            return reply(ctx, "Michael: " + name);
                        }))));
        // MB5 (0.38 Schritt 1): Behemoth im naechsten Nether-Kloster ansehen, Haltungen durchschalten
        root.then(Commands.literal("behemoth")
                .executes(ctx -> {
                    Site s = nearestMonastery(ctx, sites);
                    if (s == null) return 0;
                    if (!s.hasBehemoth()) return fail(ctx, "Der nächste Ort ist kein Nether-Kloster (Hinweg: /fr nether tp monastery).");
                    String st = s.michaelFighting() ? "kämpft (" + Math.round(s.michaelFight().body().getHealth()) + " Leben"
                            + (s.michaelFight().isDecayed() ? ", verwundbar" : "") + ")"
                            : s.data.michaelDefeated ? "ist besiegt" : "wacht auf seinem Sockel";
                    return reply(ctx, "Behemoth " + st + ". Test: /fr behemoth start | reset | zerfall | attack <name> | unlock | pose <name> | posen");
                })
                // 0.39 (MB5 Schritt 2): Kampf zum Testen
                .then(Commands.literal("start").executes(ctx -> {
                    Site s = nearestMonastery(ctx, sites);
                    if (s == null) return 0;
                    if (!s.hasBehemoth()) return fail(ctx, "Der nächste Ort ist kein Nether-Kloster.");
                    if (s.michaelFighting()) return fail(ctx, "Der Kampf läuft schon.");
                    if (!s.startMichael(s.world(), java.util.List.of())) return fail(ctx, "Behemoth steht nicht (besiegt? Dann /fr behemoth unlock) oder das Kloster ist nicht geladen.");
                    return reply(ctx, "Behemoth erwacht, das Gitter ist zu. Abbrechen: /fr behemoth reset");
                }))
                .then(Commands.literal("reset").executes(ctx -> {
                    Site s = nearestMonastery(ctx, sites);
                    if (s == null) return 0;
                    if (!s.hasBehemoth() || !s.michaelFighting()) return fail(ctx, "Kein Kampf gegen Behemoth im Gange.");
                    s.failMichael(s.world(), true);
                    return reply(ctx, "Kampf abgebrochen wie bei einer Niederlage: Gitter auf, Magma-Risse weg, Behemoth und die Statuen sind zurückgesetzt.");
                }))
                .then(Commands.literal("unlock").executes(ctx -> {
                    Site s = nearestMonastery(ctx, sites);
                    if (s == null) return 0;
                    if (!s.hasBehemoth()) return fail(ctx, "Der nächste Ort ist kein Nether-Kloster.");
                    s.unlockMichael();
                    return reply(ctx, "Behemoth gilt nicht mehr als besiegt und steht gleich wieder auf dem Sockel.");
                }))
                .then(Commands.literal("zerfall").executes(ctx -> {
                    Site s = nearestMonastery(ctx, sites);
                    if (s == null) return 0;
                    if (!s.hasBehemoth() || !s.michaelFighting()) return fail(ctx, "Kein Kampf im Gange (/fr behemoth start).");
                    s.michaelFight().decay(20 * 60);
                    return reply(ctx, "Behemoth ist 60 s verwundbar, als hätte ihn ein Trank des Zerfalls getroffen.");
                }))
                .then(Commands.literal("attack").then(Commands.argument("name", StringArgumentType.word())
                        .suggests((ctx, b) -> {
                            for (String n : de.patrick.forgottenruins.boss.BehemothBoss.ATTACKS) if (n.startsWith(b.getRemainingLowerCase())) b.suggest(n);
                            return b.buildFuture();
                        })
                        .executes(ctx -> {
                            Site s = nearestMonastery(ctx, sites);
                            if (s == null) return 0;
                            if (!s.hasBehemoth() || !s.michaelFighting()) return fail(ctx, "Kein Kampf im Gange (/fr behemoth start).");
                            String name = StringArgumentType.getString(ctx, "name");
                            if (!s.michaelFight().force(name)) return fail(ctx, "Unbekannter Angriff. Erlaubt: "
                                    + String.join(", ", de.patrick.forgottenruins.boss.BehemothBoss.ATTACKS));
                            return reply(ctx, "Behemoth: " + name);
                        })))
                // TP10 (0.71): Todesanimation. Im Kampf = echter Sieg (mit Beute), sonst auf dem Sockel zum Ansehen.
                .then(Commands.literal("tod").executes(ctx -> {
                    Site s = nearestMonastery(ctx, sites);
                    if (s == null) return 0;
                    if (!s.hasBehemoth()) return fail(ctx, "Der nächste Ort ist keine Festung mit Behemoth.");
                    if (s.michaelFighting()) {
                        s.michaelFight().body().setHealth(0);
                        return reply(ctx, "Behemoth fällt – echter Sieg, die Axt wird zu „Behemoths Vermächtnis“.");
                    }
                    if (!s.testMichaelDeath()) return fail(ctx, "Behemoth steht nicht auf dem Sockel (besiegt? /fr behemoth unlock) oder sein Tod läuft schon.");
                    return reply(ctx, "Behemoth stirbt zum Ansehen (etwa 11 s, ohne Beute; die Axt verschwindet nach 2 min, dann steht er wieder).");
                }))
                .then(Commands.literal("wunde").then(Commands.argument("stufe", IntegerArgumentType.integer(0, 4))
                        .executes(ctx -> {                                  // TP14 (0.70): Lavarisse ansehen
                            int stage = IntegerArgumentType.getInteger(ctx, "stufe");
                            Site s = nearestMonastery(ctx, sites);
                            if (s == null) return 0;
                            if (!s.hasBehemoth() || !s.behemothWound(stage)) return fail(ctx, "Behemoth ist nicht da (besiegt oder Kloster nicht geladen).");
                            return reply(ctx, s.michaelFighting()
                                    ? "Behemoth: HP auf Riss-Stufe " + stage + " gesetzt."
                                    : "Behemoth auf dem Sockel zeigt Riss-Stufe " + stage + " (bleibt bis zum Kampf bzw. /fr behemoth wunde 0).");
                        })))
                .then(Commands.literal("posen").executes(ctx -> {
                    Site s = nearestMonastery(ctx, sites);
                    if (s == null) return 0;
                    if (!s.hasBehemoth() || !s.behemothPose(-1)) return fail(ctx, "Behemoth steht nicht auf dem Sockel (Kampf läuft, besiegt oder Kloster nicht geladen).");
                    return reply(ctx, "Behemoth zeigt alle Haltungen nacheinander (alle 2 s). Beenden: /fr behemoth pose wacht");
                }))
                .then(Commands.literal("pose").then(Commands.argument("name", StringArgumentType.word())
                        .suggests((ctx, b) -> {
                            for (String n : de.patrick.forgottenruins.boss.BehemothFigure.POSE_NAMES) if (n.startsWith(b.getRemainingLowerCase())) b.suggest(n);
                            return b.buildFuture();
                        })
                        .executes(ctx -> {
                            String name = StringArgumentType.getString(ctx, "name");
                            int pose = de.patrick.forgottenruins.boss.BehemothFigure.poseByName(name);
                            if (pose < 0) return fail(ctx, "Unbekannte Haltung. Erlaubt: "
                                    + String.join(", ", de.patrick.forgottenruins.boss.BehemothFigure.POSE_NAMES));
                            Site s = nearestMonastery(ctx, sites);
                            if (s == null) return 0;
                            if (!s.hasBehemoth() || !s.behemothPose(pose)) return fail(ctx, "Behemoth steht nicht auf dem Sockel (Kampf läuft, besiegt oder Kloster nicht geladen).");
                            return reply(ctx, "Behemoth: " + name);
                        }))));
        // Paket 2D (0.62): Testfigur fuer Ophaniels Gestalten – /fr ophaniel mensch|loewe | pose <name> | posen | weg
        root.then(Commands.literal("ophaniel")
                .executes(ctx -> reply(ctx, "Ophaniel: /fr ophaniel mensch | loewe | pose <name> | posen | weg. "
                        + "Im Kampf: /fr boss phase 1 (Mensch), 2 (Löwe), 3 (Engel mit vier Ringen)."))
                .then(Commands.literal("mensch").executes(ctx -> ophanielFigure(ctx, servants, de.patrick.forgottenruins.boss.OphanielForm.Shape.MENSCH)))
                .then(Commands.literal("loewe").executes(ctx -> ophanielFigure(ctx, servants, de.patrick.forgottenruins.boss.OphanielForm.Shape.LOEWE)))
                .then(Commands.literal("weg").executes(ctx -> {
                    de.patrick.forgottenruins.boss.OphanielTest.remove();
                    return reply(ctx, "Ophaniel-Testfigur entfernt.");
                }))
                .then(Commands.literal("posen").executes(ctx -> {
                    var t = de.patrick.forgottenruins.boss.OphanielTest.current();
                    if (t == null) return fail(ctx, "Keine Testfigur. Zuerst /fr ophaniel mensch oder /fr ophaniel loewe.");
                    t.cycleAll();
                    return reply(ctx, "Alle " + t.shape().poses.size() + " Haltungen nacheinander (je 2 s), Name in der Aktionsleiste.");
                }))
                .then(Commands.literal("pose").then(Commands.argument("name", StringArgumentType.word())
                        .suggests((ctx, b) -> {
                            var t = de.patrick.forgottenruins.boss.OphanielTest.current();
                            java.util.List<String> names = new java.util.ArrayList<>();
                            if (t != null) names.addAll(t.shape().poses);
                            else for (var sh : de.patrick.forgottenruins.boss.OphanielForm.Shape.values()) names.addAll(sh.poses);
                            for (String n : new java.util.LinkedHashSet<>(names)) if (n.startsWith(b.getRemainingLowerCase())) b.suggest(n);
                            return b.buildFuture();
                        })
                        .executes(ctx -> {
                            String name = StringArgumentType.getString(ctx, "name");
                            var t = de.patrick.forgottenruins.boss.OphanielTest.current();
                            if (t == null) return fail(ctx, "Keine Testfigur. Zuerst /fr ophaniel mensch oder /fr ophaniel loewe.");
                            if (!t.pose(name)) return fail(ctx, "Unbekannte Haltung. Erlaubt: " + String.join(", ", t.shape().poses));
                            return reply(ctx, "Ophaniel: " + name);
                        }))));
        // SH11 (0.51): Testfigur Satans – Haltungen und Bewegungsablaeufe ohne Kampf ansehen
        // /fr satan figur | thron | pose <name> | posen | ablauf <name> | weg
        root.then(Commands.literal("satan")
                .executes(ctx -> reply(ctx, "Satan: /fr satan testkampf | figur | thron | pose <name> | posen | ablauf <name> | weg. "
                        + "Abläufe: " + String.join(", ", de.patrick.forgottenruins.boss.SatanTest.SEQUENCES.keySet())))
                .then(Commands.literal("figur").executes(ctx -> {
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                    Location eye = p.getLocation();
                    org.bukkit.util.Vector dir = eye.getDirection().setY(0);
                    if (dir.lengthSquared() < 1e-6) dir = new org.bukkit.util.Vector(0, 0, 1);
                    dir.normalize();
                    Location feet = eye.clone().add(dir.clone().multiply(7));
                    feet.setY(p.getWorld().getHighestBlockYAt(feet.getBlockX(), feet.getBlockZ(),
                            org.bukkit.HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1);
                    if (Math.abs(feet.getY() - eye.getY()) > 6) feet.setY(eye.getY());
                    Location look = feet.clone().setDirection(eye.toVector().subtract(feet.toVector()).setY(0));
                    var t = de.patrick.forgottenruins.boss.SatanTest.spawn(servants.models(), BalanceFile.d("bosses.satan.model-scale", 1.0),
                            servants.itemFlip(), feet, look.getYaw(), "bereit", p);
                    if (t == null) return fail(ctx, "Modell satan (SH11) fehlt in statues.json.");
                    return reply(ctx, "Satan steht 7 Blöcke vor dir. Weiter: /fr satan pose <name> | posen | ablauf <name> | weg");
                }))
                .then(Commands.literal("thron").executes(ctx -> {
                    Location feet = cathedrals.throneFeet();
                    if (feet == null) return fail(ctx, "Das Kolosseum in der Hölle steht noch nicht (/fr dim hell).");
                    Player p = ctx.getSource().getExecutor() instanceof Player pl ? pl : null;
                    var t = de.patrick.forgottenruins.boss.SatanTest.spawn(servants.models(), BalanceFile.d("bosses.satan.model-scale", 1.0),
                            servants.itemFlip(), feet, 0f, "sitzen", p);
                    if (t == null) return fail(ctx, "Modell satan (SH11) fehlt in statues.json.");
                    return reply(ctx, "Satan sitzt auf dem Thron (" + feet.getBlockX() + ", " + feet.getBlockY() + ", " + feet.getBlockZ()
                            + "). Hinweg: /fr cathedral hell arena. Weiter: /fr satan ablauf wurf");
                }))
                .then(Commands.literal("testkampf").executes(ctx -> {
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                    DimensionKind k = DimensionKind.HELL;
                    if (!dims.enabled() || dims.world(k) == null) return fail(ctx, "Die Hölle ist nicht geladen.");
                    Location throne = cathedrals.throneFeet();
                    Location center = cathedrals.arenaCenter(k);
                    if (throne == null || center == null) return fail(ctx, "Das Kolosseum steht noch nicht (/fr cathedral hell rebuild).");
                    if (cathedrals.building(k)) return fail(ctx, "Das Kolosseum wird noch gebaut, noch " + cathedrals.remaining(k) + " Blöcke.");
                    BossFight f = bosses.fight(k);
                    if (f.state() != BossFight.State.IDLE && f.state() != BossFight.State.WON) f.fail(false);
                    testers.set(p, true);
                    if (p.getGameMode() != org.bukkit.GameMode.SURVIVAL && p.getGameMode() != org.bukkit.GameMode.ADVENTURE) {
                        p.setGameMode(org.bukkit.GameMode.SURVIVAL);
                    }
                    double floor = center.getY();
                    // erst die Figur (dann startet der normale Kampf nicht), dann den Spieler suedlich vom Lavaloch absetzen
                    if (!de.patrick.forgottenruins.boss.SatanShow.start(servants.models(), BalanceFile.d("bosses.satan.model-scale", 1.0),
                            servants.itemFlip(), p, throne, floor)) return fail(ctx, "Modell satan (SH11) fehlt in statues.json.");
                    p.teleportAsync(new Location(throne.getWorld(), 0.5, floor, 16.5, 180f, -12f));
                    return reply(ctx, "Testkampf (Vorführung): Testmodus an. Satan wirft dreimal TNT, springt in die Arena und zeigt "
                            + "jeden Angriff zweimal. Der Name steht in der Aktionsleiste. Abbrechen: /fr satan weg");
                }))
                .then(Commands.literal("weg").executes(ctx -> {
                    de.patrick.forgottenruins.boss.SatanShow.stop();
                    de.patrick.forgottenruins.boss.SatanTest.remove();
                    return reply(ctx, "Satan-Testfigur entfernt.");
                }))
                .then(Commands.literal("posen").executes(ctx -> {
                    var t = de.patrick.forgottenruins.boss.SatanTest.current();
                    if (t == null) return fail(ctx, "Keine Testfigur. Zuerst /fr satan figur oder /fr satan thron.");
                    t.cycleAll();
                    return reply(ctx, "Alle " + de.patrick.forgottenruins.boss.SatanFigure.POSE_NAMES.size()
                            + " Haltungen nacheinander (je 2 s), Name in der Aktionsleiste.");
                }))
                .then(Commands.literal("pose").then(Commands.argument("name", StringArgumentType.word())
                        .suggests((ctx, b) -> {
                            for (String n : de.patrick.forgottenruins.boss.SatanFigure.POSE_NAMES) if (n.startsWith(b.getRemainingLowerCase())) b.suggest(n);
                            return b.buildFuture();
                        })
                        .executes(ctx -> {
                            String name = StringArgumentType.getString(ctx, "name");
                            var t = de.patrick.forgottenruins.boss.SatanTest.current();
                            if (t == null) return fail(ctx, "Keine Testfigur. Zuerst /fr satan figur oder /fr satan thron.");
                            if (!t.pose(name)) return fail(ctx, "Unbekannte Haltung. Erlaubt: "
                                    + String.join(", ", de.patrick.forgottenruins.boss.SatanFigure.POSE_NAMES));
                            return reply(ctx, "Satan: " + name);
                        })))
                .then(Commands.literal("ablauf").then(Commands.argument("name", StringArgumentType.word())
                        .suggests((ctx, b) -> {
                            for (String n : de.patrick.forgottenruins.boss.SatanTest.SEQUENCES.keySet()) if (n.startsWith(b.getRemainingLowerCase())) b.suggest(n);
                            return b.buildFuture();
                        })
                        .executes(ctx -> {
                            String name = StringArgumentType.getString(ctx, "name");
                            var t = de.patrick.forgottenruins.boss.SatanTest.current();
                            if (t == null) return fail(ctx, "Keine Testfigur. Zuerst /fr satan figur oder /fr satan thron.");
                            if (!t.sequence(name)) return fail(ctx, "Unbekannter Ablauf. Erlaubt: "
                                    + String.join(", ", de.patrick.forgottenruins.boss.SatanTest.SEQUENCES.keySet()));
                            return reply(ctx, "Satan: Ablauf " + name);
                        }))));
        root.then(Commands.literal("site")
                .executes(ctx -> {
                    Site s = nearestSite(ctx, sites);
                    return s == null ? 0 : reply(ctx, s.describe());
                })
                .then(Commands.literal("refill").executes(ctx -> {
                    Site s = nearestSite(ctx, sites);
                    if (s == null) return 0;
                    s.refill(s.world());
                    return reply(ctx, "Truhen neu befüllt, Kerzen an.");
                }))
                // 0.23: selbst gesetztes Kloster (/place template ... ~ ~-32 ~) als Ort uebernehmen: Statuen, Countdown, Truhen
                .then(Commands.literal("adopt").executes(ctx -> {
                    Object r = sites.adoptPlaced(de.patrick.forgottenruins.site.SiteType.MONASTERY, ctx.getSource().getLocation(), -32);
                    if (r instanceof String why) return fail(ctx, why);
                    return reply(ctx, "Kloster übernommen: Die 5 Statuen erscheinen in ein paar Sekunden auf ihren Sockeln, Truhen sind befüllt. "
                            + "Infos: /fr site, Labyrinth: /fr site maze");
                }))
                // KO3: Plan des Labyrinths im naechsten Kloster (zum Testen; T = Truhe, S = Statue, E/A = Ein-/Ausgang)
                .then(Commands.literal("maze").executes(ctx -> {
                    Site s = nearestSite(ctx, sites);
                    if (s == null) return 0;
                    Component plan = s.mazePlan();
                    if (plan == null) return fail(ctx, "Der nächste Ort ist kein Kloster (oder sein Labyrinth ist noch nicht gebaut).");
                    ctx.getSource().getSender().sendMessage(plan);
                    return 1;
                }).then(Commands.literal("neu").executes(ctx -> {        // 0.22.5: Labyrinth neu wuerfeln (Test)
                    Site s = nearestSite(ctx, sites);
                    if (s == null) return 0;
                    if (s.type != de.patrick.forgottenruins.site.SiteType.MONASTERY || s.layout().maze == null)
                        return fail(ctx, "Der nächste Ort ist kein Kloster.");
                    if (s.data.state == SiteData.State.HUNTING || s.data.state == SiteData.State.COUNTDOWN)
                        return fail(ctx, "Erst wenn das Kloster ruht (keine Jagd, kein Countdown).");
                    long seed = s.remaze(s.world(), java.util.concurrent.ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE));
                    return reply(ctx, "Neues Labyrinth gebaut (Startwert " + seed + "). Plan: /fr site maze");
                })))
                .then(Commands.literal("skip").executes(ctx -> {
                    Site s = nearestSite(ctx, sites);
                    if (s == null) return 0;
                    if (s.data.state != SiteData.State.COUNTDOWN) return fail(ctx, "Kein Countdown aktiv.");
                    s.data.countdown = Math.min(s.data.countdown, 60);
                    return reply(ctx, "Countdown auf 3 Sekunden gesetzt.");
                }))
                .then(Commands.literal("respawn").executes(ctx -> {
                    Site s = nearestSite(ctx, sites);
                    if (s == null) return 0;
                    for (SiteData.SocketData sd : s.data.sockets) sd.respawnAt = 0;
                    for (SiteData.SocketData sd : s.data.smalls) sd.respawnAt = 0;
                    s.data.redeemed = false;
                    return reply(ctx, "Getötete Statuen kommen sofort zurück (Altar nicht mehr erlöst).");
                }))
                .then(Commands.literal("decor").executes(ctx -> {
                    Site s = nearestSite(ctx, sites);
                    if (s == null) return 0;
                    s.redoDecor();
                    return reply(ctx, "Altäre, Seiteneingang, Kloster-Bäume und Schnee werden neu gesetzt (nur in freie Stellen).");
                }))
                .then(Commands.literal("day").executes(ctx -> {
                    Site s = nearestSite(ctx, sites);
                    if (s == null) return 0;
                    s.data.lastRefill -= Site.DAY;
                    for (SiteData.SocketData sd : s.data.sockets) if (sd.respawnAt > 0) sd.respawnAt -= Site.DAY;
                    for (SiteData.SocketData sd : s.data.smalls) if (sd.respawnAt > 0) sd.respawnAt -= Site.DAY;
                    return reply(ctx, "Einen Tag vorgespult: Nachfüllen und Respawn sind jetzt fällig (sofern kein Bett steht).");
                })));

        // /fr plan [church|graveyard|shrine|monastery]  – Plaene der Weltgenerierung ansehen bzw. hier einen Ort bauen lassen
        LiteralArgumentBuilder<CommandSourceStack> plan = Commands.literal("plan").executes(ctx -> {
            org.bukkit.Location at = ctx.getSource().getLocation();
            de.patrick.forgottenruins.site.WorldgenSites wg = sites.worldgenFor(at.getWorld());
            if (wg != null && wg.realm() == de.patrick.forgottenruins.site.Realm.OVERWORLD) {   // 0.35: Plaene der Weltgenerierung
                CommandSender sender = ctx.getSource().getSender();
                sender.sendMessage(Component.text(wg.summary(), NamedTextColor.GRAY));
                java.util.List<Component> lines = wg.planLines(at.getX(), at.getZ(), 1500);
                if (lines.isEmpty()) return fail(ctx, "Keine Orte im Umkreis von 1500 Blöcken geplant.");
                for (Component c : lines.subList(0, Math.min(12, lines.size()))) sender.sendMessage(c);
                return OK;
            }
            return fail(ctx, "Orte entstehen nur in der Oberwelt und im Nether. Im Nether: /fr nether plan");
        });
        for (SiteType t : SiteType.values()) {
            plan.then(Commands.literal(t.id()).executes(ctx -> {
                de.patrick.forgottenruins.site.WorldgenSites wg = sites.worldgenFor(ctx.getSource().getLocation().getWorld());
                if (wg != null && wg.realm() == de.patrick.forgottenruins.site.Realm.OVERWORLD) {
                    return reply(ctx, wg.planHere(t, ctx.getSource().getLocation()));
                }
                if (wg != null) return fail(ctx, "Im Nether: /fr nether plan " + t.id());
                return fail(ctx, "Orte entstehen nur in der Oberwelt und im Nether.");
            }));
        }
        root.then(plan);

        // 0.35: /fr tp <typ>  – direkt vor den naechsten Ort in der Oberwelt (auch aus dem Nether)
        LiteralArgumentBuilder<CommandSourceStack> owTp = Commands.literal("tp");
        for (SiteType t : SiteType.values()) {
            owTp.then(Commands.literal(t.id()).executes(ctx -> {
                if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                if (sites.overworld() == null) return fail(ctx, "Oberwelt-Orte über die Weltgenerierung sind aus (config.yml: structures.overworld-worldgen).");
                String err = sites.overworld().teleport(p, t);
                return err == null ? OK : fail(ctx, err);
            }));
        }
        root.then(owTp);

        // /fr locate <church|graveyard|shrine|monastery>  – wie /locate structure, aber ohne Chunk-Suche (0.12.0-d)
        LiteralArgumentBuilder<CommandSourceStack> locate = Commands.literal("locate");
        for (SiteType t : SiteType.values()) {
            locate.then(Commands.literal(t.id()).executes(ctx -> {
                if (sites.locator() == null) return fail(ctx, "Ortssuche nicht gestartet.");
                // im Nether mit Hoehe aus den Plaenen der Weltgenerierung (wie /fr nether locate)
                if (t.netherStructure != null && ctx.getSource().getExecutor() instanceof Player p
                        && de.patrick.forgottenruins.site.Realm.of(p.getWorld()) == de.patrick.forgottenruins.site.Realm.NETHER) {
                    if (sites.nether() == null) return fail(ctx, "Nether-Orte sind aus (config.yml: structures.nether-worldgen).");
                    p.sendMessage(sites.nether().locate(t, p.getX(), p.getZ()));
                    return OK;
                }
                ctx.getSource().getSender().sendMessage(sites.locator().locateMessage(ctx.getSource().getLocation(), t,
                        t.structure.asString(), de.patrick.forgottenruins.site.SiteLocator.LOCATE_RADIUS));
                return 1;
            }));
        }
        root.then(locate);

        // 0.30.1: /fr nether ...  – eigene Befehle fuer die Nether-Orte, immer mit Hoehe (y)
        root.then(netherCommands(sites));

        // /fr sites
        root.then(Commands.literal("sites").executes(ctx -> {
            StringBuilder sb = new StringBuilder("Bekannte Orte: " + sites.sites().size() + ", noch nicht geprüft: " + sites.pendingCount());
            for (Site s : sites.sites()) {
                var h = s.heart();
                sb.append("\n- ").append(s.type.name().toLowerCase()).append(" ").append(h.getX()).append(" ").append(h.getY())
                        .append(" ").append(h.getZ()).append(" (").append(s.realm().displayName()).append(") ").append(s.data.state);
            }
            return reply(ctx, sb.toString());
        }));

        // /fr give <decay|sword|axe|bell> [anzahl] | /fr give trophy <engel|teufel> [variante] [verwahrlost]
        LiteralArgumentBuilder<CommandSourceStack> give = Commands.literal("give");
        for (String[] g : new String[][] {{"decay", "DECAY_POTION"}, {"sword", "ANGEL_SWORD"}, {"axe", "DEVIL_AXE"}, {"bell", "HOLY_BELL"}}) {
            CustomItems.Type type = CustomItems.Type.valueOf(g[1]);
            give.then(Commands.literal(g[0])
                    .executes(ctx -> give(ctx, items.create(type), 1))
                    .then(Commands.argument("anzahl", IntegerArgumentType.integer(1, 64))
                            .executes(ctx -> give(ctx, items.create(type), IntegerArgumentType.getInteger(ctx, "anzahl")))));
        }
        give.then(Commands.literal("trophy")
                .then(Commands.argument("figur", StringArgumentType.word())
                        .suggests((ctx, b) -> {
                            for (StatueKind k : StatueKind.values()) b.suggest(k.id());
                            return b.buildFuture();
                        })
                        .executes(ctx -> giveTrophy(ctx, items, statues, 0, false))
                        .then(Commands.argument("variante", IntegerArgumentType.integer(0, Figures.MAX_VARIANTS - 1))
                                .executes(ctx -> giveTrophy(ctx, items, statues, IntegerArgumentType.getInteger(ctx, "variante"), false))
                                .then(Commands.argument("verwahrlost", BoolArgumentType.bool())
                                        .executes(ctx -> giveTrophy(ctx, items, statues, IntegerArgumentType.getInteger(ctx, "variante"),
                                                BoolArgumentType.getBool(ctx, "verwahrlost")))))));
        // MB3 (0.27): Statue des Michael (Trophaee Engel v10)
        give.then(Commands.literal("michael").executes(ctx -> {
            if (!statues.models().hasMiniBossStatue(StatueKind.ENGEL)) return fail(ctx, "Modell michael fehlt in statues.json.");
            return give(ctx, items.trophy(StatueKind.ENGEL, Figures.MINI_BOSS, false), 1);
        }));
        // MB5 (0.40): Statue des Behemoth (Trophaee Teufel v10)
        give.then(Commands.literal("behemoth").executes(ctx -> {
            if (!statues.models().hasMiniBossStatue(StatueKind.TEUFEL)) return fail(ctx, "Modell behemoth fehlt in statues.json.");
            return give(ctx, items.trophy(StatueKind.TEUFEL, Figures.MINI_BOSS, false), 1);
        }));
        give.then(Commands.literal("map")
                .then(Commands.literal("church").executes(ctx -> giveMap(ctx, sites, SiteType.CHURCH, "item.forgotten_ruins.chapel_map")))
                .then(Commands.literal("shrine").executes(ctx -> giveMap(ctx, sites, SiteType.SHRINE, "item.forgotten_ruins.shrine_map")))
                .then(Commands.literal("graveyard").executes(ctx -> giveMap(ctx, sites, SiteType.GRAVEYARD, "item.forgotten_ruins.graveyard_map")))
                .then(Commands.literal("monastery").executes(ctx -> giveMap(ctx, sites, SiteType.MONASTERY, "item.forgotten_ruins.monastery_map")))
                .then(Commands.literal("heaven").executes(ctx -> giveGateMap(ctx, gates, DimensionKind.HEAVEN)))
                .then(Commands.literal("hell").executes(ctx -> giveGateMap(ctx, gates, DimensionKind.HELL))));
        // /fr give totemset <engel|teufel>  – alle Statuen einer Seite (v0–v5 und der Mini-Boss, zusammen oeffnen sie das Tor)
        give.then(Commands.literal("totemset")
                .then(Commands.argument("figur", StringArgumentType.word())
                        .suggests((ctx, b) -> {
                            for (StatueKind k : StatueKind.values()) b.suggest(k.id());
                            return b.buildFuture();
                        })
                        .executes(ctx -> {
                            StatueKind kind;
                            try {
                                kind = StatueKind.byId(StringArgumentType.getString(ctx, "figur"));
                            } catch (IllegalArgumentException e) {
                                return fail(ctx, "Unbekannte Figur. Erlaubt: engel, teufel");
                            }
                            for (int v = 0; v < statues.models().variantCount(kind); v++) give(ctx, items.trophy(kind, v, false), 1);   // 0.27: alle Figuren
                            // 0.28 (TO2): fuer die Tore gehoert der Mini-Boss dazu (7 Sockel)
                            if (Figures.exists(kind, Figures.MINI_BOSS, statues.models())) give(ctx, items.trophy(kind, Figures.MINI_BOSS, false), 1);
                            return OK;
                        })));
        // 0.52.1: /fr give equipment – volle Testausruestung (Netherit, bestmoeglich verzaubert, Schild und Bogen mit eigenen Verzauberungen)
        give.then(Commands.literal("equipment").executes(FrCommand::giveEquipment));
        give.then(Commands.literal("book")
                .then(Commands.literal("gabriel").executes(ctx -> giveBook(ctx, sites,
                        de.patrick.forgottenruins.item.HolyEnchantments.GABRIEL)))
                .then(Commands.literal("beelzebub").executes(ctx -> giveBook(ctx, sites,
                        de.patrick.forgottenruins.item.HolyEnchantments.BEELZEBUB))));
        // /fr give reward <name>  – Belohnung aus Phase 6.7. Es gibt sie nur einmal: ein bisheriges Exemplar zerfaellt.
        give.then(Commands.literal("reward")
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests((ctx, b) -> {
                            for (de.patrick.forgottenruins.reward.RewardType t : de.patrick.forgottenruins.reward.RewardType.values()) b.suggest(t.id());
                            return b.buildFuture();
                        })
                        .executes(ctx -> {
                            if (rewards == null) return fail(ctx, "Belohnungen sind nicht gestartet.");
                            var t = rewardType(ctx);
                            if (t == null) return 0;
                            give(ctx, rewards.reissue(t), 1);
                            return reply(ctx, t.displayName() + " neu ausgegeben. Ein bisheriges Exemplar zerfällt, sobald es auftaucht.");
                        })));
        // 0.94: /fr give all – alle Items ausser Codex-Seiten, sortiert in zwei Shulkerkisten, Codex direkt ins Inventar
        give.then(Commands.literal("all").executes(ctx -> giveAll(ctx, items, statues, sites, rewards, codex)));
        root.then(give);

        // /fr codex [info|give|reset|view <spieler>]  – Codex (Phase 6.1)
        root.then(Commands.literal("codex")
                .executes(ctx -> {
                    if (codex == null) return fail(ctx, "Codex ist nicht gestartet.");
                    List<String> lines = codex.overview();
                    return reply(ctx, "Codex (" + codex.store().size() + " Spieler gespeichert):"
                            + (lines.isEmpty() ? "\n  niemand online" : "\n  " + String.join("\n  ", lines)));
                })
                .then(Commands.literal("info").then(Commands.argument("spieler", ArgumentTypes.player()).executes(ctx -> {
                    if (codex == null) return fail(ctx, "Codex ist nicht gestartet.");
                    Player t = codexTarget(ctx);
                    return reply(ctx, t.getName() + ": " + codex.describe(t.getUniqueId()));
                })))
                .then(Commands.literal("give").then(Commands.argument("spieler", ArgumentTypes.player()).executes(ctx -> {
                    if (codex == null) return fail(ctx, "Codex ist nicht gestartet.");
                    Player t = codexTarget(ctx);
                    codex.giveNew(t, false);
                    return reply(ctx, t.getName() + " hat einen neuen Codex (Seiten bleiben). Das alte Buch zerfällt, sobald es auftaucht.");
                })))
                .then(Commands.literal("reset").then(Commands.argument("spieler", ArgumentTypes.player()).executes(ctx -> {
                    if (codex == null) return fail(ctx, "Codex ist nicht gestartet.");
                    Player t = codexTarget(ctx);
                    codex.reset(t);
                    return reply(ctx, "Codex von " + t.getName() + " geleert und neu ausgegeben.");
                })))
                .then(Commands.literal("add").then(Commands.argument("spieler", ArgumentTypes.player())
                        .then(Commands.argument("seite", StringArgumentType.word())
                                .suggests((ctx, b) -> {
                                    b.suggest("all");
                                    for (int i = 1; i <= de.patrick.forgottenruins.codex.CodexPages.CHAPTERS.size(); i++) b.suggest("kapitel" + i);
                                    for (var pg : de.patrick.forgottenruins.codex.CodexPages.ALL) b.suggest(pg.id());
                                    return b.buildFuture();
                                })
                                .executes(ctx -> {
                                    if (codex == null) return fail(ctx, "Codex ist nicht gestartet.");
                                    Player t = codexTarget(ctx);
                                    int n = codex.addForTest(t, StringArgumentType.getString(ctx, "seite"));
                                    if (n < 0) return fail(ctx, "Unbekannte Seite. Möglich: all, kapitel1–7 oder eine Seiten-Id.");
                                    return reply(ctx, n + " Seite(n) in den Codex von " + t.getName() + " eingetragen ("
                                            + codex.describe(t.getUniqueId()) + ").");
                                }))))
                // 0.44 (CO2): Seite als Item, Scriptorium neu belegen
                .then(Commands.literal("page").then(Commands.argument("seite", StringArgumentType.word())
                        .suggests((ctx, b) -> {
                            for (var pg : de.patrick.forgottenruins.codex.CodexPages.ALL) b.suggest(pg.id());
                            return b.buildFuture();
                        })
                        .executes(ctx -> {
                            if (codex == null || codex.pages() == null) return fail(ctx, "Codex ist nicht gestartet.");
                            if (!(ctx.getSource().getExecutor() instanceof Player me)) return fail(ctx, "Nur für Spieler.");
                            var pg = de.patrick.forgottenruins.codex.CodexPages.byId(StringArgumentType.getString(ctx, "seite"));
                            if (pg == null) return fail(ctx, "Unbekannte Seite.");
                            me.getInventory().addItem(codex.pages().create(pg));
                            return reply(ctx, "Codex-Seite „" + pg.id() + "“ gegeben (Rechtsklick trägt sie ein).");
                        })))
                .then(Commands.literal("scriptorium").executes(ctx -> {
                    if (codex == null || codex.loot() == null) return fail(ctx, "Codex ist nicht gestartet.");
                    if (!(ctx.getSource().getExecutor() instanceof Player me)) return fail(ctx, "Nur für Spieler.");
                    de.patrick.forgottenruins.site.Site s = sites.nearest(me.getLocation(), de.patrick.forgottenruins.site.SiteType.MONASTERY, 256);
                    if (s == null) return fail(ctx, "Kein Kloster im Umkreis von 256 Blöcken.");
                    int n = codex.loot().stock(s);
                    return reply(ctx, "Scriptorium neu belegt: " + n + " Seite(n) auf den Pulten (" + s.lecterns(s.world()).size() + " Pulte).");
                }))
                // 0.44 (CO3): Aufgaben ansehen bzw. zuruecksetzen
                .then(Commands.literal("tasks").then(Commands.argument("spieler", ArgumentTypes.player())
                        .executes(ctx -> {
                            if (codex == null) return fail(ctx, "Codex ist nicht gestartet.");
                            Player t = codexTarget(ctx);
                            List<String> lines = codex.taskReport(t);
                            if (lines.isEmpty()) return fail(ctx, t.getName() + " hat noch keinen Codex.");
                            return reply(ctx, "Aufgaben von " + t.getName() + ":\n  " + String.join("\n  ", lines));
                        })
                        .then(Commands.literal("reset").executes(ctx -> {
                            if (codex == null) return fail(ctx, "Codex ist nicht gestartet.");
                            Player t = codexTarget(ctx);
                            codex.resetTasks(t);
                            return reply(ctx, "Aufgaben und Ruinen-Erfolge von " + t.getName() + " zurückgesetzt.");
                        }))))
                // 0.45 (CO5, Prototyp): Bildseiten ansehen und Stil umschalten
                .then(Commands.literal("bilder")
                        .executes(ctx -> codexImagePreview(ctx, codex, null))
                        .then(Commands.argument("stil", StringArgumentType.word())
                                .suggests((ctx, b) -> {
                                    for (var st : de.patrick.forgottenruins.codex.CodexImages.Style.values()) b.suggest(st.id);
                                    return b.buildFuture();
                                })
                                .executes(ctx -> codexImagePreview(ctx, codex, StringArgumentType.getString(ctx, "stil")))))
                .then(Commands.literal("bildstil")
                        .executes(ctx -> {
                            if (codex == null || codex.book().images() == null) return fail(ctx, "Codex ist nicht gestartet.");
                            var im = codex.book().images();
                            return reply(ctx, "Bildstil im Codex: " + im.style().id
                                    + (im.override() != null ? " (per Befehl, bis zum Neustart)" : " (aus balance.yml)"));
                        })
                        .then(Commands.argument("stil", StringArgumentType.word())
                                .suggests((ctx, b) -> {
                                    for (var st : de.patrick.forgottenruins.codex.CodexImages.Style.values()) b.suggest(st.id);
                                    b.suggest("config");
                                    return b.buildFuture();
                                })
                                .executes(ctx -> {
                                    if (codex == null || codex.book().images() == null) return fail(ctx, "Codex ist nicht gestartet.");
                                    String v = StringArgumentType.getString(ctx, "stil");
                                    var im = codex.book().images();
                                    if (v.equalsIgnoreCase("config")) {
                                        im.setOverride(null);
                                        return reply(ctx, "Bildstil wieder aus balance.yml: " + im.style().id);
                                    }
                                    var st = de.patrick.forgottenruins.codex.CodexImages.Style.parse(v);
                                    if (st == null) return fail(ctx, "Unbekannter Stil. Möglich: tinte, holzschnitt, pixel, config.");
                                    im.setOverride(st);
                                    return reply(ctx, "Bildstil im Codex jetzt " + st.id + " (bis zum Neustart; dauerhaft in balance.yml: codex.images.style).");
                                })))
                .then(Commands.literal("view").then(Commands.argument("spieler", ArgumentTypes.player()).executes(ctx -> {
                    if (codex == null) return fail(ctx, "Codex ist nicht gestartet.");
                    if (!(ctx.getSource().getExecutor() instanceof Player me)) return fail(ctx, "Nur für Spieler.");
                    Player t = codexTarget(ctx);
                    if (!codex.openFor(me, t.getUniqueId())) return fail(ctx, t.getName() + " hat noch keinen Codex.");
                    return OK;
                }))));

        // /fr gemaelde <name>  – Wandgemaelde als Portal-Hinweis zum Aufhaengen (GE1/GE2, Prototyp 0.45)
        root.then(Commands.literal("gemaelde").then(Commands.argument("name", StringArgumentType.word())
                .suggests((ctx, b) -> {
                    for (String n : de.patrick.forgottenruins.codex.Paintings.NAMES) b.suggest(n);
                    return b.buildFuture();
                })
                .executes(ctx -> {
                    if (!(ctx.getSource().getExecutor() instanceof Player me)) return fail(ctx, "Nur für Spieler.");
                    String n = StringArgumentType.getString(ctx, "name").toLowerCase(java.util.Locale.ROOT);
                    if (!de.patrick.forgottenruins.codex.Paintings.NAMES.contains(n)) return fail(ctx, "Unbekannt. Möglich: himmelstor, hoellentor.");
                    org.bukkit.inventory.ItemStack it = de.patrick.forgottenruins.codex.Paintings.item(n);
                    if (it == null) return fail(ctx, "Gemälde forgotten_ruins:" + n + " fehlt – Datapack aktiv? (neue Welt nötig?)");
                    me.getInventory().addItem(it);
                    return reply(ctx, "Gemälde „" + n + "“ gegeben (5 × 4 Blöcke, braucht so viel freie Wand).");
                })));

        // /fr reward [restore|revoke <name>]  – Stand der Belohnungen (Phase 6.7)
        root.then(Commands.literal("reward")
                .executes(ctx -> {
                    if (rewards == null) return fail(ctx, "Belohnungen sind nicht gestartet.");
                    StringBuilder sb = new StringBuilder("Belohnungen:");
                    for (de.patrick.forgottenruins.reward.RewardType t : de.patrick.forgottenruins.reward.RewardType.values()) {
                        sb.append("\n  ").append(t.id()).append(" – ").append(t.displayName()).append(": ").append(rewards.describe(t));
                    }
                    sb.append("\n  ").append(rewards.effectsSummary());
                    return reply(ctx, sb.toString());
                })
                .then(Commands.literal("restore")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((ctx, b) -> {
                                    for (de.patrick.forgottenruins.reward.RewardType t : de.patrick.forgottenruins.reward.RewardType.values()) b.suggest(t.id());
                                    return b.buildFuture();
                                })
                                .executes(ctx -> {
                                    if (rewards == null) return fail(ctx, "Belohnungen sind nicht gestartet.");
                                    var t = rewardType(ctx);
                                    if (t == null) return 0;
                                    rewards.restore(t);
                                    return reply(ctx, t.displayName() + ": neues Exemplar liegt in der Belohnungstruhe ("
                                            + t.side().displayName() + "). Das alte zerfällt, sobald es auftaucht.");
                                })))
                .then(Commands.literal("revoke")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .suggests((ctx, b) -> {
                                    b.suggest("all");
                                    for (de.patrick.forgottenruins.reward.RewardType t : de.patrick.forgottenruins.reward.RewardType.values()) b.suggest(t.id());
                                    return b.buildFuture();
                                })
                                .executes(ctx -> {
                                    if (rewards == null) return fail(ctx, "Belohnungen sind nicht gestartet.");
                                    if (StringArgumentType.getString(ctx, "name").equalsIgnoreCase("all")) {
                                        for (de.patrick.forgottenruins.reward.RewardType t : de.patrick.forgottenruins.reward.RewardType.values()) rewards.revoke(t);
                                        return reply(ctx, "Alle Belohnungen gelten wieder als nie vergeben. Vorhandene Exemplare zerfallen.");
                                    }
                                    var t = rewardType(ctx);
                                    if (t == null) return 0;
                                    rewards.revoke(t);
                                    return reply(ctx, t.displayName() + " gilt wieder als nie vergeben (kommt in die nächste Belohnungstruhe).");
                                }))));

        // /fr decay  – naechste Statue verwundbar machen (wie ein Treffer mit dem Zerfallstrank)
        root.then(Commands.literal("decay").executes(ctx -> {
            Statue s = nearest(ctx, statues);
            if (s == null) return 0;
            s.applyDecay(statues.balance().decayTicks);
            return reply(ctx, "Zerfall wirkt " + statues.balance().decayTicks / 20 + " s.");
        }));

        // /fr health <leben>  – Leben der naechsten Statue setzen (Wut unter 30 % = unter 24)
        root.then(Commands.literal("health")
                .then(Commands.argument("leben", IntegerArgumentType.integer(1, 10000))
                        .executes(ctx -> {
                            Statue s = nearest(ctx, statues);
                            if (s == null) return 0;
                            s.body().setHealth(Math.min(IntegerArgumentType.getInteger(ctx, "leben"), s.body().getHealth() + 1000));
                            return reply(ctx, "Leben: " + (int) s.body().getHealth());
                        })));

        // /fr ability  – Faehigkeit der naechsten Statue sofort ausloesen (Teufel: Skelette, Engel: Lichtball auf dich)
        root.then(Commands.literal("ability").executes(ctx -> {
            if (!(ctx.getSource().getExecutor() instanceof Player p)) return 0;
            Statue s = nearest(ctx, statues);
            if (s == null || statues.abilities() == null) return 0;
            statues.abilities().trigger(s, p);
            return reply(ctx, s.kind() == StatueKind.TEUFEL ? "Skelette gerufen." : "Lichtball abgeschossen.");
        }));

        // /fr cooldowns  – eigene Abklingzeiten (Glocke, Trophaee) zuruecksetzen
        root.then(Commands.literal("cooldowns").executes(ctx -> {
            if (!(ctx.getSource().getExecutor() instanceof Player p)) return 0;
            String before = itemListener.describe(p);
            itemListener.resetCooldowns(p);
            if (rewards != null) rewards.resetCooldowns(p);
            return reply(ctx, "Zurückgesetzt (vorher " + before + ").");
        }));

        // /fr graveyard <0-5>  – Friedhof vor dir aufbauen (Tor zu dir), als Ort anlegen; 0.48: 5 = Obstgarten
        root.then(Commands.literal("graveyard")
                .then(Commands.argument("variante", IntegerArgumentType.integer(0, 5)).executes(ctx -> {
                    if (!(ctx.getSource().getExecutor() instanceof Player p)) return 0;
                    Location l = p.getLocation();
                    int v = IntegerArgumentType.getInteger(ctx, "variante");
                    // Tor (Bauplan-Sueden) zum Spieler: Friedhof liegt in Blickrichtung, rot passend zur Blickrichtung
                    int rot = Math.floorMod(Math.round(l.getYaw() / 90f), 4);
                    int[][] dir = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};     // Blickrichtung zu rot 0..3 (Sueden, Westen, Norden, Osten)
                    int half = sites.layout(SiteType.GRAVEYARD).sizeX / 2;
                    int cx = l.getBlockX() + dir[rot][0] * (half + 3), cz = l.getBlockZ() + dir[rot][1] * (half + 3);
                    int gateRot = Math.floorMod(rot + 2, 4);                // Tor zeigt zurueck zum Spieler
                    boolean ok = sites.buildGraveyard(l.getWorld(), "graveyard_cmd_" + System.currentTimeMillis(),
                            cx - half, l.getBlockY() - 2, cz - half, gateRot, v);
                    return !ok ? fail(ctx, "Bauplan fehlt.") : reply(ctx, (v == SiteType.ORCHARD_VARIANT ? "Obstgarten" : "Friedhof " + v)
                            + " wird gebaut (Gelände, Bauplan, Bäume; "
                            + "dauert ein paar Sekunden). /fr site zeigt ihn danach.");
                })));

        // /fr info
        root.then(Commands.literal("info").executes(ctx -> {
            StringBuilder sb = new StringBuilder("Statuen geladen: " + statues.statues().size());
            for (Statue s : statues.statues()) {
                Location l = s.body().getLocation();
                Player t = s.target();
                sb.append(String.format(Locale.ROOT, "\n- %s%s%s Pose %d bei %d %d %d, Teile %d, Ziel %s, Leben %d%s",
                        s.isSmall() ? "klein " : "", s.isSmall() ? s.kind().id() + " v" + s.variant() : Figures.label(s.kind(), s.variant()),
                        s.weathered() ? " (verwahrlost)" : "", s.pose(),
                        l.getBlockX(), l.getBlockY(), l.getBlockZ(), s.displayCount(), t == null ? "-" : t.getName(),
                        (int) Math.ceil(s.body().getHealth()), s.isDecayed() ? ", Zerfall " + s.decayTicksLeft() / 20 + " s" : ""));
            }
            return reply(ctx, sb.toString());
        }));

        root.then(de.patrick.forgottenruins.lab.DamageLab.command());   // 0.84: Schadens-Labor
        return root.build();
    }

    private static int summon(CommandContext<CommandSourceStack> ctx, StatueManager statues, int variant, boolean weathered) {
        StatueKind kind;
        try {
            kind = StatueKind.byId(StringArgumentType.getString(ctx, "figur"));
        } catch (IllegalArgumentException e) {
            return fail(ctx, "Unbekannte Figur. Erlaubt: engel, teufel");
        }
        Location at = ctx.getSource().getLocation().clone();
        if (ctx.getSource().getExecutor() instanceof Player p) {
            // drei Bloecke vor den Spieler, mit Blick zu ihm
            at = p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(3));
            at.setYaw(p.getLocation().getYaw() + 180f);
            at.setPitch(0);
        }
        if (variant >= 0 && !Figures.exists(kind, variant, statues.models())) return noModel(ctx, kind, variant, statues.models().variantCount(kind));
        int v = variant < 0 ? ThreadLocalRandom.current().nextInt(statues.models().variantCount(kind)) : variant;
        Statue s = statues.summon(at, kind, v, weathered, true);
        return reply(ctx, Figures.label(kind, s.variant()) + (weathered ? " (verwahrlost)" : "")
                + " beschworen (Testmodus: jagt den naechsten Spieler im Ueberlebensmodus im Umkreis von 16 Bloecken).");
    }

    /** Pfade aus balance.yml zum Vervollstaendigen (hoechstens 100, passend zur Eingabe). */
    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggestPaths(
            BalanceFile balance, com.mojang.brigadier.suggestion.SuggestionsBuilder b) {
        String typed = b.getRemaining().toLowerCase(Locale.ROOT);
        int n = 0;
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (String p : balance.paths()) {
            if (!p.startsWith(typed)) continue;
            // erst bis zum naechsten Punkt vorschlagen, damit die Liste uebersichtlich bleibt
            int dot = p.indexOf('.', typed.length());
            String s = dot < 0 ? p : p.substring(0, dot + 1);
            if (!seen.add(s)) continue;
            b.suggest(s);
            if (++n >= 100) break;
        }
        return b.buildFuture();
    }

    /** G1: direkt in die Arena, Testmodus an, Kampf beginnt nach einer Sekunde. Ein Sieg zaehlt nicht. */
    private static int testBoss(CommandContext<CommandSourceStack> ctx, BossManager bosses, DimensionManager dims,
                                CathedralManager cathedrals, TestMode testers, DimensionKind k) {
        if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
        if (!dims.enabled() || dims.world(k) == null) return fail(ctx, k.displayName() + " ist nicht geladen.");
        Location arena = cathedrals.arenaCenter(k);
        if (arena == null) return fail(ctx, "Kathedrale in " + k.displayName() + " noch nicht gebaut (/fr cathedral " + k.id() + " rebuild).");
        BossFight f = bosses.fight(k);
        if (f.state() != BossFight.State.IDLE && f.state() != BossFight.State.WON) f.fail(false);
        testers.set(p, true);
        if (p.getGameMode() != org.bukkit.GameMode.SURVIVAL && p.getGameMode() != org.bukkit.GameMode.ADVENTURE) {
            p.setGameMode(org.bukkit.GameMode.SURVIVAL);
        }
        p.teleportAsync(arena.clone().add(0, 0, 6)).thenRun(() -> org.bukkit.Bukkit.getScheduler().runTaskLater(
                org.bukkit.Bukkit.getPluginManager().getPlugin("ForgottenRuins"), () -> {
                    BossFight fight = bosses.fight(k);
                    if (fight.state() != BossFight.State.IDLE && fight.state() != BossFight.State.WON) fight.fail(false);
                    fight.setTest(true);
                    fight.begin();
                }, 20L));
        return reply(ctx, "Testkampf gegen " + f.bossName() + ": Testmodus an, Kampf beginnt gleich. Ein Sieg zählt nicht, "
                + "eine Niederlage schließt kein Portal. Angriffe: /fr boss attack <name>, Phase: /fr boss phase <1-3>, Leben: /fr boss hp <n>.");
    }

    /**
     * 0.68: /fr test endkampf – von ueberall (auch aus der Oberwelt) ins Kolosseum, Testmodus an, Kampf zuruecksetzen,
     * Gitter zu, Satan steht sofort in der Arena (keine Wellen, keine Rede, kein Sprung). Ein Sieg zaehlt nicht.
     */
    private static int testFinal(CommandContext<CommandSourceStack> ctx, BossManager bosses, DimensionManager dims,
                                 CathedralManager cathedrals, TestMode testers) {
        if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
        DimensionKind k = DimensionKind.HELL;
        if (!dims.enabled() || dims.world(k) == null) return fail(ctx, "Die Hölle ist nicht geladen.");
        Location arena = cathedrals.arenaCenter(k);
        if (arena == null) return fail(ctx, "Kolosseum noch nicht gebaut (/fr cathedral hell rebuild).");
        BossFight f = bosses.fight(k);
        if (f.state() != BossFight.State.IDLE && f.state() != BossFight.State.WON) f.fail(false);
        testers.set(p, true);
        if (p.getGameMode() != org.bukkit.GameMode.SURVIVAL && p.getGameMode() != org.bukkit.GameMode.ADVENTURE) {
            p.setGameMode(org.bukkit.GameMode.SURVIVAL);
        }
        // seitlich vor Satans Landestelle (Sand oestlich davon), Blick nach Westen zu ihm
        Location spot = null;
        org.bukkit.World w = arena.getWorld();
        for (int dx = 0; dx <= 8 && spot == null; dx++) {
            for (int dz : new int[] {0, 1, -1, 2, -2}) {
                int x = 13 + dx, z = -15 + dz;
                org.bukkit.block.Block feet = w.getBlockAt(x, arena.getBlockY(), z);
                if (feet.isPassable() && feet.getRelative(0, 1, 0).isPassable() && !feet.getRelative(0, -1, 0).isPassable()) {
                    spot = feet.getLocation().add(0.5, 0, 0.5);
                    break;
                }
            }
        }
        if (spot == null) spot = new Location(w, 13.5, arena.getY(), -14.5);
        spot.setYaw(90f);
        spot.setPitch(-10f);
        p.teleportAsync(spot).thenRun(() -> org.bukkit.Bukkit.getScheduler().runTaskLater(
                org.bukkit.Bukkit.getPluginManager().getPlugin("ForgottenRuins"), () -> {
                    BossFight fight = bosses.fight(k);
                    fight.setTest(true);
                    fight.startFinal();
                }, 20L));
        return reply(ctx, "Endkampf-Test: Testmodus an, Satan steht gleich in der Arena. Ein Sieg zählt nicht. "
                + "Tod ansehen: /fr boss tod. Angriffe: /fr boss attack <name>. Arena wiederherstellen: /fr boss reparieren.");
    }

    /**
     * AR17–AR19 (0.64): Auftakt testen. Kampf zuruecksetzen, Testmodus an, Spieler ins Langhaus (hinter die Baenke, Blick
     * zum Altar); Ophaniel betet, bis man auf 5 Bloecke herankommt. Geht auch, wenn Ophaniel schon besiegt ist.
     */
    private static int testPrelude(CommandContext<CommandSourceStack> ctx, BossManager bosses, DimensionManager dims,
                                   CathedralManager cathedrals, TestMode testers) {
        if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
        DimensionKind k = DimensionKind.HEAVEN;
        if (!dims.enabled() || dims.world(k) == null) return fail(ctx, k.displayName() + " ist nicht geladen.");
        Location arena = cathedrals.arenaCenter(k);
        if (arena == null) return fail(ctx, "Kathedrale im Himmel noch nicht gebaut (/fr cathedral heaven rebuild).");
        BossFight f = bosses.fight(k);
        if (f.state() != BossFight.State.IDLE && f.state() != BossFight.State.WON) f.fail(false);
        testers.set(p, true);
        if (p.getGameMode() != org.bukkit.GameMode.SURVIVAL && p.getGameMode() != org.bukkit.GameMode.ADVENTURE) {
            p.setGameMode(org.bukkit.GameMode.SURVIVAL);
        }
        // Mittelgang hinter den Baenken (Bauplan z 31), Blick nach Norden zum Altar
        Location nave = new Location(arena.getWorld(), 0.5, arena.getY(), 31.5, 180f, 0f);
        p.teleportAsync(nave).thenRun(() -> org.bukkit.Bukkit.getScheduler().runTaskLater(
                org.bukkit.Bukkit.getPluginManager().getPlugin("ForgottenRuins"), () -> {
                    BossFight fight = bosses.fight(k);
                    if (fight.state() != BossFight.State.IDLE && fight.state() != BossFight.State.WON) fight.fail(false);
                    fight.setTest(true);
                    if (!fight.startPrelude()) {
                        p.sendMessage(net.kyori.adventure.text.Component.text("Auftakt geht nicht (Modell der Menschengestalt fehlt?) – Kampf beginnt direkt."));
                        fight.begin();
                    }
                }, 20L));
        return reply(ctx, "Auftakt-Test: Ophaniel betet am Altar, in den Bänken beten Engel. Geh bis auf 5 Blöcke an ihn heran. "
                + "Testmodus an, ein Sieg zählt nicht. Überspringen: /fr boss start.");
    }

    /** Kampf in der Dimension, in der der Befehl ausgefuehrt wird. */
    /** 0.81: Spawnstellen der Arena zeigen; ohne Angabe fuer die Zahl der Spieler in dieser Dimension. */
    private static int showSpawns(CommandContext<CommandSourceStack> ctx, BossManager bosses, DimensionManager dims, int players) {
        BossFight f = fightHere(ctx, bosses, dims);
        if (f == null) return 0;
        int n = players;
        if (n < 1) {
            n = 0;
            for (org.bukkit.entity.Player p : ctx.getSource().getLocation().getWorld().getPlayers()) {
                if (p.getGameMode() == org.bukkit.GameMode.SURVIVAL || p.getGameMode() == org.bukkit.GameMode.ADVENTURE) n++;
            }
            n = Math.max(1, n);
        }
        String sum = f.showSpawnPoints(n, 60);
        if (sum == null) return fail(ctx, "Die Arena ist hier nicht gebaut.");
        String legend = f.kind() == DimensionKind.HELL
                ? "W1–W4 = Boden-Teufel der Wellen (rot, orange, gelb, pink), F = Flug-Teufel auf den Säulen, N = Beispiele für den Nachschub in Satans Phasen. Die Mischung ist zufällig, die Zahlen sind ein Beispiel."
                : "W1/W2 = Wellen (gold/weiß), G = betende Engel, B = Balkone, C = Chor-Empore.";
        return reply(ctx, "Spawnpunkte für " + n + " Spieler, 60 s sichtbar – " + sum + "\n" + legend);
    }

    private static BossFight fightHere(CommandContext<CommandSourceStack> ctx, BossManager bosses, DimensionManager dims) {
        DimensionKind k = dims.kindOf(ctx.getSource().getLocation().getWorld());
        if (k == null) {
            fail(ctx, "Nur im Himmel oder in der Hölle (/fr dim heaven bzw. hell).");
            return null;
        }
        return bosses.fight(k);
    }

    private static int unlockBoss(CommandContext<CommandSourceStack> ctx, BossManager bosses, DimensionKind k) {
        bosses.setDefeated(k, false);
        bosses.fight(k).fail(false);
        return reply(ctx, bosses.fight(k).bossName() + " kann wieder erscheinen. Das Portal bleibt offen; "
                + "mit /fr gate reset " + k.id() + " wird es ganz zurückgesetzt.");
    }

    private static StatueKind servantSide(CommandContext<CommandSourceStack> ctx) {
        try {
            return StatueKind.byId(StringArgumentType.getString(ctx, "seite"));
        } catch (IllegalArgumentException e) {
            fail(ctx, "Unbekannte Seite. Erlaubt: engel, teufel");
            return null;
        }
    }

    /** Diener drei Bloecke vor dem Spieler, mit Blick zu ihm. Er greift den naechsten Spieler im Ueberlebensmodus an. */
    static final String BALCONY_TEST_GROUP = "test:balkon";
    static final String BALCONY_HELP = "Varianten: a Kanzel (Quarzmauer, Goldpfosten), b Podest (Goldmauer), "
            + "c Pfeilernische (Goldmauer), d klein + 2 im Langhaus (Quarzmauer), e offen ohne Mauer (0.59.2). "
            + "Mauer wählbar: gold oder quarz.";

    /** 0.59.3: Balkone der Himmelskathedrale auf eine andere Variante umbauen (ohne Neubau, nur die Balkonbereiche). */
    private static int balconyVariant(CommandContext<CommandSourceStack> ctx, ServantManager servants, CathedralManager cathedrals,
                                      DimensionKind k, String variant, String rail) {
        String v = variant.toLowerCase(java.util.Locale.ROOT);
        String m = rail.toLowerCase(java.util.Locale.ROOT);
        if (k != DimensionKind.HEAVEN) return fail(ctx, "Balkone gibt es nur in der Himmelskathedrale.");
        if (!de.patrick.forgottenruins.dimension.CathedralBuilder.BALCONY_VARIANTS.contains(v)) return fail(ctx, "Unbekannte Variante " + variant + ". " + BALCONY_HELP);
        if (!m.isEmpty() && !m.equals("gold") && !m.equals("quarz")) return fail(ctx, "Mauer: gold oder quarz.");
        int gone = servants.removeGroup(BALCONY_TEST_GROUP);
        int n = cathedrals.rebuildBalconies(k, v, m);
        if (n < 0) return fail(ctx, "Himmelskathedrale nicht gebaut.");
        return reply(ctx, "Balkone umgebaut: Variante " + v + (m.isEmpty() ? "" : " mit " + m + "mauer") + ", " + n + " Plätze"
                + (gone > 0 ? " (" + gone + " Test-Engel entfernt, /fr test balkon stellt sie neu auf)" : "") + ".");
    }

    /**
     * 0.59.1: Uriel-Engel (Lichtbaelle und Salve) fest auf die Balkonplaetze der Himmelskathedrale stellen, um Trefferbild
     * und Schusslinien zu pruefen. Sie bleiben stehen, drehen sich zum naechsten Spieler im Ueberlebensmodus und
     * schiessen von dort; Reichweite der Verfolgung 64 Bloecke. Plaetze gleichmaessig ueber die vier Balkone verteilt.
     */
    private static int testBalconies(CommandContext<CommandSourceStack> ctx, ServantManager servants, DimensionManager dims,
                                     CathedralManager cathedrals, int count) {
        org.bukkit.World w = dims.world(DimensionKind.HEAVEN);
        CathedralManager.State st = cathedrals.state(DimensionKind.HEAVEN);
        if (w == null || st == null || st.balconySpots.isEmpty()) return fail(ctx, "Himmelskathedrale nicht gebaut (oder ohne Balkone).");
        servants.removeGroup(BALCONY_TEST_GROUP);
        // die Plaetze sind schon so sortiert, dass erst jeder Balkon einen Engel bekommt (CathedralBuilder.balconies)
        java.util.List<double[]> order = st.balconySpots;
        int n = 0;
        for (double[] sp : order) {
            if (n >= count) break;
            Location at = new Location(w, sp[0], sp[1], sp[2], (float) sp[3], 0f);
            Servant d = servants.spawn(at, StatueKind.ENGEL, 0, null, BALCONY_TEST_GROUP,
                    servants.defaultOptions(StatueKind.ENGEL, 0).withFollowRange(64));
            d.anchor(at);
            n++;
        }
        return reply(ctx, n + " Uriel-Engel stehen auf den Balkonen (fest, Reichweite 64). Sie schießen auf Spieler im "
                + "Überlebensmodus bis " + (int) servants.lightBallRange() + " Blöcke (servants.angel.light-balls.range). "
                + "Weg mit /fr test balkon weg.");
    }

    private static int summonServant(CommandContext<CommandSourceStack> ctx, ServantManager servants, int variant) {
        StatueKind kind = servantSide(ctx);
        if (kind == null) return 0;
        Location at = ctx.getSource().getLocation().clone();
        if (ctx.getSource().getExecutor() instanceof Player p) {
            at = p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(3));
            at.setYaw(p.getLocation().getYaw() + 180f);
            at.setPitch(0);
        }
        int count = servants.models().variantCount(kind);
        if (variant >= count) return noModel(ctx, kind, variant, count);
        int v = variant < 0 ? ThreadLocalRandom.current().nextInt(count) : variant;
        Servant d = servants.spawn(at, kind, v, null, null);
        return reply(ctx, "Diener " + Figures.label(kind, d.variant()) + " (" + d.ability().displayName()
                + ") beschworen. Er greift den nächsten Spieler im Überlebensmodus an (/gamemode survival).");
    }

    /** Testwelle: so viele Diener zufaelliger Variante im Kreis um den Spieler. */
    private static int servantWave(CommandContext<CommandSourceStack> ctx, ServantManager servants, int count) {
        StatueKind kind = servantSide(ctx);
        if (kind == null) return 0;
        Location c = ctx.getSource().getLocation();
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int n = 0;
        for (int i = 0; i < count; i++) {
            double a = Math.PI * 2 * i / count + r.nextDouble() * 0.3;
            for (int attempt = 0; attempt < 6; attempt++) {
                double rad = 6 + r.nextDouble() * 3;
                Location at = c.clone().add(Math.cos(a) * rad, 0, Math.sin(a) * rad);
                at = standable(at);
                if (at == null) { a += 0.4; continue; }
                Location look = c.clone().subtract(at);
                at.setYaw((float) Math.toDegrees(Math.atan2(-look.getX(), look.getZ())));
                servants.spawn(at, kind, servants.pickFigure("bosses.wave-figures", kind), null, "test");   // DI7
                n++;
                break;
            }
        }
        return reply(ctx, n + " " + (kind == StatueKind.ENGEL ? "Engel" : "Teufel") + "-Diener beschworen (Gruppe \"test\").");
    }

    /** Freie Stelle fuer die Fuesse nahe at (bis 3 Bloecke hoeher oder tiefer). */
    private static Location standable(Location at) {
        for (int dy : new int[] {0, 1, -1, 2, -2, 3, -3}) {
            org.bukkit.block.Block feet = at.getWorld().getBlockAt(at.getBlockX(), at.getBlockY() + dy, at.getBlockZ());
            if (feet.isPassable() && !feet.isLiquid() && feet.getRelative(0, 1, 0).isPassable() && !feet.getRelative(0, -1, 0).isPassable()) {
                return feet.getLocation().add(0.5, 0, 0.5);
            }
        }
        return null;
    }

    /** GR1: Varianten v3–v5 gibt es im Figurensystem schon, ihre Modelle kommen erst mit Phase 2. */
    private static int noModel(CommandContext<CommandSourceStack> ctx, StatueKind kind, int variant, int count) {
        return fail(ctx, Figures.name(kind, variant) + " (" + kind.id() + " v" + variant + ") hat noch kein Modell. Vorhanden: v0–v"
                + (count - 1) + ". Die Modelle v3–v5 kommen mit Phase 2.");
    }

    private static int give(CommandContext<CommandSourceStack> ctx, ItemStack stack, int count) {
        if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
        int max = stack.getMaxStackSize();
        for (int left = count; left > 0; left -= max) {
            ItemStack s = stack.clone();
            s.setAmount(Math.min(left, max));
            for (ItemStack rest : p.getInventory().addItem(s).values()) p.getWorld().dropItem(p.getLocation(), rest);
        }
        return reply(ctx, count + "× gegeben.");
    }

    /**
     * Testausruestung: Netherit-Ruestung, -Schwert, Schild (Schutz Gabriels) und Bogen (Unendlichkeit, Beelzebubs Fliegen),
     * jeweils mit den besten vertraeglichen Vanilla-Verzauberungen (Bogen ohne Reparatur, die vertraegt sich nicht mit
     * Unendlichkeit). Dazu ein Pfeil fuer den Bogen.
     */
    private static int giveEquipment(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
        var reg = io.papermc.paper.registry.RegistryAccess.registryAccess()
                .getRegistry(io.papermc.paper.registry.RegistryKey.ENCHANTMENT);
        org.bukkit.enchantments.Enchantment gabriel = reg.get(de.patrick.forgottenruins.item.HolyEnchantments.GABRIEL);
        org.bukkit.enchantments.Enchantment flies = reg.get(de.patrick.forgottenruins.item.HolyEnchantments.BEELZEBUB);
        java.util.List<ItemStack> kit = new java.util.ArrayList<>();
        kit.add(ench(Material.NETHERITE_HELMET, "PROTECTION", 4, "UNBREAKING", 3, "MENDING", 1, "RESPIRATION", 3, "AQUA_AFFINITY", 1));
        kit.add(ench(Material.NETHERITE_CHESTPLATE, "PROTECTION", 4, "UNBREAKING", 3, "MENDING", 1));
        kit.add(ench(Material.NETHERITE_LEGGINGS, "PROTECTION", 4, "UNBREAKING", 3, "MENDING", 1, "SWIFT_SNEAK", 3));
        kit.add(ench(Material.NETHERITE_BOOTS, "PROTECTION", 4, "UNBREAKING", 3, "MENDING", 1, "FEATHER_FALLING", 4,
                "DEPTH_STRIDER", 3, "SOUL_SPEED", 3));
        kit.add(ench(Material.NETHERITE_SWORD, "SHARPNESS", 5, "UNBREAKING", 3, "MENDING", 1, "FIRE_ASPECT", 2, "LOOTING", 3,
                "SWEEPING_EDGE", 3));
        ItemStack shield = ench(Material.SHIELD, "UNBREAKING", 3, "MENDING", 1);
        if (gabriel != null) shield.addUnsafeEnchantment(gabriel, 1);
        kit.add(shield);
        ItemStack bow = ench(Material.BOW, "POWER", 5, "PUNCH", 2, "FLAME", 1, "INFINITY", 1, "UNBREAKING", 3);
        if (flies != null) bow.addUnsafeEnchantment(flies, 1);
        kit.add(bow);
        kit.add(new ItemStack(Material.ARROW));
        for (ItemStack it : kit) {
            for (ItemStack rest : p.getInventory().addItem(it).values()) p.getWorld().dropItem(p.getLocation(), rest);
        }
        if (gabriel == null || flies == null) {
            return fail(ctx, "Ausrüstung gegeben, aber Schutz Gabriels / Beelzebubs Fliegen fehlen (Datapack aktiv?).");
        }
        return reply(ctx, "Testausrüstung gegeben: Netherit-Rüstung, Netherit-Schwert, Schild (Schutz Gabriels), "
                + "Bogen (Unendlichkeit, Beelzebubs Fliegen) und ein Pfeil.");
    }

    /** Item mit Vanilla-Verzauberungen; Paare aus Name (Registry-Schluessel in Grossbuchstaben) und Stufe. */
    private static ItemStack ench(Material m, Object... pairs) {
        ItemStack it = new ItemStack(m);
        var reg = io.papermc.paper.registry.RegistryAccess.registryAccess()
                .getRegistry(io.papermc.paper.registry.RegistryKey.ENCHANTMENT);
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            org.bukkit.enchantments.Enchantment e = reg.get(org.bukkit.NamespacedKey.minecraft(((String) pairs[i]).toLowerCase(java.util.Locale.ROOT)));
            if (e != null) it.addUnsafeEnchantment(e, (Integer) pairs[i + 1]);
        }
        return it;
    }

    private static int giveTrophy(CommandContext<CommandSourceStack> ctx, CustomItems items, StatueManager statues, int variant, boolean weathered) {
        StatueKind kind;
        try {
            kind = StatueKind.byId(StringArgumentType.getString(ctx, "figur"));
        } catch (IllegalArgumentException e) {
            return fail(ctx, "Unbekannte Figur. Erlaubt: engel, teufel");
        }
        if (!Figures.exists(kind, variant, statues.models())) return noModel(ctx, kind, variant, statues.models().variantCount(kind));
        return give(ctx, items.trophy(kind, variant, weathered), 1);
    }

    /**
     * 0.94: alle Items zum Testen. Kiste 1 „Trophäen“: alle Engel- und Teufelsfiguren, frisch und verwahrlost, dazu
     * Michael und Behemoth. Kiste 2 „Items und Belohnungen“: Zerfallstrank, Engelsschwert, Teufelsaxt, Glocke, alle
     * Boss-Belohnungen (der Schaedel gleich als Netherithelm mit Skin), beide Verzauberungsbuecher, beide Codex-Einbaende
     * und beide Buchstaende. Der Codex kommt direkt ins Inventar. Belohnungen werden neu ausgegeben (alte zerfallen).
     */
    private static int giveAll(CommandContext<CommandSourceStack> ctx, CustomItems items, StatueManager statues, SiteManager sites,
                               de.patrick.forgottenruins.reward.RewardManager rewards,
                               de.patrick.forgottenruins.codex.CodexManager codex) {
        if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
        List<ItemStack> trophies = new java.util.ArrayList<>();
        for (StatueKind kind : StatueKind.values()) {
            for (int v = 0; v < statues.models().variantCount(kind); v++) {
                trophies.add(items.trophy(kind, v, false));
                trophies.add(items.trophy(kind, v, true));
            }
            if (statues.models().hasMiniBossStatue(kind)) trophies.add(items.trophy(kind, Figures.MINI_BOSS, false));
        }
        List<ItemStack> other = new java.util.ArrayList<>();
        for (CustomItems.Type t : new CustomItems.Type[] {CustomItems.Type.DECAY_POTION, CustomItems.Type.ANGEL_SWORD,
                CustomItems.Type.DEVIL_AXE, CustomItems.Type.HOLY_BELL}) other.add(items.create(t));
        if (rewards != null) {
            for (var t : de.patrick.forgottenruins.reward.RewardType.values()) {
                if (t != de.patrick.forgottenruins.reward.RewardType.SKULL) other.add(rewards.reissue(t));
            }
            other.add(rewards.reissueSkullHelmet());
        }
        if (sites.loot() != null) {
            for (var key : new net.kyori.adventure.key.Key[] {de.patrick.forgottenruins.item.HolyEnchantments.GABRIEL,
                    de.patrick.forgottenruins.item.HolyEnchantments.BEELZEBUB}) {
                ItemStack book = sites.loot().holyBook(key);
                if (book != null) other.add(book);
            }
        }
        for (var k : de.patrick.forgottenruins.follower.FollowerKind.values()) {
            other.add(de.patrick.forgottenruins.follower.CodexSkins.item(k));
            if (followers != null) other.add(followers.stands().item(k));
        }
        int n = trophies.size() + other.size();
        putShulker(p, Material.WHITE_SHULKER_BOX, "Trophäen", trophies);
        putShulker(p, Material.RED_SHULKER_BOX, "Items und Belohnungen", other);
        if (codex != null) {
            codex.giveNew(p, false);
            n++;
        }
        return reply(ctx, n + " Items gegeben (2 Shulkerkisten" + (codex != null ? " und der Codex" : "") + "). Codex-Seiten nicht dabei.");
    }

    /** Items in eine benannte Shulkerkiste (bei mehr als 27 in mehrere) und ins Inventar, Rest vor die Fuesse. */
    private static void putShulker(Player p, Material box, String name, List<ItemStack> content) {
        for (int from = 0; from < content.size(); from += 27) {
            ItemStack shulker = ItemStack.of(box);
            var meta = (org.bukkit.inventory.meta.BlockStateMeta) shulker.getItemMeta();
            var state = (org.bukkit.block.ShulkerBox) meta.getBlockState();
            for (int i = from; i < Math.min(content.size(), from + 27); i++) state.getInventory().setItem(i - from, content.get(i));
            meta.setBlockState(state);
            meta.customName(net.kyori.adventure.text.Component.text(name)
                    .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
            shulker.setItemMeta(meta);
            for (ItemStack rest : p.getInventory().addItem(shulker).values()) p.getWorld().dropItem(p.getLocation(), rest);
        }
    }

    private static int giveBook(CommandContext<CommandSourceStack> ctx, SiteManager sites, net.kyori.adventure.key.Key key) {
        ItemStack book = sites.loot() == null ? null : sites.loot().holyBook(key);
        if (book == null) return fail(ctx, "Verzauberung " + key.asString() + " fehlt – Datapack aktiv?");
        return give(ctx, book, 1);
    }

    private static int giveMap(CommandContext<CommandSourceStack> ctx, SiteManager sites, SiteType type, String nameKey) {
        if (sites.loot() == null) return 0;
        ItemStack map = sites.loot().explorerMap(ctx.getSource().getLocation(), type, nameKey);
        if (map == null) return fail(ctx, "Kein Ort dieses Typs im Umkreis von " + RuinLoot.MAP_SEARCH_RADIUS + " Chunks.");
        return give(ctx, map, 1);
    }

    private static int summonSmall(CommandContext<CommandSourceStack> ctx, StatueManager statues, int variant) {
        StatueKind kind;
        try {
            kind = StatueKind.byId(StringArgumentType.getString(ctx, "figur"));
        } catch (IllegalArgumentException e) {
            return fail(ctx, "Unbekannte Figur. Erlaubt: engel, teufel");
        }
        Location at = ctx.getSource().getLocation().clone();
        if (ctx.getSource().getExecutor() instanceof Player p) {
            at = p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(3));
            at = at.getBlock().getLocation().add(0.5, 0, 0.5);
            at.setYaw(Math.round((p.getLocation().getYaw() + 180f) / 90f) * 90f);
            at.setPitch(0);
        }
        int v = variant < 0 ? ThreadLocalRandom.current().nextInt(statues.models().variantCount(kind, true)) : variant;
        Statue s = statues.summonSmall(at, kind, v);
        return reply(ctx, (kind == StatueKind.ENGEL ? "Putto" : "Kobold") + " v" + s.variant()
                + " beschworen (jagt den nächsten Spieler im Überlebensmodus, gibt ab 20 Blöcken auf und kehrt hierher zurück).");
    }

    private static int gateInfo(CommandContext<CommandSourceStack> ctx, GateManager gates, DimensionKind k) {
        GateData d = gates.gate(k);
        if (d == null) return fail(ctx, "Kein Tor festgelegt.");
        if (!d.placed) return reply(ctx, GateManager.gateName(k) + ": noch nicht festgelegt. Es entsteht mit der ersten Karte "
                + (k == DimensionKind.HEAVEN ? "(Michael, zum Testen /fr give map heaven), weit weg von den Betten der Spieler."
                : "(Nether-Kloster, später Behemoth; zum Testen /fr give map hell), im Nether."));
        String state = !d.built ? "noch nicht gebaut (entsteht beim ersten Laden des Chunks oder mit /fr gate tp " + k.id() + ")"
                : d.conquered ? "besiegt, für immer offen"
                : d.open ? "offen"
                : "zu, " + d.filled() + " / " + d.slots.length + " Statuen";
        return reply(ctx, GateManager.gateName(k) + ": " + d.x + " " + (d.built ? d.y + " " : "") + d.z + " in \"" + d.world
                + "\", " + state + (d.returnBuilt ? ". Rückkehrportal bei " + d.rx + " " + d.ry + " " + d.rz : "")
                + ". Hin mit /fr gate tp " + k.id() + ".");
    }

    private static int giveGateMap(CommandContext<CommandSourceStack> ctx, GateManager gates, DimensionKind k) {
        ItemStack map = gates.map(k);
        if (map == null) return fail(ctx, "Welt des Tors nicht geladen.");
        return give(ctx, map, 1);
    }

    private static int dim(CommandContext<CommandSourceStack> ctx, DimensionManager dims, DimensionKind kind) {
        if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
        if (!dims.enabled()) return fail(ctx, "Dimensionen sind in der config.yml ausgeschaltet (dimensions.enabled).");
        if (!dims.send(p, kind)) return fail(ctx, kind.displayName() + " ist nicht geladen, siehe Konsole.");
        return reply(ctx, "Reise in " + (kind == DimensionKind.HEAVEN ? "den Himmel" : "die Hölle")
                + ". Zurück mit /fr dim back.");
    }

    private static String doorText(CathedralManager cathedrals, DimensionKind k) {
        CathedralManager.State st = cathedrals.state(k);
        if (st == null || st.version == 0) return "(nicht gebaut)";
        if (!cathedrals.doorsClosed(k)) return "offen";
        return "zu (" + st.doorKills + " / " + CathedralManager.killsNeeded() + " Diener)";
    }

    private static int dimInfo(CommandContext<CommandSourceStack> ctx, DimensionManager dims, CathedralManager cathedrals,
                               de.patrick.forgottenruins.dimension.DimensionLife life) {
        if (!dims.enabled()) return fail(ctx, "Dimensionen sind ausgeschaltet.");
        StringBuilder sb = new StringBuilder();
        for (DimensionKind k : DimensionKind.values()) {
            org.bukkit.World w = dims.world(k);
            if (w == null) {
                sb.append(k.displayName()).append(": nicht geladen\n");
                continue;
            }
            Location a = dims.arrival(k);
            Location c = dims.center(k);
            sb.append(k.displayName()).append(": Welt \"").append(w.getName()).append("\", ")
                    .append(w.getPlayers().size()).append(" Spieler, Grenze ")
                    .append((int) w.getWorldBorder().getSize()).append(", Ankunft ")
                    .append(a.getBlockX()).append(' ').append(a.getBlockY()).append(' ').append(a.getBlockZ())
                    .append(", Mitte ").append(c.getBlockX()).append(' ').append(c.getBlockY()).append(' ').append(c.getBlockZ())
                    .append(", Tore ").append(doorText(cathedrals, k))
                    .append(", ").append(life == null ? "-" : life.summary(k))
                    .append('\n');
        }
        return reply(ctx, sb.toString().trim());
    }

    private static Statue nearest(CommandContext<CommandSourceStack> ctx, StatueManager statues) {
        Statue s = statues.nearest(ctx.getSource().getLocation(), 32);
        if (s == null) fail(ctx, "Keine Statue im Umkreis von 32 Bloecken.");
        return s;
    }

    /** 0.25: naechstes Kloster im Umkreis von 300 Bloecken. */
    private static Site nearestMonastery(CommandContext<CommandSourceStack> ctx, SiteManager sites) {
        Site s = sites.nearest(ctx.getSource().getLocation(), de.patrick.forgottenruins.site.SiteType.MONASTERY, 300);
        if (s == null) fail(ctx, "Kein Kloster in der Nähe (300 Blöcke). Selbst setzen: /place template forgotten_ruins:forgotten_monastery ~ ~-32 ~, dann /fr site adopt");
        return s;
    }

    private static Site nearestSite(CommandContext<CommandSourceStack> ctx, SiteManager sites) {
        Site s = sites.nearest(ctx.getSource().getLocation());
        if (s == null) fail(ctx, "Keine Kirche und kein Altar in dieser Welt bekannt. /locate structure forgotten_ruins:ruined_chapel");
        return s;
    }

    private static de.patrick.forgottenruins.reward.RewardType rewardType(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        var t = de.patrick.forgottenruins.reward.RewardType.byId(name);
        if (t == null) {
            StringBuilder sb = new StringBuilder("Unbekannte Belohnung. Erlaubt:");
            for (var r : de.patrick.forgottenruins.reward.RewardType.values()) sb.append(' ').append(r.id());
            fail(ctx, sb.toString());
        }
        return t;
    }

    // =====================================================================
    // 0.30.1: /fr nether
    // =====================================================================

    /**
     * /fr nether                 – Hilfe
     * /fr nether tp <typ>        – direkt vor den naechsten Ort (0.34)
     * /fr nether locate <typ>    – naechster Ort im Nether mit x y z (aus dem Plan der Weltgenerierung)
     * /fr nether sites           – alle Nether-Orte mit x y z (anklickbar)
     * /fr nether plan            – Plaene im Nether in der Naehe: Boden, Stand, Platzwahl
     * /fr nether plan <typ>      – an der eigenen Position im Nether einen Ort anlegen lassen
     * Aus der Oberwelt gilt die passende Nether-Stelle (x/8, z/8), Teleport per Klick in den Nether.
     */
    private static LiteralArgumentBuilder<CommandSourceStack> netherCommands(SiteManager sites) {
        LiteralArgumentBuilder<CommandSourceStack> nether = Commands.literal("nether").executes(ctx -> reply(ctx,
                "Nether-Orte (alle Angaben mit Höhe y):\n"
                        + "  /fr nether tp <" + netherTypes() + "> – direkt vor den nächsten Ort (auch aus der Oberwelt)\n"
                        + "  /fr nether tp church kopfueber|boden – nächste Kirche an der Decke bzw. am Boden\n"
                        + "  /fr nether locate <" + netherTypes() + "> – nächster Ort mit Höhe\n"
                        + "  /fr nether sites – alle angelegten Nether-Orte\n"
                        + "  /fr nether plan – Pläne in der Nähe: Boden, Stand, Platzwahl\n"
                        + "  /fr nether plan <" + netherTypes() + "> – hier im Nether einen Ort bauen lassen\n"
                        + "  /fr nether plan church kopfueber|boden – Kirche hier an der Decke bzw. am Boden\n"
                        + "  /fr nether status – Stand der Weltgenerierung\n"
                        + "Aus der Oberwelt gilt die passende Nether-Stelle (x/8, z/8)."));

        // 0.34: Teleport direkt zum Ort (ohne Netherportal)
        LiteralArgumentBuilder<CommandSourceStack> tp = Commands.literal("tp");
        for (SiteType t : SiteType.values()) {
            if (t.netherStructure == null) continue;
            LiteralArgumentBuilder<CommandSourceStack> one = Commands.literal(t.id()).executes(ctx -> netherTp(ctx, sites, t, null));
            if (t == SiteType.CHURCH) {                                    // 0.41: gezielt zu einer Kopfueber- bzw. Boden-Kirche
                one.then(Commands.literal("kopfueber").executes(ctx -> netherTp(ctx, sites, t, Boolean.TRUE)));
                one.then(Commands.literal("boden").executes(ctx -> netherTp(ctx, sites, t, Boolean.FALSE)));
            }
            tp.then(one);
        }
        nether.then(tp);

        LiteralArgumentBuilder<CommandSourceStack> locate = Commands.literal("locate");
        for (SiteType t : SiteType.values()) {
            if (t.netherStructure == null) continue;                       // entsteht (noch) nicht im Nether
            locate.then(Commands.literal(t.id()).executes(ctx -> {
                if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
                double[] o = de.patrick.forgottenruins.site.NetherLookup.netherOrigin(p.getLocation());
                if (o == null) return fail(ctx, "Nur aus der Oberwelt oder dem Nether.");
                if (sites.nether() == null) return fail(ctx, "Nether-Orte sind aus (config.yml: structures.nether-worldgen).");
                p.sendMessage(sites.nether().locate(t, o[0], o[1]));             // 0.34: sofort aus dem Plan
                return OK;
            }));
        }
        nether.then(locate);

        nether.then(Commands.literal("status").executes(ctx -> sites.nether() == null
                ? fail(ctx, "Nether-Orte über die Weltgenerierung sind aus.") : reply(ctx, sites.nether().summary())));

        nether.then(Commands.literal("sites").executes(ctx -> {
            CommandSender sender = ctx.getSource().getSender();
            org.bukkit.entity.Entity viewer = ctx.getSource().getExecutor();
            double[] o = viewer == null ? null : de.patrick.forgottenruins.site.NetherLookup.netherOrigin(viewer.getLocation());
            java.util.List<Site> list = new java.util.ArrayList<>();
            for (Site s : sites.sites()) if (s.realm() == de.patrick.forgottenruins.site.Realm.NETHER && s.world() != null) list.add(s);
            if (o != null) list.sort(java.util.Comparator.comparingDouble(s -> Math.hypot(s.center().getX() - o[0], s.center().getZ() - o[1])));
            if (list.isEmpty()) return fail(ctx, "Noch keine Orte im Nether angelegt. Hin: /fr nether tp shrine");
            sender.sendMessage(Component.text("Orte im Nether: " + list.size() + (list.size() > 20 ? " (die 20 nächsten)" : ""), NamedTextColor.GRAY));
            for (Site s : list.subList(0, Math.min(20, list.size()))) {
                sender.sendMessage(Component.text("- " + s.type.displayName() + " ", NamedTextColor.GRAY)
                        .append(de.patrick.forgottenruins.site.NetherLookup.line(s, viewer))
                        .append(Component.text(" " + s.data.state, NamedTextColor.DARK_GRAY)));
            }
            return OK;
        }));

        LiteralArgumentBuilder<CommandSourceStack> plan = Commands.literal("plan").executes(ctx -> {
            org.bukkit.entity.Entity viewer = ctx.getSource().getExecutor();
            double[] o = viewer == null ? null : de.patrick.forgottenruins.site.NetherLookup.netherOrigin(viewer.getLocation());
            if (o == null) return fail(ctx, "Nur aus der Oberwelt oder dem Nether.");
            CommandSender sender = ctx.getSource().getSender();
            if (sites.nether() != null) {                                   // 0.34: Plaene der Weltgenerierung
                java.util.List<Component> lines = sites.nether().planLines(o[0], o[1], 1200);
                if (lines.isEmpty()) return fail(ctx, "Keine Nether-Orte im Umkreis von 1200 Blöcken.");
                sender.sendMessage(Component.text("Nether-Orte in der Nähe (" + lines.size() + "):", NamedTextColor.GRAY));
                for (Component c : lines.subList(0, Math.min(12, lines.size()))) sender.sendMessage(c);
                return OK;
            }
            return fail(ctx, "Nether-Orte sind aus (config.yml: structures.nether-worldgen).");
        });
        for (SiteType t : SiteType.values()) {
            if (t.netherStructure == null) continue;
            LiteralArgumentBuilder<CommandSourceStack> one = Commands.literal(t.id()).executes(ctx -> netherPlan(ctx, sites, t, null));
            if (t == SiteType.CHURCH) {                                    // 0.41: Kopfueber erzwingen bzw. abschalten (Test)
                one.then(Commands.literal("kopfueber").executes(ctx -> netherPlan(ctx, sites, t, Boolean.TRUE)));
                one.then(Commands.literal("boden").executes(ctx -> netherPlan(ctx, sites, t, Boolean.FALSE)));
            }
            plan.then(one);
        }
        nether.then(plan);
        return nether;
    }

    private static int netherTp(CommandContext<CommandSourceStack> ctx, SiteManager sites, SiteType t, Boolean flip) {
        if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
        if (sites.nether() == null) return fail(ctx, "Nether-Orte über die Weltgenerierung sind aus (config.yml: structures.nether-worldgen).");
        String err = sites.nether().teleport(p, t, flip);
        return err == null ? OK : fail(ctx, err);
    }

    private static int netherPlan(CommandContext<CommandSourceStack> ctx, SiteManager sites, SiteType t, Boolean flip) {
        if (de.patrick.forgottenruins.site.Realm.of(ctx.getSource().getLocation().getWorld()) != de.patrick.forgottenruins.site.Realm.NETHER)
            return fail(ctx, "Nur im Nether. In der Oberwelt: /fr plan " + t.id());
        if (sites.nether() == null) return fail(ctx, "Nether-Orte sind aus (config.yml: structures.nether-worldgen).");
        return reply(ctx, sites.nether().planHere(t, ctx.getSource().getLocation(), flip));
    }

    /** Ortstypen, die im Nether entstehen, fuer die Hilfe (z. B. "shrine"). */
    private static String netherTypes() {
        StringBuilder sb = new StringBuilder();
        for (SiteType t : SiteType.values()) {
            if (t.netherStructure == null) continue;
            if (sb.length() > 0) sb.append("|");
            sb.append(t.id());
        }
        return sb.toString();
    }

    /** /fr codex bilder [stil]: Probebuch mit allen Bildseiten (0.45). */
    private static int codexImagePreview(CommandContext<CommandSourceStack> ctx, de.patrick.forgottenruins.codex.CodexManager codex, String stil) {
        if (codex == null || codex.book().images() == null) return fail(ctx, "Codex ist nicht gestartet.");
        if (!(ctx.getSource().getExecutor() instanceof Player me)) return fail(ctx, "Nur für Spieler.");
        var im = codex.book().images();
        var st = stil == null ? im.style() : de.patrick.forgottenruins.codex.CodexImages.Style.parse(stil);
        if (st == null) return fail(ctx, "Unbekannter Stil. Möglich: tinte, holzschnitt, pixel.");
        if (im.count(st) == 0) return fail(ctx, "Keine Bilder im Stil " + st.id + " (tools/codex_art/build.py).");
        me.openBook(codex.book().imagePreview(st));
        return OK;
    }

    private static Player codexTarget(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return ctx.getArgument("spieler", PlayerSelectorArgumentResolver.class).resolve(ctx.getSource()).getFirst();
    }

    /** Paket 2D: Testfigur einer Gestalt 7 Bloecke vor dem Spieler, Blick zu ihm. */
    private static int ophanielFigure(CommandContext<CommandSourceStack> ctx, ServantManager servants,
                                      de.patrick.forgottenruins.boss.OphanielForm.Shape shape) {
        if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
        Location eye = p.getLocation();
        org.bukkit.util.Vector dir = eye.getDirection().setY(0);
        if (dir.lengthSquared() < 1e-6) dir = new org.bukkit.util.Vector(0, 0, 1);
        dir.normalize();
        Location feet = eye.clone().add(dir.clone().multiply(7));
        feet.setY(p.getWorld().getHighestBlockYAt(feet.getBlockX(), feet.getBlockZ(), org.bukkit.HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1);
        if (Math.abs(feet.getY() - eye.getY()) > 6) feet.setY(eye.getY());
        Location look = feet.clone().setDirection(eye.toVector().subtract(feet.toVector()).setY(0));
        var t = de.patrick.forgottenruins.boss.OphanielTest.spawn(servants.models(), shape,
                BalanceFile.d("bosses.ophaniel.forms." + (shape == de.patrick.forgottenruins.boss.OphanielForm.Shape.MENSCH ? "mensch" : "loewe")
                        + ".model-scale", 1.0), servants.itemFlip(), feet, look.getYaw(), p);
        if (t == null) return fail(ctx, "Modell " + shape.id + " fehlt in statues.json.");
        return reply(ctx, (shape == de.patrick.forgottenruins.boss.OphanielForm.Shape.MENSCH ? "Ophaniel als Mensch" : "Ophaniel als Löwe")
                + " steht 7 Blöcke vor dir. Weiter: /fr ophaniel pose <name> | posen | weg");
    }

    /** /fr anhaenger tp [n]: zum n-naechsten Ort mit Anhaengern (1 = naechster). */
    private static int followerTp(CommandContext<CommandSourceStack> ctx, int n) {
        if (followers == null) return fail(ctx, "Anhänger nicht geladen.");
        if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
        var list = followers.sites(p.getWorld(), p.getLocation());
        if (list.isEmpty()) return fail(ctx, "In dieser Welt sind noch keine Anhänger entstanden.");
        if (n > list.size()) return fail(ctx, "Es gibt nur " + list.size() + " Orte.");
        var st = list.get(n - 1);
        org.bukkit.Location to = new org.bukkit.Location(p.getWorld(), st.x() + 0.5, st.y() + 1.5, st.z() + 2.5, 180f, 20f);
        if (!st.built()) {                                              // Mitte noch nicht geladen: von oben, langsam fallen
            p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SLOW_FALLING, 200, 0, false, false));
            to.setY(st.y() + 3);
        }
        p.teleport(to);
        return reply(ctx, st.kind().standName + " bei " + st.x() + " " + st.y() + " " + st.z() + (st.built() ? "." : " – wird beim Laden gebaut."));
    }

    private static int followerSpawn(CommandContext<CommandSourceStack> ctx, de.patrick.forgottenruins.follower.FollowerKind k, int level) {
        if (followers == null) return fail(ctx, "Anhänger nicht geladen.");
        if (!(ctx.getSource().getExecutor() instanceof Player p)) return fail(ctx, "Nur für Spieler.");
        return reply(ctx, followers.testSpawn(p, k, level));
    }

    private static int reply(CommandContext<CommandSourceStack> ctx, String msg) {
        CommandSender sender = ctx.getSource().getSender();
        sender.sendMessage(Component.text(msg, NamedTextColor.GRAY));
        return OK;
    }

    private static int fail(CommandContext<CommandSourceStack> ctx, String msg) {
        ctx.getSource().getSender().sendMessage(Component.text(msg, NamedTextColor.RED));
        return 0;
    }
}
