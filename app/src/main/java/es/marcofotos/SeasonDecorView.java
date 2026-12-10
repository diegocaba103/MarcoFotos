package es.marcofotos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/**
 * Paisaje del reloj de temporada, dibujado a mano:
 * Navidad → guirnalda de luces que parpadean, árboles con bolas y estrella, suelo nevado;
 * invierno → colinas nevadas y pinos; primavera → prado con flores;
 * verano → sol y olas del mar; otoño → colinas y árboles anaranjados.
 */
public class SeasonDecorView extends View {

    public static final int CHRISTMAS = 0, WINTER = 1, SPRING = 2, SUMMER = 3, AUTUMN = 4;

    private final int theme;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private boolean animating;
    private final float density;

    public SeasonDecorView(Context c, int theme) {
        super(c);
        this.theme = theme;
        density = c.getResources().getDisplayMetrics().density;
    }

    /** Las luces de Navidad parpadean y las olas se mueven: se repinta unas 12 veces por segundo. */
    public void setAnimating(boolean on) {
        animating = on;
        if (on) invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        if (w == 0) return;
        long t = SystemClock.uptimeMillis();
        switch (theme) {
            case CHRISTMAS: drawChristmas(c, w, h, t); break;
            case WINTER: drawWinter(c, w, h); break;
            case SPRING: drawSpring(c, w, h); break;
            case SUMMER: drawSummer(c, w, h, t); break;
            default: drawAutumn(c, w, h); break;
        }
        if (animating && (theme == CHRISTMAS || theme == SUMMER)) postInvalidateDelayed(80);
    }

    // ───────────────────────── Navidad ─────────────────────────

    private void drawChristmas(Canvas c, float w, float h, long t) {
        // Guirnalda de luces arriba (dos curvas)
        drawGarland(c, -w * 0.02f, w * 0.52f, h * 0.02f, h * 0.11f, t, 0);
        drawGarland(c, w * 0.48f, w * 1.02f, h * 0.02f, h * 0.11f, t, 7);

        // Suelo nevado
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFEAF2FA);
        path.reset();
        path.moveTo(0, h * 0.88f);
        path.quadTo(w * 0.25f, h * 0.82f, w * 0.5f, h * 0.87f);
        path.quadTo(w * 0.78f, h * 0.92f, w, h * 0.85f);
        path.lineTo(w, h);
        path.lineTo(0, h);
        path.close();
        c.drawPath(path, p);

        // Árboles
        float unit = Math.min(w, h);
        drawTree(c, w * 0.08f, h * 0.87f, unit * 0.30f, t, 1);
        drawTree(c, w * 0.17f, h * 0.885f, unit * 0.20f, t, 2);
        drawTree(c, w * 0.90f, h * 0.86f, unit * 0.34f, t, 3);
        drawTree(c, w * 0.80f, h * 0.885f, unit * 0.18f, t, 4);

