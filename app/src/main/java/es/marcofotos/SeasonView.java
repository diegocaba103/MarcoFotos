package es.marcofotos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Random;

/**
 * Animación de temporada que se pinta encima de la pantalla durante unos segundos:
 * invierno → nieve, primavera → pétalos y flores, verano → rayos de sol y destellos,
 * otoño → hojas cayendo. No recibe toques (los deja pasar a lo de debajo).
 */
public class SeasonView extends View {

    public static final int WINTER = 0, SPRING = 1, SUMMER = 2, AUTUMN = 3;

    /** Duración de la animación. */
    private static final long DURATION_MS = 22_000;
    /** A partir de aquí no salen partículas nuevas; las que hay terminan de caer. */
    private static final long EMIT_MS = 16_000;

    private static class Particle {
        float x, y, vx, vy, size, rot, vrot, phase, sway;
        int color;
        int kind;
    }

    private final List<Particle> particles = new ArrayList<>();
    private final Random rnd = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shape = new Path();

    private int season = WINTER;
    private long startTime;
    private long lastFrame;
    private float emitAcc;
    private boolean running;
    /** Sin fin (para el reloj de temporada). */
    private boolean loop;

    public SeasonView(Context c) { super(c); init(); }
    public SeasonView(Context c, AttributeSet a) { super(c, a); init(); }
    public SeasonView(Context c, AttributeSet a, int s) { super(c, a, s); init(); }

    private void init() {
        setClickable(false);
        setFocusable(false);
        setWillNotDraw(false);
    }

    /** Estación según la fecha (hemisferio norte). */
    public static int currentSeason() {
        Calendar c = Calendar.getInstance();
        int m = c.get(Calendar.MONTH) + 1, d = c.get(Calendar.DAY_OF_MONTH);
        int md = m * 100 + d;
        if (md >= 320 && md < 621) return SPRING;
        if (md >= 621 && md < 922) return SUMMER;
        if (md >= 922 && md < 1201) return AUTUMN;
        return WINTER; // diciembre (Navidad) hasta el 19 de marzo
    }

    public boolean isRunning() {
        return running;
    }

    public void start() {
        startInternal(currentSeason(), false);
    }

    /** Animación continua con la estación indicada (para el reloj de temporada). */
    public void startLoop(int season) {
        startInternal(season, true);
    }

