package com.playerzin13mv.mpj;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

public class MainActivity extends Activity {
    interface Hold { void set(boolean down); }

    static class Crosshair extends View {
        final Paint p = new Paint(), o = new Paint();
        final float d;

        Crosshair(android.content.Context c) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            p.setColor(0xFFFFFFFF);
            o.setColor(0xAA000000);
        }

        @Override protected void onDraw(Canvas c) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f, L = 9 * d, t = 1.5f * d;
            c.drawRect(cx - L - d, cy - t - d, cx + L + d, cy + t + d, o);
            c.drawRect(cx - t - d, cy - L - d, cx + t + d, cy + L + d, o);
            c.drawRect(cx - L, cy - t, cx + L, cy + t, p);
            c.drawRect(cx - t, cy - L, cx + t, cy + L, p);
        }
    }

    static final int[] DISTS = {3, 4, 5, 6, 8};
    static final int REQ_SKIN = 77;

    GameView game;
    final Inv inv = new Inv();
    FrameLayout root;
    TextView blockLabel, coords, descBtn;
    SlotView[] hb = new SlotView[9];
    Bitmap atlas;
    final Bitmap[] tileCache = new Bitmap[64];
    InventoryUI invUI;
    SharedPreferences prefs;
    Runnable coordTick;
    int di = 2;

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    Drawable icon(int id) {
        int t = Blocks.iconTile(id);
        if (tileCache[t] == null) tileCache[t] = Textures.tile(atlas, t);
        BitmapDrawable bd = new BitmapDrawable(getResources(), tileCache[t]);
        bd.setFilterBitmap(false);
        return bd;
    }

    Drawable bg(boolean pressed) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(8));
        g.setColor(pressed ? 0xCC8A8A8A : 0xAA3A3A3A);
        g.setStroke(dp(2), pressed ? 0xFFFFFFFF : 0xCCBBBBBB);
        return g;
    }

    Drawable btnBg() {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, bg(true));
        s.addState(new int[]{}, bg(false));
        return s;
    }

    Drawable slotBg(boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(4));
        g.setColor(0xAA202020);
        g.setStroke(dp(3), on ? 0xFFFFFFFF : 0xFF555555);
        return g;
    }

    TextView mk(String t, int g, int hm, int vm, int w, int h) {
        TextView b = new TextView(this);
        b.setText(t);
        b.setTextColor(Color.WHITE);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setShadowLayer(2, 1, 1, Color.BLACK);
        b.setTextSize(13);
        b.setGravity(Gravity.CENTER);
        b.setBackground(btnBg());
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(dp(w), dp(h), g);
        if ((g & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.LEFT) p.leftMargin = dp(hm);
        else p.rightMargin = dp(hm);
        if ((g & Gravity.VERTICAL_GRAVITY_MASK) == Gravity.BOTTOM) p.bottomMargin = dp(vm);
        else p.topMargin = dp(vm);
        root.addView(b, p);
        return b;
    }

    void hold(TextView b, Hold h) {
        b.setOnTouchListener((v, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) { v.setPressed(true); h.set(true); }
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { v.setPressed(false); h.set(false); }
            return true;
        });
    }

    void tap(TextView b, Runnable r) {
        b.setOnTouchListener((v, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) v.setPressed(true);
            else if (a == MotionEvent.ACTION_UP) { v.setPressed(false); r.run(); }
            else if (a == MotionEvent.ACTION_CANCEL) v.setPressed(false);
            return true;
        });
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    void refreshHotbar() {
        for (int i = 0; i < 9; i++) {
            hb[i].set(inv.itemAt(i), inv.countAt(i));
            hb[i].setBackground(slotBg(i == game.sel));
        }
        int held = inv.itemAt(game.sel);
        blockLabel.setText(held == 0 ? "" : Blocks.name(held));
    }

    void updateFlyUi() { descBtn.setVisibility(game.flying ? View.VISIBLE : View.GONE); }

    // ---------- skins ----------
    Bitmap loadSkin() {
        String mode = prefs.getString("skin", "asset");
        if (mode.equals("file")) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            Bitmap b = BitmapFactory.decodeFile(new File(getFilesDir(), "skin.png").getPath(), o);
            if (b != null) return b;
        }
        if (mode.equals("asset") || mode.equals("file")) {
            Bitmap b = Textures.assetSkin(getAssets());
            if (b != null) return b;
        }
        return Textures.defaultSkin();
    }

    void skinDialog() {
        String[] o = {"Minha skin (steve.jpg convertida)", "Steve padr\u00e3o", "Escolher arquivo\u2026"};
        new AlertDialog.Builder(this).setTitle("Skin").setItems(o, (d, w) -> {
            if (w == 0) {
                Bitmap b = Textures.assetSkin(getAssets());
                if (b == null) { toast("steve.jpg n\u00e3o encontrada nos assets"); return; }
                prefs.edit().putString("skin", "asset").apply();
                game.setSkin(b);
            } else if (w == 1) {
                prefs.edit().putString("skin", "default").apply();
                game.setSkin(Textures.defaultSkin());
            } else {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("image/*");
                startActivityForResult(i, REQ_SKIN);
            }
        }).show();
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_SKIN || res != RESULT_OK || data == null || data.getData() == null) return;
        try {
            InputStream in = getContentResolver().openInputStream(data.getData());
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            Bitmap b = BitmapFactory.decodeStream(in, null, o);
            in.close();
            if (b == null) { toast("N\u00e3o consegui abrir essa imagem"); return; }
            Bitmap sk = Textures.normalizeSkin(b);
            try (FileOutputStream fo = new FileOutputStream(new File(getFilesDir(), "skin.png"))) {
                sk.compress(Bitmap.CompressFormat.PNG, 100, fo);
            }
            prefs.edit().putString("skin", "file").apply();
            game.setSkin(sk);
            toast("Skin aplicada!");
        } catch (Exception e) {
            toast("Erro ao carregar a skin");
        }
    }

    // ---------- tela ----------
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = getSharedPreferences("mpj", MODE_PRIVATE);
        atlas = Textures.atlas(getAssets());

        int[] start = {Blocks.GRASS, Blocks.DIRT, Blocks.STONE, Blocks.COBBLE, Blocks.PLANKS,
            Blocks.LOG, Blocks.SAND, Blocks.GRAVEL, Blocks.LEAVES};
        for (int i = 0; i < 9; i++) { inv.id[i] = start[i]; inv.n[i] = 64; }

        game = new GameView(this, atlas, loadSkin(), inv);
        root = new FrameLayout(this);
        root.addView(game);

        TextView ver = new TextView(this);
        ver.setText("Minecraft Pocket Java Alpha 0.2.0");
        ver.setTextColor(Color.WHITE);
        ver.setShadowLayer(3, 1, 1, Color.BLACK);
        FrameLayout.LayoutParams vlp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.LEFT);
        vlp.leftMargin = dp(12);
        vlp.topMargin = dp(8);
        root.addView(ver, vlp);

        coords = new TextView(this);
        coords.setTextColor(Color.WHITE);
        coords.setShadowLayer(3, 1, 1, Color.BLACK);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        clp.topMargin = dp(8);
        root.addView(coords, clp);

        root.addView(new Crosshair(this), new FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER));

        int TL = Gravity.TOP | Gravity.LEFT, TR = Gravity.TOP | Gravity.RIGHT;
        int BL = Gravity.BOTTOM | Gravity.LEFT, BR = Gravity.BOTTOM | Gravity.RIGHT;

        hold(mk("\u25B2", BL, 78, 140, 60, 60), d -> game.fw = d);
        hold(mk("\u25BC", BL, 78, 16, 60, 60), d -> game.bk = d);
        hold(mk("\u25C0", BL, 16, 78, 60, 60), d -> game.lf = d);
        hold(mk("\u25B6", BL, 140, 78, 60, 60), d -> game.rt = d);

        TextView jb = mk("Pular", BR, 16, 16, 100, 56);
        jb.setOnTouchListener((v, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) { v.setPressed(true); game.jumpDown(); }
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { v.setPressed(false); game.jump = false; }
            return true;
        });
        hold(mk("Quebrar", BR, 16, 80, 100, 56), d -> game.breaking = d);
        hold(mk("Colocar", BR, 124, 48, 100, 56), d -> game.placing = d);
        descBtn = mk("Descer", BR, 124, 112, 100, 56);
        hold(descBtn, d -> game.descend = d);
        descBtn.setVisibility(View.GONE);

        TextView invBtn = mk("Invent\u00e1rio", TL, 12, 34, 110, 38);
        TextView skinBtn = mk("Skin", TL, 12, 76, 110, 38);
        tap(skinBtn, this::skinDialog);

        TextView cam = mk("C\u00e2mera: 1\u00aa pessoa", TR, 16, 16, 150, 44);
        tap(cam, () -> {
            game.thirdPerson = !game.thirdPerson;
            cam.setText(game.thirdPerson ? "C\u00e2mera: 3\u00aa pessoa" : "C\u00e2mera: 1\u00aa pessoa");
        });
        TextView dist = mk("Dist: " + DISTS[di], TR, 16, 66, 150, 40);
        tap(dist, () -> {
            di = (di + 1) % DISTS.length;
            game.radius = DISTS[di];
            dist.setText("Dist: " + DISTS[di]);
        });
        TextView modeBtn = mk("Modo: Criativo", TR, 16, 112, 150, 40);
        tap(modeBtn, () -> {
            game.creative = !game.creative;
            if (!game.creative) game.flying = false;
            modeBtn.setText(game.creative ? "Modo: Criativo" : "Modo: Sobreviv.");
            updateFlyUi();
        });

        blockLabel = new TextView(this);
        blockLabel.setTextColor(Color.WHITE);
        blockLabel.setTypeface(Typeface.DEFAULT_BOLD);
        blockLabel.setShadowLayer(3, 1, 1, Color.BLACK);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lp.bottomMargin = dp(56);
        root.addView(blockLabel, lp);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 9; i++) {
            final int idx = i;
            hb[i] = new SlotView(this, 40);
            hb[i].setOnClickListener(v -> { game.sel = idx; refreshHotbar(); });
            bar.addView(hb[i]);
        }
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        bp.bottomMargin = dp(6);
        root.addView(bar, bp);

        invUI = new InventoryUI(this, inv, game, root);
        tap(invBtn, () -> invUI.show(2));

        game.onInv = () -> runOnUiThread(this::refreshHotbar);
        game.onFly = () -> runOnUiThread(this::updateFlyUi);
        game.onTable = () -> runOnUiThread(() -> invUI.show(3));
        refreshHotbar();

        coordTick = new Runnable() {
            @Override public void run() {
                coords.setText(String.format(java.util.Locale.US, "XYZ: %.1f / %.1f / %.1f", game.px, game.py, game.pz));
                root.postDelayed(this, 300);
            }
        };
        root.postDelayed(coordTick, 300);

        setContentView(root);
    }

    @Override public void onBackPressed() {
        if (invUI != null && invUI.isOpen()) invUI.close();
        else super.onBackPressed();
    }

    @Override protected void onResume() { super.onResume(); game.onResume(); }
    @Override protected void onPause() { super.onPause(); game.onPause(); }
    @Override protected void onDestroy() {
        super.onDestroy();
        root.removeCallbacks(coordTick);
        game.shutdown();
    }

    @Override public void onWindowFocusChanged(boolean f) {
        super.onWindowFocusChanged(f);
        if (f) getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }
}
