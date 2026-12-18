package de.patrick.forgottenruins.site;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.tag.Tag;
import io.papermc.paper.registry.tag.TagKey;
import net.kyori.adventure.key.Key;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;

/**
 * Schnelle Ortssuche ohne Chunks (0.12.0-d).
 * <p>
 * Das Vanilla-{@code /locate} (und {@code World#locateNearestStructure} fuer Karten) laeuft im Hauptthread und liest
 * fuer jede Kandidatenstelle Chunkdaten von der Platte oder berechnet die Gelaendehoehe neu. Bei seltenen Strukturen
 * haengt der Server dabei viele Sekunden. Dazu zeigt es auf den urspruenglichen Vorschlag des Weltgenerators, nicht
 * auf die Stelle, an der das Plugin tatsaechlich gebaut hat.
 * <p>
 * Hier wird dasselbe Raster wie im Weltgenerator aus dem Welt-Seed berechnet (random_spread: spacing, separation,
 * salt aus dem Datapack), das Biom ueber den Biom-Rauschgenerator geprueft (ohne Chunk) und mit dem Wissen des
 * Planers abgeglichen: gebaut → genaue Stelle, verworfen → uebersprungen, noch nicht erzeugt → voraussichtliche Stelle.
 * Das dauert Millisekunden.
 */
public final class SiteLocator implements org.bukkit.event.Listener {

    /** Ergebnis: Ort (genau, wenn gebaut) und ob er schon steht. */
    public record Hit(SiteType type, int x, int y, int z, boolean built, Site site) {
        public double distance(double fx, double fz) {
            return Math.hypot(this.x - fx, this.z - fz);
        }
    }

    record SpreadSet(int spacing, int separation, int salt, SiteType exclusion, int exclusionChunks) {}

    private final JavaPlugin plugin;
    private final SiteManager sites;
    private final Map<SiteType, SpreadSet> sets = new EnumMap<>(SiteType.class);
    private final Map<SiteType, Tag<Biome>> biomeTags = new EnumMap<>(SiteType.class);
    /** 0.30 (Phase 5): eigene Raster und Biome im Nether. */
    private final Map<SiteType, SpreadSet> netherSets = new EnumMap<>(SiteType.class);
    private final Map<SiteType, Tag<Biome>> netherTags = new EnumMap<>(SiteType.class);

    public SiteLocator(JavaPlugin plugin, SiteManager sites) {
        this.plugin = plugin;
        this.sites = sites;
        for (SiteType t : SiteType.values()) {
            putIfPresent(this.sets, t, readSet(t.structure));
            putIfPresent(this.biomeTags, t, readTag(t.structure));
            if (t.netherStructure != null) {
                putIfPresent(this.netherSets, t, readSet(t.netherStructure));
                putIfPresent(this.netherTags, t, readTag(t.netherStructure));
            }
        }
    }

    /** 0.34: Raster dieses Ortstyps im Nether (oder null). */
    SpreadSet netherSet(SiteType type) {
        return this.netherSets.get(type);
    }

    /** 0.34: Biome dieses Ortstyps im Nether (oder null = ueberall). */
    Tag<Biome> netherTag(SiteType type) {
        return this.netherTags.get(type);
    }

    /** 0.35: Raster dieses Ortstyps in der Oberwelt (oder null). */
    SpreadSet overworldSet(SiteType type) {
        return this.sets.get(type);
    }

    /** 0.35: Biome dieses Ortstyps in der Oberwelt (oder null = ueberall). */
    Tag<Biome> overworldTag(SiteType type) {
        return this.biomeTags.get(type);
    }

    /** Entsteht dieser Ortstyp von selbst (gibt es ein Strukturraster im Datapack)? Das Kloster vorerst nicht. */
    public boolean natural(SiteType type) {
        return this.sets.get(type) != null;
    }

    private static <V> void putIfPresent(Map<SiteType, V> map, SiteType t, V v) {
        if (v != null) map.put(t, v);
    }

    /** Raster in dieser Welt: Oberwelt oder (0.30) Nether, sonst keins. */
    private SpreadSet setFor(World w, SiteType type) {
        return switch (Realm.of(w)) {
            case OVERWORLD -> this.sets.get(type);
            case NETHER -> this.netherSets.get(type);
            default -> null;
        };
    }

    /**
     * Naechster Ort dieses Typs um (x, z), hoechstens {@code maxBlocks} entfernt; null, wenn keiner.
     * Gebaute Orte (auch alte und von Hand angelegte) gehen vor; sonst die naechste Stelle, an der der Weltgenerator
     * einen Ort vorschlagen wird und die der Planer nicht verworfen hat.
     */
    public Hit nearest(World w, int x, int z, SiteType type, int maxBlocks) {
        return nearest(w, x, z, type, maxBlocks, null);
    }

