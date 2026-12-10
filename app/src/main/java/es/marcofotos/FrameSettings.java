package es.marcofotos;

import android.content.Context;
import android.content.SharedPreferences;

/** Ajustes que se cambian desde la propia tablet (pantalla de Ajustes del marco). */
public final class FrameSettings {

    public static final int TR_FADE = 0, TR_SLIDE = 1, TR_ZOOM = 2, TR_RANDOM = 3;
    public static final int NIGHT_OFF = 0, NIGHT_DIM = 1, NIGHT_BLACK = 2;

    public static final String PHOTO_SECONDS = "photoSeconds";
    public static final String TRANSITION = "transition";
    public static final String KEN_BURNS = "kenBurns";
    public static final String FULL_CROP = "fullscreenCrop";
    public static final String DUAL = "dualPortrait";
    public static final String NIGHT_MODE = "nightMode";
    public static final String NIGHT_START = "nightStart";
    public static final String NIGHT_END = "nightEnd";
    public static final String WIFI_UPLOAD = "wifiUpload";
    public static final String SEASON_FX = "seasonFx";
    public static final String WEATHER_ROTATE = "weatherRotate";
    public static final String CLOCK_STYLE = "clockStyle";
    /** 1 = enseñar la animación de temporada al volver al marco (botón "Ver ahora"). */
    public static final String SEASON_DEMO = "seasonDemo";

    private final SharedPreferences p;

    public FrameSettings(Context c) {
        p = c.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    public int get(String key) {
        return p.getInt(key, def(key));
    }

    public void set(String key, int value) {
        p.edit().putInt(key, value).apply();
    }

    public static int def(String key) {
        switch (key) {
            case PHOTO_SECONDS: return 20;
            case TRANSITION: return TR_FADE;
            case KEN_BURNS: return 1;
            case FULL_CROP: return 0;
            case DUAL: return 1;
            case NIGHT_MODE: return NIGHT_DIM;
            case NIGHT_START: return 23;
            case NIGHT_END: return 7;
            case WIFI_UPLOAD: return 1;
            case SEASON_FX: return 1;
            case WEATHER_ROTATE: return 5;
            case CLOCK_STYLE: return 0;
            case SEASON_DEMO: return 0;
            default: return 0;
        }
    }

    public long photoIntervalMs() { return Math.max(5, get(PHOTO_SECONDS)) * 1000L; }
    public int transition() { return get(TRANSITION); }
    public boolean kenBurns() { return get(KEN_BURNS) == 1; }
    public boolean fullscreenCrop() { return get(FULL_CROP) == 1; }
    public boolean dualPortrait() { return get(DUAL) == 1; }
    public int nightMode() { return get(NIGHT_MODE); }
    public boolean wifiUpload() { return get(WIFI_UPLOAD) == 1; }
    public boolean seasonFx() { return get(SEASON_FX) == 1; }
    /** Minutos entre cambios de ubicación del tiempo (0 = no cambiar). */
    public int weatherRotateMinutes() { return get(WEATHER_ROTATE); }

    public boolean isNightHour(int hour) {
        int s = get(NIGHT_START), e = get(NIGHT_END);
        if (s == e) return false;
        return s > e ? (hour >= s || hour < e) : (hour >= s && hour < e);
    }
}
