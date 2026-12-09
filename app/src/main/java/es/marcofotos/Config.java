package es.marcofotos;

/**
 * Ajustes del marco. Cambia estos valores y vuelve a compilar.
 */
public final class Config {
    private Config() {}

    /** Carpeta de fotos (en la memoria interna y/o en la tarjeta SD). Las subcarpetas se muestran como álbumes. */
    public static final String PHOTO_FOLDER = "MarcoFotos";

    /** Segundos que se muestra cada foto. */
    public static final long PHOTO_INTERVAL_MS = 20_000;

    /** Duración del fundido entre fotos. */
    public static final long FADE_MS = 1_500;

    /** Zoom lento sobre la foto (efecto "Ken Burns"). Ponlo a false si la tablet va lenta. */
    public static final boolean KEN_BURNS = true;

    /**
     * Pantalla completa (al tocar la foto):
     * false = se ve la foto entera, con bandas negras si no encaja con la pantalla.
     * true  = la foto llena toda la pantalla, recortando los bordes si hace falta.
     */
    public static final boolean FULLSCREEN_CROP = false;

    /** Cada cuánto se vuelve a leer la carpeta para detectar fotos nuevas. */
    public static final long RESCAN_MS = 30 * 60_000;

    /** Cada cuánto se actualiza el tiempo (si hay conexión). */
    public static final long WEATHER_REFRESH_MS = 30 * 60_000;

    /** Número de horas de previsión que se muestran. */
    public static final int HOURLY_COUNT = 4;

    /** Bajar el brillo por la noche. */
    public static final boolean NIGHT_DIM = true;
    public static final int NIGHT_START_HOUR = 23;
    public static final int NIGHT_END_HOUR = 7;
    /** Brillo nocturno (0.01 = mínimo, 1.0 = máximo). */
    public static final float NIGHT_BRIGHTNESS = 0.03f;
}
