package de.patrick.forgottenruins.site;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Roadmap KO3: Labyrinth einer Kellerebene des Klosters, reine Rechnung ohne Welt (deshalb auch ausserhalb des Servers
 * pruefbar, siehe tools/MazePreview).
 * <p>
 * Raster aus {@code n × n} Zellen. Erzeugt wird ein „perfektes“ Labyrinth mit einer Tiefensuche (lange, verwinkelte
 * Gaenge, jede Zelle erreichbar), danach werden ein paar zusaetzliche Waende geoeffnet: So entstehen Rundwege, auf
 * denen man einer Statue ausweichen kann (Katz und Maus) – oder auf denen sie einem den Weg abschneidet.
 * Zellen mit einer Statue werden zu Kreuzungen (alle vier Waende offen).
 * <p>
 * Gleicher Startwert = gleiches Labyrinth.
 */
public final class MazeGenerator {

    /** Richtungen: 0 = Osten (+x), 1 = Sueden (+z), 2 = Westen, 3 = Norden. */
    public static final int[] DX = {1, 0, -1, 0}, DZ = {0, 1, 0, -1};

    /** Sackgasse: Zelle und Richtung ihres einzigen Ausgangs. */
    public record DeadEnd(int i, int j, int dir, int distance) {}

    public final int n;
    /** east[i][j]: Durchgang zwischen (i, j) und (i + 1, j). */
    public final boolean[][] east;
    /** south[i][j]: Durchgang zwischen (i, j) und (i, j + 1). */
    public final boolean[][] south;
    /** Schritte vom Eingang (Breitensuche), -1 = unerreichbar (kommt nicht vor). */
    public final int[][] distance;
    private final int entryI, entryJ;

    private MazeGenerator(int n, int entryI, int entryJ) {
        this.n = n;
        this.east = new boolean[n][n];
        this.south = new boolean[n][n];
        this.distance = new int[n][n];
        this.entryI = entryI;
        this.entryJ = entryJ;
    }

    /**
     * @param n        Zellen je Seite
     * @param seed     Startwert (je Kloster und Ebene)
     * @param entry    Eingangszelle {i, j}
     * @param loops    Anteil zusaetzlich geoeffneter Waende (0 = keine Rundwege, 0.08 = etwa jede zwoelfte Zelle)
     * @param plazas   Zellen, deren vier Waende ganz offen sind (Statuen), als {i, j}
     */
    public static MazeGenerator generate(int n, long seed, int[] entry, double loops, List<int[]> plazas) {
        MazeGenerator m = new MazeGenerator(n, entry[0], entry[1]);
        Random r = new Random(seed);
        // Tiefensuche (iterativ): bevorzugt geradeaus weiter, das gibt laengere Gaenge als reiner Zufall
        boolean[][] seen = new boolean[n][n];
        ArrayDeque<int[]> stack = new ArrayDeque<>();
        stack.push(new int[] {entry[0], entry[1], -1});
        seen[entry[0]][entry[1]] = true;
        while (!stack.isEmpty()) {
            int[] c = stack.peek();
            List<Integer> dirs = new ArrayList<>(List.of(0, 1, 2, 3));
            Collections.shuffle(dirs, r);
            if (c[2] >= 0 && r.nextDouble() < 0.2) {                     // manchmal geradeaus bevorzugen
                dirs.remove(Integer.valueOf(c[2]));
                dirs.addFirst(c[2]);
            }
            boolean moved = false;
            for (int d : dirs) {
                int ni = c[0] + DX[d], nj = c[1] + DZ[d];
                if (ni < 0 || nj < 0 || ni >= n || nj >= n || seen[ni][nj]) continue;
                m.open(c[0], c[1], d);
                seen[ni][nj] = true;
                stack.push(new int[] {ni, nj, d});
                moved = true;
                break;
            }
            if (!moved) stack.pop();
        }
        // Rundwege: zufaellige geschlossene Innenwaende oeffnen
        int extra = (int) Math.round(loops * n * n);
        for (int tries = 0; extra > 0 && tries < extra * 40; tries++) {
            int i = r.nextInt(n), j = r.nextInt(n), d = r.nextInt(2);
            if (d == 0 && i < n - 1 && !m.east[i][j]) { m.east[i][j] = true; extra--; }
            else if (d == 1 && j < n - 1 && !m.south[i][j]) { m.south[i][j] = true; extra--; }
        }
        for (int[] p : plazas) for (int d = 0; d < 4; d++) m.open(p[0], p[1], d);
        m.measure();
        return m;
    }

