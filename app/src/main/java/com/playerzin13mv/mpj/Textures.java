package com.playerzin13mv.mpj;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import java.io.InputStream;
import java.util.Arrays;

final class Textures {
    static final int T = 16;

    static int[] load(AssetManager am, String name) {
        try {
            InputStream in = am.open("blocks/" + name + ".png");
            Bitmap b = BitmapFactory.decodeStream(in);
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

    static void tint(int[] p, float tr, float tg, float tb) {
        for (int i = 0; i < p.length; i++) {
            int c = p[i];
            p[i] = rgb(Color.red(c) * tr, Color.green(c) * tg, Color.blue(c) * tb);
        }
    }

    static Bitmap atlas(AssetManager am) {
        int[][] t = new int[16][];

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
        t[5] = orSolid(load(am, "planks_oak"), 0xFF9C7F4E);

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

        t[15] = solid(0xFFFFFFFF);

        Bitmap atlas = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        for (int i = 0; i < 16; i++) {
            if (t[i] == null) t[i] = solid(0xFFFF00FF);
            atlas.setPixels(t[i], 0, T, (i % 4) * T, (i / 4) * T, T, T);
        }
        return atlas;
    }

    static Bitmap tile(Bitmap atlas, int i) {
        return Bitmap.createBitmap(atlas, (i % 4) * T, (i / 4) * T, T, T);
    }

    /** Skin 64x32 a partir de assets/steve.jpg (aceita imagem ampliada/jpeg). */
    static Bitmap skin(AssetManager am) {
        Bitmap out = Bitmap.createBitmap(64, 32, Bitmap.Config.ARGB_8888);
        try {
            InputStream in = am.open("steve.jpg");
            Bitmap src = BitmapFactory.decodeStream(in);
            in.close();
            if (src != null) {
                int sw = src.getWidth(), sh = src.getHeight();
                float sc = sw / 64f;
                float k = sc * .2f;
                for (int y = 0; y < 32; y++)
                    for (int x = 0; x < 64; x++) {
                        float cx = (x + .5f) * sc, cy = (y + .5f) * sc;
                        int r = 0, g = 0, b = 0, n = 0;
                        for (int dy = -1; dy <= 1; dy++)
                            for (int dx = -1; dx <= 1; dx++) {
                                int sx = Math.min(sw - 1, Math.max(0, (int) (cx + dx * k)));
                                int sy = Math.min(sh - 1, Math.max(0, (int) (cy + dy * k)));
                                int p = src.getPixel(sx, sy);
                                r += Color.red(p); g += Color.green(p); b += Color.blue(p); n++;
                            }
                        out.setPixel(x, y, 0xFF000000 | ((r / n) << 16) | ((g / n) << 8) | (b / n));
                    }
                return out;
            }
        } catch (Exception e) { }
        int[] px = new int[64 * 32];
        Arrays.fill(px, 0xFFC69C6D);
        for (int y = 0; y < 8; y++) for (int x = 0; x < 32; x++) px[y * 64 + x] = 0xFF4A3018;
        for (int y = 16; y < 32; y++) {
            for (int x = 0; x < 16; x++) px[y * 64 + x] = 0xFF3C3C9E;
            for (int x = 16; x < 40; x++) px[y * 64 + x] = 0xFF00AAAA;
        }
        out.setPixels(px, 0, 64, 0, 0, 64, 32);
        return out;
    }
}
