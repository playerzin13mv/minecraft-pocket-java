package com.playerzin13mv.mpj;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import java.io.InputStream;
import java.util.Arrays;

final class Textures {
    static final int T = 16, COLS = 8;
    static final float EPS = .0005f;
    static final String[] WOOLF = {null, "orange", "magenta", "light_blue", "yellow", "lime",
        "pink", "gray", "silver", "cyan", "purple", "blue", "brown", "green", "red", "black"};

    static int[] load(AssetManager am, String name) {
        try {
            InputStream in = am.open("blocks/" + name + ".png");
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            Bitmap b = BitmapFactory.decodeStream(in, null, o);
            in.close();
            if (b == null) return null;
            if (b.getWidth() != T || b.getHeight() != T) b = Bitmap.createScaledBitmap(b, T, T, false);
            int[] px = new int[T * T];
            b.getPixels(px, 0, T, 0, 0, T, T);
            return px;
        } catch (Exception e) {
            return null;
        }
    }

    static int[] solid(int color) {
        int[] p = new int[T * T];
        Arrays.fill(p, color);
        return p;
    }

    static int[] orSolid(int[] a, int color) { return a != null ? a : solid(color); }

    static int rgb(float r, float g, float b) {
        int ri = Math.max(0, Math.min(255, (int) r));
        int gi = Math.max(0, Math.min(255, (int) g));
        int bi = Math.max(0, Math.min(255, (int) b));
        return 0xFF000000 | (ri << 16) | (gi << 8) | bi;
    }

    static int dark(int c, float k) { return rgb(Color.red(c) * k, Color.green(c) * k, Color.blue(c) * k); }

    static void tint(int[] p, float tr, float tg, float tb) {
        for (int i = 0; i < p.length; i++) {
            int c = p[i];
            p[i] = rgb(Color.red(c) * tr, Color.green(c) * tg, Color.blue(c) * tb);
        }
    }