    /**
     * Labyrinth aus dem Bauplan (0.23, fest in der Vorlage): {@code bits} sind erst die n·n Ost-Durchgaenge
     * (Index i·n + j), dann die n·n Sued-Durchgaenge, je '1' = offen.
     */
    public static MazeGenerator fromBits(int n, String bits, int[] entry) {
        MazeGenerator m = new MazeGenerator(n, entry[0], entry[1]);
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                m.east[i][j] = bits.charAt(i * n + j) == '1';
                m.south[i][j] = bits.charAt(n * n + i * n + j) == '1';
            }
        }
        m.measure();
        return m;
    }

    /** Kammern (2 x 2 Zellen, linke obere Zelle) ganz oeffnen und die Abstaende neu rechnen. */
    public MazeGenerator withRooms(List<int[]> rooms) {
        for (int[] r : rooms) {
            this.east[r[0]][r[1]] = true;
            this.east[r[0]][r[1] + 1] = true;
            this.south[r[0]][r[1]] = true;
            this.south[r[0] + 1][r[1]] = true;
        }
        measure();
        return this;
    }

    /** Wand zwischen Zelle (i, j) und ihrem Nachbarn in Richtung d oeffnen (am Rand: nichts). */
    public void open(int i, int j, int d) {
        int ni = i + DX[d], nj = j + DZ[d];
        if (ni < 0 || nj < 0 || ni >= this.n || nj >= this.n) return;
        switch (d) {
            case 0 -> this.east[i][j] = true;
            case 1 -> this.south[i][j] = true;
            case 2 -> this.east[ni][j] = true;
            default -> this.south[i][nj] = true;
        }
    }

    public boolean isOpen(int i, int j, int d) {
        int ni = i + DX[d], nj = j + DZ[d];
        if (ni < 0 || nj < 0 || ni >= this.n || nj >= this.n) return false;
        return switch (d) {
            case 0 -> this.east[i][j];
            case 1 -> this.south[i][j];
            case 2 -> this.east[ni][j];
            default -> this.south[i][nj];
        };
    }

    public int degree(int i, int j) {
        int k = 0;
        for (int d = 0; d < 4; d++) if (isOpen(i, j, d)) k++;
        return k;
    }

    private void measure() {
        for (int[] row : this.distance) java.util.Arrays.fill(row, -1);
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(new int[] {this.entryI, this.entryJ});
        this.distance[this.entryI][this.entryJ] = 0;
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int d = 0; d < 4; d++) {
                if (!isOpen(c[0], c[1], d)) continue;
                int ni = c[0] + DX[d], nj = c[1] + DZ[d];
                if (this.distance[ni][nj] >= 0) continue;
                this.distance[ni][nj] = this.distance[c[0]][c[1]] + 1;
                q.add(new int[] {ni, nj});
            }
        }
    }

    /** Alle erreichbar? (Selbsttest) */
    public boolean connected() {
        for (int[] row : this.distance) for (int v : row) if (v < 0) return false;
        return true;
    }

    /** Sackgassen (genau ein Ausgang), ohne die Zellen in {@code skip} (Schluessel {@link #key}). Weit entfernte zuerst. */
    public List<DeadEnd> deadEnds(Set<Integer> skip) {
        List<DeadEnd> out = new ArrayList<>();
        for (int i = 0; i < this.n; i++) {
            for (int j = 0; j < this.n; j++) {
                if (skip.contains(key(i, j)) || degree(i, j) != 1) continue;
                int dir = 0;
                for (int d = 0; d < 4; d++) if (isOpen(i, j, d)) dir = d;
                out.add(new DeadEnd(i, j, dir, this.distance[i][j]));
            }
        }
        out.sort((a, b) -> Integer.compare(b.distance(), a.distance()));
        return out;
    }

    /**
     * Sackgassen fuer Truhen: aus der entfernteren Haelfte zufaellig {@code count} Stueck, nicht direkt nebeneinander.
     */
    public List<DeadEnd> chestSpots(Set<Integer> skip, int count, long seed) {
        List<DeadEnd> all = deadEnds(skip);
        if (all.isEmpty() || count <= 0) return List.of();
        List<DeadEnd> far = new ArrayList<>(all.subList(0, Math.max(Math.min(all.size(), count), (all.size() + 1) / 2)));
        Collections.shuffle(far, new Random(seed ^ 0x5DEECE66DL));
        List<DeadEnd> out = new ArrayList<>();
        for (DeadEnd d : far) {
            boolean close = false;
            for (DeadEnd o : out) if (Math.abs(o.i() - d.i()) + Math.abs(o.j() - d.j()) < 3) close = true;
            if (close) continue;
            out.add(d);
            if (out.size() >= count) break;
        }
        return out;
    }

    public static int key(int i, int j) {
        return i * 1000 + j;
    }

    /** Textbild fuer Tests und /fr site maze: # Wand, Leerzeichen Gang. */
    public String ascii(Set<Integer> marks, char mark) {
        int w = this.n * 2 + 1;
        char[][] g = new char[w][w];
        for (char[] row : g) java.util.Arrays.fill(row, '#');
        for (int i = 0; i < this.n; i++) {
            for (int j = 0; j < this.n; j++) {
                g[2 * j + 1][2 * i + 1] = marks != null && marks.contains(key(i, j)) ? mark : ' ';
                if (isOpen(i, j, 0)) g[2 * j + 1][2 * i + 2] = ' ';
                if (isOpen(i, j, 1)) g[2 * j + 2][2 * i + 1] = ' ';
            }
        }
        StringBuilder sb = new StringBuilder();
        for (char[] row : g) sb.append(row).append('\n');
        return sb.toString();
    }
}