    private void startInternal(int s, boolean forever) {
        if (getWidth() == 0) return;
        season = s;
        loop = forever;
        particles.clear();
        startTime = SystemClock.uptimeMillis();
        lastFrame = startTime;
        emitAcc = 0;
        running = true;
        setVisibility(VISIBLE);
        if (season == SUMMER) {
            float r = Math.max(getWidth(), getHeight()) * 0.9f;
            rayPaint.setShader(new RadialGradient(getWidth(), 0, r,
                    new int[]{0x66FFE9A8, 0x22FFD36B, 0x00FFD36B}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        }
        postInvalidateOnAnimation();
    }

    public void stop() {
        running = false;
        particles.clear();
        // INVISIBLE (no GONE): así la vista conserva su tamaño y puede volver a arrancar
        setVisibility(INVISIBLE);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!running) return;
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(0.05f, (now - lastFrame) / 1000f);
        lastFrame = now;
        long elapsed = now - startTime;
        if (!loop && elapsed > DURATION_MS) {
            stop();
            return;
        }

        float w = getWidth(), h = getHeight();
        // Aparece y desaparece suavemente
        float fade = loop ? Math.min(1f, elapsed / 1500f)
                : Math.min(1f, Math.min(elapsed / 1500f, (DURATION_MS - elapsed) / 2500f));

        if (season == SUMMER) drawSunRays(c, w, h, elapsed, fade);

        // Nuevas partículas
        if (loop || elapsed < EMIT_MS) {
            emitAcc += dt * ratePerSecond();
            while (emitAcc >= 1f) {
                emitAcc -= 1f;
                particles.add(newParticle(w, h));
            }
        }

        for (int i = particles.size() - 1; i >= 0; i--) {
            Particle p = particles.get(i);
            p.phase += dt;
            p.x += (p.vx + (float) Math.sin(p.phase * 1.3f) * p.sway) * dt;
            p.y += p.vy * dt;
            p.rot += p.vrot * dt;
            if (p.y > h + p.size * 3 || p.x < -p.size * 4 || p.x > w + p.size * 4 || p.y < -h) {
                particles.remove(i);
                continue;
            }
            drawParticle(c, p, fade);
        }
        postInvalidateOnAnimation();
    }

    private float ratePerSecond() {
        switch (season) {
            case WINTER: return 7f;
            case AUTUMN: return 1.6f;
            case SPRING: return 2.2f;
            default: return 2.5f; // destellos de verano
        }
    }

    private Particle newParticle(float w, float h) {
        Particle p = new Particle();
        p.phase = rnd.nextFloat() * 6f;
        p.rot = rnd.nextFloat() * 360f;
        switch (season) {
            case WINTER:
                p.size = dp(2f + rnd.nextFloat() * 4f);
                p.x = rnd.nextFloat() * w;
                p.y = -p.size * 2;
                p.vy = dp(40 + rnd.nextFloat() * 50) * (0.6f + p.size / dp(6f));
                p.vx = dp(-6 + rnd.nextFloat() * 12);
                p.sway = dp(10 + rnd.nextFloat() * 20);
                p.color = 0xFFFFFFFF;
                p.kind = rnd.nextInt(6) == 0 ? 1 : 0; // algún copo con forma de estrella
                break;
            case AUTUMN: {
                int[] colors = {0xFFE07B39, 0xFFC4452F, 0xFFE8A93C, 0xFF9C5A2E, 0xFFD9672B};
                p.size = dp(10 + rnd.nextFloat() * 10);
                p.x = rnd.nextFloat() * w;
                p.y = -p.size * 2;
                p.vy = dp(45 + rnd.nextFloat() * 45);
                p.vx = dp(-15 + rnd.nextFloat() * 40);
                p.sway = dp(30 + rnd.nextFloat() * 40);
                p.vrot = -120 + rnd.nextFloat() * 240;
                p.color = colors[rnd.nextInt(colors.length)];
                break;
            }
            case SPRING: {
                int[] colors = {0xFFFFC1D6, 0xFFFFD9E6, 0xFFFFFFFF, 0xFFF7A8C4, 0xFFFFE08A};
                p.size = dp(6 + rnd.nextFloat() * 8);
                p.x = rnd.nextFloat() * w * 1.2f - w * 0.2f;
                p.y = -p.size * 2;
                p.vy = dp(35 + rnd.nextFloat() * 35);
                p.vx = dp(15 + rnd.nextFloat() * 30);
                p.sway = dp(20 + rnd.nextFloat() * 25);
                p.vrot = -90 + rnd.nextFloat() * 180;
                p.color = colors[rnd.nextInt(colors.length)];
                p.kind = rnd.nextInt(5) == 0 ? 1 : 0; // a veces una flor entera
                break;
            }
            default: { // Verano: destellos que suben despacio
                p.size = dp(2 + rnd.nextFloat() * 3.5f);
                p.x = w * (0.35f + rnd.nextFloat() * 0.65f);
                p.y = h * (0.1f + rnd.nextFloat() * 0.8f);
                p.vy = -dp(8 + rnd.nextFloat() * 12);
                p.vx = -dp(4 + rnd.nextFloat() * 8);
                p.sway = dp(4);
                p.color = 0xFFFFF1B8;
                break;
            }
        }
        return p;
    }

    private void drawParticle(Canvas c, Particle p, float fade) {
        int baseAlpha = (p.color >>> 24);
        float alpha = fade;
        if (season == SUMMER) alpha *= 0.5f + 0.5f * (float) Math.sin(p.phase * 3f); // parpadeo
        if (season == WINTER) alpha *= 0.85f;
        paint.setColor(p.color);
        paint.setAlpha((int) (baseAlpha * Math.max(0f, alpha)));

        c.save();
        c.translate(p.x, p.y);
        c.rotate(p.rot);
        switch (season) {
            case WINTER:
                if (p.kind == 1) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(Math.max(1f, p.size * 0.25f));
                    paint.setStrokeCap(Paint.Cap.ROUND);
                    float r = p.size * 1.6f;
                    for (int k = 0; k < 3; k++) {
                        c.drawLine(-r, 0, r, 0, paint);
                        c.rotate(60);
                    }
                    paint.setStyle(Paint.Style.FILL);
                } else {
                    c.drawCircle(0, 0, p.size, paint);
                }
                break;
            case AUTUMN:
                drawLeaf(c, p.size);
                break;
            case SPRING:
                if (p.kind == 1) drawFlower(c, p.size); else drawPetal(c, p.size);
                break;
            default:
                c.drawCircle(0, 0, p.size, paint);
                break;
        }
        c.restore();
    }

