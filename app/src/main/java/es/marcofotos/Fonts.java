package es.marcofotos;

import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Map;

/**
 * Tipografía de la app (Poppins, licencia SIL OFL). En los layouts se elige el peso con
 * android:tag="light" o "medium"; sin etiqueta se usa el normal.
 */
public final class Fonts {
    private Fonts() {}

    public static final String REGULAR = "fonts/Poppins-Regular.ttf";
    public static final String MEDIUM = "fonts/Poppins-Medium.ttf";
    public static final String LIGHT = "fonts/Poppins-Light.ttf";
    public static final String ANTON = "fonts/Anton-Regular.ttf";
    public static final String LORA = "fonts/Lora-Medium.ttf";
    public static final String LORA_ITALIC = "fonts/Lora-Italic.ttf";
    public static final String INTER_BOLD = "fonts/InterDisplay-Bold.ttf";
    public static final String POPPINS_BOLD = "fonts/Poppins-Bold.ttf";
    public static final String MONTSERRAT_LIGHT = "fonts/Montserrat-Light.ttf";
    public static final String MONO_BOLD = "fonts/AnonymousPro-Bold.ttf";
    public static final String SERIF_ITALIC = "fonts/CrimsonText-SemiBoldItalic.ttf";
    /** Estas dos las descarga GitHub al compilar; si faltan se usa otra. */
    public static final String CHRISTMAS = "fonts/MountainsofChristmas-Bold.ttf";
    public static final String PACIFICO = "fonts/Pacifico-Regular.ttf";

    private static final Map<String, Typeface> cache = new HashMap<>();

    public static Typeface get(Context c, String path) {
        Typeface t = load(c, path);
        return t != null ? t : Typeface.DEFAULT;
    }

    /** Tipografía de {@code path}, o la de {@code fallback} si no está en la app. */
    public static Typeface getOr(Context c, String path, String fallback) {
        Typeface t = load(c, path);
        return t != null ? t : get(c, fallback);
    }

    private static Typeface load(Context c, String path) {
        synchronized (cache) {
            if (cache.containsKey(path)) return cache.get(path);
            Typeface t;
            try {
                t = Typeface.createFromAsset(c.getApplicationContext().getAssets(), path);
            } catch (Exception e) {
                t = null;
            }
            cache.put(path, t);
            return t;
        }
    }

    /** Aplica la tipografía a una vista y a todo lo que contiene. */
    public static void apply(View v) {
        if (v instanceof TextView) {
            Object tag = v.getTag();
            String path = "medium".equals(tag) ? MEDIUM : "light".equals(tag) ? LIGHT : REGULAR;
            ((TextView) v).setTypeface(get(v.getContext(), path));
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) apply(g.getChildAt(i));
        }
    }

    /** Pone un peso concreto a un TextView creado por código. */
    public static void set(TextView t, String path) {
        t.setTypeface(get(t.getContext(), path));
    }
}
