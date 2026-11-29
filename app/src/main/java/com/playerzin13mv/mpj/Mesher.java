package com.playerzin13mv.mpj;

import java.util.Arrays;

final class Mesher {
    static final int[][] N = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    static final float[][] Q = {
        {1, 0, 1, 1, 0, 0, 1, 1, 0, 1, 1, 1},
        {0, 0, 0, 0, 0, 1, 0, 1, 1, 0, 1, 0},
        {0, 1, 1, 1, 1, 1, 1, 1, 0, 0, 1, 0},
        {0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1},
        {0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1, 1},
        {1, 0, 0, 0, 0, 0, 0, 1, 0, 1, 1, 0}};
    static final float[] SH = {.8f, .8f, 1f, .55f, .7f, .7f};
    static final int[] TRI = {0, 1, 2, 0, 2, 3};
    static final float[][] UVC = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};

    float[] buf = new float[1 << 15];
    int n;
    Chunk c, ec, wc, sc, nc;

    int blk(int x, int y, int z) {
        if (y < 0) return 3;
        if (y >= Chunk.H) return 0;
        Chunk t;
        if (x < 0) t = wc; else if (x >= 16) t = ec;
        else if (z < 0) t = nc; else if (z >= 16) t = sc; else t = c;
        if (t == null) return 3;
        return t.b[(y * 16 + (z & 15)) * 16 + (x & 15)];
    }

    int hmAt(int x, int z) {
        Chunk t;
        if (x < 0) t = wc; else if (x >= 16) t = ec;
        else if (z < 0) t = nc; else if (z >= 16) t = sc; else t = c;
        if (t == null) return -1;
        return t.hm[(z & 15) * 16 + (x & 15)];
    }

    void vtx(float x, float y, float z, float u, float v, float s) {
        if (n + 8 > buf.length) buf = Arrays.copyOf(buf, buf.length * 2);
        buf[n++] = x; buf[n++] = y; buf[n++] = z;
        buf[n++] = u; buf[n++] = v;
        buf[n++] = s; buf[n++] = s; buf[n++] = s;
    }

    float[] build(World w, Chunk ch) {
        c = ch;
        ec = w.chunk(ch.cx + 1, ch.cz);
        wc = w.chunk(ch.cx - 1, ch.cz);
        sc = w.chunk(ch.cx, ch.cz + 1);
        nc = w.chunk(ch.cx, ch.cz - 1);
        n = 0;
        int ox = ch.cx * 16, oz = ch.cz * 16;
        float cs = 1f / Textures.COLS;
        for (int y = 0; y < Chunk.H; y++)
            for (int z = 0; z < 16; z++)
                for (int x = 0; x < 16; x++) {
                    int t = ch.b[(y * 16 + z) * 16 + x];
                    if (t == 0) continue;
                    for (int f = 0; f < 6; f++) {
                        int nx = x + N[f][0], ny = y + N[f][1], nz = z + N[f][2];
                        int o = blk(nx, ny, nz);
                        if (o != 0 && o != Blocks.LEAVES) continue;
                        float light = ny > hmAt(nx, nz) ? 1f : .42f;
                        float s = SH[f] * light;
                        int tile = Blocks.TILE[t][f == 2 ? 0 : (f == 3 ? 1 : 2)];
                        float u0 = (tile % Textures.COLS) * cs + Textures.EPS;
                        float u1 = (tile % Textures.COLS + 1) * cs - Textures.EPS;
                        float v0 = (tile / Textures.COLS) * cs + Textures.EPS;
                        float v1 = (tile / Textures.COLS + 1) * cs - Textures.EPS;
                        float[] q = Q[f];
                        for (int k : TRI)
                            vtx(ox + x + q[k * 3], y + q[k * 3 + 1], oz + z + q[k * 3 + 2],
                                u0 + UVC[k][0] * (u1 - u0), v0 + UVC[k][1] * (v1 - v0), s);
                    }
                }
        return Arrays.copyOf(buf, n);
    }
}
