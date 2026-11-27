package com.playerzin13mv.mpj;

import android.app.Activity;
import android.graphics.Color;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Arrays;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class MainActivity extends Activity {
    interface Hold { void set(boolean down); }

    static final String[] NAMES = {"", "Grama", "Terra", "Pedra", "Madeira", "Pedregulho"};
    GameView game;
    FrameLayout root;

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    Button mk(String t, int g, int hm, int vm, int w, int h) {
        Button b = new Button(this);
        b.setText(t);
        b.setAlpha(0.65f);
        b.setTextSize(12);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(dp(w), dp(h), g);
        if ((g & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.LEFT) p.leftMargin = dp(hm);
        else p.rightMargin = dp(hm);
        if ((g & Gravity.VERTICAL_GRAVITY_MASK) == Gravity.BOTTOM) p.bottomMargin = dp(vm);
        else p.topMargin = dp(vm);
        root.addView(b, p);
        return b;
    }

    void hold(Button b, Hold h) {
        b.setOnTouchListener((v, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) h.set(true);
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) h.set(false);
            return true;
        });
    }

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        game = new GameView(this);
        root = new FrameLayout(this);
        root.addView(game);

        TextView ver = new TextView(this);
        ver.setText("Minecraft Pocket Java Alpha 0.0.1");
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
        mk("Quebrar", BR, 16, 80, 100, 56).setOnClickListener(v -> game.queueEvent(game::breakBlock));
        mk("Colocar", BR, 124, 48, 100, 56).setOnClickListener(v -> game.queueEvent(game::placeBlock));

        Button sb = mk("Bloco: Grama", Gravity.TOP | Gravity.RIGHT, 16, 16, 170, 48);
        sb.setOnClickListener(v -> {
            game.sel = game.sel % 5 + 1;
            sb.setText("Bloco: " + NAMES[game.sel]);
        });

        setContentView(root);
    }

    @Override protected void onResume() { super.onResume(); game.onResume(); }
    @Override protected void onPause() { super.onPause(); game.onPause(); }

    @Override public void onWindowFocusChanged(boolean f) {
        super.onWindowFocusChanged(f);
        if (f) getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }
}

/** Mundo finito 64x32x64. 0=ar 1=grama 2=terra 3=pedra 4=madeira 5=pedregulho 6=bedrock */
class World {
    static final int W = 64, H = 32, D = 64;
    final byte[] b = new byte[W * H * D];

    int idx(int x, int y, int z) { return (y * D + z) * W + x; }
    boolean in(int x, int y, int z) { return x >= 0 && y >= 0 && z >= 0 && x < W && y < H && z < D; }
    int get(int x, int y, int z) { return in(x, y, z) ? b[idx(x, y, z)] : 0; }
    void set(int x, int y, int z, int t) { if (in(x, y, z)) b[idx(x, y, z)] = (byte) t; }

    boolean solid(int x, int y, int z) {
        if (x < 0 || z < 0 || x >= W || z >= D || y < 0) return true; // limite do mundo
        if (y >= H) return false;
        return b[idx(x, y, z)] != 0;
    }

    World() {
        for (int x = 0; x < W; x++)
            for (int z = 0; z < D; z++) {
                int h = (int) (10 + 3 * Math.sin(x * 0.15) + 3 * Math.cos(z * 0.12) + 2 * Math.sin((x + z) * 0.07));
                for (int y = 0; y <= h; y++)
                    set(x, y, z, y == 0 ? 6 : y == h ? 1 : y >= h - 3 ? 2 : 3);
            }
    }
}

class GameView extends GLSurfaceView implements GLSurfaceView.Renderer {
    static final int[] TRI = {0, 1, 2, 0, 2, 3};
    static final int[][] N = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    static final int[][] F = {
        {1, 0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1},
        {0, 0, 0, 0, 0, 1, 0, 1, 1, 0, 1, 0},
        {0, 1, 0, 0, 1, 1, 1, 1, 1, 1, 1, 0},
        {0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1},
        {0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1, 1},
        {0, 0, 0, 0, 1, 0, 1, 1, 0, 1, 0, 0}};
    static final float[] S = {.8f, .8f, 1f, .5f, .65f, .65f};
    static final float[][] COL = {null,
        {.33f, .65f, .22f}, {.55f, .38f, .24f}, {.5f, .5f, .5f},
        {.72f, .57f, .33f}, {.42f, .42f, .42f}, {.2f, .2f, .2f}};

