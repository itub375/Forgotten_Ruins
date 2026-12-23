package t;
import com.mojang.authlib.GameProfile;
import de.patrick.forgottenruins.*;
import de.patrick.forgottenruins.site.*;
import de.patrick.forgottenruins.statue.*;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.CommonListenerCookie;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.craftbukkit.*;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.*;

public class T extends JavaPlugin {
    static class Fake extends Connection {
        Fake() { super(PacketFlow.SERVERBOUND); this.channel = new EmbeddedChannel(); this.address = new java.net.InetSocketAddress("127.0.0.1", 1); }
        @Override public void send(Packet<?> p) {}
        @Override public void send(Packet<?> p, io.netty.channel.ChannelFutureListener l) {}
        @Override public void send(Packet<?> p, io.netty.channel.ChannelFutureListener l, boolean f) {}
        @Override public void setReadOnly() {}
        @Override public void handleDisconnection() {}
        @Override public <T extends net.minecraft.network.PacketListener> void setupInboundProtocol(net.minecraft.network.ProtocolInfo<T> p, T l) {
            try { var f = Connection.class.getDeclaredField("packetListener"); f.setAccessible(true); f.set(this, l); } catch (Exception e) { throw new RuntimeException(e); } }
        @Override public void setupOutboundProtocol(net.minecraft.network.ProtocolInfo<?> p) {}
    }
    String name = "Tester"; UUID id = UUID.nameUUIDFromBytes("Tester".getBytes());
    Player P() { return Bukkit.getPlayer(id); }
    SiteManager sites; StatueManager statues;
    void log(String s) { getLogger().info("##" + s); }
    void check(String what, boolean ok) { log((ok ? "OK   " : "FAIL ") + what); }
    interface S { void run() throws Exception; }
    record Step(int delay, S s) {}
    Deque<Step> q = new ArrayDeque<>();
    void at(double sec, S s) { q.add(new Step((int) (sec * 20), s)); }
    int wait = 0;
    void join() {
        MinecraftServer srv = ((CraftServer) Bukkit.getServer()).getServer();
        GameProfile gp = new GameProfile(id, name);
        ServerPlayer sp = new ServerPlayer(srv, ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle(), gp, ClientInformation.createDefault());
        srv.getPlayerList().placeNewPlayer(new Fake(), sp, CommonListenerCookie.createInitial(gp, false));
    }
    void hold(World w, int x, int z, int r) { for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) w.addPluginChunkTicket((x >> 4) + a, (z >> 4) + b, this); }
    void release(World w) { w.removePluginChunkTickets(this); }
    Site near(Location l, SiteType t) { return sites.nearest(l, t, 300); }
    void tp(World w, double x, double y, double z) { Player p = P(); p.setFallDistance(0); p.teleport(new Location(w, x, y, z)); p.setAllowFlight(true); p.setFlying(true); }
    Location up(Block b) { return b.getLocation().add(0.5, 1, 0.5); }
    Statue st(Site s, int i) { String u = s.data.sockets.get(i).statue; return u == null ? null : statues.get(UUID.fromString(u)); }
    Site shrine, grave, church, mon, fort; double hp; Location chestAt; World ow, ne;
    static Object field(Object o, String n) throws Exception { var f = o.getClass().getDeclaredField(n); f.setAccessible(true); return f.get(o); }

    @Override public void onEnable() {
        Bukkit.getScheduler().runTaskLater(this, () -> { try { start(); } catch (Throwable e) { e.printStackTrace(); Bukkit.shutdown(); } }, 60);
    }
    void heal() { Player p = P(); if (p != null && !p.isDead()) { p.setHealth(20); p.setFoodLevel(20); p.setFireTicks(0); } }
    boolean immortal = true;
    void start() throws Exception {
        Object fr = Bukkit.getPluginManager().getPlugin("ForgottenRuins");
        sites = (SiteManager) field(fr, "sites"); statues = (StatueManager) field(fr, "statues");
        ow = Bukkit.getWorlds().get(0); ne = Bukkit.getWorld(ow.getName() + "_nether"); if (ne == null) for (World w : Bukkit.getWorlds()) if (w.getEnvironment() == World.Environment.NETHER) ne = w;
        ow.setTime(15000); ow.setGameRule(GameRules.ADVANCE_TIME, false); for (World w : List.of(ow, ne)) w.setGameRule(GameRules.SPAWN_MOBS, false);
        join(); P().setGameMode(GameMode.SURVIVAL);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            Player p = P();
            if (p != null) { try { ((CraftPlayer) p).getHandle().doTick(); } catch (Throwable t) { log("tick " + t); } if (immortal) { heal(); if (p.isDead()) { log("gestorben, respawn"); p.spigot().respawn(); } } }
            if (wait > 0) { wait--; return; }
            Step s = q.poll();
            if (s == null) { log("DONE"); Bukkit.shutdown(); return; }
            wait = s.delay;
            try { s.s.run(); } catch (Throwable t) { log("FAIL Ausnahme " + t); t.printStackTrace(); }
        }, 1, 1);
        plan();
    }
    void go(SiteType t, World w, int r) {
        var hit = sites.locator().nearest(w, 0, 0, t, 12000);
        log("Ort " + t + " " + hit);
        release(w); hold(w, hit.x(), hit.z(), r); tp(w, hit.x() + 0.5, w == ne ? hit.y() + 60 : 250, hit.z() + 0.5);
    }
    SiteData.State state(Site s) { return s.data.state; }
    void cmd(String c) { getServer().dispatchCommand(getServer().getConsoleSender(), c); }
    Villager V() { return ow.getNearbyEntitiesByType(Villager.class, new Location(ow, 6000, 191, 6000), 8).iterator().next(); }
    void stand(boolean on) throws Exception { var st = ((de.patrick.forgottenruins.follower.Followers) field(Bukkit.getPluginManager().getPlugin("ForgottenRuins"), "followers")).stands(); Block b = ow.getBlockAt(6000, 191, 6000); if (on) st.create(b, de.patrick.forgottenruins.follower.FollowerKind.SATANIST, 0, false); else st.remove(st.at(b)); }
    void plan() {
        if (Boolean.getBoolean("nur3")) {
            at(1, () -> { for (String q : List.of("loot.places.monastery.netherite-ingot-chance", "loot.places.fortress.netherite-upgrade-chance", "anhaenger.stand-chance", "anhaenger.lectern-chance")) cmd("fr get " + q); });
            at(35, () -> go(SiteType.MONASTERY, ow, 9));
            at(1, () -> { mon = near(P().getLocation(), SiteType.MONASTERY); loot(mon, 3, 8); cmd("fr set loot.places.monastery.netherite-ingot-chance 1.0"); cmd("fr set loot.places.monastery.netherite-upgrade-chance 0"); loot(mon, 3, 8); });
            at(8, () -> { cmd("fr set anhaenger.stand-chance 0"); release(ow); hold(ow, 6000, 6000, 3); tp(ow, 6000, 200, 6000); });
            at(12, () -> { for (int x = -4; x < 5; x++) for (int z = -4; z < 5; z++) for (int y = 0; y < 4; y++) ow.getBlockAt(6000 + x, 190 + y, 6000 + z).setType(y == 0 || Math.abs(x) == 4 || Math.abs(z) == 4 ? Material.STONE : Material.AIR); ow.spawn(new Location(ow, 6002.5, 191, 6000.5), Villager.class); stand(true); });
            at(5, () -> { check("Stand 0 %: nicht bekehrt", V().customName() == null); cmd("fr set anhaenger.stand-chance 1.0"); });
            at(5, () -> { check("gleicher Stand: kein neuer Wurf", V().customName() == null); stand(false); stand(true); });
            at(1, () -> check("neu gesetzt, 100 %: bekehrt " + V().customName(), V().customName() != null));
            return;
        }
        if (!Boolean.getBoolean("nur2")) {
        at(1, () -> { int n = 0, k = 0; for (int x = -4000; x <= 4000; x += 1000) for (int z = -4000; z <= 4000; z += 1000) { k++; ItemStack m = sites.loot().explorerMap(new Location(ow, x, 64, z), SiteType.MONASTERY, "item.forgotten_ruins.monastery_map"); if (m != null) n++; } log("Klosterkarte moeglich an " + n + " von " + k + " Stellen");
            for (String q : List.of("statues.medium.health", "sites.shrine.statue.decay-potion-drop-chance", "sites.fortress.statue.health", "loot.places.monastery.pages-max", "loot.caps.forgotten_monastery_maze.diamonds", "anhaenger.kreuzritter.chance", "anhaenger.lectern-chance", "servants.figures.teufel.v4.health", "statues.loot-theft.map")) getServer().dispatchCommand(getServer().getConsoleSender(), "fr get " + q); });
        // ---------- Altar
        at(25, () -> go(SiteType.SHRINE, ow, 5));
        at(3, () -> { shrine = near(P().getLocation(), SiteType.SHRINE); check("Altar da " + shrine.describe().split("\n")[0], st(shrine, 0) != null); Location l = up(shrine.socketBlock(0)); tp(ow, l.getX() + 13, l.getY() + 3, l.getZ()); });
        at(14, () -> {});
        at(0, () -> { check("Altar 13 Bloecke: nichts", state(shrine) == SiteData.State.IDLE); Location l = up(shrine.socketBlock(0)); tp(ow, l.getX() + 7, l.getY() + 3, l.getZ()); });
        at(7, () -> {});
        at(0, () -> { check("Altar 7 s: noch nichts", state(shrine) == SiteData.State.IDLE); Location l = up(shrine.socketBlock(0)); tp(ow, l.getX() + 20, l.getY() + 3, l.getZ()); });
        at(3, () -> {});
        at(0, () -> { Location l = up(shrine.socketBlock(0)); tp(ow, l.getX() + 7, l.getY() + 3, l.getZ()); });
        at(7, () -> {});
        at(0, () -> check("Altar neu gezaehlt nach Weggehen", state(shrine) == SiteData.State.IDLE));
        at(5, () -> {});
        at(0, () -> { check("Altar nach 12 s: Countdown " + shrine.data.countdown / 20, state(shrine) == SiteData.State.COUNTDOWN && shrine.data.countdown > 50 * 20); shrine.skipCountdown(); });
        at(5, () -> {});
        at(0, () -> { check("Altar jagt", state(shrine) == SiteData.State.HUNTING && shrine.data.sockets.get(0).target != null); Location l = up(shrine.socketBlock(0)); hold(ow, l.getBlockX() + 900, l.getBlockZ(), 3); tp(ow, l.getX() + 900, 200, l.getZ()); });
        at(8, () -> {});
        at(0, () -> { check("900 Bloecke: jagt noch", shrine.data.sockets.get(0).target != null); Location l = up(shrine.socketBlock(0)); hold(ow, l.getBlockX() + 1010, l.getBlockZ(), 2); tp(ow, l.getX() + 1010, 200, l.getZ()); });
        at(7, () -> {});
        at(0, () -> { check("1010 Bloecke: laesst ab, steht wieder: " + state(shrine) + " " + st(shrine, 0), shrine.data.sockets.get(0).target == null); });
        at(4, () -> {});
        at(0, () -> check("Altar ruht, Statue zurueck", state(shrine) == SiteData.State.IDLE && st(shrine, 0) != null));
        // ---------- Schaden
        at(2, () -> { Location l = up(shrine.socketBlock(0)); tp(ow, l.getX() + 2, l.getY(), l.getZ()); P().getInventory().setItemInMainHand(new ItemStack(Material.DIAMOND_SWORD)); });
        at(1, () -> { Statue s = st(shrine, 0); hp = s.body().getHealth(); P().attack(s.body()); check("Schwert ohne Zerfall: 0 Schaden, HP " + s.body().getHealth(), s.body().getHealth() == hp && s.targetId() == null);
            ItemStack k = new ItemStack(Material.NETHERITE_PICKAXE); k.addUnsafeEnchantment(Enchantment.EFFICIENCY, 5); P().getInventory().setItemInMainHand(k); });
        at(2, () -> {});
        at(0.5, () -> { Statue s = st(shrine, 0); Location b = s.body().getLocation(); P().attack(s.body()); check("Spitzhacke ohne Zerfall " + hp + " -> " + s.body().getHealth(), Math.abs(hp - 8 - s.body().getHealth()) < 0.3); check("Treffer weckt", s.targetId() != null); chestAt = b; });
        at(0, () -> { Statue s = st(shrine, 0); check("teleportiert " + s.body().getLocation().distance(chestAt), s.body().getLocation().distance(chestAt) > 0.5); s.applyDecay(2000); hp = s.body().getHealth(); });
        at(1.5, () -> {});
        at(0.5, () -> { Statue s = st(shrine, 0); s.body().setNoDamageTicks(0); P().attack(s.body()); check("Spitzhacke mit Zerfall " + hp + " -> " + s.body().getHealth(), Math.abs(hp - 14 - s.body().getHealth()) < 0.3); });
        at(1, () -> { ow.setTime(6000); Statue s = st(shrine, 0); s.applyDecay(1); tp(ow, s.body().getX() + 1.5, s.body().getY(), s.body().getZ()); });
        at(4, () -> { Statue s = st(shrine, 0); log("Tag, unter freiem Himmel: " + s.isPinnedByDaylight()); Location a = s.body().getLocation(); tp(ow, a.getX() + 1.5, a.getY(), a.getZ()); });
        at(0.3, () -> { Statue s = st(shrine, 0); chestAt = s.body().getLocation(); s.body().setNoDamageTicks(0); P().attack(s.body()); });
        at(0, () -> { Statue s = st(shrine, 0); double d = s.body().getLocation().distance(chestAt); check("Tageslicht: springt sofort weg " + d, d > 1); ow.setTime(15000); Location a = s.body().getLocation(); tp(ow, a.getX() + 2, a.getY(), a.getZ()); });
        // ---------- Tod, Truhe, Karte
        at(1, () -> { immortal = false; P().getInventory().setItemInMainHand(null); P().getInventory().addItem(new ItemStack(Material.DIAMOND, 33)); Statue s = st(shrine, 0); s.body().teleport(P().getLocation().add(0.6, 0, 0)); });
        at(1, () -> { Statue s = st(shrine, 0); if (!P().isDead() && s != null) { P().setFlying(false); s.body().teleport(P().getLocation().add(0.5, 0, 0)); } });
        at(0, () -> { check("Spieler tot", P().isDead()); int n = 0; Location c = up(shrine.socketBlock(0)); for (int x = -6; x <= 6; x++) for (int y = -9; y < 9; y++) for (int z = -6; z <= 6; z++) { Block b = c.getBlock().getRelative(x, y, z); if (b.getType() == Material.CHEST && b.getState() instanceof Chest ch && ch.customName() != null) { n++; log("Truhe " + b.getLocation().toVector() + " " + ch.getInventory().contains(Material.DIAMOND, 33)); } } check("Beutetruhe (Engel) " + n, n == 2);
            MinecraftServer srv = ((CraftServer) Bukkit.getServer()).getServer(); });
        at(1, () -> P().spigot().respawn());
        at(1, () -> {});
        at(0, () -> { immortal = true; ItemStack m = null; for (ItemStack i : P().getInventory()) if (i != null && i.getType() == Material.FILLED_MAP) m = i; check("Karte: " + (m == null ? null : m.lore()), m != null); P().getInventory().clear(); P().setGameMode(GameMode.SURVIVAL); });
        // ---------- Friedhof
        at(2, () -> { World w = ow; release(ow); hold(ow, 3000, 3000, 4); tp(ow, 3000, 250, 3000); });
        at(12, () -> {});
        at(3, () -> { check("Friedhof gebaut", sites.buildGraveyard(ow, "g1", 3000, 180, 3000, 0, 1)); grave = sites.site("g1"); });
        at(1, () -> tp(ow, 3017, 183, 3020));
        at(3, () -> check("Friedhof 1 s: nichts", state(grave) == SiteData.State.IDLE));
        at(4, () -> {});
        at(0, () -> { check("Friedhof nach 8 s Countdown " + grave.data.countdown / 20, state(grave) == SiteData.State.COUNTDOWN && grave.data.countdown > 20 * 20);
            boolean small = false; for (var s : grave.data.smalls) { Statue x = s.statue == null ? null : statues.get(UUID.fromString(s.statue)); if (x != null && x.targetId() != null) small = true; } check("kleine Statue wach", small);
            Block b = P().getLocation().getBlock().getRelative(0, 10, 0); b.setType(Material.STONE); P().breakBlock(b); check("Grabschaendung: sofort wach " + state(grave), grave.data.sockets.get(0).target != null);
            tp(ow, 3000 - 100, 183, 3017); hold(ow, 2900, 3017, 2); });
        at(6, () -> {});
        at(0, () -> { check("100 Bloecke: jagt", grave.data.sockets.get(0).target != null); boolean small = false; for (var s : grave.data.smalls) { Statue x = s.statue == null ? null : statues.get(UUID.fromString(s.statue)); if (x != null && x.targetId() != null) small = true; } check("kleine lassen ab", !small); hold(ow, 2740, 3017, 2); tp(ow, 3017 - 262, 183, 3017); });
        at(6, () -> {});
        at(0, () -> { check("262 Bloecke: laesst ab", grave.data.sockets.get(0).target == null); });
        at(3, () -> { tp(ow, 3017, 183, 3020); });
        at(0, () -> { Block c = null; for (var cs : grave.chestSpots()) c = Bukkit.getWorlds().get(0).getBlockAt(grave.data.ox + cs.pos().x(), grave.data.oy + cs.pos().y(), grave.data.oz + cs.pos().z()); log("Truhe " + c.getType()); P().openInventory(((Chest) c.getState()).getInventory()); check("Truhe oeffnen: sofort wach " + state(grave) + " Beutetruhen " + grave.data.lootChests, state(grave) == SiteData.State.HUNTING && grave.data.lootChests == 1); P().closeInventory(); });
        // ---------- Lesepult
        at(1, () -> { release(ow); hold(ow, 6000, 6000, 3); tp(ow, 6000, 200, 6000); });
        at(10, () -> {});
        at(1, () -> { log(String.valueOf(getServer().dispatchCommand(getServer().getConsoleSender(), "fr set anhaenger.lectern-chance 1.0"))); for (int k = 0; k < 2; k++) { int X = 6000 + k * 60; for (int x = -4; x < 5; x++) for (int z = -4; z < 5; z++) for (int y = 0; y < 4; y++) ow.getBlockAt(X + x, 190 + y, 6000 + z).setType(y == 0 || Math.abs(x) == 4 || Math.abs(z) == 4 ? Material.STONE : Material.AIR); } });
        at(1, () -> { ow.setTime(1000); ow.getBlockAt(6000, 191, 6000).setType(Material.LECTERN); ow.spawn(new Location(ow, 6002.5, 191, 6000.5), Villager.class); });
        at(40, () -> {});
        at(0, () -> { Villager v = ow.getNearbyEntitiesByType(Villager.class, new Location(ow, 6000, 191, 6000), 8).iterator().next(); check("Lesepult bekehrt: " + v.customName() + " " + ow.getBlockAt(6000, 191, 6000).getType(), v.customName() != null && ow.getBlockAt(6000, 191, 6000).getType() == Material.BARRIER);
            getServer().dispatchCommand(getServer().getConsoleSender(), "fr set anhaenger.lectern-chance 0.0"); v.remove(); });
        at(1, () -> { hold(ow, 6060, 6000, 2); });
        at(4, () -> {}); 
        at(1, () -> { ow.getBlockAt(6060, 191, 6000).setType(Material.LECTERN); ow.spawn(new Location(ow, 6062.5, 191, 6000.5), Villager.class); });
        at(40, () -> {});
        at(0, () -> { Villager v = ow.getNearbyEntitiesByType(Villager.class, new Location(ow, 6060, 191, 6000), 8).iterator().next(); var l = (Lectern) ow.getBlockAt(6060, 191, 6000).getState(); check("nicht bekehrt, gemerkt: " + v.getProfession().getKey() + " " + l.getPersistentDataContainer().getKeys(), l.getPersistentDataContainer().getKeys().size() == 1); ow.setTime(15000); });
        }
        if (Boolean.getBoolean("nur1")) return;
        // ---------- Kloster
        at(35, () -> go(SiteType.MONASTERY, ow, 9));
        at(4, () -> { mon = near(P().getLocation(), SiteType.MONASTERY); log(mon.describe()); int n = 0; for (int i = 0; i < 5; i++) { log("Sockel " + i + " Zone " + mon.socketZone(i) + " " + mon.placePath(i) + " " + (st(mon, i) != null)); if (st(mon, i) != null) n++; } check("Kloster 5 Statuen", n == 5); });
        at(0, () -> { loot(mon, 3, 8); });
        at(1, () -> { int up = -1; for (int i = 0; i < 5; i++) if (mon.socketZone(i) == Site.ZONE_UPPER) up = i; UP = up; Location l = up(mon.socketBlock(up)); tp(ow, l.getX() + 4, l.getY() + 2, l.getZ()); });
        at(7, () -> {});
        at(0, () -> check("Kloster oben 7 s: nichts", state(mon) == SiteData.State.IDLE));
        at(6, () -> {});
        at(0, () -> { check("Kloster oben: Countdown " + mon.data.countdown / 20, state(mon) == SiteData.State.COUNTDOWN && mon.data.countdown > 400); mon.skipCountdown(); });
        at(5, () -> {});
        at(0, () -> { int up = 0, low = 0; for (int i = 0; i < 5; i++) if (mon.data.sockets.get(i).target != null) { if (mon.socketZone(i) == Site.ZONE_UPPER) up++; else low++; } check("oben wach " + up + ", unten " + low, up == 2 && low == 0); edge(mon, 80); });
        at(6, () -> {});
        at(0, () -> { check("80 Bloecke ausserhalb: jagt noch", mon.data.sockets.get(UP).target != null); edge(mon, 112); });
        at(6, () -> {});
        at(0, () -> { check("112 Bloecke: laesst ab, " + state(mon), mon.data.sockets.get(UP).target == null && state(mon) == SiteData.State.IDLE); int lo = -1; for (int i = 0; i < 5; i++) if (mon.socketZone(i) == 0) lo = i; LO = lo; Location l = up(mon.socketBlock(lo)); tp(ow, l.getX() + 1, l.getY(), l.getZ() + 3.5); });
        at(3, () -> check("Labyrinth, Ebene " + mon.mazeLevel(P().getLocation()), mon.mazeLevel(P().getLocation()) == 0));
        at(4, () -> {});
        at(0, () -> check("Labyrinth: Countdown " + mon.data.countdown / 20, state(mon) == SiteData.State.COUNTDOWN && mon.data.countdown <= 200));
        for (int k = 0; k < 24; k++) at(0.5, () -> { if (mon.data.sockets.get(LO).target != null) SEEN = true; });
        at(0, () -> { check("Labyrinth wach", SEEN); edge(mon, 5); });
        at(4, () -> {});
        at(0, () -> check("Labyrinth verlassen: laesst ab", mon.data.sockets.get(LO).target == null));
        // ---------- Kirche
        at(25, () -> { ow.setTime(15000); go(SiteType.CHURCH, ow, 5); });
        at(2, () -> { church = near(P().getLocation(), SiteType.CHURCH); log(church.describe()); loot(church, 1, 3); Block h = church.heart(); tp(ow, h.getX() + 0.5, h.getY() + 3, h.getZ() + 0.5); });
        at(3, () -> {});
        at(0, () -> { check("Kirche: Countdown sofort " + church.data.countdown / 20, state(church) == SiteData.State.COUNTDOWN && church.data.countdown > 110 * 20); church.skipCountdown(); });
        at(5, () -> {});
        at(0, () -> { check("Kirche: beide jagen", church.data.sockets.get(0).target != null && church.data.sockets.get(1).target != null); Block h = church.heart(); hold(ow, h.getX() + 510, h.getZ(), 2); tp(ow, h.getX() + 510, 200, h.getZ()); });
        at(6, () -> {});
        at(0, () -> check("Kirche 510 Bloecke: lassen ab", church.data.sockets.get(0).target == null && church.data.sockets.get(1).target == null));
        // ---------- Festung
        at(50, () -> go(SiteType.MONASTERY, ne, 9));
        at(4, () -> { fort = near(P().getLocation(), SiteType.MONASTERY); log(fort.describe()); for (int i = 0; i < 5; i++) log("Sockel " + i + " Zone " + fort.socketZone(i) + " " + fort.placePath(i) + " " + (st(fort, i) != null)); check("Festung " + fort.isFortress() + " " + fort.lootPath(), fort.isFortress()); loot(fort, 3, 8); Location l = up(fort.socketBlock(0)); tp(ne, l.getX() + 2, l.getY() + 1, l.getZ()); });
        at(3, () -> check("Festung kurz: nichts", state(fort) == SiteData.State.IDLE));
        at(5, () -> {});
        at(0, () -> { check("Festung: Countdown " + fort.data.countdown / 20, state(fort) == SiteData.State.COUNTDOWN && fort.data.countdown <= 400); });
        at(20, () -> {});
        at(0, () -> { check("Festung wach", fort.data.sockets.get(0).target != null); edge(fort, 112); });
        at(6, () -> {});
        at(0, () -> check("Festung 112 Bloecke: laesst ab", fort.data.sockets.get(0).target == null));
    }
    int UP, LO; boolean SEEN;
    void edge(Site s, int d) { double x = s.data.ox - d; Location c = s.heart().getLocation(); hold(c.getWorld(), (int) x, c.getBlockZ(), 2); tp(c.getWorld(), x, c.getWorld() == ne ? c.getY() + 10 : 200, c.getZ()); }
    /** Beute viele Male neu wuerfeln: Schnitt und Grenzen. */
    void loot(Site s, int min, int max) throws Exception {
        World w = s.world(); int runs = 60; Map<String, Integer> sum = new TreeMap<>(); int lo = 99, hi = 0, lost = 0;
        for (int r = 0; r < runs; r++) {
            s.refill(w); int pages = 0;
            for (var c : s.chestSpots()) {
                Block b = null; var pl = field(s, "placement"); var m = pl.getClass().getDeclaredMethod("block", World.class, c.pos().getClass()); m.setAccessible(true); b = (Block) m.invoke(pl, w, c.pos());
                if (!(b.getState() instanceof Chest ch)) { lost++; continue; }
                P().openInventory(ch.getInventory()); 
                for (ItemStack i : ((Chest) b.getState()).getBlockInventory()) if (i != null) { sum.merge(i.getType().name(), i.getAmount(), Integer::sum); }
                P().closeInventory();
            }
            pages = s.data.codexPages; lo = Math.min(lo, pages); hi = Math.max(hi, pages); sum.merge("~SEITEN", pages, Integer::sum); sum.merge("~TRAENKE", s.data.decayPotions, Integer::sum); sum.merge("~KARTE", s.data.maps, Integer::sum);
        }
        StringBuilder sb = new StringBuilder(); for (String k : List.of("DIAMOND", "GOLDEN_APPLE", "NETHERITE_INGOT", "NETHERITE_UPGRADE_SMITHING_TEMPLATE", "ENCHANTED_BOOK", "PAINTING", "~SEITEN", "~TRAENKE", "~KARTE")) sb.append(k).append("=").append(String.format("%.2f ", sum.getOrDefault(k, 0) / (double) runs));
        log("Beute " + s.displayName() + " Truhen " + s.lootChestCount() + "/" + s.chestSpots().size() + " fehlend " + lost + ": " + sb); check("Seiten " + lo + ".." + hi, lo >= min && hi <= max);
    }
}
