package com.playerzin13mv.mpj;

import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Arrays;

class SlotView extends FrameLayout {
    final ImageView iv;
    final TextView tv;
    final MainActivity a;

    SlotView(MainActivity a, int sizeDp) {
        super(a);
        this.a = a;
        setBackground(a.slotBg(false));
        iv = new ImageView(a);
        iv.setScaleType(ImageView.ScaleType.FIT_XY);
        int p = a.dp(5);
        iv.setPadding(p, p, p, p);
        addView(iv, new FrameLayout.LayoutParams(-1, -1));
        tv = new TextView(a);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setShadowLayer(2, 1, 1, Color.BLACK);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.RIGHT);
        tp.rightMargin = a.dp(3);
        tp.bottomMargin = a.dp(1);
        addView(tv, tp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(a.dp(sizeDp), a.dp(sizeDp));
        lp.setMargins(a.dp(1), a.dp(1), a.dp(1), a.dp(1));
        setLayoutParams(lp);
    }

    void set(int id, int n) {
        iv.setImageDrawable(id == 0 ? null : a.icon(id));
        tv.setText(n > 1 ? String.valueOf(n) : "");
    }
}

class InventoryUI {
    static final int INV = 0, CRAFT = 1, RES = 2, PAL = 3;
    final MainActivity a;
    final Inv inv;
    final GameView game;
    final FrameLayout panel;
    final LinearLayout leftBox;
    final SlotView[] invSlots = new SlotView[36];
    SlotView[] craftSlots = new SlotView[9];
    SlotView resSlot;
    final SlotView cursorSlot;
    final TextView cursorText;
    final int[] gi = new int[9], gc = new int[9];
    int cid, cn, size = 2;
    boolean open;