    /**
     * GR3: Gesucht wird immer nur in der Welt {@code w}: in der Oberwelt gebaute und vorgeschlagene Orte, im Nether
     * (ab Phase 5) die dort gebauten. {@code exclude} wird uebersprungen (KL3: Friedhof an der eigenen Kirche).
     */
    public Hit nearest(World w, int x, int z, SiteType type, int maxBlocks, Site exclude) {
        if (this.sites.worldgen(w)) {                                       // 0.34: Nether aus den Plaenen, mit Hoehe
            Hit h = this.sites.worldgenFor(w).hit(type, x, z, maxBlocks);
            if (h != null && h.site() != null && h.site() == exclude) h = null;
            // 0.35: angelegte Orte zaehlen mit (alte Orte, angebaute Friedhoefe der Kirchen)
            Site known = builtNear(w, x, z, type, h == null ? maxBlocks : h.distance(x, z), exclude);
            if (known != null) {
                org.bukkit.block.Block b = known.heart();
                return new Hit(type, b.getX(), b.getY(), b.getZ(), true, known);
            }
            return h;
        }
        // 0.36: in anderen Welten entstehen keine neuen Orte mehr, es zaehlen nur angelegte (aus aelteren Versionen)
        Site known = builtNear(w, x, z, type, maxBlocks, exclude);
        if (known == null) return null;
        org.bukkit.block.Block h = known.heart();
        return new Hit(type, h.getX(), h.getY(), h.getZ(), true, known);
    }

    /** Vorgeschlagener Chunk einer Rasterzelle (wie RandomSpreadStructurePlacement, Verteilung linear). */
    static int[] chunkFor(long seed, int regionX, int regionZ, SpreadSet set) {
        java.util.Random r = new java.util.Random(regionX * 341873128712L + regionZ * 132897987541L + seed + set.salt());
        int k = set.spacing() - set.separation();
        int ox = r.nextInt(k), oz = r.nextInt(k);
        return new int[] {regionX * set.spacing() + ox, regionZ * set.spacing() + oz};
    }

    /** 0.32: Entsteht dieser Ortstyp in dieser Welt von selbst? */
    public boolean natural(World w, SiteType type) {
        return setFor(w, type) != null;
    }

    /**
     * 0.30.1: Gebauter Ort dieses Typs in dieser Welt, waagerecht gemessen. Bis 0.30 zaehlte die Entfernung mit
     * Hoehe 64, im Nether liegen Orte aber zwischen 33 und ueber 100.
     */
    public Site builtNear(World w, int x, int z, SiteType type, double maxBlocks, Site exclude) {
        Site best = null;
        double bestD = maxBlocks;
        for (Site s : this.sites.sites()) {
            if (s == exclude || s.type != type || s.world() != w) continue;
            if (s.isOrchard()) continue;                                    // 0.48: Obstgarten ist kein Friedhof (Karten)
            org.bukkit.util.Vector c = s.center();
            double d = Math.hypot(c.getX() - x, c.getZ() - z);
            if (d <= bestD) { bestD = d; best = s; }
        }
        return best;
    }

    static boolean hasCandidateInRange(long seed, SpreadSet other, int cx, int cz, int range) {
        int r0x = Math.floorDiv(cx - range, other.spacing()), r1x = Math.floorDiv(cx + range, other.spacing());
        int r0z = Math.floorDiv(cz - range, other.spacing()), r1z = Math.floorDiv(cz + range, other.spacing());
        for (int i = r0x; i <= r1x; i++) {
            for (int j = r0z; j <= r1z; j++) {
                int[] c = chunkFor(seed, i, j, other);
                if (Math.abs(c[0] - cx) <= range && Math.abs(c[1] - cz) <= range) return true;
            }
        }
        return false;
    }

    // =====================================================================
    // /locate structure forgotten_ruins:... umleiten
    // =====================================================================

    /** Suchweite fuer /locate (Bloecke). */
    public static final int LOCATE_RADIUS = 6400;

