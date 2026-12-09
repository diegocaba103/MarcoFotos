package es.marcofotos;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewPropertyAnimator;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Pantalla de inicio del marco: reloj, fecha, tiempo y fotos. */
public class MainActivity extends Activity {

    private static final int REQ_PERMISSIONS = 42;
    private static final Locale ES = new Locale("es", "ES");

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService photoExecutor = Executors.newSingleThreadExecutor();
    private final ExecutorService weatherExecutor = Executors.newSingleThreadExecutor();

    private PhotoRepository photos;
    private WeatherRepository weather;

    // Reloj
    private View clockCard;
    private TextClock clockView;
    private TextView greetingView, dateView;
    // Barra superior
    private TextView statusView, topTempView;
    private WeatherIconView topIconView;
    // Tiempo
    private TextView cityView, updatedView, tempView, descView, maxMinView;
    private WeatherIconView weatherIconView;
    private LinearLayout hourlyContainer;
    // Fotos
    private View photoCard, photoInfo, photoScrim;
    private ImageView photoA, photoB;
    private TextView photoTitle, photoCaption, photoEmpty;
    private boolean frontIsA = true;
    private int photoToken;
    private ObjectAnimator kenBurns;
    // Pantalla completa
    private View fullView;
    private ImageView fullA, fullB;
    private TextView fullDate;
    private boolean fullscreen;
    private boolean fullFrontIsA = true;
    private PhotoRepository.Photo currentPhoto;
    // Noche
    private View nightOverlay;
    private long nightWakeUntil;

    private FrameSettings settings;
    private UploadServer uploadServer;
    private final Random random = new Random();

    private boolean weatherUpdating;
    private boolean receiversRegistered;

    // ───────────────────────── Temporizadores ─────────────────────────

    private final Runnable photoTick = new Runnable() {
        @Override
        public void run() {
            if (photoCard.getWidth() == 0) { // aún no se ha dibujado la pantalla
                handler.postDelayed(this, 300);
                return;
            }
            // Con la pantalla negra nocturna no se cargan fotos (ahorra trabajo a la tablet)
            if (nightOverlay.getVisibility() != View.VISIBLE) showNextPhoto();
            handler.postDelayed(this, settings.photoIntervalMs());
        }
    };

    private final Runnable weatherTick = new Runnable() {
        @Override
        public void run() {
            updateWeather();
            handler.postDelayed(this, Config.WEATHER_REFRESH_MS);
        }
    };

