package es.marcofotos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

/**
 * Iconos del tiempo dibujados a mano (sin imágenes ni emojis, para que se vean
 * igual en cualquier tablet, también en Android 5).
 */
public class WeatherIconView extends View {
    public static final int CLEAR = 0, PARTLY = 1, CLOUDY = 2, FOG = 3, RAIN = 4, SNOW = 5, STORM = 6;

    private int type = CLOUDY;
    private boolean day = true;
    private final Painter painter = new Painter();

    public WeatherIconView(Context c) { super(c); }
    public WeatherIconView(Context c, AttributeSet a) { super(c, a); }
    public WeatherIconView(Context c, AttributeSet a, int s) { super(c, a, s); }

    public void setIcon(int type, boolean day) {
        if (this.type != type || this.day != day) {
            this.type = type;
            this.day = day;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight());
        if (s > 0) painter.draw(c, type, day, getWidth() / 2f, getHeight() / 2f, s);
    }

    /** Dibuja un icono del tiempo en cualquier lienzo (lo usan también la gráfica y el reloj). */
    public static class Painter {
        private static final int SUN = 0xFFFFC83D;
        private static final int MOON = 0xFFF4E9B8;
        private static final int CLOUD = 0xFFFFFFFF;
        private static final int CLOUD_BACK = 0xFFB8C4D2;
        private static final int CLOUD_DARK = 0xFF8D99A8;
        private static final int DROP = 0xFF9AD4FF;

        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final Path cut = new Path();
        private int alpha = 255;

        public Painter() {
            fill.setStyle(Paint.Style.FILL);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeCap(Paint.Cap.ROUND);
        }

        /** Transparencia de los iconos (0-255). */
        public void setAlpha(int a) {
            alpha = a;
        }

        private int col(int c) {
            return (c & 0x00FFFFFF) | ((((c >>> 24) * alpha) / 255) << 24);
        }

        /** Dibuja el icono centrado en (cx, cy) dentro de un cuadrado de lado s. */
        public void draw(Canvas c, int type, boolean day, float cx, float cy, float s) {
            switch (type) {
                case CLEAR:
                    if (day) sun(c, cx, cy, s * 0.22f); else moon(c, cx, cy, s * 0.3f);
                    break;
                case PARTLY:
                    if (day) sun(c, cx - s * 0.14f, cy - s * 0.13f, s * 0.15f);
                    else moon(c, cx - s * 0.12f, cy - s * 0.14f, s * 0.2f);
                    cloud(c, cx + s * 0.06f, cy + s * 0.08f, s * 0.8f, CLOUD);
                    break;
                case CLOUDY:
                    cloud(c, cx + s * 0.12f, cy - s * 0.1f, s * 0.6f, CLOUD_BACK);
                    cloud(c, cx - s * 0.04f, cy + s * 0.08f, s * 0.85f, CLOUD);
                    break;
                case FOG:
                    cloud(c, cx, cy - s * 0.14f, s * 0.8f, CLOUD);
                    stroke.setColor(col(CLOUD));
                    stroke.setStrokeWidth(s * 0.06f);
                    c.drawLine(cx - s * 0.36f, cy + s * 0.2f, cx + s * 0.3f, cy + s * 0.2f, stroke);
                    c.drawLine(cx - s * 0.28f, cy + s * 0.33f, cx + s * 0.38f, cy + s * 0.33f, stroke);
                    break;
                case RAIN:
                    cloud(c, cx, cy - s * 0.12f, s * 0.85f, CLOUD);
                    stroke.setColor(col(DROP));
                    stroke.setStrokeWidth(s * 0.06f);
                    for (int i = -1; i <= 1; i++) {
                        float x = cx + i * s * 0.2f;
                        c.drawLine(x, cy + s * 0.17f, x - s * 0.06f, cy + s * 0.36f, stroke);
                    }
                    break;
                case SNOW:
                    cloud(c, cx, cy - s * 0.12f, s * 0.85f, CLOUD);
                    fill.setColor(col(CLOUD));
                    for (int i = -1; i <= 1; i++) c.drawCircle(cx + i * s * 0.2f, cy + s * 0.22f, s * 0.045f, fill);
                    for (int i = 0; i < 2; i++) c.drawCircle(cx - s * 0.1f + i * s * 0.2f, cy + s * 0.36f, s * 0.045f, fill);
                    break;
                case STORM:
                    cloud(c, cx, cy - s * 0.14f, s * 0.85f, CLOUD_DARK);
                    path.reset();
                    path.moveTo(cx + s * 0.03f, cy + s * 0.06f);
                    path.lineTo(cx - s * 0.1f, cy + s * 0.27f);
                    path.lineTo(cx, cy + s * 0.27f);
                    path.lineTo(cx - s * 0.06f, cy + s * 0.46f);
                    path.lineTo(cx + s * 0.13f, cy + s * 0.19f);
                    path.lineTo(cx + s * 0.03f, cy + s * 0.19f);
                    path.lineTo(cx + s * 0.11f, cy + s * 0.06f);
                    path.close();
                    fill.setColor(col(SUN));
                    c.drawPath(path, fill);
                    break;
            }
        }

        private void sun(Canvas c, float x, float y, float r) {
            fill.setColor(col(SUN));
            c.drawCircle(x, y, r, fill);
            stroke.setColor(col(SUN));
            stroke.setStrokeWidth(r * 0.22f);
            for (int i = 0; i < 8; i++) {
                double a = Math.PI / 4 * i;
                float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
                c.drawLine(x + cos * r * 1.4f, y + sin * r * 1.4f, x + cos * r * 1.85f, y + sin * r * 1.85f, stroke);
            }
        }

        private void moon(Canvas c, float x, float y, float r) {
            path.reset();
            path.addCircle(x, y, r, Path.Direction.CW);
            cut.reset();
            cut.addCircle(x + r * 0.55f, y - r * 0.35f, r * 0.85f, Path.Direction.CW);
            path.op(cut, Path.Op.DIFFERENCE);
            fill.setColor(col(MOON));
            c.drawPath(path, fill);
        }

        /** Nube de ancho {@code u} centrada aproximadamente en (x, y). */
        private void cloud(Canvas c, float x, float y, float u, int color) {
            fill.setColor(col(color));
            c.drawRoundRect(x - 0.45f * u, y, x + 0.45f * u, y + 0.25f * u, 0.125f * u, 0.125f * u, fill);
            c.drawCircle(x - 0.2f * u, y + 0.05f * u, 0.18f * u, fill);
            c.drawCircle(x + 0.07f * u, y - 0.04f * u, 0.25f * u, fill);
            c.drawCircle(x + 0.28f * u, y + 0.08f * u, 0.15f * u, fill);
        }
    }
}