    private void drawLeaf(Canvas c, float s) {
        shape.reset();
        shape.moveTo(0, -s);
        shape.quadTo(s * 0.75f, -s * 0.2f, 0, s);
        shape.quadTo(-s * 0.75f, -s * 0.2f, 0, -s);
        shape.close();
        c.drawPath(shape, paint);
        int a = paint.getAlpha();
        paint.setColor(0xFF6B3A1E);
        paint.setAlpha(a / 2);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, s * 0.08f));
        c.drawLine(0, -s * 0.8f, 0, s * 1.25f, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawPetal(Canvas c, float s) {
        shape.reset();
        shape.moveTo(0, -s * 0.6f);
        shape.cubicTo(s * 0.7f, -s * 0.6f, s * 0.5f, s * 0.6f, 0, s * 0.6f);
        shape.cubicTo(-s * 0.5f, s * 0.6f, -s * 0.7f, -s * 0.6f, 0, -s * 0.6f);
        shape.close();
        c.drawPath(shape, paint);
    }

    private void drawFlower(Canvas c, float s) {
        int a = paint.getAlpha();
        for (int k = 0; k < 5; k++) {
            c.save();
            c.rotate(72 * k);
            c.translate(0, -s * 0.55f);
            drawPetal(c, s * 0.75f);
            c.restore();
        }
        paint.setColor(0xFFFFC83D);
        paint.setAlpha(a);
        c.drawCircle(0, 0, s * 0.28f, paint);
    }

    private void drawSunRays(Canvas c, float w, float h, long elapsed, float fade) {
        // Resplandor desde la esquina superior derecha
        rayPaint.setAlpha((int) (255 * fade));
        c.drawRect(0, 0, w, h, rayPaint);

        // Rayos que giran muy despacio
        paint.setStyle(Paint.Style.FILL);
        float len = (float) Math.hypot(w, h);
        // Ángulos entre 90° (hacia abajo) y 180° (hacia la izquierda), girando despacio
        float base = 100f + (loop ? 12f * (float) Math.sin(elapsed / 20000.0) + 12f : (elapsed / 1000f) * 1.0f);
        for (int k = 0; k < 7; k++) {
            float angle = base + k * 9f + (float) Math.sin(elapsed / 2000.0 + k) * 2f;
            float spread = 2.2f + (k % 3) * 1.1f;
            double a1 = Math.toRadians(angle - spread / 2), a2 = Math.toRadians(angle + spread / 2);
            shape.reset();
            shape.moveTo(w, 0);
            shape.lineTo(w + (float) Math.cos(a1) * len, (float) Math.sin(a1) * len);
            shape.lineTo(w + (float) Math.cos(a2) * len, (float) Math.sin(a2) * len);
            shape.close();
            paint.setColor(0xFFFFE6A0);
            paint.setAlpha((int) ((18 + (k % 2) * 10) * fade));
            c.drawPath(shape, paint);
        }
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}