    static Bitmap atlas(AssetManager am) {
        int[][] t = new int[COLS * COLS][];

        int[] grass = load(am, "grass_top");
        if (grass == null) grass = solid(0xFF5E9E34); else tint(grass, .62f, 1.0f, .36f);
        t[0] = grass;

        int[] dirt = orSolid(load(am, "dirt"), 0xFF866043);
        t[2] = dirt;
        int[] side = dirt.clone();
        for (int y = 0; y < 4; y++)
            for (int x = 0; x < T; x++)
                if (y < 3 || Noise.rnd(x, y, 7, 11) < .5f) side[y * T + x] = grass[y * T + x];
        t[1] = side;

        t[3] = orSolid(load(am, "stone"), 0xFF7D7D7D);
        t[4] = orSolid(load(am, "cobblestone"), 0xFF757575);
        int[] planks = orSolid(load(am, "planks_oak"), 0xFF9C7F4E);
        t[5] = planks;

        int[] log = new int[T * T];
        for (int y = 0; y < T; y++)
            for (int x = 0; x < T; x++) {
                float s = .75f + .35f * Noise.rnd(x, 0, 3, 5);
                float n = .9f + .2f * Noise.rnd(x, y, 4, 6);
                float k = s * n;
                log[y * T + x] = rgb(104 * k, 80 * k, 48 * k);
            }
        t[6] = log;
        t[7] = orSolid(load(am, "log_oak_top"), 0xFF9A7D4D);

        int[] leaves = new int[T * T];
        for (int y = 0; y < T; y++)
            for (int x = 0; x < T; x++) {
                if (Noise.rnd(x, y, 1, 9) < .15f) { leaves[y * T + x] = 0; continue; }
                float v = .7f + .6f * Noise.rnd(x, y, 2, 9);
                leaves[y * T + x] = rgb(45 * v, 110 * v, 35 * v);
            }
        t[8] = leaves;

        t[9] = orSolid(load(am, "sand"), 0xFFD9D29E);
        t[10] = orSolid(load(am, "gravel"), 0xFF887E7D);

        int[] bed = new int[T * T];
        for (int y = 0; y < T; y++)
            for (int x = 0; x < T; x++) {
                float v = Noise.rnd(x, y, 5, 3);
                float g = 45 + 55 * v;
                bed[y * T + x] = rgb(g, g, g);
            }
        t[11] = bed;

        t[12] = orSolid(load(am, "brick"), 0xFF96594B);
        t[13] = orSolid(load(am, "cobblestone_mossy"), 0xFF6E7F62);
        t[14] = orSolid(load(am, "diamond_block"), 0xFF62EDE4);
        t[15] = orSolid(load(am, "gold_block"), 0xFFF9EC4E);
        t[16] = orSolid(load(am, "iron_block"), 0xFFDBDBDB);
        t[17] = orSolid(load(am, "lapis_block"), 0xFF1F4A9C);
        t[18] = orSolid(load(am, "end_stone"), 0xFFDDDF9E);
        t[19] = orSolid(load(am, "netherrack"), 0xFF6F3636);
        t[20] = orSolid(load(am, "glowstone"), 0xFFAB8654);
        t[21] = orSolid(load(am, "sponge"), 0xFFC4C34A);

        // mesa de trabalho (gerada)
        int[] tt = planks.clone();
        int[] ts = planks.clone();
        for (int y = 0; y < T; y++)
            for (int x = 0; x < T; x++) {
                boolean edge = x < 2 || x > 13 || y < 2 || y > 13;
                boolean grid = (x == 7 || x == 8 || y == 7 || y == 8);
                if (edge) tt[y * T + x] = dark(planks[y * T + x], .55f);
                else if (grid) tt[y * T + x] = dark(planks[y * T + x], .72f);
                if (y < 4) ts[y * T + x] = dark(planks[y * T + x], .5f);
                if (y >= 6 && y <= 12 && x >= 3 && x <= 5) ts[y * T + x] = 0xFF8C8C8C;
                if (y >= 7 && y <= 9 && x >= 9 && x <= 12) ts[y * T + x] = 0xFFD8D8D8;
            }
        t[22] = tt;
        t[23] = ts;
        t[24] = ts;

        // graveto (gerado)
        int[] st = new int[T * T];
        for (int i = 2; i <= 13; i++) {
            st[(15 - i) * T + i] = 0xFF8A6A3A;
            if (i + 1 < T) st[(15 - i) * T + i + 1] = 0xFF6B4F27;
        }
        t[25] = st;

        // la (16 cores)
        for (int i = 0; i < 16; i++) {
            if (i == 0) {
                int[] w = load(am, "wool_colored_silver");
                if (w == null) w = solid(0xFFDDDDDD); else tint(w, 1.3f, 1.3f, 1.3f);
                t[26] = w;
            } else {
                t[26 + i] = orSolid(load(am, "wool_colored_" + WOOLF[i]), 0xFF888888);
            }
        }

        t[63] = solid(0xFFFFFFFF);

        Bitmap atlas = Bitmap.createBitmap(COLS * T, COLS * T, Bitmap.Config.ARGB_8888);
        for (int i = 0; i < COLS * COLS; i++) {
            if (t[i] == null) t[i] = i < 42 ? solid(0xFFFF00FF) : new int[T * T];
            atlas.setPixels(t[i], 0, T, (i % COLS) * T, (i / COLS) * T, T, T);
        }
        return atlas;
    }

    static Bitmap tile(Bitmap atlas, int i) {
        return Bitmap.createBitmap(atlas, (i % COLS) * T, (i / COLS) * T, T, T);
    }

    // ---------------- SKINS ----------------

    static void flipCopy(int[] px, int sx, int sy, int dx, int dy, int w, int h) {
        for (int j = 0; j < h; j++)
            for (int i = 0; i < w; i++)
                px[(dy + j) * 64 + dx + i] = px[(sy + j) * 64 + sx + (w - 1 - i)];
    }

    static void opaque(int[] px, int x, int y, int w, int h) {
        for (int j = y; j < y + h; j++)
            for (int i = x; i < x + w; i++) px[j * 64 + i] |= 0xFF000000;
    }

