package es.marcofotos;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Modelos de reloj digital para la pantalla del reloj. Se cambia de modelo deslizando
 * arriba/abajo o tocando la pantalla. El "Clásico" está en el layout; el resto se crean aquí.
 */
public final class ClockFaces {
    private ClockFaces() {}

    public static final int CLASSIC = 0, MINIMAL = 1, CALENDAR = 2, RETRO = 3, WORDS = 4, SEASON = 5;
    public static final int COUNT = 6;
    public static final String[] NAMES = {"Clásico", "Minimalista", "Calendario", "Retro", "En palabras", "De temporada"};

    private static final Locale ES = new Locale("es", "ES");

    public interface Face {
        View view();
        /** Se llama al mostrarse y cada minuto. */
        void update(Calendar now);
        void onShow();
        void onHide();
    }

    /** Crea el modelo pedido (null para el Clásico, que ya está en el layout). */
    public static Face create(Context c, int style) {
        switch (style) {
            case MINIMAL: return new Minimal(c);
            case CALENDAR: return new CalendarFace(c);
            case RETRO: return new Retro(c);
            case WORDS: return new Words(c);
            case SEASON: return new Season(c);
            default: return null;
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

    // ───────────────────────── 1. Minimalista: solo la hora, muy fina ─────────────────────────

    static class Minimal implements Face {
        final FrameLayout root;
        final TextView time, date;

        Minimal(Context c) {
            root = new FrameLayout(c);
            int[] s = screen(c);
            LinearLayout col = column(c);
            time = text(c, "", 10, 0xFFFFFFFF, Typeface.create("sans-serif-thin", Typeface.NORMAL));
            time.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.min(s[1] * 0.48f, s[0] / 2.7f));
            date = text(c, "", 20, 0x80FFFFFF, Fonts.get(c, Fonts.LIGHT));
            date.setLetterSpacing(0.25f);
            col.addView(time);
            col.addView(date, wrap((int) dp(c, 8)));
            root.addView(col, centered());
        }

        public View view() { return root; }

        public void update(Calendar now) {
            time.setText(hhmm(now));
            date.setText(new SimpleDateFormat("EEEE  d  MMMM", ES).format(now.getTime()).toUpperCase(ES));
        }

        public void onShow() {}
        public void onHide() {}
    }

    // ───────────────────────── 2. Calendario: hoja de taco con el día y el mes ─────────────────────────

    static class CalendarFace implements Face {
        final LinearLayout root;
        final TextView time, weekday, info, month, day, dayName, year;

        CalendarFace(Context c) {
            int[] s = screen(c);
            root = new LinearLayout(c);
            root.setOrientation(LinearLayout.HORIZONTAL);
            root.setGravity(Gravity.CENTER);

            // Izquierda: hora y día de la semana
            LinearLayout left = column(c);
            left.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            time = text(c, "", 10, 0xFFFFFFFF, Fonts.get(c, Fonts.MEDIUM));
            time.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.min(s[1] * 0.30f, s[0] * 0.48f / 2.9f));
            weekday = text(c, "", 30, 0xFFFFFFFF, Fonts.get(c, Fonts.LIGHT));
            info = text(c, "", 16, 0x80FFFFFF, Fonts.get(c, Fonts.REGULAR));
            left.addView(time);
            left.addView(weekday, wrap((int) dp(c, 6)));
            left.addView(info, wrap((int) dp(c, 10)));
            for (int i = 0; i < left.getChildCount(); i++) ((TextView) left.getChildAt(i)).setGravity(Gravity.START);
            root.addView(left);

            // Derecha: la hoja del calendario
            float cardW = Math.min(s[0] * 0.30f, s[1] * 0.62f);
            FrameLayout holder = new FrameLayout(c);
            LinearLayout card = column(c);
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xFFFAFAFA);
            bg.setCornerRadius(dp(c, 26));
            card.setBackground(bg);
            card.setClipToOutline(true);

            month = text(c, "", 10, 0xFFFFFFFF, Fonts.get(c, Fonts.MEDIUM));
            month.setTextSize(TypedValue.COMPLEX_UNIT_PX, cardW * 0.11f);
            month.setLetterSpacing(0.15f);
            month.setBackgroundColor(0xFFE5483B);
            month.setPadding(0, (int) (cardW * 0.08f), 0, (int) (cardW * 0.06f));
            card.addView(month, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));

