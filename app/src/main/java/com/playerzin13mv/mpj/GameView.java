package com.playerzin13mv.mpj;

import android.content.Context;
import android.graphics.Bitmap;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import android.view.MotionEvent;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Iterator;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

class GameView extends GLSurfaceView implements GLSurfaceView.Renderer {
    static final float SC = 1.8f / 32f;
    static final int[][] EDGES = {{0, 1}, {1, 3}, {3, 2}, {2, 0}, {4, 5}, {5, 7}, {7, 6}, {6, 4},
        {0, 4}, {1, 5}, {2, 6}, {3, 7}};

    final World world = new World(new java.util.Random().nextInt(1 << 20));
    final Bitmap atlasBmp, skinBmp;

    volatile boolean fw, bk, lf, rt, jump, thirdPerson;
    volatile float yaw, pitch;
    volatile int sel = 0;
    volatile int radius = 5;

    float px = 8.5f, py = 40f, pz = 8.5f, vy;
    boolean ground, spawned;
    float bodyYaw, walk, walkAmt, swing;
    int[] target;
    long last = System.nanoTime();
    int frame;

    int prog, ap, at, ac, um, us, ufg, ufc;
    int texAtlas, texSkin;
    final float[] proj = new float[16], view = new float[16], vp = new float[16];
    final float[] mvp = new float[16], m = new float[16], base = new float[16];
    FloatBuffer head, body, arm, leg, lines;

    int lookId = -1;
    float lx, ly;