    /** Converte qualquer skin (64x32 antiga, 64x64 nova, ampliada ou jpeg) para 64x64 (formato novo). */
    static Bitmap normalizeSkin(Bitmap src) {
        int sw = src.getWidth(), sh = src.getHeight();
        boolean legacy = sh * 2 <= sw + sw / 10 && sh * 2 >= sw - sw / 10;
        int rows = legacy ? 32 : 64;
        float sc = sw / 64f;
        float k = sc * .2f;
        int[] px = new int[64 * 64];
        for (int y = 0; y < rows; y++)
            for (int x = 0; x < 64; x++) {
                float cx = (x + .5f) * sc, cy = (y + .5f) * sc;
                int a = 0, r = 0, g = 0, b = 0, n = 0;
                for (int dy = -1; dy <= 1; dy++)
                    for (int dx = -1; dx <= 1; dx++) {
                        int sx = Math.min(sw - 1, Math.max(0, (int) (cx + dx * k)));
                        int sy = Math.min(sh - 1, Math.max(0, (int) (cy + dy * k)));
                        int p = src.getPixel(sx, sy);
                        a += Color.alpha(p); r += Color.red(p); g += Color.green(p); b += Color.blue(p); n++;
                    }
                px[y * 64 + x] = ((a / n) << 24) | ((r / n) << 16) | ((g / n) << 8) | (b / n);
            }
        if (legacy) {
            // perna esquerda = perna direita espelhada
            flipCopy(px, 4, 16, 20, 48, 4, 4);
            flipCopy(px, 8, 16, 24, 48, 4, 4);
            flipCopy(px, 0, 20, 24, 52, 4, 12);
            flipCopy(px, 4, 20, 20, 52, 4, 12);
            flipCopy(px, 8, 20, 16, 52, 4, 12);
            flipCopy(px, 12, 20, 28, 52, 4, 12);
            // braco esquerdo = braco direito espelhado
            flipCopy(px, 44, 16, 36, 48, 4, 4);
            flipCopy(px, 48, 16, 40, 48, 4, 4);
            flipCopy(px, 40, 20, 40, 52, 4, 12);
            flipCopy(px, 44, 20, 36, 52, 4, 12);
            flipCopy(px, 48, 20, 32, 52, 4, 12);
            flipCopy(px, 52, 20, 44, 52, 4, 12);
            // chapeu: branco vira transparente
            for (int y = 0; y < 16; y++)
                for (int x = 32; x < 64; x++) {
                    int p = px[y * 64 + x];
                    if (Color.red(p) > 235 && Color.green(p) > 235 && Color.blue(p) > 235) px[y * 64 + x] = 0;
                }
        }
        // camada base sempre opaca
        opaque(px, 0, 0, 32, 16);
        opaque(px, 16, 16, 24, 16);
        opaque(px, 40, 16, 16, 16);
        opaque(px, 0, 16, 16, 16);
        opaque(px, 32, 48, 16, 16);
        opaque(px, 16, 48, 16, 16);
        Bitmap out = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        out.setPixels(px, 0, 64, 0, 0, 64, 64);
        return out;
    }

    /** Sua skin (assets/steve.jpg) ja convertida para 64x64, ou null. */
    static Bitmap assetSkin(AssetManager am) {
        try {
            InputStream in = am.open("steve.jpg");
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            Bitmap src = BitmapFactory.decodeStream(in, null, o);
            in.close();
            if (src != null) return normalizeSkin(src);
        } catch (Exception e) { }
        return null;
    }

    static void fill(int[] px, int x, int y, int w, int h, int c) {
        for (int j = y; j < y + h; j++)
            for (int i = x; i < x + w; i++) px[j * 64 + i] = c;
    }

    static Bitmap defaultSkin() {
        int[] px = new int[64 * 64];
        int skin = 0xFFC69C6D, hair = 0xFF4A3018, shirt = 0xFF00A8A8, pants = 0xFF3B3D9B, shoe = 0xFF6B6B6B;
        fill(px, 0, 0, 32, 16, skin);
        fill(px, 8, 0, 8, 8, hair);
        fill(px, 24, 8, 8, 8, hair);
        fill(px, 0, 8, 32, 2, hair);
        px[12 * 64 + 9] = 0xFFFFFFFF;
        px[12 * 64 + 10] = 0xFF3B2A8C;
        px[12 * 64 + 13] = 0xFF3B2A8C;
        px[12 * 64 + 14] = 0xFFFFFFFF;
        fill(px, 10, 14, 4, 1, 0xFF8A5A3A);
        fill(px, 16, 16, 24, 16, shirt);
        fill(px, 40, 16, 16, 16, skin);
        fill(px, 40, 20, 16, 4, shirt);
        fill(px, 44, 16, 4, 4, shirt);
        fill(px, 0, 16, 16, 16, pants);
        fill(px, 0, 29, 16, 3, shoe);
        fill(px, 32, 48, 16, 16, skin);
        fill(px, 32, 52, 16, 4, shirt);
        fill(px, 36, 48, 4, 4, shirt);
        fill(px, 16, 48, 16, 16, pants);
        fill(px, 16, 61, 16, 3, shoe);
        Bitmap out = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        out.setPixels(px, 0, 64, 0, 0, 64, 64);
        return out;
    }
}
