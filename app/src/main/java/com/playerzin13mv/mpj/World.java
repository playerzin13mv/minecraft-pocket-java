package com.playerzin13mv.mpj;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

class Chunk {
    static final int H = 64;
    final int cx, cz;
    final byte[] b = new byte[16 * H * 16];
    final int[] hm = new int[256];
    volatile boolean dirty = true, modified;
    final AtomicReference<float[]> pending = new AtomicReference<>();
    int vbo, vcount; // so na thread do GL

    Chunk(int cx, int cz) { this.cx = cx; this.cz = cz; }
}

class World {
    final ConcurrentHashMap<Long, Chunk> chunks = new ConcurrentHashMap<>();
    final int seed;
    final Noise tn, fo, ca, cb, cc, ce;
    volatile int pcx, pcz;
    final Worker worker = new Worker();

    World(int seed) {
        this.seed = seed;
        tn = new Noise(seed);
        fo = new Noise(seed + 11);
        ca = new Noise(seed + 23);
        cb = new Noise(seed + 37);
        cc = new Noise(seed + 51);
        ce = new Noise(seed + 67);
    }

    static long key(int cx, int cz) { return ((long) cx << 32) ^ (cz & 0xffffffffL); }

    Chunk chunk(int cx, int cz) { return chunks.get(key(cx, cz)); }

    int get(int x, int y, int z) {
        if (y < 0 || y >= Chunk.H) return 0;
        Chunk c = chunk(x >> 4, z >> 4);
        if (c == null) return 0;
        return c.b[(y * 16 + (z & 15)) * 16 + (x & 15)];
    }

    boolean solid(int x, int y, int z) {
        if (y < 0) return true;
        if (y >= Chunk.H) return false;
        Chunk c = chunk(x >> 4, z >> 4);
        if (c == null) return true;
        return c.b[(y * 16 + (z & 15)) * 16 + (x & 15)] != 0;
    }

    void dirty(int cx, int cz) {
        Chunk n = chunk(cx, cz);
        if (n != null) n.dirty = true;
    }

    void set(int x, int y, int z, int t) {
        if (y < 0 || y >= Chunk.H) return;
        int cx = x >> 4, cz = z >> 4;
        Chunk c = chunk(cx, cz);
        if (c == null) return;
        int lx = x & 15, lz = z & 15;
        c.b[(y * 16 + lz) * 16 + lx] = (byte) t;
        c.modified = true;
        c.dirty = true;
        int i = lz * 16 + lx;
        if (t != 0 && t != Blocks.LEAVES) {
            if (y > c.hm[i]) c.hm[i] = y;
        } else if (y == c.hm[i]) {
            int yy = y - 1;
            while (yy >= 0) {
                int q = c.b[(yy * 16 + lz) * 16 + lx];
                if (q != 0 && q != Blocks.LEAVES) break;
                yy--;
            }
            c.hm[i] = yy;
        }
        if (lx == 0) dirty(cx - 1, cz);
        if (lx == 15) dirty(cx + 1, cz);
        if (lz == 0) dirty(cx, cz - 1);
        if (lz == 15) dirty(cx, cz + 1);
    }

    int topY(int x, int z) {
        Chunk c = chunk(x >> 4, z >> 4);
        if (c == null) return 0;
        return c.hm[(z & 15) * 16 + (x & 15)];
    }

    // ---------- geracao ----------
    int height(int x, int z) {
        float n = tn.fbm2(x * 0.011f, z * 0.011f, 4);
        float m = tn.n2(x * 0.0035f + 57f, z * 0.0035f + 91f);
        float h = 24 + (n - 0.5f) * 36 + Math.max(0f, m - 0.55f) * 60;
        return Math.max(5, Math.min(56, (int) h));
    }

    boolean open(int x, int z) { return ce.n2(x * 0.02f, z * 0.02f) > 0.8f; }

    boolean carved(int x, int y, int z) {
        if (y < 3) return false;
        float a = ca.n3(x * 0.045f, y * 0.07f, z * 0.045f);
        float b = cb.n3(x * 0.045f, y * 0.07f, z * 0.045f);
        if (Math.abs(a - .5f) < 0.04f && Math.abs(b - .5f) < 0.04f) return true;
        return y < 36 && cc.n3(x * 0.022f, y * 0.035f, z * 0.022f) > 0.74f;
    }

    boolean treeAt(int x, int z) {
        if (Math.abs(x - 8) <= 5 && Math.abs(z - 8) <= 5) return false;
        float dens = 0.003f + 0.12f * Math.max(0f, fo.n2(x * 0.02f, z * 0.02f) - 0.5f);
        if (Noise.rnd(x, 3, z, seed) >= dens) return false;
        int h = height(x, z);
        if (h > 50) return false;
        return !(open(x, z) && carved(x, h, z));
    }