    InventoryUI(MainActivity a, Inv inv, GameView game, FrameLayout root) {
        this.a = a;
        this.inv = inv;
        this.game = game;
        panel = new FrameLayout(a);
        panel.setBackgroundColor(0xDD000000);
        panel.setClickable(true);
        panel.setVisibility(View.GONE);
        root.addView(panel, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.addView(col, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        LinearLayout top = hrow();
        top.setGravity(Gravity.CENTER_VERTICAL);
        cursorSlot = new SlotView(a, 38);
        top.addView(cursorSlot);
        cursorText = txt("", 14);
        cursorText.setPadding(a.dp(8), 0, a.dp(12), 0);
        top.addView(cursorText);
        top.addView(btn("Descartar", () -> { cid = 0; cn = 0; refresh(); }), lp(100, 36));
        top.addView(btn("Fechar", this::close), lp(80, 36));
        col.addView(top);

        LinearLayout main = hrow();
        leftBox = new LinearLayout(a);
        leftBox.setOrientation(LinearLayout.VERTICAL);
        leftBox.setPadding(a.dp(8), a.dp(8), a.dp(16), a.dp(8));
        main.addView(leftBox, new LinearLayout.LayoutParams(-2, -2));

        LinearLayout right = new LinearLayout(a);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setPadding(a.dp(8), a.dp(8), a.dp(8), a.dp(8));
        right.addView(txt("Invent\u00e1rio", 14));
        for (int r = 0; r < 3; r++) {
            LinearLayout row = hrow();
            for (int c = 0; c < 9; c++) {
                int i = 9 + r * 9 + c;
                invSlots[i] = slot(INV, i);
                row.addView(invSlots[i]);
            }
            right.addView(row);
        }
        View gap = new View(a);
        right.addView(gap, new LinearLayout.LayoutParams(1, a.dp(8)));
        LinearLayout hb = hrow();
        for (int i = 0; i < 9; i++) {
            invSlots[i] = slot(INV, i);
            hb.addView(invSlots[i]);
        }
        right.addView(hb);
        main.addView(right, new LinearLayout.LayoutParams(-2, -2));
        col.addView(main);
    }

    LinearLayout hrow() {
        LinearLayout l = new LinearLayout(a);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    LinearLayout.LayoutParams lp(int w, int h) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(a.dp(w), a.dp(h));
        p.setMargins(a.dp(3), a.dp(3), a.dp(3), a.dp(3));
        return p;
    }

    TextView txt(String s, int sp) {
        TextView t = new TextView(a);
        t.setText(s);
        t.setTextColor(Color.WHITE);
        t.setTextSize(sp);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setShadowLayer(2, 1, 1, Color.BLACK);
        return t;
    }

    TextView btn(String s, Runnable r) {
        TextView t = txt(s, 13);
        t.setGravity(Gravity.CENTER);
        t.setBackground(a.btnBg());
        t.setOnClickListener(v -> r.run());
        return t;
    }

    SlotView slot(final int kind, final int idx) {
        SlotView s = new SlotView(a, 38);
        s.setOnClickListener(v -> click(kind, idx));
        s.setOnLongClickListener(v -> { longClick(kind, idx); return true; });
        return s;
    }

    void buildLeft() {
        leftBox.removeAllViews();
        craftSlots = new SlotView[9];
        resSlot = null;
        if (size == 2 && game.creative) {
            leftBox.addView(txt("Itens (criativo)", 14));
            ScrollView sv = new ScrollView(a);
            LinearLayout v = new LinearLayout(a);
            v.setOrientation(LinearLayout.VERTICAL);
            int[] pal = Blocks.palette();
            LinearLayout row = null;
            for (int i = 0; i < pal.length; i++) {
                if (i % 6 == 0) { row = hrow(); v.addView(row); }
                SlotView s = slot(PAL, pal[i]);
                s.set(pal[i], 1);
                row.addView(s);
            }
            sv.addView(v);
            leftBox.addView(sv, new LinearLayout.LayoutParams(a.dp(6 * 40 + 8), a.dp(190)));
        } else {
            leftBox.addView(txt(size == 3 ? "Mesa de trabalho" : "Cria\u00e7\u00e3o", 14));
            LinearLayout r0 = hrow();
            r0.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout grid = new LinearLayout(a);
            grid.setOrientation(LinearLayout.VERTICAL);
            for (int y = 0; y < size; y++) {
                LinearLayout row = hrow();
                for (int x = 0; x < size; x++) {
                    int i = y * size + x;
                    craftSlots[i] = slot(CRAFT, i);
                    row.addView(craftSlots[i]);
                }
                grid.addView(row);
            }
            r0.addView(grid);
            TextView ar = txt("\u2192", 28);
            ar.setPadding(a.dp(10), 0, a.dp(10), 0);
            r0.addView(ar);
            resSlot = slot(RES, 0);
            r0.addView(resSlot);
            leftBox.addView(r0);
        }
    }

    void show(int sz) {
        game.fw = false; game.bk = false; game.lf = false; game.rt = false;
        game.jump = false; game.descend = false; game.breaking = false; game.placing = false;
        size = sz;
        Arrays.fill(gi, 0);
        Arrays.fill(gc, 0);
        cid = 0;
        cn = 0;
        buildLeft();
        refresh();
        panel.setVisibility(View.VISIBLE);
        open = true;
    }

    boolean isOpen() { return open; }

    void close() {
        synchronized (inv) {
            for (int i = 0; i < 9; i++) if (gc[i] > 0) inv.add(gi[i], gc[i]);
            Arrays.fill(gi, 0);
            Arrays.fill(gc, 0);
            if (cn > 0) inv.add(cid, cn);
            cid = 0;
            cn = 0;
        }
        panel.setVisibility(View.GONE);
        open = false;
        a.refreshHotbar();
    }

    int[] result() {
        int n = size * size;
        int[] g = new int[n];
        for (int i = 0; i < n; i++) g[i] = gc[i] > 0 ? gi[i] : 0;
        return Recipes.match(g, size, size);
    }

    int getI(int kind, int idx) { return kind == INV ? inv.id[idx] : gi[idx]; }
    int getC(int kind, int idx) { return kind == INV ? inv.n[idx] : gc[idx]; }

    void put(int kind, int idx, int id, int n) {
        if (n <= 0) { id = 0; n = 0; }
        if (kind == INV) { inv.id[idx] = id; inv.n[idx] = n; }
        else { gi[idx] = id; gc[idx] = n; }
    }

    void click(int kind, int idx) {
        synchronized (inv) {
            if (kind == PAL) {
                cid = idx;
                cn = Blocks.MAXSTACK;
            } else if (kind == RES) {
                int[] r = result();
                if (r != null && (cn == 0 || (cid == r[0] && cn + r[1] <= Blocks.MAXSTACK))) {
                    cid = r[0];
                    cn += r[1];
                    for (int i = 0; i < size * size; i++)
                        if (gc[i] > 0) { gc[i]--; if (gc[i] == 0) gi[i] = 0; }
                }
            } else {
                int id = getI(kind, idx), n = getC(kind, idx);
                if (cn == 0) {
                    if (n > 0) { cid = id; cn = n; put(kind, idx, 0, 0); }
                } else if (n == 0) {
                    put(kind, idx, cid, cn);
                    cid = 0;
                    cn = 0;
                } else if (id == cid) {
                    int m = Math.min(cn, Blocks.MAXSTACK - n);
                    put(kind, idx, id, n + m);
                    cn -= m;
                    if (cn == 0) cid = 0;
                } else {
                    put(kind, idx, cid, cn);
                    cid = id;
                    cn = n;
                }
            }
        }
        refresh();
    }

    void longClick(int kind, int idx) {
        if (kind == PAL || kind == RES) return;
        synchronized (inv) {
            int id = getI(kind, idx), n = getC(kind, idx);
            if (cn == 0) {
                if (n > 1) {
                    int take = (n + 1) / 2;
                    cid = id;
                    cn = take;
                    put(kind, idx, id, n - take);
                }
            } else if (n == 0 || (id == cid && n < Blocks.MAXSTACK)) {
                put(kind, idx, cid, n + 1);
                cn--;
                if (cn == 0) cid = 0;
            }
        }
        refresh();
    }

    void refresh() {
        for (int i = 0; i < 36; i++) invSlots[i].set(inv.n[i] > 0 ? inv.id[i] : 0, inv.n[i]);
        for (int i = 0; i < size * size; i++)
            if (craftSlots[i] != null) craftSlots[i].set(gc[i] > 0 ? gi[i] : 0, gc[i]);
        if (resSlot != null) {
            int[] r = result();
            resSlot.set(r == null ? 0 : r[0], r == null ? 0 : r[1]);
        }
        cursorSlot.set(cn > 0 ? cid : 0, cn);
        cursorText.setText(cn > 0 ? Blocks.name(cid) + " x" + cn : "M\u00e3o vazia");
        a.refreshHotbar();
    }
}
