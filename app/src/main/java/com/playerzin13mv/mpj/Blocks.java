package com.playerzin13mv.mpj;

import java.util.Arrays;

final class Blocks {
    static final int AIR = 0, GRASS = 1, DIRT = 2, STONE = 3, COBBLE = 4, PLANKS = 5,
        LOG = 6, SAND = 7, GRAVEL = 8, LEAVES = 9, BEDROCK = 10, BRICK = 11, MOSSY = 12,
        DIAMOND = 13, GOLD = 14, IRON = 15, LAPIS = 16, ENDSTONE = 17, NETHERRACK = 18,
        GLOWSTONE = 19, SPONGE = 20, TABLE = 21, WOOL0 = 22; // lã: 22..37
    static final int NBLOCKS = 38, STICK = 100, MAXSTACK = 64;

    static final String[] NAMES = {"Ar", "Grama", "Terra", "Pedra", "Pedregulho",
        "T\u00e1buas", "Tronco", "Areia", "Cascalho", "Folhas", "Bedrock", "Tijolos",
        "Pedregulho musgoso", "Bloco de diamante", "Bloco de ouro", "Bloco de ferro",
        "Bloco de laz\u00fali", "Pedra do End", "Netherrack", "Glowstone", "Esponja",
        "Mesa de trabalho"};

    static final String[] WOOL = {"branca", "laranja", "magenta", "azul-clara", "amarela",
        "verde-lima", "rosa", "cinza", "cinza-clara", "ciano", "roxa", "azul", "marrom",
        "verde", "vermelha", "preta"};

    // tiles do atlas (8x8):
    // 0 grama topo, 1 grama lado, 2 terra, 3 pedra, 4 pedregulho, 5 tabuas, 6 tronco lado,
    // 7 tronco topo, 8 folhas, 9 areia, 10 cascalho, 11 bedrock, 12 tijolo, 13 musgoso,
    // 14 diamante, 15 ouro, 16 ferro, 17 lazuli, 18 end, 19 netherrack, 20 glowstone,
    // 21 esponja, 22 mesa topo, 23 mesa lado, 25 graveto, 26..41 la, 63 branco
    // {topo, base, lado}
    static final int[][] TILE = new int[NBLOCKS][];
    static {
        int[][] t = {
            {0, 0, 0}, {0, 2, 1}, {2, 2, 2}, {3, 3, 3}, {4, 4, 4}, {5, 5, 5},
            {7, 7, 6}, {9, 9, 9}, {10, 10, 10}, {8, 8, 8}, {11, 11, 11},
            {12, 12, 12}, {13, 13, 13}, {14, 14, 14}, {15, 15, 15}, {16, 16, 16},
            {17, 17, 17}, {18, 18, 18}, {19, 19, 19}, {20, 20, 20}, {21, 21, 21},
            {22, 5, 23}};
        for (int i = 0; i < t.length; i++) TILE[i] = t[i];
        for (int i = 0; i < 16; i++) TILE[WOOL0 + i] = new int[]{26 + i, 26 + i, 26 + i};
    }

    static boolean isBlock(int id) { return id > 0 && id < NBLOCKS; }

    static String name(int id) {
        if (id == STICK) return "Graveto";
        if (id >= WOOL0 && id < WOOL0 + 16) return "L\u00e3 " + WOOL[id - WOOL0];
        if (id >= 0 && id < NAMES.length) return NAMES[id];
        return "?";
    }

    static int iconTile(int id) {
        if (id == STICK) return 25;
        return TILE[id][2];
    }

    /** O que o bloco solta ao quebrar (0 = nada). */
    static int drop(int id) {
        if (id == GRASS) return DIRT;
        if (id == STONE) return COBBLE;
        if (id == LEAVES) return 0;
        return id;
    }

    static int[] palette() {
        int[] p = new int[NBLOCKS];
        int k = 0;
        for (int i = 1; i < NBLOCKS; i++) if (i != BEDROCK) p[k++] = i;
        p[k++] = STICK;
        return Arrays.copyOf(p, k);
    }
}