            day = text(c, "", 10, 0xFF1C1C1E, Fonts.get(c, Fonts.LORA));
            day.setTextSize(TypedValue.COMPLEX_UNIT_PX, cardW * 0.55f);
            card.addView(day, wrap((int) (cardW * 0.04f)));
            dayName = text(c, "", 10, 0xFF8E8E93, Fonts.get(c, Fonts.REGULAR));
            dayName.setTextSize(TypedValue.COMPLEX_UNIT_PX, cardW * 0.085f);
            card.addView(dayName);
            year = text(c, "", 10, 0xFFC7C7CC, Fonts.get(c, Fonts.MEDIUM));
            year.setTextSize(TypedValue.COMPLEX_UNIT_PX, cardW * 0.06f);
            LinearLayout.LayoutParams ylp = wrap((int) (cardW * 0.02f));
            ylp.bottomMargin = (int) (cardW * 0.08f);
            card.addView(year, ylp);
            holder.addView(card, new FrameLayout.LayoutParams((int) cardW, FrameLayout.LayoutParams.WRAP_CONTENT));

            // Anillas de la hoja
            for (int k = 0; k < 2; k++) {
                View ring = new View(c);
                GradientDrawable r = new GradientDrawable();
                r.setShape(GradientDrawable.OVAL);
                r.setColor(0xFF2C2C2E);
                ring.setBackground(r);
                int rs = (int) (cardW * 0.07f);
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(rs, rs);
                lp.leftMargin = (int) (cardW * (k == 0 ? 0.25f : 0.68f));
                lp.topMargin = (int) (cardW * 0.03f);
                holder.addView(ring, lp);
            }
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            hlp.leftMargin = (int) (s[0] * 0.07f);
            root.addView(holder, hlp);
        }

        public View view() { return root; }

        public void update(Calendar now) {
            Date d = now.getTime();
            time.setText(hhmm(now));
            weekday.setText(cap(new SimpleDateFormat("EEEE", ES).format(d)));
            info.setText("Semana " + now.get(Calendar.WEEK_OF_YEAR) + "  ·  día " + now.get(Calendar.DAY_OF_YEAR) + " del año");
            month.setText(new SimpleDateFormat("MMMM", ES).format(d).toUpperCase(ES));
            day.setText(String.valueOf(now.get(Calendar.DAY_OF_MONTH)));
            dayName.setText(new SimpleDateFormat("EEEE", ES).format(d));
            year.setText(String.valueOf(now.get(Calendar.YEAR)));
        }

        public void onShow() {}
        public void onHide() {}
    }

    // ───────────────────────── 3. Retro: fichas que dan la vuelta ─────────────────────────

    static class Retro implements Face {
        final FrameLayout root;
        final TextView[] digits = new TextView[4];
        final TextView date;
        final String[] shown = {"", "", "", ""};

        Retro(Context c) {
            root = new FrameLayout(c);
            int[] s = screen(c);
            float tileW = Math.min(s[0] * 0.17f, s[1] * 0.40f * 0.72f);
            float tileH = tileW * 1.38f;
            LinearLayout col = column(c);
            LinearLayout row = new LinearLayout(c);
            row.setGravity(Gravity.CENTER_VERTICAL);
            for (int i = 0; i < 4; i++) {
                if (i == 2) {
                    TextView colon = text(c, ":", 10, 0xFF5A5A5E, Fonts.get(c, Fonts.ANTON));
                    colon.setTextSize(TypedValue.COMPLEX_UNIT_PX, tileH * 0.5f);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT);
                    lp.leftMargin = lp.rightMargin = (int) (tileW * 0.12f);
                    row.addView(colon, lp);
                }
                FrameLayout tile = new FrameLayout(c);
                GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{0xFF3A3A3C, 0xFF1C1C1E});
                bg.setCornerRadius(tileW * 0.12f);
                tile.setBackground(bg);
                TextView d = text(c, "0", 10, 0xFFF2F2F7, Fonts.get(c, Fonts.ANTON));
                d.setTextSize(TypedValue.COMPLEX_UNIT_PX, tileH * 0.78f);
                d.setCameraDistance(tileH * 20);
                tile.addView(d, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT));
                View line = new View(c); // la raya de las fichas de los relojes de antes
                line.setBackgroundColor(0xCC000000);
                tile.addView(line, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                        Math.max(2, (int) dp(c, 2)), Gravity.CENTER_VERTICAL));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) tileW, (int) tileH);
                lp.leftMargin = lp.rightMargin = (int) (tileW * 0.05f);
                row.addView(tile, lp);
                digits[i] = d;
            }
            col.addView(row);
            date = text(c, "", 30, 0xFF8E8E93, Fonts.get(c, Fonts.ANTON));
            date.setLetterSpacing(0.2f);
            col.addView(date, wrap((int) (tileH * 0.16f)));
            root.addView(col, centered());
        }

        public View view() { return root; }

        public void update(Calendar now) {
            String t = String.format(Locale.US, "%02d%02d", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE));
            for (int i = 0; i < 4; i++) {
                final String v = t.substring(i, i + 1);
                if (v.equals(shown[i])) continue;
                final TextView d = digits[i];
                boolean animate = !shown[i].isEmpty();
                shown[i] = v;
                if (!animate) {
                    d.setText(v);
                    continue;
                }
                // Media vuelta, cambia el número y termina la vuelta
                d.animate().cancel();
                d.setRotationX(0f);
                d.animate().rotationX(90f).setDuration(180).withEndAction(() -> {
                    d.setText(v);
                    d.setRotationX(-90f);
                    d.animate().rotationX(0f).setDuration(180).start();
                }).start();
            }
            date.setText(new SimpleDateFormat("EEE · d MMM · yyyy", ES).format(now.getTime())
                    .replace(".", "").toUpperCase(ES));
        }

        public void onShow() {}
        public void onHide() {}
    }

    // ───────────────────────── 4. En palabras: "Son las diez y cuarto" ─────────────────────────

    static class Words implements Face {
        final FrameLayout root;
        final TextView l1, l2, l3, l4, date;

        Words(Context c) {
            root = new FrameLayout(c);
            int[] s = screen(c);
            LinearLayout col = column(c);
            l1 = text(c, "", 34, 0xB3FFFFFF, Fonts.get(c, Fonts.LIGHT));
            l2 = text(c, "", 10, 0xFFFFFFFF, Fonts.get(c, Fonts.LORA_ITALIC));
            l2.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.min(s[1] * 0.26f, s[0] * 0.17f));
            l3 = text(c, "", 42, 0xFFFFC83D, Fonts.get(c, Fonts.LIGHT));
            l4 = text(c, "", 20, 0x80FFFFFF, Fonts.get(c, Fonts.REGULAR));
            date = text(c, "", 16, 0x59FFFFFF, Fonts.get(c, Fonts.REGULAR));
            date.setLetterSpacing(0.15f);
            col.addView(l1);
            col.addView(l2, wrap((int) dp(c, 4)));
            col.addView(l3, wrap((int) dp(c, 2)));
            col.addView(l4, wrap((int) dp(c, 14)));
            col.addView(date, wrap((int) dp(c, 36)));
            root.addView(col, centered());
        }

        public View view() { return root; }

        public void update(Calendar now) {
            int h = now.get(Calendar.HOUR_OF_DAY), m = now.get(Calendar.MINUTE);
            String[] w = SpanishTime.words(h, m);
            l1.setText(w[0]);
            l2.setText(w[1]);
            l3.setText(w[2]);
            l4.setText(w[3]);
            date.setText(new SimpleDateFormat("EEEE d 'de' MMMM", ES).format(now.getTime()).toUpperCase(ES));
        }

        public void onShow() {}
        public void onHide() {}
    }

    /** La hora dicha como en España. */
    static final class SpanishTime {
        static final String[] HOURS = {"doce", "una", "dos", "tres", "cuatro", "cinco", "seis", "siete",
                "ocho", "nueve", "diez", "once", "doce"};
        static final String[] NUM = {"", "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve",
                "diez", "once", "doce", "trece", "catorce", "cuarto", "dieciséis", "diecisiete", "dieciocho",
                "diecinueve", "veinte", "veintiuno", "veintidós", "veintitrés", "veinticuatro", "veinticinco",
                "veintiséis", "veintisiete", "veintiocho", "veintinueve", "media"};

        /** [encabezado, hora, minutos, parte del día] */
        static String[] words(int h24, int m) {
            int hourRef = m > 30 ? (h24 + 1) % 24 : h24;
            int h12 = hourRef % 12;
            String hour = HOURS[h12 == 0 ? 12 : h12];
            String head = h12 == 1 ? "Es la" : "Son las";
            String mins;
            if (m == 0) mins = "en punto";
            else if (m <= 30) mins = "y " + NUM[m];
            else mins = "menos " + NUM[60 - m];
            String part;
            if (hourRef == 0 && m <= 30 && h24 == 0) part = "de la noche";
            else if (hourRef >= 1 && hourRef < 6) part = "de la madrugada";
            else if (hourRef >= 6 && hourRef < 12) part = "de la mañana";
            else if (hourRef == 12) part = "del mediodía";
            else if (hourRef > 12 && hourRef < 21) part = "de la tarde";
            else part = "de la noche";
            return new String[]{head, hour, mins, part};
        }
    }

    // ───────────────────────── 5. De temporada ─────────────────────────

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
