package com.playerzin13mv.mpj;

import java.util.Arrays;

/** 36 slots: 0..8 = hotbar, 9..35 = inventario. */
final class Inv {
    final int[] id = new int[36], n = new int[36];

    synchronized int itemAt(int s) { return n[s] > 0 ? id[s] : 0; }

    synchronized int countAt(int s) { return n[s]; }

    /** Retorna o que sobrou (nao coube). */
    synchronized int add(int item, int count) {
        for (int i = 0; i < 36 && count > 0; i++)
            if (n[i] > 0 && id[i] == item && n[i] < Blocks.MAXSTACK) {
                int a = Math.min(count, Blocks.MAXSTACK - n[i]);
                n[i] += a;
                count -= a;
            }
        for (int i = 0; i < 36 && count > 0; i++)
            if (n[i] == 0) {
                id[i] = item;
                int a = Math.min(count, Blocks.MAXSTACK);
                n[i] = a;
                count -= a;
            }
        return count;
    }

    synchronized void take(int slot) {
        if (n[slot] <= 0) return;
        n[slot]--;
        if (n[slot] == 0) id[slot] = 0;
    }
}

final class Recipes {
    static final class R {
        final int w, h, out, cnt;
        final int[] c;
        R(int w, int h, int out, int cnt, int... c) { this.w = w; this.h = h; this.out = out; this.cnt = cnt; this.c = c; }
    }

    static final class L {
        final int out, cnt;
        final int[] in;
        L(int out, int cnt, int... in) { this.out = out; this.cnt = cnt; this.in = in; }
    }

    static final int P = Blocks.PLANKS, S = Blocks.STONE;

    static final R[] SHAPED = {
        new R(1, 2, Blocks.STICK, 4, P, P),
        new R(2, 2, Blocks.TABLE, 1, P, P, P, P),
        new R(2, 2, Blocks.BRICK, 4, S, S, S, S),
    };

    static final L[] SHAPELESS = {
        new L(Blocks.PLANKS, 4, Blocks.LOG),
        new L(Blocks.MOSSY, 1, Blocks.COBBLE, Blocks.LEAVES),
    };

    static boolean sameMulti(int[] in, int[] g) {
        int[] a = in.clone();
        int[] b = new int[a.length];
        int k = 0;
        for (int v : g) if (v != 0) { if (k >= b.length) return false; b[k++] = v; }
        if (k != a.length) return false;
        Arrays.sort(a);
        Arrays.sort(b);
        return Arrays.equals(a, b);
    }

    /** g = ids da grade (gw x gh). Retorna {item, quantidade} ou null. */
    static int[] match(int[] g, int gw, int gh) {
        int minx = gw, miny = gh, maxx = -1, maxy = -1, cnt = 0;
        for (int y = 0; y < gh; y++)
            for (int x = 0; x < gw; x++)
                if (g[y * gw + x] != 0) {
                    cnt++;
                    minx = Math.min(minx, x); maxx = Math.max(maxx, x);
                    miny = Math.min(miny, y); maxy = Math.max(maxy, y);
                }
        if (cnt == 0) return null;
        for (L l : SHAPELESS)
            if (l.in.length == cnt && sameMulti(l.in, g)) return new int[]{l.out, l.cnt};
        int w = maxx - minx + 1, h = maxy - miny + 1;
        int[] sub = new int[w * h];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) sub[y * w + x] = g[(miny + y) * gw + minx + x];
        int[] mir = new int[w * h];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) mir[y * w + x] = sub[y * w + (w - 1 - x)];
        for (R r : SHAPED)
            if (r.w == w && r.h == h && (Arrays.equals(r.c, sub) || Arrays.equals(r.c, mir)))
                return new int[]{r.out, r.cnt};
        return null;
    }
}
