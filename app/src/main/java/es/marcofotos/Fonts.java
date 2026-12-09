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

    private static final Map<String, Typeface> cache = new HashMap<>();

    public static Typeface get(Context c, String path) {
        synchronized (cache) {
            Typeface t = cache.get(path);
            if (t == null) {
                try {
                    t = Typeface.createFromAsset(c.getApplicationContext().getAssets(), path);
                } catch (Exception e) {
                    t = Typeface.DEFAULT;
                }
                cache.put(path, t);
            }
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
