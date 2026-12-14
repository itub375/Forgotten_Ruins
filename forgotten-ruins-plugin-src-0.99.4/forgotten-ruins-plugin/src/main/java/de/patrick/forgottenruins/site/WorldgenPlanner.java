package de.patrick.forgottenruins.site;

import java.util.Collection;
import java.util.List;

/**
 * 0.35: Planer einer Welt, deren Orte mit der Weltgenerierung entstehen ({@link NetherPlanner} fuer den Nether,
 * {@link OverworldPlanner} fuer die Oberwelt). {@link WorldgenSites} fragt hier nach den Plaenen und laesst bauen.
 */
interface WorldgenPlanner {

    /** Alle Plaene, die diesen Chunk beruehren. Threadsicher. */
    List<WorldgenPlan> touching(int chunkX, int chunkZ);

    /** Naechster Plan dieses Typs um (x, z), hoechstens {@code max} Bloecke entfernt, sonst null. */
    WorldgenPlan nearest(SiteType t, double x, double z, int max);

    /** Alle schon berechneten Plaene. */
    List<WorldgenPlan> known();

    /** Plan um diese Stelle (Befehl zum Testen), oder null. */
    WorldgenPlan manual(SiteType t, int x, int z);

    /** Ortstypen, die in dieser Welt entstehen. */
    Collection<SiteType> types();

    boolean terrainKnown();

    /** Den Ausschnitt dieses Chunks bauen. Rueckgabe: gesetzte Bloecke. */
    int build(WorldgenPlan p, BlockCanvas c, int chunkX, int chunkZ);

    void markDirty();

    void save();
}