    GameView(Context ctx, Bitmap atlas, Bitmap skin) {
        super(ctx);
        atlasBmp = atlas;
        skinBmp = skin;
        head = box(-4, 0, -4, 4, 8, 4, 0, 0, 8, 8, 8);
        body = box(-4, 12, -2, 4, 24, 2, 16, 16, 8, 12, 4);
        arm = box(-2, -12, -2, 2, 0, 2, 40, 16, 4, 12, 4);
        leg = box(-2, -12, -2, 2, 0, 2, 0, 16, 4, 12, 4);
        lines = ByteBuffer.allocateDirect(24 * 8 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        setEGLContextClientVersion(2);
        setRenderer(this);
        world.worker.start();
    }

    void shutdown() {
        world.worker.running = false;
        world.worker.interrupt();
    }

    // ---------- modelo do Steve ----------
    void quad(float[] o, int[] n, float[] p, float u, float v, float w, float h, float s) {
        float[] cu = {u, u + w, u + w, u};
        float[] cv = {v + h, v + h, v, v};
        int[] tri = {0, 1, 2, 0, 2, 3};
        for (int k : tri) {
            o[n[0]++] = p[k * 3] * SC; o[n[0]++] = p[k * 3 + 1] * SC; o[n[0]++] = p[k * 3 + 2] * SC;
            o[n[0]++] = cu[k] / 64f; o[n[0]++] = cv[k] / 32f;
            o[n[0]++] = s; o[n[0]++] = s; o[n[0]++] = s;
        }
    }

    FloatBuffer box(float x0, float y0, float z0, float x1, float y1, float z1,
                    int u0, int v0, int w, int h, int d) {
        float[] o = new float[36 * 8];
        int[] n = {0};
        quad(o, n, new float[]{x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1}, u0 + d, v0 + d, w, h, .85f);
        quad(o, n, new float[]{x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0}, u0 + 2 * d + w, v0 + d, w, h, .85f);
        quad(o, n, new float[]{x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0}, u0, v0 + d, d, h, .75f);
        quad(o, n, new float[]{x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1}, u0 + d + w, v0 + d, d, h, .75f);
        quad(o, n, new float[]{x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0}, u0 + d, v0, w, d, 1f);
        quad(o, n, new float[]{x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1}, u0 + d + w, v0, w, d, .6f);
        FloatBuffer fb = ByteBuffer.allocateDirect(o.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        fb.put(o);
        fb.position(0);
        return fb;
    }

    // ---------- controles de olhar ----------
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

    // ---------- fisica ----------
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
        if (!spawned) {
            Chunk c = world.chunk(0, 0);
            if (c == null) return;
            py = world.topY((int) px, (int) pz) + 1.05f;
            spawned = true;
        }
        float r = (float) Math.toRadians(yaw), s = (float) Math.sin(r), c = (float) Math.cos(r);
        float f = (fw ? 1 : 0) - (bk ? 1 : 0), t = (rt ? 1 : 0) - (lf ? 1 : 0);
        boolean moving = f != 0 || t != 0;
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
        if (py < -20) { py = Chunk.H; vy = 0; }

        walkAmt += ((moving ? 1f : 0f) - walkAmt) * Math.min(1f, dt * 10f);
        if (moving) walk += dt * 9f;
        float diff = yaw - bodyYaw;
        diff = diff - 360f * (float) Math.floor((diff + 180f) / 360f);
        if (moving) bodyYaw += diff * Math.min(1f, dt * 12f);
        else if (Math.abs(diff) > 50f) bodyYaw += diff - Math.signum(diff) * 50f;
        if (swing > 0) swing = Math.max(0f, swing - dt * 3.5f);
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
        swing = 1f;
        int[] r = ray();
        if (r != null && world.get(r[0], r[1], r[2]) != Blocks.BEDROCK) world.set(r[0], r[1], r[2], 0);
    }

    void placeBlock() {
        swing = 1f;
        int[] r = ray();
        if (r == null || r[4] < 0 || r[4] >= Chunk.H || world.get(r[3], r[4], r[5]) != 0) return;
        boolean overlap = r[3] + 1 > px - .3f && r[3] < px + .3f
                && r[4] + 1 > py && r[4] < py + 1.8f
                && r[5] + 1 > pz - .3f && r[5] < pz + .3f;
        if (overlap) return;
        world.set(r[3], r[4], r[5], Blocks.PLACEABLE[sel]);
    }

    // ---------- OpenGL ----------
    int sh(int type, String src) {
        int s = GLES20.glCreateShader(type);
        GLES20.glShaderSource(s, src);
        GLES20.glCompileShader(s);
        return s;
    }

    int makeTex(Bitmap b) {
        int[] t = new int[1];
        GLES20.glGenTextures(1, t, 0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0]);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0);
        return t[0];
    }

    @Override public void onSurfaceCreated(GL10 gl, EGLConfig cfg) {
        GLES20.glClearColor(.53f, .81f, .92f, 1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        prog = GLES20.glCreateProgram();
        GLES20.glAttachShader(prog, sh(GLES20.GL_VERTEX_SHADER,
            "uniform mat4 u;attribute vec4 p;attribute vec2 t;attribute vec3 c;"
            + "varying vec2 vt;varying vec3 vc;varying float vw;"
            + "void main(){gl_Position=u*p;vt=t;vc=c;vw=gl_Position.w;}"));
        GLES20.glAttachShader(prog, sh(GLES20.GL_FRAGMENT_SHADER,
            "precision mediump float;uniform sampler2D s;uniform vec2 fg;uniform vec3 fc;"
            + "varying vec2 vt;varying vec3 vc;varying float vw;"
            + "void main(){vec4 k=texture2D(s,vt);if(k.a<0.5)discard;"
            + "float f=clamp((vw-fg.x)/(fg.y-fg.x),0.0,1.0);"
            + "gl_FragColor=vec4(mix(k.rgb*vc,fc,f),1.0);}"));
        GLES20.glLinkProgram(prog);
        ap = GLES20.glGetAttribLocation(prog, "p");
        at = GLES20.glGetAttribLocation(prog, "t");
        ac = GLES20.glGetAttribLocation(prog, "c");
        um = GLES20.glGetUniformLocation(prog, "u");
        us = GLES20.glGetUniformLocation(prog, "s");
        ufg = GLES20.glGetUniformLocation(prog, "fg");
        ufc = GLES20.glGetUniformLocation(prog, "fc");
        texAtlas = makeTex(atlasBmp);
        texSkin = makeTex(skinBmp);
        for (Chunk c : world.chunks.values()) { c.vbo = 0; c.vcount = 0; c.dirty = true; }
        last = System.nanoTime();
    }

    @Override public void onSurfaceChanged(GL10 gl, int w, int h) {
        GLES20.glViewport(0, 0, w, h);
        Matrix.perspectiveM(proj, 0, 70f, (float) w / h, .05f, 300f);
    }

    void upload(Chunk c, float[] p) {
        if (c.vbo == 0) {
            int[] t = new int[1];
            GLES20.glGenBuffers(1, t, 0);
            c.vbo = t[0];
        }
        c.vcount = p.length / 8;
        if (c.vcount == 0) return;
        FloatBuffer fb = ByteBuffer.allocateDirect(p.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        fb.put(p);
        fb.position(0);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, c.vbo);
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, p.length * 4, fb, GLES20.GL_STATIC_DRAW);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
    }

    void uploadPending() {
        int up = 0;
        for (Chunk c : world.chunks.values()) {
            float[] p = c.pending.getAndSet(null);
            if (p == null) continue;
            upload(c, p);
            if (++up >= 4) break;
        }
    }

    void unload() {
        int lim = (radius + 3) * (radius + 3);
        for (Iterator<Chunk> it = world.chunks.values().iterator(); it.hasNext(); ) {
            Chunk c = it.next();
            int dx = c.cx - world.pcx, dz = c.cz - world.pcz;
            if (dx * dx + dz * dz > lim && !c.modified) {
                if (c.vbo != 0) GLES20.glDeleteBuffers(1, new int[]{c.vbo}, 0);
                it.remove();
            }
        }
    }

    void bindClient(FloatBuffer fb) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
        fb.position(0);
        GLES20.glVertexAttribPointer(ap, 3, GLES20.GL_FLOAT, false, 32, fb);
        fb.position(3);
        GLES20.glVertexAttribPointer(at, 2, GLES20.GL_FLOAT, false, 32, fb);
        fb.position(5);
        GLES20.glVertexAttribPointer(ac, 3, GLES20.GL_FLOAT, false, 32, fb);
    }

    void drawModel(FloatBuffer fb, float[] model, float[] viewProj) {
        Matrix.multiplyMM(mvp, 0, viewProj, 0, model, 0);
        GLES20.glUniformMatrix4fv(um, 1, false, mvp, 0);
        bindClient(fb);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36);
    }

    void limb(FloatBuffer fb, float tx, float ty, float tz, float rx) {
        System.arraycopy(base, 0, m, 0, 16);
        Matrix.translateM(m, 0, tx, ty, tz);
        Matrix.rotateM(m, 0, rx, 1, 0, 0);
        drawModel(fb, m, vp);
    }

    void drawPlayer() {
        Matrix.setIdentityM(base, 0);
        Matrix.translateM(base, 0, px, py, pz);
        Matrix.rotateM(base, 0, 180f - bodyYaw, 0, 1, 0);
        float ang = (float) Math.sin(walk) * walkAmt * 40f;
        float sw = swing > 0 ? (float) Math.sin((1f - swing) * Math.PI) : 0f;
        drawModel(body, base, vp);
        System.arraycopy(base, 0, m, 0, 16);
        Matrix.translateM(m, 0, 0, 24 * SC, 0);
        Matrix.rotateM(m, 0, bodyYaw - yaw, 0, 1, 0);
        Matrix.rotateM(m, 0, -pitch, 1, 0, 0);
        drawModel(head, m, vp);
        limb(arm, -6 * SC, 24 * SC, 0, -ang - 100f * sw);
        limb(arm, 6 * SC, 24 * SC, 0, ang);
        limb(leg, -2 * SC, 12 * SC, 0, ang);
        limb(leg, 2 * SC, 12 * SC, 0, -ang);
    }

    void drawHand() {
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT);
        float sw = swing > 0 ? (float) Math.sin((1f - swing) * Math.PI) : 0f;
        Matrix.setIdentityM(m, 0);
        Matrix.translateM(m, 0, .52f + (float) Math.sin(walk) * .02f * walkAmt,
            -.5f + Math.abs((float) Math.cos(walk)) * .02f * walkAmt, -.8f - sw * .2f);
        Matrix.rotateM(m, 0, 15f, 0, 1, 0);
        Matrix.rotateM(m, 0, 65f + sw * 45f, 1, 0, 0);
        Matrix.scaleM(m, 0, 1.7f, 1.7f, 1.7f);
        drawModel(arm, m, proj);
    }

    void drawOutline() {
        int[] t = target;
        if (t == null) return;
        float e = .003f;
        float[] cx = new float[8], cy = new float[8], cz = new float[8];
        for (int i = 0; i < 8; i++) {
            cx[i] = t[0] + ((i & 1) != 0 ? 1 + e : -e);
            cy[i] = t[1] + ((i & 2) != 0 ? 1 + e : -e);
            cz[i] = t[2] + ((i & 4) != 0 ? 1 + e : -e);
        }
        lines.position(0);
        for (int[] ed : EDGES)
            for (int k : ed) {
                lines.put(cx[k]); lines.put(cy[k]); lines.put(cz[k]);
                lines.put(.875f); lines.put(.875f);
                lines.put(0f); lines.put(0f); lines.put(0f);
            }
        lines.position(0);
        GLES20.glUniformMatrix4fv(um, 1, false, vp, 0);
        bindClient(lines);
        GLES20.glLineWidth(3f);
        GLES20.glDrawArrays(GLES20.GL_LINES, 0, 24);
    }

    @Override public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        float dt = Math.min((now - last) / 1e9f, .05f);
        last = now;
        step(dt);
        world.pcx = (int) Math.floor(px) >> 4;
        world.pcz = (int) Math.floor(pz) >> 4;
        world.worker.radius = radius;
        uploadPending();
        if (++frame % 60 == 0) unload();

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        float ex = px, ey = py + 1.62f, ez = pz;
        float[] d = dir();
        float cxp = ex, cyp = ey, czp = ez;
        if (thirdPerson) {
            float dist = 4f;
            for (float t = .2f; t <= 4f; t += .1f)
                if (world.solid((int) Math.floor(ex - d[0] * t), (int) Math.floor(ey - d[1] * t),
                        (int) Math.floor(ez - d[2] * t))) { dist = Math.max(.3f, t - .3f); break; }
            cxp = ex - d[0] * dist; cyp = ey - d[1] * dist; czp = ez - d[2] * dist;
        }
        Matrix.setLookAtM(view, 0, cxp, cyp, czp, cxp + d[0], cyp + d[1], czp + d[2], 0, 1, 0);
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0);
        target = ray();

        GLES20.glUseProgram(prog);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glUniform1i(us, 0);
        GLES20.glUniform3f(ufc, .53f, .81f, .92f);
        GLES20.glEnableVertexAttribArray(ap);
        GLES20.glEnableVertexAttribArray(at);
        GLES20.glEnableVertexAttribArray(ac);

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texAtlas);
        float fe = radius * 16f - 6f;
        GLES20.glUniform2f(ufg, fe * .55f, fe);
        GLES20.glUniformMatrix4fv(um, 1, false, vp, 0);
        float maxD = (radius + 1) * 16f;
        for (Chunk c : world.chunks.values()) {
            if (c.vcount == 0) continue;
            float vx = c.cx * 16 + 8 - cxp, vy2 = 32 - cyp, vz = c.cz * 16 + 8 - czp;
            if (vx * vx + vz * vz > maxD * maxD) continue;
            if (vx * d[0] + vy2 * d[1] + vz * d[2] < -34f) continue;
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, c.vbo);
            GLES20.glVertexAttribPointer(ap, 3, GLES20.GL_FLOAT, false, 32, 0);
            GLES20.glVertexAttribPointer(at, 2, GLES20.GL_FLOAT, false, 32, 12);
            GLES20.glVertexAttribPointer(ac, 3, GLES20.GL_FLOAT, false, 32, 20);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, c.vcount);
        }
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);

        drawOutline();

        GLES20.glUniform2f(ufg, 1000f, 2000f);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texSkin);
        if (thirdPerson) drawPlayer(); else drawHand();
    }
}
