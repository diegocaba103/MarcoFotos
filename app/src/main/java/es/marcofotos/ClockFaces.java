package es.marcofotos;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/**
 * Modelos de reloj digital para la pantalla del reloj. Todos tienen la hora en el centro;
 * cambia el estilo de los números. Se cambia de modelo deslizando arriba/abajo o tocando la pantalla.
 */
public final class ClockFaces {
    private ClockFaces() {}

    public static final int FLIP = 0, COLORS = 1, NEON = 2, LED = 3, SERIF = 4, TERMINAL = 5, SEASON = 6;
    public static final int COUNT = 7;
    public static final String[] NAMES = {"Pasa página", "De colores", "Neón", "Despertador LED",
            "Clásico con serifa", "Terminal", "Navidad y temporada"};

    private static final Locale ES = new Locale("es", "ES");

    public interface Face {
        View view();
        /** Se llama al mostrarse y cada minuto. */
        void update(Calendar now);
        /** Línea con el tiempo de la tablet ("Madrid 8°C"), para los modelos que la enseñan. */
        void setInfo(String line);
        void onShow();
        void onHide();
    }

    public static Face create(Context c, int style) {
        switch (style) {
            case COLORS: return new Colors(c);
            case NEON: return new Neon(c);
            case LED: return new Led(c);
            case SERIF: return new Serif(c);
            case TERMINAL: return new Terminal(c);
            case SEASON: return new Season(c);
            default: return new Flip(c);
        }
    }

    // ───────────────────────── Utilidades ─────────────────────────

