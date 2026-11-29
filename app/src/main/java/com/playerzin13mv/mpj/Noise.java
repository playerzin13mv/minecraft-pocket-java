package com.playerzin13mv.mpj;

final class Noise {
    final int seed;

    Noise(int seed) { this.seed = seed; }

    static float rnd(int x, int y, int z, int s) {
        int h = s;
        h = h * 31 + x; h *= 0x27d4eb2d; h ^= h >>> 15;
        h = h * 31 + y; h *= 0x27d4eb2d; h ^= h >>> 15;
        h = h * 31 + z; h *= 0x27d4eb2d; h ^= h >>> 15;
        h *= 0x165667b1; h ^= h >>> 13;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    static float fade(float t) { return t * t * t * (t * (t * 6 - 15) + 10); }
    static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    float n2(float x, float z) {
        int xi = (int) Math.floor(x), zi = (int) Math.floor(z);
        float u = fade(x - xi), v = fade(z - zi);
        float a = rnd(xi, 0, zi, seed), b = rnd(xi + 1, 0, zi, seed);
        float c = rnd(xi, 0, zi + 1, seed), d = rnd(xi + 1, 0, zi + 1, seed);
        return lerp(lerp(a, b, u), lerp(c, d, u), v);
    }

    float n3(float x, float y, float z) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y), zi = (int) Math.floor(z);
        float u = fade(x - xi), v = fade(y - yi), w = fade(z - zi);
        float c000 = rnd(xi, yi, zi, seed), c100 = rnd(xi + 1, yi, zi, seed);
        float c010 = rnd(xi, yi + 1, zi, seed), c110 = rnd(xi + 1, yi + 1, zi, seed);
        float c001 = rnd(xi, yi, zi + 1, seed), c101 = rnd(xi + 1, yi, zi + 1, seed);
        float c011 = rnd(xi, yi + 1, zi + 1, seed), c111 = rnd(xi + 1, yi + 1, zi + 1, seed);
        float x00 = lerp(c000, c100, u), x10 = lerp(c010, c110, u);
        float x01 = lerp(c001, c101, u), x11 = lerp(c011, c111, u);
        return lerp(lerp(x00, x10, v), lerp(x01, x11, v), w);
    }

    float fbm2(float x, float z, int oct) {
        float s = 0, a = 1, f = 1, t = 0;
        for (int i = 0; i < oct; i++) {
            s += a * n2(x * f, z * f);
            t += a;
            a *= .5f;
            f *= 2f;
        }
        return s / t;
    }
}