        // Regalos al pie del árbol grande
        drawGift(c, w * 0.86f - unit * 0.05f, h * 0.885f, unit * 0.06f, 0xFFD94040, 0xFFFFD54F);
        drawGift(c, w * 0.93f, h * 0.89f, unit * 0.05f, 0xFF3F8CD9, 0xFFFFFFFF);
    }

    private void drawGarland(Canvas c, float x1, float x2, float yTop, float sag, long t, int seed) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * density);
        p.setColor(0xFF2E4A3A);
        path.reset();
        path.moveTo(x1, yTop);
        path.quadTo((x1 + x2) / 2, yTop + sag * 2, x2, yTop);
        c.drawPath(path, p);

        int[] colors = {0xFFFF5A5A, 0xFFFFD54F, 0xFF66E08A, 0xFF5AB8FF, 0xFFFF9BE0};
        int n = 11;
        p.setStyle(Paint.Style.FILL);
        for (int i = 1; i < n; i++) {
            float u = i / (float) n;
            float x = (1 - u) * (1 - u) * x1 + 2 * (1 - u) * u * (x1 + x2) / 2 + u * u * x2;
            float y = (1 - u) * (1 - u) * yTop + 2 * (1 - u) * u * (yTop + sag * 2) + u * u * yTop;
            int col = colors[(i + seed) % colors.length];
            boolean on = ((t / 600) + i + seed) % 3 != 0;
            float r = 6 * density;
            if (on) { // brillo alrededor de la bombilla encendida
                p.setColor((col & 0x00FFFFFF) | 0x40000000);
                c.drawCircle(x, y + r, r * 2.2f, p);
            }
            p.setColor(on ? col : (col & 0x00FFFFFF) | 0x66000000);
            c.drawOval(x - r * 0.75f, y + r * 0.2f, x + r * 0.75f, y + r * 2.2f, p);
        }
    }

    private void drawTree(Canvas c, float cx, float base, float size, long t, int seed) {
        p.setStyle(Paint.Style.FILL);
        // Tronco
        p.setColor(0xFF6B4226);
        c.drawRect(cx - size * 0.06f, base - size * 0.12f, cx + size * 0.06f, base, p);
        // Tres pisos de ramas
        int[] greens = {0xFF1F6B3F, 0xFF237A47, 0xFF2A8A52};
        for (int k = 0; k < 3; k++) {
            float bottom = base - size * 0.1f - k * size * 0.24f;
            float half = size * (0.42f - k * 0.1f);
            float top = bottom - size * 0.42f;
            p.setColor(greens[k]);
            path.reset();
            path.moveTo(cx, top);
            path.lineTo(cx + half, bottom);
            path.lineTo(cx - half, bottom);
            path.close();
            c.drawPath(path, p);
        }
        // Bolas
        int[] balls = {0xFFFF5A5A, 0xFFFFD54F, 0xFF5AB8FF, 0xFFFFFFFF};
        float[][] pos = {{-0.22f, 0.22f}, {0.18f, 0.30f}, {-0.08f, 0.45f}, {0.14f, 0.55f}, {-0.16f, 0.62f}, {0.05f, 0.72f}};
        for (int i = 0; i < pos.length; i++) {
            boolean on = ((t / 900) + i + seed) % 4 != 0;
            p.setColor(on ? balls[(i + seed) % balls.length] : 0xFF8A8A8A);
            c.drawCircle(cx + pos[i][0] * size, base - pos[i][1] * size, size * 0.035f, p);
        }
        // Estrella
        float sy = base - size * 0.1f - 2 * size * 0.24f - size * 0.42f;
        drawStar(c, cx, sy, size * 0.08f, 0xFFFFD54F);
    }

    private void drawStar(Canvas c, float cx, float cy, float r, int color) {
        p.setColor(color);
        path.reset();
        for (int i = 0; i < 10; i++) {
            double a = Math.PI / 2 + i * Math.PI / 5;
            float rr = i % 2 == 0 ? r : r * 0.45f;
            float x = cx + (float) Math.cos(a) * rr, y = cy - (float) Math.sin(a) * rr;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
        c.drawPath(path, p);
    }

    private void drawGift(Canvas c, float x, float base, float s, int box, int ribbon) {
        p.setColor(box);
        c.drawRect(x, base - s, x + s, base, p);
        p.setColor(ribbon);
        c.drawRect(x + s * 0.42f, base - s, x + s * 0.58f, base, p);
        c.drawRect(x, base - s * 0.58f, x + s, base - s * 0.42f, p);
    }

    // ───────────────────────── Invierno ─────────────────────────

    private void drawWinter(Canvas c, float w, float h) {
        p.setStyle(Paint.Style.FILL);
        hill(c, w, h, 0.78f, 0.70f, 0.82f, 0xFFB9CCE0);
        float unit = Math.min(w, h);
        for (int i = 0; i < 6; i++) {
            float x = w * (0.05f + i * 0.18f) + (i % 2) * w * 0.04f;
            pine(c, x, h * (0.80f + (i % 3) * 0.015f), unit * (0.14f + (i % 3) * 0.04f), 0xFF34506B);
        }
        hill(c, w, h, 0.88f, 0.84f, 0.90f, 0xFFF2F7FC);
    }

    private void pine(Canvas c, float cx, float base, float size, int color) {
        p.setColor(color);
        path.reset();
        path.moveTo(cx, base - size);
        path.lineTo(cx + size * 0.3f, base);
        path.lineTo(cx - size * 0.3f, base);
        path.close();
        c.drawPath(path, p);
    }

    private void hill(Canvas c, float w, float h, float yLeft, float yMid, float yRight, int color) {
        p.setColor(color);
        path.reset();
        path.moveTo(0, h * yLeft);
        path.quadTo(w * 0.5f, h * (2 * yMid - (yLeft + yRight) / 2), w, h * yRight);
        path.lineTo(w, h);
        path.lineTo(0, h);
        path.close();
        c.drawPath(path, p);
    }

    // ───────────────────────── Primavera ─────────────────────────

    private void drawSpring(Canvas c, float w, float h) {
        p.setStyle(Paint.Style.FILL);
        hill(c, w, h, 0.84f, 0.78f, 0.86f, 0xFF8BC98A);
        hill(c, w, h, 0.92f, 0.88f, 0.90f, 0xFF6DB56E);
        int[] petals = {0xFFFF8FB1, 0xFFFFFFFF, 0xFFFFD54F, 0xFFC58BFF, 0xFFFF6F61};
        float unit = Math.min(w, h);
        for (int i = 0; i < 14; i++) {
            float x = w * (0.03f + i * 0.072f);
            float base = h * (0.95f - (i % 3) * 0.02f);
            float stem = unit * (0.07f + (i % 4) * 0.02f);
            p.setColor(0xFF3E8E45);
            c.drawRect(x - density, base - stem, x + density, base, p);
            flower(c, x, base - stem, unit * 0.022f, petals[i % petals.length]);
        }
    }

    private void flower(Canvas c, float cx, float cy, float r, int color) {
        p.setColor(color);
        for (int k = 0; k < 5; k++) {
            double a = k * 2 * Math.PI / 5;
            c.drawCircle(cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, r * 0.8f, p);
        }
        p.setColor(0xFFFFC83D);
        c.drawCircle(cx, cy, r * 0.6f, p);
    }

    // ───────────────────────── Verano ─────────────────────────

    private void drawSummer(Canvas c, float w, float h, long t) {
        p.setStyle(Paint.Style.FILL);
        // Sol con resplandor
        float sx = w * 0.84f, sy = h * 0.2f, sr = Math.min(w, h) * 0.09f;
        p.setShader(new RadialGradient(sx, sy, sr * 3.5f, 0x88FFE08A, 0x00FFE08A, Shader.TileMode.CLAMP));
        c.drawCircle(sx, sy, sr * 3.5f, p);
        p.setShader(null);
        p.setColor(0xFFFFD54F);
        c.drawCircle(sx, sy, sr, p);
        // Mar con olas que se mueven
        int[] sea = {0xFF4FB3E8, 0xFF2E8FCB, 0xFF1F6FA8};
        for (int k = 0; k < 3; k++) {
            float y0 = h * (0.80f + k * 0.06f);
            float amp = h * 0.012f, len = w / 3.5f;
            float shift = (t / (30f + k * 12f)) % len;
            p.setColor(sea[k]);
            path.reset();
            path.moveTo(0, h);
            for (float x = -len; x <= w + len; x += 8) {
                float y = y0 + (float) Math.sin((x + shift * (k % 2 == 0 ? 1 : -1)) / len * 2 * Math.PI) * amp;
                if (x == -len) path.lineTo(0, y);
                path.lineTo(Math.max(0, Math.min(w, x)), y);
            }
            path.lineTo(w, h);
            path.close();
            c.drawPath(path, p);
        }
    }

    // ───────────────────────── Otoño ─────────────────────────

    private void drawAutumn(Canvas c, float w, float h) {
        p.setStyle(Paint.Style.FILL);
        hill(c, w, h, 0.80f, 0.74f, 0.84f, 0xFF8A5A3A);
        float unit = Math.min(w, h);
        int[] crowns = {0xFFE07B39, 0xFFC4452F, 0xFFE8A93C, 0xFFD9672B};
        for (int i = 0; i < 5; i++) {
            float x = w * (0.08f + i * 0.21f);
            float base = h * (0.82f + (i % 2) * 0.02f);
            float s = unit * (0.12f + (i % 3) * 0.03f);
            p.setColor(0xFF5A3A24);
            c.drawRect(x - s * 0.06f, base - s * 0.9f, x + s * 0.06f, base, p);
            p.setColor(crowns[i % crowns.length]);
            c.drawCircle(x, base - s, s * 0.45f, p);
            c.drawCircle(x - s * 0.3f, base - s * 0.8f, s * 0.32f, p);
            c.drawCircle(x + s * 0.3f, base - s * 0.8f, s * 0.32f, p);
        }
        hill(c, w, h, 0.92f, 0.88f, 0.93f, 0xFF6E452B);
    }
}
