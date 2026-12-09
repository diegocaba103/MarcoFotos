package es.marcofotos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Gráfica de temperatura de las próximas horas, estilo app del Tiempo del iPhone:
 * línea suave con relleno degradado, punto en "Ahora", temperaturas encima,
 * iconos, probabilidad de lluvia y horas debajo.
 */
public class WeatherChartView extends View {

    public static class Point {
        final String label;
        final double temp;
        final int icon;
        final boolean day;
        final int rain;

        public Point(String label, double temp, int icon, boolean day, int rain) {
            this.label = label;
            this.temp = temp;
            this.icon = icon;
            this.day = day;
            this.rain = rain;
        }
    }

    private final List<Point> points = new ArrayList<>();
    private final WeatherIconView.Painter icons = new WeatherIconView.Painter();
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint area = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tempText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hourText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rainText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path curve = new Path();
    private final Path fillPath = new Path();
    private int lastHeight = -1;

    /** Cada cuántos puntos se pone etiqueta (temperatura, icono y hora). */
    private int labelEvery = 2;

    public WeatherChartView(Context c) { super(c); init(); }
    public WeatherChartView(Context c, AttributeSet a) { super(c, a); init(); }
    public WeatherChartView(Context c, AttributeSet a, int s) { super(c, a, s); init(); }

    private void init() {
        line.setStyle(Paint.Style.STROKE);
        line.setColor(0xFFFFFFFF);
        line.setStrokeWidth(dp(2.5f));
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        area.setStyle(Paint.Style.FILL);
        dot.setColor(0xFFFFFFFF);

        tempText.setColor(0xFFFFFFFF);
        tempText.setTextSize(sp(14));
        tempText.setTextAlign(Paint.Align.CENTER);
        tempText.setTypeface(Fonts.get(getContext(), Fonts.MEDIUM));

        hourText.setColor(0xB3FFFFFF);
        hourText.setTextSize(sp(12));
        hourText.setTextAlign(Paint.Align.CENTER);
        hourText.setTypeface(Fonts.get(getContext(), Fonts.REGULAR));

        rainText.setColor(0xFFA8DBFF);
        rainText.setTextSize(sp(10));
        rainText.setTextAlign(Paint.Align.CENTER);
        rainText.setTypeface(Fonts.get(getContext(), Fonts.MEDIUM));
    }

    public void setPoints(List<Point> data) {
        points.clear();
        if (data != null) points.addAll(data);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        int n = points.size();
        if (n < 2) return;
        float w = getWidth(), h = getHeight();

        float side = dp(18);
        float top = dp(24);                 // sitio para las temperaturas
        float bottom = h - dp(62);          // debajo: iconos, lluvia y horas
        if (bottom - top < dp(20)) bottom = top + dp(20);

        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (Point p : points) {
            if (Double.isNaN(p.temp)) continue;
            lo = Math.min(lo, p.temp);
            hi = Math.max(hi, p.temp);
        }
        if (lo == Double.MAX_VALUE) return;
        if (hi - lo < 4) { // que una variación pequeña no parezca enorme
            double mid = (hi + lo) / 2;
            lo = mid - 2;
            hi = mid + 2;
        }

        float[] xs = new float[n], ys = new float[n];
        for (int i = 0; i < n; i++) {
            xs[i] = side + i * (w - 2 * side) / (n - 1);
            double t = Double.isNaN(points.get(i).temp) ? (lo + hi) / 2 : points.get(i).temp;
            ys[i] = (float) (top + (hi - t) / (hi - lo) * (bottom - top));
        }

        // Curva suave (Catmull-Rom → Bézier)
        curve.reset();
        curve.moveTo(xs[0], ys[0]);
        for (int i = 1; i < n; i++) {
            int i0 = Math.max(i - 2, 0), i3 = Math.min(i + 1, n - 1);
            float c1x = xs[i - 1] + (xs[i] - xs[i0]) / 6f, c1y = ys[i - 1] + (ys[i] - ys[i0]) / 6f;
            float c2x = xs[i] - (xs[i3] - xs[i - 1]) / 6f, c2y = ys[i] - (ys[i3] - ys[i - 1]) / 6f;
            curve.cubicTo(c1x, c1y, c2x, c2y, xs[i], ys[i]);
        }
        fillPath.set(curve);
        fillPath.lineTo(xs[n - 1], bottom + dp(4));
        fillPath.lineTo(xs[0], bottom + dp(4));
        fillPath.close();
        if (lastHeight != (int) h) {
            area.setShader(new LinearGradient(0, top, 0, bottom, 0x59FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            lastHeight = (int) h;
        }
        c.drawPath(fillPath, area);
        c.drawPath(curve, line);

        // Punto de "Ahora"
        dot.setAlpha(64);
        c.drawCircle(xs[0], ys[0], dp(9), dot);
        dot.setAlpha(255);
        c.drawCircle(xs[0], ys[0], dp(5), dot);

        float iconSize = dp(24);
        for (int i = 0; i < n; i += labelEvery) {
            Point p = points.get(i);
            c.drawText(deg(p.temp), xs[i], ys[i] - dp(10), tempText);
            icons.draw(c, p.icon, p.day, xs[i], bottom + dp(18), iconSize);
            if (p.rain >= 20) c.drawText(p.rain + "%", xs[i], bottom + dp(42), rainText);
            c.drawText(p.label, xs[i], h - dp(4), hourText);
        }
    }

    private static String deg(double v) {
        if (Double.isNaN(v)) return "--°";
        long r = Math.round(v);
        return (r == 0 ? 0 : r) + "°";
    }

    /** Etiqueta de hora para un punto ("Ahora" para el primero). */
    public static String hourLabel(java.util.Date d) {
        return new SimpleDateFormat("HH", Locale.US).format(d);
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private float sp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, getResources().getDisplayMetrics());
    }
}
