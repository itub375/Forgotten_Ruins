package de.patrick.forgottenruins.site;

import org.bukkit.World;

import java.lang.reflect.Method;

/**
 * 0.34: Nether-Gelaende aus dem Rauschen des Weltgenerators, ohne Chunks ({@code ChunkGenerator#getBaseColumn}, wie
 * Minecraft selbst es fuer Doerfer und andere Strukturen nutzt).
 * <p>
 * Die Paper-API bietet dafuer nichts. Statt das Plugin mit paperweight an genau eine Server-Version zu binden, ruft
 * diese Klasse die (seit 1.20.5 lesbar benannten) Server-Methoden ueber Reflexion auf. Fehlt eine davon nach einem
 * Update, meldet {@link NetherTerrain#create} das einmal im Log, und der Planer plant ohne Gelaende weiter (feste
 * Hoehe, Gewoelbe wird ausgehoehlt). Nichts bricht, es wird nur weniger schoen.
 * <p>
 * Threadsicher: {@code getBaseColumn} legt je Aufruf eigene Rauschdaten an und wird von Minecraft selbst auf den
 * Generierungs-Threads benutzt.
 */
final class NoiseNetherTerrain implements NetherTerrain {

    private final Object level;
    private final Object generator;
    private final Object randomState;
    private final Method baseColumn;
    private final Method getBlock;
    private final Method isAir;
    private final Method fluidState;
    private final Method fluidEmpty;
    private final Method fluidType;
    private final int minY, height;
    /** 0.35: ChunkGenerator.getBaseHeight und die Hoehenkarten OCEAN_FLOOR_WG / WORLD_SURFACE_WG (oder null). */
    private Method baseHeight;
    private Object oceanFloor, worldSurface;

    NoiseNetherTerrain(World w) throws ReflectiveOperationException {
        this.level = w.getClass().getMethod("getHandle").invoke(w);
        Object source = call(this.level, "getChunkSource");
        this.generator = call(source, "getGenerator");
        this.randomState = call(source, "randomState");
        Method base = null;
        for (Method m : this.generator.getClass().getMethods()) {
            if (m.getName().equals("getBaseColumn") && m.getParameterCount() == 4) {
                base = m;
                break;
            }
        }
        if (base == null) throw new NoSuchMethodException("ChunkGenerator.getBaseColumn");
        this.baseColumn = base;
        this.minY = intCall(this.level, "getMinY", "getMinBuildHeight");
        this.height = intCall(this.level, "getHeight");
        Object col = this.baseColumn.invoke(this.generator, 0, 0, this.level, this.randomState);
        this.getBlock = col.getClass().getMethod("getBlock", int.class);
        Object state = this.getBlock.invoke(col, 64);
        this.isAir = state.getClass().getMethod("isAir");
        this.fluidState = state.getClass().getMethod("getFluidState");
        Object fluid = this.fluidState.invoke(state);
        this.fluidEmpty = fluid.getClass().getMethod("isEmpty");
        this.fluidType = fluid.getClass().getMethod("getType");
        try {
            for (Method m : this.generator.getClass().getMethods()) {
                if (m.getName().equals("getBaseHeight") && m.getParameterCount() == 5) {
                    this.baseHeight = m;
                    break;
                }
            }
            Class<?> types = this.baseHeight.getParameterTypes()[2];
            this.oceanFloor = types.getField("OCEAN_FLOOR_WG").get(null);
            this.worldSurface = types.getField("WORLD_SURFACE_WG").get(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            this.baseHeight = null;                                       // dann ueber die ganze Spalte
        }
    }

    @Override
    public int[] surface(int x, int z) {
        try {
            if (this.baseHeight != null) {
                int floor = (int) this.baseHeight.invoke(this.generator, x, z, this.oceanFloor, this.level, this.randomState) - 1;
                int top = (int) this.baseHeight.invoke(this.generator, x, z, this.worldSurface, this.level, this.randomState) - 1;
                return new int[] {floor, Math.max(floor, top)};
            }
            Column c = column(x, z);
            if (c == null) return null;
            int floor = c.minY() - 1, top = c.minY() - 1;
            for (int y = c.minY() + c.solid().length - 1; y >= c.minY(); y--) {
                if (top < c.minY() && !c.air(y)) top = y;
                if (c.solid(y)) { floor = y; break; }
            }
            return new int[] {floor, Math.max(floor, top)};
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static Object call(Object o, String name) throws ReflectiveOperationException {
        return o.getClass().getMethod(name).invoke(o);
    }

    private static int intCall(Object o, String... names) throws ReflectiveOperationException {
        for (String n : names) {
            try {
                return (int) o.getClass().getMethod(n).invoke(o);
            } catch (NoSuchMethodException ignored) {
                // naechsten Namen versuchen
            }
        }
        throw new NoSuchMethodException(String.join("/", names));
    }

    @Override
    public Column column(int x, int z) {
        try {
            Object col = this.baseColumn.invoke(this.generator, x, z, this.level, this.randomState);
            boolean[] solid = new boolean[this.height], lava = new boolean[this.height];
            for (int i = 0; i < this.height; i++) {
                Object s = this.getBlock.invoke(col, this.minY + i);
                if ((boolean) this.isAir.invoke(s)) continue;
                Object f = this.fluidState.invoke(s);
                if ((boolean) this.fluidEmpty.invoke(f)) {
                    solid[i] = true;
                } else {
                    lava[i] = this.fluidType.invoke(f).getClass().getName().contains("Lava");
                }
            }
            return new Column(this.minY, solid, lava);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    @Override
    public String describe() {
        return "aus dem Weltgenerator (" + this.generator.getClass().getSimpleName() + ")";
    }
}
