package com.playerzin13mv.mpj;

final class Blocks {
    static final int AIR = 0, GRASS = 1, DIRT = 2, STONE = 3, COBBLE = 4, PLANKS = 5,
        LOG = 6, SAND = 7, GRAVEL = 8, LEAVES = 9, BEDROCK = 10;

    static final String[] NAMES = {"Ar", "Grama", "Terra", "Pedra", "Pedregulho",
        "T\u00e1buas", "Tronco", "Areia", "Cascalho", "Folhas", "Bedrock"};

    // tiles do atlas: 0 grama(topo) 1 grama(lado) 2 terra 3 pedra 4 pedregulho 5 tabuas
    // 6 tronco(lado) 7 tronco(topo) 8 folhas 9 areia 10 cascalho 11 bedrock 15 branco
    // {topo, base, lado}
    static final int[][] TILE = {
        {0, 0, 0}, {0, 2, 1}, {2, 2, 2}, {3, 3, 3}, {4, 4, 4}, {5, 5, 5},
        {7, 7, 6}, {9, 9, 9}, {10, 10, 10}, {8, 8, 8}, {11, 11, 11}};

    static final int[] PLACEABLE = {GRASS, DIRT, STONE, COBBLE, PLANKS, LOG, SAND, GRAVEL, LEAVES};
}
