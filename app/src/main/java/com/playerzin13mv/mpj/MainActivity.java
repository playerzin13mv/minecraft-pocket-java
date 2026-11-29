package com.playerzin13mv.mpj;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    interface Hold { void set(boolean down); }

    static final int[] DISTS = {3, 4, 5, 6, 8};
    GameView game;
    FrameLayout root;
    TextView blockLabel;
    ImageView[] slots;
    int di = 2;

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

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

    void select(int i) {
        game.sel = i;
        for (int k = 0; k < slots.length; k++) slots[k].setBackground(slotBg(k == i));
        blockLabel.setText(Blocks.NAMES[Blocks.PLACEABLE[i]]);
    }

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Bitmap atlas = Textures.atlas(getAssets());
        Bitmap skin = Textures.skin(getAssets());
        game = new GameView(this, atlas, skin);
        root = new FrameLayout(this);
        root.addView(game);

        TextView ver = new TextView(this);
        ver.setText("Minecraft Pocket Java Alpha 0.1.0");
        ver.setTextColor(Color.WHITE);
        ver.setShadowLayer(3, 1, 1, Color.BLACK);
        FrameLayout.LayoutParams vp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.LEFT);
        vp.leftMargin = dp(12);
        vp.topMargin = dp(8);
        root.addView(ver, vp);

        TextView cross = new TextView(this);
        cross.setText("+");
        cross.setTextSize(30);
        cross.setTextColor(Color.WHITE);
        cross.setShadowLayer(3, 1, 1, Color.BLACK);
        root.addView(cross, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        int BL = Gravity.BOTTOM | Gravity.LEFT, BR = Gravity.BOTTOM | Gravity.RIGHT;
        hold(mk("\u25B2", BL, 78, 140, 60, 60), d -> game.fw = d);
        hold(mk("\u25BC", BL, 78, 16, 60, 60), d -> game.bk = d);
        hold(mk("\u25C0", BL, 16, 78, 60, 60), d -> game.lf = d);
        hold(mk("\u25B6", BL, 140, 78, 60, 60), d -> game.rt = d);
        hold(mk("Pular", BR, 16, 16, 100, 56), d -> game.jump = d);
        tap(mk("Quebrar", BR, 16, 80, 100, 56), () -> game.queueEvent(game::breakBlock));
        tap(mk("Colocar", BR, 124, 48, 100, 56), () -> game.queueEvent(game::placeBlock));

        TextView cam = mk("C\u00e2mera: 1\u00aa pessoa", Gravity.TOP | Gravity.RIGHT, 16, 16, 150, 44);
        tap(cam, () -> {
            game.thirdPerson = !game.thirdPerson;
            cam.setText(game.thirdPerson ? "C\u00e2mera: 3\u00aa pessoa" : "C\u00e2mera: 1\u00aa pessoa");
        });
        TextView dist = mk("Dist: " + DISTS[di], Gravity.TOP | Gravity.RIGHT, 16, 66, 150, 40);
        tap(dist, () -> {
            di = (di + 1) % DISTS.length;
            game.radius = DISTS[di];
            dist.setText("Dist: " + DISTS[di]);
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
        slots = new ImageView[Blocks.PLACEABLE.length];
        for (int i = 0; i < slots.length; i++) {
            ImageView iv = new ImageView(this);
            BitmapDrawable bd = new BitmapDrawable(getResources(),
                Textures.tile(atlas, Blocks.TILE[Blocks.PLACEABLE[i]][2]));
            bd.setFilterBitmap(false);
            iv.setImageDrawable(bd);
            iv.setScaleType(ImageView.ScaleType.FIT_XY);
            iv.setPadding(dp(5), dp(5), dp(5), dp(5));
            final int idx = i;
            iv.setOnClickListener(v -> select(idx));
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(40), dp(40));
            ip.leftMargin = dp(2);
            ip.rightMargin = dp(2);
            bar.addView(iv, ip);
            slots[i] = iv;
        }
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        bp.bottomMargin = dp(6);
        root.addView(bar, bp);
        select(0);

        setContentView(root);
    }

    @Override protected void onResume() { super.onResume(); game.onResume(); }
    @Override protected void onPause() { super.onPause(); game.onPause(); }
    @Override protected void onDestroy() { super.onDestroy(); game.shutdown(); }

    @Override public void onWindowFocusChanged(boolean f) {
        super.onWindowFocusChanged(f);
        if (f) getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }
}
