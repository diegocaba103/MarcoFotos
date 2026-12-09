package es.marcofotos;

/**
 * Valores fijos del marco. Lo que se puede cambiar desde la tablet
 * (tiempo por foto, transición, modo noche…) está en {@link FrameSettings}.
 */
public final class Config {
    private Config() {}

    /** Carpeta de fotos (en la memoria interna y/o en la tarjeta SD). Las subcarpetas se muestran como álbumes. */
    public static final String PHOTO_FOLDER = "MarcoFotos";

    /** Subcarpeta donde se guardan las fotos recibidas por wifi. */
    public static final String UPLOAD_FOLDER = "Subidas";

    /** Puerto de la página para subir fotos por wifi. */
    public static final int UPLOAD_PORT = 8080;

    /** Duración del fundido entre fotos. */
    public static final long FADE_MS = 1_500;

    /** Cada cuánto se vuelve a leer la carpeta para detectar fotos nuevas. */
    public static final long RESCAN_MS = 30 * 60_000;

    /** Cada cuánto se actualiza el tiempo (si hay conexión). */
    public static final long WEATHER_REFRESH_MS = 30 * 60_000;

    /** Número de horas de previsión que se muestran. */
    public static final int HOURLY_COUNT = 12;

    /** Brillo nocturno (0.01 = mínimo, 1.0 = máximo). */
    public static final float NIGHT_BRIGHTNESS = 0.03f;

    /** Cada cuánto sale la animación de temporada (nieve, hojas, flores, sol). */
    public static final long SEASON_EVERY_MS = 15 * 60_000;

    /** Al tocar la pantalla negra nocturna, cuánto tiempo se vuelve a ver el marco. */
    public static final long NIGHT_WAKE_MS = 2 * 60_000;
}