    final World world = new World();
    volatile boolean fw, bk, lf, rt, jump;
    volatile float yaw, pitch;
    volatile int sel = 1;
    float px = 32.5f, py = 31f, pz = 32.5f, vy;
    boolean ground, dirty = true;
    long last = System.nanoTime();

    float[] verts = new float[1 << 20];
    int n, cnt;
    FloatBuffer vb;
    int prog, ap, ac, um;
    final float[] proj = new float[16], view = new float[16], mvp = new float[16];

    int lookId = -1;
    float lx, ly;

    GameView(android.content.Context c) {
        super(c);
        setEGLContextClientVersion(2);
        setRenderer(this);
    }

    // ---------- controles de olhar (arrastar na tela) ----------
    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked(), i = e.getActionIndex();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) {
            if (lookId < 0) { lookId = e.getPointerId(i); lx = e.getX(i); ly = e.getY(i); }
        } else if (a == MotionEvent.ACTION_MOVE) {
            int k = e.findPointerIndex(lookId);
            if (k >= 0) {
                float x = e.getX(k), y = e.getY(k);
                yaw += (x - lx) * .2f;
                pitch = Math.max(-89, Math.min(89, pitch - (y - ly) * .2f));
                lx = x; ly = y;
            }
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL
                || (a == MotionEvent.ACTION_POINTER_UP && e.getPointerId(i) == lookId)) {
            lookId = -1;
        }
        return true;
    }

    // ---------- física ----------
    boolean hit(float x, float y, float z) {
        float r = .3f;
        float[] hs = {.01f, .9f, 1.79f};
        for (int i = 0; i < 2; i++)
            for (int j = 0; j < 2; j++)
                for (float h : hs)
                    if (world.solid((int) Math.floor(x + (i == 0 ? -r : r)),
                            (int) Math.floor(y + h),
                            (int) Math.floor(z + (j == 0 ? -r : r)))) return true;
        return false;
    }

    void step(float dt) {
        dt = Math.min(dt, .05f);
        float r = (float) Math.toRadians(yaw), s = (float) Math.sin(r), c = (float) Math.cos(r);
        float f = (fw ? 1 : 0) - (bk ? 1 : 0), t = (rt ? 1 : 0) - (lf ? 1 : 0);
        float sp = 4.3f * dt;
        float mx = (s * f + c * t) * sp, mz = (-c * f + s * t) * sp;
        if (!hit(px + mx, py, pz)) px += mx;
        if (!hit(px, py, pz + mz)) pz += mz;
        if (jump && ground) vy = 8.5f;
        vy -= 25f * dt;
        float dy = vy * dt;
        ground = false;
        if (!hit(px, py + dy, pz)) py += dy;
        else { if (vy < 0) ground = true; vy = 0; }
    }

    float[] dir() {
        float y = (float) Math.toRadians(yaw), p = (float) Math.toRadians(pitch);
        return new float[]{(float) (Math.sin(y) * Math.cos(p)), (float) Math.sin(p), (float) (-Math.cos(y) * Math.cos(p))};
    }

    // ---------- quebrar / colocar ----------
    int[] ray() {
        float ex = px, ey = py + 1.62f, ez = pz;
        float[] d = dir();
        int cx = (int) Math.floor(ex), cy = (int) Math.floor(ey), cz = (int) Math.floor(ez);
        for (float t = 0; t < 5f; t += .02f) {
            int x = (int) Math.floor(ex + d[0] * t), y = (int) Math.floor(ey + d[1] * t), z = (int) Math.floor(ez + d[2] * t);
            if (x != cx || y != cy || z != cz) {
                if (world.get(x, y, z) != 0) return new int[]{x, y, z, cx, cy, cz};
                cx = x; cy = y; cz = z;
            }
        }
        return null;
    }

    void breakBlock() {
        int[] r = ray();
        if (r != null && world.get(r[0], r[1], r[2]) != 6) {
            world.set(r[0], r[1], r[2], 0);
            dirty = true;
        }
    }

    void placeBlock() {
        int[] r = ray();
        if (r == null || !world.in(r[3], r[4], r[5]) || world.get(r[3], r[4], r[5]) != 0) return;
        boolean overlap = r[3] + 1 > px - .3f && r[3] < px + .3f
                && r[4] + 1 > py && r[4] < py + 1.8f
                && r[5] + 1 > pz - .3f && r[5] < pz + .3f;
        if (overlap) return;
        world.set(r[3], r[4], r[5], sel);
        dirty = true;
    }

    // ---------- malha ----------
    void vtx(float x, float y, float z, float r, float g, float b) {
        if (n + 6 > verts.length) verts = Arrays.copyOf(verts, verts.length * 2);
        verts[n++] = x; verts[n++] = y; verts[n++] = z;
        verts[n++] = r; verts[n++] = g; verts[n++] = b;
    }

    void build() {
        n = 0;
        for (int y = 0; y < World.H; y++)
            for (int z = 0; z < World.D; z++)
                for (int x = 0; x < World.W; x++) {
                    int t = world.get(x, y, z);
                    if (t == 0) continue;
                    float j = ((x * 73856093 ^ y * 19349663 ^ z * 83492791) & 15) / 15f * .1f - .05f;
                    for (int f = 0; f < 6; f++) {
                        int ny = y + N[f][1];
                        if (ny < 0 || world.get(x + N[f][0], ny, z + N[f][2]) != 0) continue;
                        float[] c = (t == 1 && f != 2) ? COL[2] : COL[t];
                        float s = S[f] + j;
                        int[] q = F[f];
                        for (int k : TRI)
                            vtx(x + q[k * 3], y + q[k * 3 + 1], z + q[k * 3 + 2], c[0] * s, c[1] * s, c[2] * s);
                    }
                }
        vb = ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        vb.put(verts, 0, n);
        cnt = n / 6;
    }

    // ---------- OpenGL ----------
    int sh(int type, String src) {
        int s = GLES20.glCreateShader(type);
        GLES20.glShaderSource(s, src);
        GLES20.glCompileShader(s);
        return s;
    }

    @Override public void onSurfaceCreated(GL10 gl, EGLConfig cfg) {
        GLES20.glClearColor(.53f, .81f, .92f, 1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        prog = GLES20.glCreateProgram();
        GLES20.glAttachShader(prog, sh(GLES20.GL_VERTEX_SHADER,
            "uniform mat4 u;attribute vec4 p;attribute vec3 c;varying vec3 v;void main(){gl_Position=u*p;v=c;}"));
        GLES20.glAttachShader(prog, sh(GLES20.GL_FRAGMENT_SHADER,
            "precision mediump float;varying vec3 v;void main(){gl_FragColor=vec4(v,1.0);}"));
        GLES20.glLinkProgram(prog);
        ap = GLES20.glGetAttribLocation(prog, "p");
        ac = GLES20.glGetAttribLocation(prog, "c");
        um = GLES20.glGetUniformLocation(prog, "u");
        dirty = true;
        last = System.nanoTime();
    }

    @Override public void onSurfaceChanged(GL10 gl, int w, int h) {
        GLES20.glViewport(0, 0, w, h);
        Matrix.perspectiveM(proj, 0, 70f, (float) w / h, .05f, 200f);
    }

    @Override public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        float dt = (now - last) / 1e9f;
        last = now;
        step(dt);
        if (dirty) { dirty = false; build(); }
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        if (cnt == 0) return;
        float ex = px, ey = py + 1.62f, ez = pz;
        float[] d = dir();
        Matrix.setLookAtM(view, 0, ex, ey, ez, ex + d[0], ey + d[1], ez + d[2], 0, 1, 0);
        Matrix.multiplyMM(mvp, 0, proj, 0, view, 0);
        GLES20.glUseProgram(prog);
        GLES20.glUniformMatrix4fv(um, 1, false, mvp, 0);
        vb.position(0);
        GLES20.glVertexAttribPointer(ap, 3, GLES20.GL_FLOAT, false, 24, vb);
        GLES20.glEnableVertexAttribArray(ap);
        vb.position(3);
        GLES20.glVertexAttribPointer(ac, 3, GLES20.GL_FLOAT, false, 24, vb);
        GLES20.glEnableVertexAttribArray(ac);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cnt);
    }
}