    private final BroadcastReceiver minuteReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            onMinute();
        }
    };

    private final BroadcastReceiver connectivityReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            updateStatus();
            if (WeatherRepository.isOnline(MainActivity.this) && weather.isStale(10 * 60_000L)) updateWeather();
        }
    };

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            updateStatus();
        }
    };

    // ───────────────────────── Ciclo de vida ─────────────────────────

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // La pantalla no se apaga nunca mientras el marco está abierto (inicio y pantalla completa),
        // y se muestra por encima de la pantalla de bloqueo al encender la tablet.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        setContentView(R.layout.activity_main);

        settings = new FrameSettings(this);
        photos = new PhotoRepository(this);
        weather = new WeatherRepository(this);

        clockCard = findViewById(R.id.clockCard);
        clockView = (TextClock) findViewById(R.id.clock);
        greetingView = (TextView) findViewById(R.id.greeting);
        dateView = (TextView) findViewById(R.id.date);
        statusView = (TextView) findViewById(R.id.statusText);
        topTempView = (TextView) findViewById(R.id.topTemp);
        topIconView = (WeatherIconView) findViewById(R.id.topWeatherIcon);
        cityView = (TextView) findViewById(R.id.city);
        updatedView = (TextView) findViewById(R.id.updated);
        tempView = (TextView) findViewById(R.id.temp);
        descView = (TextView) findViewById(R.id.desc);
        maxMinView = (TextView) findViewById(R.id.maxMin);
        weatherIconView = (WeatherIconView) findViewById(R.id.weatherIcon);
        hourlyContainer = (LinearLayout) findViewById(R.id.hourly);
        photoCard = findViewById(R.id.photoCard);
        photoInfo = findViewById(R.id.photoInfo);
        photoScrim = findViewById(R.id.photoScrim);
        photoA = (ImageView) findViewById(R.id.photoA);
        photoB = (ImageView) findViewById(R.id.photoB);
        photoTitle = (TextView) findViewById(R.id.photoTitle);
        photoCaption = (TextView) findViewById(R.id.photoCaption);
        photoEmpty = (TextView) findViewById(R.id.photoEmpty);
        fullView = findViewById(R.id.fullView);
        fullA = (ImageView) findViewById(R.id.fullA);
        fullB = (ImageView) findViewById(R.id.fullB);
        fullDate = (TextView) findViewById(R.id.fullDate);
        nightOverlay = findViewById(R.id.nightOverlay);

        // Esquinas redondeadas de la foto
        photoCard.setClipToOutline(true);

        findViewById(R.id.btnApps).setOnClickListener(v -> startActivity(new Intent(this, AppsActivity.class)));
        findViewById(R.id.btnSettings).setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        // Tocar la foto la pone a pantalla completa (se sale con el botón Atrás)
        photoCard.setOnClickListener(v -> enterFullscreen());
        // Tocar la pantalla negra nocturna enseña el marco un rato
        nightOverlay.setOnClickListener(v -> {
            nightWakeUntil = System.currentTimeMillis() + Config.NIGHT_WAKE_MS;
            applyNightMode();
            handler.postDelayed(this::applyNightMode, Config.NIGHT_WAKE_MS + 500);
            handler.removeCallbacks(photoTick);
            handler.post(photoTick);
        });

        // Fotos recibidas por wifi: salen en el siguiente cambio
        uploadServer = new UploadServer(file -> {
            photos.addNext(file);
            handler.post(() -> Toast.makeText(this, "Foto recibida: " + file.getName(), Toast.LENGTH_SHORT).show());
        });

        clockCard.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> handler.post(this::fitClock));

        onMinute();
        requestMissingPermissions();
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUi();
        if (!receiversRegistered) {
            IntentFilter time = new IntentFilter();
            time.addAction(Intent.ACTION_TIME_TICK);
            time.addAction(Intent.ACTION_TIME_CHANGED);
            time.addAction(Intent.ACTION_TIMEZONE_CHANGED);
            registerReceiver(minuteReceiver, time);
            registerReceiver(connectivityReceiver, new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION));
            registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            receiversRegistered = true;
        }
        // Aplica los ajustes (pueden haber cambiado en la pantalla de Ajustes)
        ImageView.ScaleType fullScale = settings.fullscreenCrop() ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER;
        fullA.setScaleType(fullScale);
        fullB.setScaleType(fullScale);
        if (settings.wifiUpload()) uploadServer.start(); else uploadServer.stop();

        onMinute();
        handler.removeCallbacks(photoTick);
        handler.removeCallbacks(weatherTick);
        handler.post(photoTick);
        handler.post(weatherTick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(photoTick);
        handler.removeCallbacks(weatherTick);
        if (receiversRegistered) {
            unregisterReceiver(minuteReceiver);
            unregisterReceiver(connectivityReceiver);
            unregisterReceiver(batteryReceiver);
            receiversRegistered = false;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        uploadServer.stop();
        photoExecutor.shutdownNow();
        weatherExecutor.shutdownNow();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemUi();
    }

    @Override
    public void onBackPressed() {
        // Atrás solo sirve para salir de la pantalla completa; en el inicio no hace nada.
        if (fullscreen) exitFullscreen();
    }

    // ───────────────────────── Permisos ─────────────────────────

    private void requestMissingPermissions() {
        if (Build.VERSION.SDK_INT < 23) return; // Android 5: se conceden al instalar
        String storage = Build.VERSION.SDK_INT >= 33
                ? "android.permission.READ_MEDIA_IMAGES"
                : Manifest.permission.READ_EXTERNAL_STORAGE;
        // Escribir hace falta para guardar las fotos recibidas por wifi (Android 6 a 9)
        String write = Build.VERSION.SDK_INT <= 28 ? Manifest.permission.WRITE_EXTERNAL_STORAGE : storage;
        List<String> needed = new ArrayList<>();
        for (String p : new String[]{storage, write, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION}) {
            if (needed.contains(p)) continue;
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) needed.add(p);
        }
        if (!needed.isEmpty()) requestPermissions(needed.toArray(new String[0]), REQ_PERMISSIONS);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_PERMISSIONS) return;
        photos.invalidate();
        handler.removeCallbacks(photoTick);
        handler.post(photoTick);
        updateWeather();
    }

    // ───────────────────────── Reloj y fecha ─────────────────────────

    private void onMinute() {
        Date now = new Date();
        String date = new SimpleDateFormat("EEEE, d 'de' MMMM", ES).format(now);
        dateView.setText(capitalize(date));

        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        greetingView.setText(h >= 6 && h < 13 ? "Buenos días" : (h >= 13 && h < 21 ? "Buenas tardes" : "Buenas noches"));

        applyNightMode();
        renderWeather();
        updateStatus();
    }

    /** Ajusta el tamaño de la hora para que ocupe todo lo posible en su tarjeta. */
    private void fitClock() {
        int availW = clockCard.getWidth() - clockCard.getPaddingLeft() - clockCard.getPaddingRight();
        int availH = clockCard.getHeight() - clockCard.getPaddingTop() - clockCard.getPaddingBottom()
                - greetingView.getHeight() - dateView.getHeight();
        if (availW <= 0 || availH <= 0) return;
        float size = Math.min(availH / 1.15f, availW / 2.6f);
        if (Math.abs(clockView.getTextSize() - size) > 2f) {
            clockView.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
        }
    }

    /**
     * Modo noche: brillo mínimo o pantalla negra (la pantalla sigue "encendida", nunca se apaga).
     * Al tocar la pantalla negra se ve el marco durante {@link Config#NIGHT_WAKE_MS}.
     */
    private void applyNightMode() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        int mode = settings.nightMode();
        boolean night = mode != FrameSettings.NIGHT_OFF && settings.isNightHour(hour)
                && System.currentTimeMillis() >= nightWakeUntil;
        boolean black = night && mode == FrameSettings.NIGHT_BLACK;

        boolean wasBlack = nightOverlay.getVisibility() == View.VISIBLE;
        nightOverlay.setVisibility(black ? View.VISIBLE : View.GONE);
        if (wasBlack && !black) { // al salir de la pantalla negra, foto nueva enseguida
            handler.removeCallbacks(photoTick);
            handler.post(photoTick);
        }

        float target = night ? Config.NIGHT_BRIGHTNESS : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        if (lp.screenBrightness != target) {
            lp.screenBrightness = target;
            getWindow().setAttributes(lp);
        }
    }

    private void updateStatus() {
        StringBuilder sb = new StringBuilder();
        ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        NetworkInfo ni = cm != null ? cm.getActiveNetworkInfo() : null;
        if (ni == null || !ni.isConnected()) sb.append("Sin conexión");
        else sb.append(ni.getType() == ConnectivityManager.TYPE_WIFI ? "Wi-Fi" : "Conectado");

        Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b != null) {
            int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            boolean plugged = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
            if (level >= 0 && scale > 0) {
                sb.append("   ·   ").append(level * 100 / scale).append(" %");
                if (plugged) sb.append(" cargando");
            }
        }
        statusView.setText(sb.toString());
    }

    // ───────────────────────── Tiempo ─────────────────────────

    private void updateWeather() {
        if (weatherUpdating) return;
        weatherUpdating = true;
        weatherExecutor.execute(() -> {
            try {
                weather.update();
            } catch (Throwable ignored) {
            }
            handler.post(() -> {
                weatherUpdating = false;
                renderWeather();
            });
        });
    }

    private void renderWeather() {
        long now = System.currentTimeMillis();
        WeatherRepository.Snapshot s = weather.snapshot(now);
        cityView.setText(s.city != null ? s.city : "Buscando ubicación…");

        if (!s.valid) {
            boolean online = WeatherRepository.isOnline(this);
            tempView.setText("--°");
            descView.setText(online ? "Cargando el tiempo…" : "Sin datos del tiempo");
            maxMinView.setText(online ? "" : "Se actualizará al conectar el wifi");
            weatherIconView.setIcon(WeatherIconView.CLOUDY, true);
            topIconView.setIcon(WeatherIconView.CLOUDY, true);
            topTempView.setText("--°");
            updatedView.setText("");
            hourlyContainer.removeAllViews();
            return;
        }

        String temp = deg(s.temp);
        tempView.setText(temp);
        topTempView.setText(temp);
        descView.setText(Wmo.description(s.code, s.isDay));
        maxMinView.setText(Double.isNaN(s.max) ? "" : "Máx. " + deg(s.max) + "   Mín. " + deg(s.min));
        int icon = Wmo.icon(s.code);
        weatherIconView.setIcon(icon, s.isDay);
        topIconView.setIcon(icon, s.isDay);

        if (now - s.fetchedAt > 60 * 60_000L) {
            boolean sameDay = new SimpleDateFormat("yyyyMMdd", ES).format(new Date(now))
                    .equals(new SimpleDateFormat("yyyyMMdd", ES).format(new Date(s.fetchedAt)));
            String when = new SimpleDateFormat(sameDay ? "HH:mm" : "d MMM HH:mm", ES).format(new Date(s.fetchedAt));
            updatedView.setText("Actualizado " + when);
        } else {
            updatedView.setText("");
        }

        hourlyContainer.removeAllViews();
        SimpleDateFormat hourFmt = new SimpleDateFormat("HH:mm", ES);
        for (WeatherRepository.Hour h : s.hours) {
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            col.addView(text(hourFmt.format(h.time), 13, 0xD9FFFFFF));
            WeatherIconView iv = new WeatherIconView(this);
            iv.setIcon(Wmo.icon(h.code), h.isDay);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(30), dp(30));
            ilp.topMargin = dp(4);
            ilp.bottomMargin = dp(2);
            col.addView(iv, ilp);
            col.addView(text(deg(h.temp), 15, 0xFFFFFFFF));
            hourlyContainer.addView(col);
        }
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        return t;
    }

    private static String deg(double v) {
        if (Double.isNaN(v)) return "--°";
        long r = Math.round(v);
        return (r == 0 ? 0 : r) + "°";
    }

    // ───────────────────────── Fotos ─────────────────────────

    private void showNextPhoto() {
        // Se decodifica al tamaño de la pantalla entera para que sirva también en pantalla completa
        View root = findViewById(android.R.id.content);
        final int w = Math.max(root.getWidth(), photoCard.getWidth());
        final int h = Math.max(root.getHeight(), photoCard.getHeight());
        final boolean dual = fullscreen && settings.dualPortrait() && w > h;
        final int token = ++photoToken;
        photoExecutor.execute(() -> {
            PhotoRepository.Photo p = null;
            try {
                p = photos.loadNext(w, h, dual);
            } catch (Throwable ignored) {
            }
            final PhotoRepository.Photo photo = p;
            handler.post(() -> {
                if (token != photoToken || isFinishing()) return;
                if (photo == null) showNoPhotos();
                else crossfadeTo(photo);
            });
        });
    }

    private void showNoPhotos() {
        currentPhoto = null;
        if (fullscreen) exitFullscreen();
        photoA.setImageDrawable(null);
        photoB.setImageDrawable(null);
        photoInfo.setVisibility(View.GONE);
        photoScrim.setVisibility(View.GONE);
        photoEmpty.setVisibility(View.VISIBLE);
        photoEmpty.setText("No hay fotos todavía\n\nCrea una carpeta llamada \"" + Config.PHOTO_FOLDER
                + "\" en la memoria de la tablet (o en la tarjeta SD) y copia ahí tus fotos.\n"
                + "Las subcarpetas se mostrarán como álbumes.");
    }

    private void crossfadeTo(PhotoRepository.Photo p) {
        currentPhoto = p;
        if (fullscreen) crossfadeFull(p);
        else crossfadeCard(p);
    }

    // ───────────────────────── Pantalla completa ─────────────────────────

    private void enterFullscreen() {
        if (currentPhoto == null || fullscreen) return;
        fullscreen = true;
        fullFrontIsA = true;
        fullA.animate().cancel();
        fullB.animate().cancel();
        resetView(fullA);
        resetView(fullB);
        fullA.setImageBitmap(currentPhoto.bitmap);
        fullA.bringToFront();
        fullB.setImageDrawable(null);
        fullDate.setText(currentPhoto.shortDate);
        fullView.setAlpha(0f);
        fullView.setVisibility(View.VISIBLE);
        fullView.animate().alpha(1f).setDuration(350).start();
        // La foto actual se queda su tiempo completo antes de cambiar
        handler.removeCallbacks(photoTick);
        handler.postDelayed(photoTick, settings.photoIntervalMs());

        // Si es vertical, se busca otra vertical para ponerlas juntas
        final PhotoRepository.Photo first = currentPhoto;
        View root = findViewById(android.R.id.content);
        final int w = root.getWidth(), h = root.getHeight();
        if (settings.dualPortrait() && first.portrait && w > h) {
            final int token = ++photoToken;
            photoExecutor.execute(() -> {
                PhotoRepository.Photo pair = null;
                try {
                    pair = photos.pairWith(first, w, h);
                } catch (Throwable ignored) {
                }
                final PhotoRepository.Photo result = pair;
                handler.post(() -> {
                    if (result != null && fullscreen && token == photoToken && currentPhoto == first) crossfadeTo(result);
                });
            });
        }
    }

    private void exitFullscreen() {
        if (!fullscreen) return;
        fullscreen = false;
        fullView.animate().cancel();
        fullView.animate().alpha(0f).setDuration(300).withEndAction(() -> {
            if (fullscreen) return; // se volvió a entrar mientras tanto
            fullView.setVisibility(View.GONE);
            fullA.setImageDrawable(null);
            fullB.setImageDrawable(null);
        }).start();
        handler.removeCallbacks(photoTick);
        if (currentPhoto != null && currentPhoto.dual) {
            // Dos fotos juntas no lucen en la tarjeta: se pasa directamente a otra foto
            handler.post(photoTick);
        } else {
            // La tarjeta pasa a mostrar la foto que se estaba viendo en grande
            if (currentPhoto != null) crossfadeCard(currentPhoto);
            handler.postDelayed(photoTick, settings.photoIntervalMs());
        }
    }

    private void crossfadeFull(PhotoRepository.Photo p) {
        final ImageView front = fullFrontIsA ? fullA : fullB;
        final ImageView back = fullFrontIsA ? fullB : fullA;
        fullFrontIsA = !fullFrontIsA;

        back.setImageBitmap(p.bitmap);
        runTransition(back, front, fullView.getWidth(), () -> {
            if ((fullFrontIsA ? fullA : fullB) != front) front.setImageDrawable(null);
        });
        fullDate.setText(p.shortDate);
    }

    private void crossfadeCard(PhotoRepository.Photo p) {
        photoEmpty.setVisibility(View.GONE);
        photoInfo.setVisibility(View.VISIBLE);
        photoScrim.setVisibility(View.VISIBLE);

        final ImageView front = frontIsA ? photoA : photoB;
        final ImageView back = frontIsA ? photoB : photoA;
        frontIsA = !frontIsA;

        if (kenBurns != null) kenBurns.cancel();
        back.setImageBitmap(p.bitmap);
        runTransition(back, front, photoCard.getWidth(), () -> {
            // Libera la foto anterior (si no ha vuelto a ser la de delante entretanto)
            if ((frontIsA ? photoA : photoB) != front) front.setImageDrawable(null);
            // Zoom lento mientras se ve la foto
            if (settings.kenBurns() && (frontIsA ? photoA : photoB) == back) {
                if (kenBurns != null) kenBurns.cancel();
                kenBurns = ObjectAnimator.ofPropertyValuesHolder(back,
                        PropertyValuesHolder.ofFloat(View.SCALE_X, back.getScaleX(), 1.08f),
                        PropertyValuesHolder.ofFloat(View.SCALE_Y, back.getScaleY(), 1.08f));
                kenBurns.setDuration(settings.photoIntervalMs());
                kenBurns.setInterpolator(new LinearInterpolator());
                kenBurns.start();
            }
        });

        photoTitle.setText(p.title);
        photoCaption.setText(p.caption);
        photoInfo.animate().cancel();
        photoInfo.setAlpha(0f);
        photoInfo.animate().alpha(1f).setStartDelay(Config.FADE_MS / 2).setDuration(Config.FADE_MS).start();
    }

    // ───────────────────────── Transiciones ─────────────────────────

    /** Muestra {@code back} encima de {@code front} con la transición elegida en Ajustes. */
    private void runTransition(final ImageView back, final ImageView front, int width, final Runnable onEnd) {
        int type = settings.transition();
        if (type == FrameSettings.TR_RANDOM) type = random.nextInt(3);

        back.animate().cancel();
        front.animate().cancel();
        resetView(back);
        front.setTranslationX(0f);
        front.setAlpha(1f);
        back.bringToFront();

        ViewPropertyAnimator a = back.animate();
        switch (type) {
            case FrameSettings.TR_SLIDE:
                back.setTranslationX(width);
                a.translationX(0f).setDuration(900).setInterpolator(new DecelerateInterpolator(1.6f));
                front.animate().translationX(-width * 0.3f).setDuration(900)
                        .setInterpolator(new DecelerateInterpolator(1.6f)).start();
                break;
            case FrameSettings.TR_ZOOM:
                back.setAlpha(0f);
                back.setScaleX(1.3f);
                back.setScaleY(1.3f);
                a.alpha(1f).scaleX(1f).scaleY(1f).setDuration(1300).setInterpolator(new DecelerateInterpolator());
                break;
            default: // Fundido
                back.setAlpha(0f);
                a.alpha(1f).setDuration(Config.FADE_MS).setInterpolator(new AccelerateDecelerateInterpolator());
                break;
        }
        a.withEndAction(() -> {
            front.setTranslationX(0f);
            onEnd.run();
        }).start();
    }

    private static void resetView(View v) {
        v.setTranslationX(0f);
        v.setScaleX(1f);
        v.setScaleY(1f);
        v.setAlpha(1f);
    }

    // ───────────────────────── Utilidades ─────────────────────────

    private void hideSystemUi() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(ES) + s.substring(1);
    }
}