    void put(Chunk c, int x, int y, int z, int t, boolean force) {
        int lx = x - c.cx * 16, lz = z - c.cz * 16;
        if (lx < 0 || lz < 0 || lx >= 16 || lz >= 16 || y < 0 || y >= Chunk.H) return;
        int i = (y * 16 + lz) * 16 + lx;
        if (force || c.b[i] == 0) c.b[i] = (byte) t;
    }

    void plant(Chunk c, int tx, int tz) {
        int h = height(tx, tz);
        int th = 4 + (int) (Noise.rnd(tx, 4, tz, seed) * 3);
        int top = h + th;
        for (int ly = top - 2; ly <= top + 1; ly++) {
            int r = ly >= top ? 1 : 2;
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) == r && Math.abs(dz) == r
                        && (ly >= top || Noise.rnd(tx + dx, ly, tz + dz, seed + 5) < 0.5f)) continue;
                    put(c, tx + dx, ly, tz + dz, Blocks.LEAVES, false);
                }
        }
        for (int y = h + 1; y <= top; y++) put(c, tx, y, tz, Blocks.LOG, true);
    }

    Chunk generate(int cx, int cz) {
        Chunk c = new Chunk(cx, cz);
        int bx = cx * 16, bz = cz * 16;
        for (int lz = 0; lz < 16; lz++)
            for (int lx = 0; lx < 16; lx++) {
                int x = bx + lx, z = bz + lz, h = height(x, z);
                int limit = open(x, z) ? h : h - 4;
                for (int y = 0; y <= h; y++) {
                    int t = y == 0 ? Blocks.BEDROCK : y == h ? Blocks.GRASS
                        : y >= h - 3 ? Blocks.DIRT : Blocks.STONE;
                    if (y > 2 && y <= limit && carved(x, y, z)) t = 0;
                    c.b[(y * 16 + lz) * 16 + lx] = (byte) t;
                }
            }
        for (int tx = bx - 2; tx < bx + 18; tx++)
            for (int tz = bz - 2; tz < bz + 18; tz++)
                if (treeAt(tx, tz)) plant(c, tx, tz);
        for (int lz = 0; lz < 16; lz++)
            for (int lx = 0; lx < 16; lx++) {
                int y = Chunk.H - 1;
                while (y >= 0) {
                    int t = c.b[(y * 16 + lz) * 16 + lx];
                    if (t != 0 && t != Blocks.LEAVES) break;
                    y--;
                }
                c.hm[lz * 16 + lx] = y;
            }
        return c;
    }

    boolean ready(Chunk c) {
        return chunk(c.cx + 1, c.cz) != null && chunk(c.cx - 1, c.cz) != null
            && chunk(c.cx, c.cz + 1) != null && chunk(c.cx, c.cz - 1) != null;
    }

    boolean tick(Mesher m, int R) {
        int pc = pcx, pz = pcz;
        int genD = Integer.MAX_VALUE, gx = 0, gz = 0;
        int dirD = Integer.MAX_VALUE;
        Chunk dirC = null;
        int lim = (R + 1) * (R + 1);
        for (int dx = -(R + 1); dx <= R + 1; dx++)
            for (int dz = -(R + 1); dz <= R + 1; dz++) {
                int d = dx * dx + dz * dz;
                if (d > lim) continue;
                Chunk c = chunk(pc + dx, pz + dz);
                if (c == null) {
                    if (d < genD) { genD = d; gx = pc + dx; gz = pz + dz; }
                } else if (c.dirty && d <= R * R && d < dirD && ready(c)) {
                    dirD = d; dirC = c;
                }
            }
        if (dirC != null && dirD <= 2) { mesh(m, dirC); return true; }
        if (genD != Integer.MAX_VALUE) {
            chunks.put(key(gx, gz), generate(gx, gz));
            return true;
        }
        if (dirC != null) { mesh(m, dirC); return true; }
        return false;
    }

    void mesh(Mesher m, Chunk c) {
        c.dirty = false;
        c.pending.set(m.build(this, c));
    }

    class Worker extends Thread {
        volatile boolean running = true;
        volatile int radius = 5;

        Worker() { setDaemon(true); }

        @Override public void run() {
            Mesher m = new Mesher();
            while (running) {
                try {
                    if (!tick(m, radius)) Thread.sleep(25);
                } catch (InterruptedException e) {
                    return;
                } catch (Throwable t) {
                    try { Thread.sleep(50); } catch (InterruptedException e) { return; }
                }
            }
        }
    }
}