    static float dp(Context c, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    static TextView text(Context c, String s, float sp, int color, Typeface tf) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(tf);
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);
        return t;
    }

    /** Ancho y alto de la pantalla (en horizontal). */
    static int[] screen(Context c) {
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        return new int[]{Math.max(dm.widthPixels, dm.heightPixels), Math.min(dm.widthPixels, dm.heightPixels)};
    }

    static String hhmm(Calendar now) {
        return String.format(Locale.US, "%02d:%02d", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE));
    }

    static String cap(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(ES) + s.substring(1);
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        return l;
    }

    static FrameLayout.LayoutParams centered() {
        return new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
    }

    static LinearLayout.LayoutParams wrap(int topMarginPx) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = topMarginPx;
        return lp;
    }

    // ───────────────────────── 1. Pasa página (estilo iPhone) ─────────────────────────

    static class Flip implements Face {
        final LinearLayout root;
        final FlipCard hours, minutes;

        Flip(Context c) {
            int[] s = screen(c);
            root = new LinearLayout(c);
            root.setGravity(Gravity.CENTER);
            root.setBackgroundColor(0xFF000000);
            Typeface tf = Fonts.getOr(c, Fonts.INTER_BOLD, Fonts.MEDIUM);
            int cardH = (int) (s[1] * 0.86f);
            int cardW = (int) Math.min(s[0] * 0.45f, cardH * 0.86f);
            hours = new FlipCard(c, tf);
            minutes = new FlipCard(c, tf);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cardW, cardH);
            lp.rightMargin = (int) (s[0] * 0.012f);
            root.addView(hours, lp);
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(cardW, cardH);
            lp2.leftMargin = (int) (s[0] * 0.012f);
            root.addView(minutes, lp2);
        }

        public View view() { return root; }

        public void update(Calendar now) {
            hours.setValue(String.format(Locale.US, "%02d", now.get(Calendar.HOUR_OF_DAY)));
            minutes.setValue(String.format(Locale.US, "%02d", now.get(Calendar.MINUTE)));
        }

        public void setInfo(String line) {}
        public void onShow() {}
        public void onHide() {}
    }

    /** Ficha que cambia doblando la hoja por la mitad, como los relojes de tablillas. */
    static class FlipCard extends View {
        private final Paint top = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bottom = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shade = new Paint();
        private final Paint split = new Paint();
        private final RectF rect = new RectF();
        private String current = "", previous = "";
        private float progress = 1f;
        private ValueAnimator anim;

        FlipCard(Context c, Typeface tf) {
            super(c);
            top.setColor(0xFF232325);
            bottom.setColor(0xFF1B1B1D);
            text.setColor(0xFFF2F2F7);
            text.setTypeface(tf);
            text.setTextAlign(Paint.Align.CENTER);
            split.setColor(0xFF000000);
        }

        void setValue(String v) {
            if (v.equals(current)) return;
            boolean animate = !current.isEmpty();
            previous = current.isEmpty() ? v : current;
            current = v;
            if (anim != null) anim.cancel();
            if (!animate) {
                progress = 1f;
                invalidate();
                return;
            }
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(750);
            anim.setInterpolator(new AccelerateDecelerateInterpolator());
            anim.addUpdateListener(a -> {
                progress = (float) a.getAnimatedValue();
                invalidate();
            });
            anim.start();
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            text.setTextSize(Math.min(h * 0.62f, w / 1.22f));
            text.setLetterSpacing(-0.04f);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), mid = h / 2f;
            if (w == 0) return;
            boolean moving = progress < 1f;
            half(c, current, true, 1f);                       // arriba: el número nuevo
            half(c, moving ? previous : current, false, 1f);  // abajo: el viejo hasta que cae la hoja
            if (moving) {
                if (progress < 0.5f) half(c, previous, true, 1f - progress * 2f);  // la hoja vieja se dobla
                else half(c, current, false, (progress - 0.5f) * 2f);             // la nueva cae
            }
            float line = Math.max(3f, h * 0.008f);
            c.drawRect(0, mid - line / 2, w, mid + line / 2, split);
        }

        private void half(Canvas c, String t, boolean isTop, float scale) {
            float w = getWidth(), h = getHeight(), mid = h / 2f;
            c.save();
            if (isTop) c.clipRect(0, 0, w, mid); else c.clipRect(0, mid, w, h);
            c.scale(1f, Math.max(0.001f, scale), w / 2f, mid);
            rect.set(0, 0, w, h);
            c.drawRoundRect(rect, w * 0.09f, w * 0.09f, isTop ? top : bottom);
            float baseline = mid - (text.descent() + text.ascent()) / 2f;
            c.drawText(t, w / 2f, baseline, text);
            if (scale < 1f) { // sombra mientras gira
                shade.setColor(Color.argb((int) ((1f - scale) * 110), 0, 0, 0));
                c.drawRect(0, 0, w, h, shade);
            }
            c.restore();
        }
    }

    // ───────────────────────── 2. De colores (cambian poco a poco) ─────────────────────────

    static class Colors implements Face {
        final FrameLayout root;
        final TextView[] digits = new TextView[4];
        final TextView colon, date;
        ValueAnimator anim;

        Colors(Context c) {
            int[] s = screen(c);
            root = new FrameLayout(c);
            root.setBackgroundColor(0xFF101216);
            LinearLayout col = column(c);
            LinearLayout row = new LinearLayout(c);
            row.setGravity(Gravity.CENTER);
            Typeface tf = Fonts.get(c, Fonts.POPPINS_BOLD);
            float size = Math.min(s[1] * 0.46f, s[0] / 3.2f);
            for (int i = 0; i < 4; i++) {
                if (i == 2) {
                    TextView k = text(c, ":", 10, 0x80FFFFFF, tf);
                    k.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
                    row.addView(k);
                }
                digits[i] = text(c, "0", 10, 0xFFFFFFFF, tf);
                digits[i].setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
                row.addView(digits[i]);
            }
            colon = (TextView) row.getChildAt(2);
            col.addView(row);
            date = text(c, "", 22, 0xFF9AA0A6, Fonts.get(c, Fonts.MEDIUM));
            col.addView(date, wrap((int) dp(c, 6)));
            root.addView(col, centered());
            setHue(0f);
        }

        /** Cada número tiene un color distinto y todos van girando por el arcoíris. */
        void setHue(float base) {
            for (int i = 0; i < 4; i++) {
                float hue = (base + i * 70f) % 360f;
                digits[i].setTextColor(Color.HSVToColor(new float[]{hue, 0.62f, 1f}));
            }
        }

        public View view() { return root; }

        public void update(Calendar now) {
            String t = String.format(Locale.US, "%02d%02d", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE));
            for (int i = 0; i < 4; i++) digits[i].setText(t.substring(i, i + 1));
            date.setText(cap(new SimpleDateFormat("EEEE, d 'de' MMMM", ES).format(now.getTime())));
        }

        public void setInfo(String line) {}

        public void onShow() {
            if (anim != null) anim.cancel();
            anim = ValueAnimator.ofFloat(0f, 360f);
            anim.setDuration(240_000); // una vuelta completa de colores cada 4 minutos
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(a -> setHue((float) a.getAnimatedValue()));
            anim.start();
        }

        public void onHide() {
            if (anim != null) anim.cancel();
        }
    }

    // ───────────────────────── 3. Neón ─────────────────────────

    static class Neon implements Face {
        final FrameLayout root;
        final TextView glow, time, date;
        final Handler handler = new Handler(Looper.getMainLooper());
        final Random rnd = new Random();
        boolean showing;

        Neon(Context c) {
            int[] s = screen(c);
            root = new FrameLayout(c);
            GradientDrawable bg = new GradientDrawable();
            bg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
            bg.setGradientRadius(s[0] * 0.6f);
            bg.setColors(new int[]{0xFF1A0630, 0xFF07010F});
            root.setBackground(bg);

            Typeface tf = Fonts.get(c, Fonts.MONTSERRAT_LIGHT);
            float size = Math.min(s[1] * 0.40f, s[0] / 3.4f);
            LinearLayout col = column(c);
            FrameLayout stack = new FrameLayout(c);
            // Dos capas: un halo morado grande y el tubo rosa encima
            glow = text(c, "", 10, 0xFFFF3FD0, tf);
            glow.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
            glow.setShadowLayer(size * 0.18f, 0, 0, 0xFFB100FF);
            glow.setLetterSpacing(0.04f);
            time = text(c, "", 10, 0xFFFFE6FA, tf);
            time.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
            time.setShadowLayer(size * 0.07f, 0, 0, 0xFFFF3FD0);
            time.setLetterSpacing(0.04f);
            stack.addView(glow);
            stack.addView(time);
            col.addView(stack);
            date = text(c, "", 20, 0xFF22E5FF, Fonts.get(c, Fonts.MONTSERRAT_LIGHT));
            date.setLetterSpacing(0.3f);
            date.setShadowLayer(dp(c, 8), 0, 0, 0xFF22E5FF);
            col.addView(date, wrap((int) dp(c, 18)));
            root.addView(col, centered());
        }

        public View view() { return root; }

        public void update(Calendar now) {
            String t = hhmm(now);
            SpannableString sp = new SpannableString(t);
            sp.setSpan(new ForegroundColorSpan(0xFFD9FBFF), 2, 3, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            time.setText(sp);
            glow.setText(t);
            date.setText(new SimpleDateFormat("EEEE d MMMM", ES).format(now.getTime()).toUpperCase(ES));
        }

        public void setInfo(String line) {}

        /** De vez en cuando el tubo de neón parpadea. */
        private final Runnable flicker = new Runnable() {
            int step;

            @Override
            public void run() {
                if (!showing) return;
                if (step < 6) {
                    float a = step % 2 == 0 ? 0.35f + rnd.nextFloat() * 0.3f : 1f;
                    time.setAlpha(a);
                    glow.setAlpha(a);
                    step++;
                    handler.postDelayed(this, 60 + rnd.nextInt(90));
                } else {
                    time.setAlpha(1f);
                    glow.setAlpha(1f);
                    step = 0;
                    handler.postDelayed(this, 15_000 + rnd.nextInt(25_000));
                }
            }
        };

        public void onShow() {
            showing = true;
            handler.removeCallbacks(flicker);
            handler.postDelayed(flicker, 4_000);
        }

        public void onHide() {
            showing = false;
            handler.removeCallbacks(flicker);
            time.setAlpha(1f);
            glow.setAlpha(1f);
        }
    }

    // ───────────────────────── 4. Despertador LED ─────────────────────────

    static class Led implements Face {
        final FrameLayout root;
        final SevenSegmentView segs;
        final TextView date;

        Led(Context c) {
            int[] s = screen(c);
            root = new FrameLayout(c);
            root.setBackgroundColor(0xFF050505);
            LinearLayout col = column(c);
            segs = new SevenSegmentView(c);
            col.addView(segs, new LinearLayout.LayoutParams((int) (s[0] * 0.86f), (int) (s[1] * 0.56f)));
            date = text(c, "", 24, 0xFF7A1A15, Fonts.get(c, Fonts.MONO_BOLD));
            date.setLetterSpacing(0.3f);
            col.addView(date, wrap((int) dp(c, 18)));
            root.addView(col, centered());
        }

        public View view() { return root; }

        public void update(Calendar now) {
            segs.setTime(String.format(Locale.US, "%02d%02d", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE)));
            date.setText(new SimpleDateFormat("EEE d MMM", ES).format(now.getTime()).replace(".", "").toUpperCase(ES));
        }

        public void setInfo(String line) {}
        public void onShow() { segs.setBlinking(true); }
        public void onHide() { segs.setBlinking(false); }
    }

    /** Números de 7 segmentos con los segmentos apagados en penumbra y brillo rojo. */
    static class SevenSegmentView extends View {
        private static final String[] SEGMENTS = {"abcdef", "bc", "abged", "abgcd", "fgbc", "afgcd", "afgedc", "abc", "abcdefg", "abcfgd"};
        private final Paint on = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint off = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private String time = "0000";
        private boolean colonOn = true, blinking;

        SevenSegmentView(Context c) {
            super(c);
            setLayerType(LAYER_TYPE_SOFTWARE, null); // necesario para el brillo
            on.setColor(0xFFFF3B30);
            off.setColor(0xFF2A0806);
        }

        void setTime(String t) {
            time = t;
            invalidate();
        }

        void setBlinking(boolean b) {
            blinking = b;
            removeCallbacks(blink);
            colonOn = true;
            if (b) postDelayed(blink, 1000);
            invalidate();
        }

        private final Runnable blink = new Runnable() {
            @Override
            public void run() {
                if (!blinking) return;
                colonOn = !colonOn;
                invalidate();
                postDelayed(this, 1000);
            }
        };

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            if (w == 0) return;
            float dh = h * 0.92f;
            float dw = Math.min(dh * 0.55f, w / 5.2f);
            dh = Math.min(dh, dw / 0.55f);
            float gap = dw * 0.38f, colonW = dw * 0.7f;
            float total = 4 * dw + 2 * gap + colonW + 2 * gap * 0.3f;
            float x = (w - total) / 2f, y = (h - dh) / 2f;
            on.setShadowLayer(dw * 0.12f, 0, 0, 0xCCFF3B30);
            float[] xs = {x, x + dw + gap, x + 2 * dw + gap + colonW + gap * 0.6f, x + 3 * dw + 2 * gap + colonW + gap * 0.6f};
            for (int i = 0; i < 4; i++) digit(c, time.charAt(i) - '0', xs[i], y, dw, dh);
            float cx = x + 2 * dw + gap + gap * 0.3f + colonW / 2f, r = dw * 0.09f;
            Paint p = colonOn ? on : off;
            c.drawCircle(cx, y + dh * 0.3f, r, p);
            c.drawCircle(cx, y + dh * 0.7f, r, p);
        }

        private void digit(Canvas c, int d, float x, float y, float w, float h) {
            String lit = SEGMENTS[Math.max(0, Math.min(9, d))];
            float t = w * 0.17f, m = y + h / 2f;
            seg(c, lit.indexOf('a') >= 0, x, y, x + w, y, t);
            seg(c, lit.indexOf('b') >= 0, x + w, y, x + w, m, t);
            seg(c, lit.indexOf('c') >= 0, x + w, m, x + w, y + h, t);
            seg(c, lit.indexOf('d') >= 0, x, y + h, x + w, y + h, t);
            seg(c, lit.indexOf('e') >= 0, x, m, x, y + h, t);
            seg(c, lit.indexOf('f') >= 0, x, y, x, m, t);
            seg(c, lit.indexOf('g') >= 0, x, m, x + w, m, t);
        }

        private void seg(Canvas c, boolean lit, float x1, float y1, float x2, float y2, float t) {
            path.reset();
            float g = t * 0.12f; // pequeña separación entre segmentos
            if (y1 == y2) {
                path.moveTo(x1 + t / 2 + g, y1);
                path.lineTo(x1 + t + g, y1 - t / 2);
                path.lineTo(x2 - t - g, y1 - t / 2);
                path.lineTo(x2 - t / 2 - g, y1);
                path.lineTo(x2 - t - g, y1 + t / 2);
                path.lineTo(x1 + t + g, y1 + t / 2);
            } else {
                path.moveTo(x1, y1 + t / 2 + g);
                path.lineTo(x1 + t / 2, y1 + t + g);
                path.lineTo(x1 + t / 2, y2 - t - g);
                path.lineTo(x1, y2 - t / 2 - g);
                path.lineTo(x1 - t / 2, y2 - t - g);
                path.lineTo(x1 - t / 2, y1 + t + g);
            }
            path.close();
            c.drawPath(path, lit ? on : off);
        }
    }

    // ───────────────────────── 5. Clásico con serifa ─────────────────────────

    static class Serif implements Face {
        final FrameLayout root;
        final TextView weekday, time, date;

        Serif(Context c) {
            int[] s = screen(c);
            root = new FrameLayout(c);
            root.setBackgroundColor(0xFF17110D);
            LinearLayout col = column(c);
            weekday = text(c, "", 18, 0xFFC9A46A, Fonts.get(c, Fonts.SERIF_ITALIC));
            weekday.setLetterSpacing(0.45f);
            time = text(c, "", 10, 0xFFF3E9D8, Fonts.get(c, Fonts.SERIF_ITALIC));
            time.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.min(s[1] * 0.46f, s[0] / 3.1f));
            date = text(c, "", 18, 0xFFC9A46A, Fonts.get(c, Fonts.SERIF_ITALIC));
            date.setLetterSpacing(0.35f);
            col.addView(weekday);
            col.addView(rule(c), ruleParams(c));
            col.addView(time, wrap((int) dp(c, 4)));
            col.addView(rule(c), ruleParams(c));
            col.addView(date);
            root.addView(col, centered());
        }

        static View rule(Context c) {
            View v = new View(c);
            v.setBackgroundColor(0xFFC9A46A);
            return v;
        }

        static LinearLayout.LayoutParams ruleParams(Context c) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) dp(c, 90), Math.max(1, (int) dp(c, 1.5f)));
            lp.topMargin = lp.bottomMargin = (int) dp(c, 16);
            return lp;
        }

        public View view() { return root; }

        public void update(Calendar now) {
            Date d = now.getTime();
            weekday.setText(new SimpleDateFormat("EEEE", ES).format(d).toUpperCase(ES));
            time.setText(hhmm(now));
            date.setText(new SimpleDateFormat("d 'de' MMMM", ES).format(d).toUpperCase(ES));
        }

        public void setInfo(String line) {}
        public void onShow() {}
        public void onHide() {}
    }

    // ───────────────────────── 6. Terminal ─────────────────────────

    static class Terminal implements Face {
        final FrameLayout root;
        final TextView prompt, time, info;
        final View cursor;
        final Handler handler = new Handler(Looper.getMainLooper());
        String shown = "", target = "", infoLine = "";
        boolean showing;

        Terminal(Context c) {
            int[] s = screen(c);
            root = new FrameLayout(c);
            root.setBackgroundColor(0xFF020A04);
            Typeface mono = Fonts.get(c, Fonts.MONO_BOLD);
            float size = Math.min(s[1] * 0.40f, s[0] / 3.9f);

            LinearLayout col = column(c);
            col.setGravity(Gravity.START);
            prompt = text(c, "marco@tablet:~$ hora", 24, 0xFF1F9C3F, mono);
            prompt.setGravity(Gravity.START);
            col.addView(prompt);
            LinearLayout row = new LinearLayout(c);
            row.setGravity(Gravity.BOTTOM);
            time = text(c, "", 10, 0xFF39FF6A, mono);
            time.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
            time.setShadowLayer(size * 0.06f, 0, 0, 0x9939FF6A);
            row.addView(time);
            cursor = new View(c);
            cursor.setBackgroundColor(0xFF39FF6A);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams((int) (size * 0.45f), (int) (size * 0.09f));
            clp.leftMargin = (int) (size * 0.08f);
            clp.bottomMargin = (int) (size * 0.12f);
            row.addView(cursor, clp);
            col.addView(row, wrap((int) dp(c, 10)));
            info = text(c, "", 24, 0xFF1F9C3F, mono);
            info.setGravity(Gravity.START);
            col.addView(info, wrap((int) dp(c, 14)));
            root.addView(col, centered());

            // Líneas de pantalla antigua
            root.addView(new Scanlines(c), new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));
        }

        public View view() { return root; }

        public void update(Calendar now) {
            target = hhmm(now);
            String day = new SimpleDateFormat("EEE dd/MM/yyyy", ES).format(now.getTime()).replace(".", "");
            info.setText(day + (infoLine.isEmpty() ? "" : "  ·  " + infoLine));
            if (shown.isEmpty() || !showing) {
                shown = target;
                time.setText(shown);
            } else if (!shown.equals(target)) {
                shown = "";
                handler.removeCallbacks(typer);
                handler.post(typer); // se escribe la hora nueva letra a letra
            }
        }

        public void setInfo(String line) {
            infoLine = line == null ? "" : line;
        }

        private final Runnable typer = new Runnable() {
            @Override
            public void run() {
                if (shown.length() < target.length()) {
                    shown = target.substring(0, shown.length() + 1);
                    time.setText(shown);
                    handler.postDelayed(this, 110);
                }
            }
        };

        private final Runnable blink = new Runnable() {
            @Override
            public void run() {
                if (!showing) return;
                cursor.setVisibility(cursor.getVisibility() == View.VISIBLE ? View.INVISIBLE : View.VISIBLE);
                handler.postDelayed(this, 530);
            }
        };

        public void onShow() {
            showing = true;
            handler.removeCallbacks(blink);
            handler.post(blink);
        }

        public void onHide() {
            showing = false;
            handler.removeCallbacksAndMessages(null);
            cursor.setVisibility(View.VISIBLE);
            if (!target.isEmpty()) {
                shown = target;
                time.setText(shown);
            }
        }
    }

    /** Rayas horizontales como en las pantallas de tubo. */
    static class Scanlines extends View {
        private final Paint p = new Paint();

        Scanlines(Context c) {
            super(c);
            p.setColor(0x59000000);
        }

        @Override
        protected void onDraw(Canvas c) {
            float step = Math.max(3f, getResources().getDisplayMetrics().density * 3f);
            for (float y = 0; y < getHeight(); y += step) c.drawRect(0, y + step * 0.66f, getWidth(), y + step, p);
        }
    }

    // ───────────────────────── 7. De temporada (Navidad, invierno, primavera, verano, otoño) ─────────────────────────

    static class Season implements Face {
        final FrameLayout root;
        final SeasonDecorView decor;
        final SeasonView particles;
        final TextView title, time, message, date;
        final int theme;

        Season(Context c) {
            theme = themeFor(Calendar.getInstance());
            root = new FrameLayout(c);
            root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, background(theme)));
            int[] s = screen(c);

            decor = new SeasonDecorView(c, theme);
            root.addView(decor, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));
            particles = new SeasonView(c);
            root.addView(particles, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));

            LinearLayout col = column(c);
            Typeface festive = theme == SeasonDecorView.CHRISTMAS
                    ? Fonts.getOr(c, Fonts.CHRISTMAS, Fonts.LORA_ITALIC)
                    : Fonts.getOr(c, Fonts.PACIFICO, Fonts.LORA_ITALIC);
            int accent = accent(theme);
            title = text(c, "", 10, accent, festive);
            title.setTextSize(TypedValue.COMPLEX_UNIT_PX, s[1] * 0.11f);
            title.setShadowLayer(dp(c, 6), 0, dp(c, 2), 0x66000000);
            time = text(c, "", 10, 0xFFFFFFFF, Fonts.get(c, Fonts.MEDIUM));
            time.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.min(s[1] * 0.30f, s[0] / 3.6f));
            time.setShadowLayer(dp(c, 10), 0, dp(c, 3), 0x66000000);
            message = text(c, "", 22, 0xFFFFFFFF, Fonts.get(c, Fonts.MEDIUM));
            message.setShadowLayer(dp(c, 4), 0, dp(c, 1), 0x88000000);
            date = text(c, "", 17, 0xD9FFFFFF, Fonts.get(c, Fonts.REGULAR));
            date.setShadowLayer(dp(c, 4), 0, dp(c, 1), 0x88000000);
            col.addView(title);
            col.addView(time, wrap((int) dp(c, 2)));
            col.addView(message, wrap((int) dp(c, 6)));
            col.addView(date, wrap((int) dp(c, 4)));
            FrameLayout.LayoutParams lp = centered();
            lp.bottomMargin = (int) (s[1] * 0.08f); // un poco por encima del paisaje
            root.addView(col, lp);
        }

        public View view() { return root; }

        public void update(Calendar now) {
            title.setText(title(theme, now));
            time.setText(hhmm(now));
            message.setText(message(theme, now));
            date.setText(cap(new SimpleDateFormat("EEEE, d 'de' MMMM", ES).format(now.getTime())));
        }

        public void setInfo(String line) {}

        public void onShow() {
            decor.setAnimating(true);
            particles.post(() -> particles.startLoop(particleSeason(theme)));
        }

        public void onHide() {
            decor.setAnimating(false);
            particles.stop();
        }

        static int themeFor(Calendar c) {
            int md = (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH);
            if (md >= 1201 || md <= 106) return SeasonDecorView.CHRISTMAS;
            if (md < 320) return SeasonDecorView.WINTER;
            if (md < 621) return SeasonDecorView.SPRING;
            if (md < 922) return SeasonDecorView.SUMMER;
            return SeasonDecorView.AUTUMN;
        }

        static int particleSeason(int theme) {
            switch (theme) {
                case SeasonDecorView.SPRING: return SeasonView.SPRING;
                case SeasonDecorView.SUMMER: return SeasonView.SUMMER;
                case SeasonDecorView.AUTUMN: return SeasonView.AUTUMN;
                default: return SeasonView.WINTER;
            }
        }

        static int[] background(int theme) {
            switch (theme) {
                case SeasonDecorView.CHRISTMAS: return new int[]{0xFF06142B, 0xFF0D2A3F, 0xFF123D33};
                case SeasonDecorView.WINTER: return new int[]{0xFF2B4A6F, 0xFF5D82A8, 0xFF9DB9D6};
                case SeasonDecorView.SPRING: return new int[]{0xFF7FB8E8, 0xFFB9DDF2, 0xFFFBE3EC};
                case SeasonDecorView.SUMMER: return new int[]{0xFF2F8FE0, 0xFF6BB8F0, 0xFFFFD9A0};
                default: return new int[]{0xFF3B2335, 0xFF8A4A35, 0xFFE09A5A};
            }
        }

        static int accent(int theme) {
            switch (theme) {
                case SeasonDecorView.CHRISTMAS: return 0xFFFFD54F;
                case SeasonDecorView.WINTER: return 0xFFFFFFFF;
                case SeasonDecorView.SPRING: return 0xFFFF6F9C;
                case SeasonDecorView.SUMMER: return 0xFFFFF3C4;
                default: return 0xFFFFC26B;
            }
        }

        static String title(int theme, Calendar now) {
            switch (theme) {
                case SeasonDecorView.CHRISTMAS:
                    return now.get(Calendar.MONTH) == Calendar.JANUARY ? "Feliz " + now.get(Calendar.YEAR) : "Feliz Navidad";
                case SeasonDecorView.WINTER: return "Invierno";
                case SeasonDecorView.SPRING: return "Primavera";
                case SeasonDecorView.SUMMER: return "Verano";
                default: return "Otoño";
            }
        }

        /** Cuenta atrás o felicitación según el día. */
        static String message(int theme, Calendar now) {
            int m = now.get(Calendar.MONTH) + 1, d = now.get(Calendar.DAY_OF_MONTH);
            if (theme == SeasonDecorView.CHRISTMAS) {
                if (m == 12 && d < 24) return countdown(now, 12, 24, "Nochebuena");
                if (m == 12 && d == 24) return "¡Feliz Nochebuena!";
                if (m == 12 && d == 25) return "¡Feliz Navidad!";
                if (m == 12 && d < 31) return countdown(now, 12, 31, "Nochevieja");
                if (m == 12) return "¡Feliz Nochevieja!";
                if (d == 1) return "¡Feliz Año Nuevo!";
                if (d < 5) return countdown(now, 1, 6, "Reyes");
                if (d == 5) return "¡Esta noche vienen los Reyes Magos!";
                return "¡Feliz Día de Reyes!";
            }
            switch (theme) {
                case SeasonDecorView.WINTER: return countdown(now, 3, 20, "la primavera");
                case SeasonDecorView.SPRING: return countdown(now, 6, 21, "el verano");
                case SeasonDecorView.SUMMER: return countdown(now, 9, 22, "el otoño");
                default: return countdown(now, 12, 25, "Navidad");
            }
        }

        static String countdown(Calendar now, int month, int day, String what) {
            Calendar target = (Calendar) now.clone();
            target.set(Calendar.MONTH, month - 1);
            target.set(Calendar.DAY_OF_MONTH, day);
            target.set(Calendar.HOUR_OF_DAY, 0);
            target.set(Calendar.MINUTE, 0);
            target.set(Calendar.SECOND, 0);
            target.set(Calendar.MILLISECOND, 0);
            Calendar today = (Calendar) now.clone();
            today.set(Calendar.HOUR_OF_DAY, 0);
            today.set(Calendar.MINUTE, 0);
            today.set(Calendar.SECOND, 0);
            today.set(Calendar.MILLISECOND, 0);
            if (target.before(today)) target.add(Calendar.YEAR, 1);
            long days = Math.round((target.getTimeInMillis() - today.getTimeInMillis()) / 86_400_000.0);
            if (days == 1) return "¡Mañana es " + what + "!";
            return "Faltan " + days + " días para " + what;
        }
    }
}