    @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.LOW, ignoreCancelled = true)
    public void onCommand(org.bukkit.event.player.PlayerCommandPreprocessEvent event) {
        String[] a = event.getMessage().trim().split("\\s+");
        if (a.length < 3) return;
        String cmd = a[0].toLowerCase(java.util.Locale.ROOT);
        if (!cmd.equals("/locate") && !cmd.equals("/minecraft:locate")) return;
        if (!a[1].equalsIgnoreCase("structure")) return;
        SiteType type = a[2].toLowerCase(java.util.Locale.ROOT).startsWith("forgotten_ruins:") ? SiteType.byName(a[2]) : null;
        if (type == null) return;
        org.bukkit.entity.Player p = event.getPlayer();
        if (!p.hasPermission("minecraft.command.locate")) return;          // Vanilla lehnt ab wie immer
        event.setCancelled(true);
        p.sendMessage(locateMessage(p.getLocation(), type, a[2], LOCATE_RADIUS));
    }

    /** Antwort wie bei Vanilla-/locate, mit Klick zum Teleportieren. */
    public net.kyori.adventure.text.Component locateMessage(org.bukkit.Location from, SiteType type, String name, int radius) {
        long t0 = System.nanoTime();
        Hit h = nearest(from.getWorld(), from.getBlockX(), from.getBlockZ(), type, radius);
        long ms = (System.nanoTime() - t0) / 1_000_000;
        net.kyori.adventure.text.format.NamedTextColor gray = net.kyori.adventure.text.format.NamedTextColor.GRAY;
        if (h == null) {
            Realm realm = Realm.of(from.getWorld());
            String where = realm == Realm.OVERWORLD ? "" : realm == Realm.NETHER
                    ? (type.netherStructure == null ? " Im Nether entsteht dieser Ort (noch) nicht von selbst; gesucht wird nur in dieser Welt."
                    : " Gesucht wird nur im Nether.")
                    : " In dieser Welt gibt es keine Orte.";
            return net.kyori.adventure.text.Component.text("Kein Ort „" + name + "“ im Umkreis von " + radius + " Blöcken gefunden." + where,
                    net.kyori.adventure.text.format.NamedTextColor.RED);
        }
        boolean exact = h.built() || this.sites.worldgen(from.getWorld());   // 0.34: Nether-Plaene kennen die Hoehe
        String y = exact ? String.valueOf(h.y()) : "~";
        String coords = "[" + h.x() + ", " + y + ", " + h.z() + "]";
        net.kyori.adventure.text.Component link = net.kyori.adventure.text.Component.text(coords, net.kyori.adventure.text.format.NamedTextColor.GREEN)
                .clickEvent(net.kyori.adventure.text.event.ClickEvent.suggestCommand("/tp @s " + h.x() + " " + (exact ? h.y() + 1 : "~") + " " + h.z()))
                .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(net.kyori.adventure.text.Component.text("Klicken zum Teleportieren")));
        return net.kyori.adventure.text.Component.text("Der nächste Ort „" + name + "“ ist bei ")
                .append(link)
                .append(net.kyori.adventure.text.Component.text(" (" + Math.round(h.distance(from.getX(), from.getZ())) + " Blöcke entfernt)"))
                .append(net.kyori.adventure.text.Component.text(h.built() ? "" : " – geplant, entsteht mit den Chunks (" + (Realm.of(from.getWorld()) == Realm.NETHER ? "/fr nether tp " : "/fr tp ") + type.id() + ").", gray))
                .append(net.kyori.adventure.text.Component.text(" [" + ms + " ms]", net.kyori.adventure.text.format.NamedTextColor.DARK_GRAY));
    }

    // =====================================================================
    // Datapack lesen
    // =====================================================================

    private SpreadSet readSet(Key key) {
        String name = key.value();
        try (InputStream in = this.plugin.getResource("datapack/data/forgotten_ruins/worldgen/structure_set/" + name + ".json")) {
            if (in == null) return null;
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject pl = o.getAsJsonObject("placement");
            if (!"minecraft:random_spread".equals(pl.get("type").getAsString())) return null;
            SiteType ex = null;
            int exc = 0;
            if (pl.has("exclusion_zone")) {
                JsonObject z = pl.getAsJsonObject("exclusion_zone");
                String other = z.get("other_set").getAsString();
                ex = SiteType.byName(other);
                exc = z.get("chunk_count").getAsInt();
            }
            return new SpreadSet(pl.get("spacing").getAsInt(), pl.get("separation").getAsInt(), pl.get("salt").getAsInt(), ex, exc);
        } catch (Exception e) {
            this.plugin.getLogger().warning("Ortssuche: structure_set " + name + " nicht lesbar: " + e.getMessage());
            return null;
        }
    }

    private Tag<Biome> readTag(Key structure) {
        try {
            Registry<Biome> reg = RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME);
            TagKey<Biome> key = TagKey.create(RegistryKey.BIOME, Key.key("forgotten_ruins", "has_structure/" + structure.value()));
            return reg.hasTag(key) ? reg.getTag(key) : null;
        } catch (Exception e) {
            return null;
        }
    }
}
