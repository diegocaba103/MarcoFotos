package es.marcofotos;

import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.MotionEvent;

/**
 * Detecta deslizamientos del dedo en cualquier parte de la pantalla.
 *
 * Código de gestos del marco:
 *   ←  deslizar hacia la izquierda  = ADELANTE (siguiente pantalla)
 *   →  deslizar hacia la derecha    = ATRÁS (pantalla anterior; en Ajustes y Apps, salir)
 *   ↑  deslizar hacia arriba        = foto siguiente
 *   ↓  deslizar hacia abajo         = foto anterior
 *
 * Uso: en dispatchTouchEvent de la actividad, llamar a {@link #onTouch}. Si devuelve
 * un gesto, el toque no debe llegar a los botones (se cancela).
 */
public class Swipe {
    public static final int NONE = 0, LEFT = 1, RIGHT = 2, UP = 3, DOWN = 4;

    private final float minDistance;
    private float downX, downY;
    private long downTime;
    private boolean tracking;

    public Swipe(DisplayMetrics dm) {
        minDistance = Math.max(90 * dm.density, Math.min(dm.widthPixels, dm.heightPixels) * 0.12f);
    }

    /** Devuelve el gesto al levantar el dedo, o NONE. */
    public int onTouch(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                downTime = SystemClock.uptimeMillis();
                tracking = true;
                return NONE;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                tracking = false;
                return NONE;
            case MotionEvent.ACTION_UP:
                if (!tracking) return NONE;
                tracking = false;
                if (SystemClock.uptimeMillis() - downTime > 1200) return NONE;
                float dx = e.getX() - downX, dy = e.getY() - downY;
                if (Math.abs(dx) > minDistance && Math.abs(dx) > Math.abs(dy) * 1.5f) return dx < 0 ? LEFT : RIGHT;
                if (Math.abs(dy) > minDistance && Math.abs(dy) > Math.abs(dx) * 1.5f) return dy < 0 ? UP : DOWN;
                return NONE;
            default:
                return NONE;
        }
    }

    /** Evento de cancelación para avisar a los botones de que el toque no era un clic. */
    public static MotionEvent cancelOf(MotionEvent e) {
        MotionEvent c = MotionEvent.obtain(e);
        c.setAction(MotionEvent.ACTION_CANCEL);
        return c;
    }
}
