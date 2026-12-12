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
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewPropertyAnimator;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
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
    private View weatherCard;
    private WeatherChartView weatherChart;
    private int cardGradientKey = -1;
    // Reloj a pantalla completa
    private View clockFull, clockFullContent;
    private TextClock bigClock;
    private TextView bigDate, bigNow;
    private WeatherIconView bigNowIcon;
    private LinearLayout bigHourly;
    // Animación de temporada
    private SeasonView seasonView;
    // Modelos de reloj
    private FrameLayout clockFaceHost;
    private TextView clockFaceLabel;
    private ClockFaces.Face clockFace;
    /** "Madrid 8°C": el tiempo de la tablet para los relojes que lo enseñan. */
    private String clockInfo = "";
    // Pantalla del tiempo de todas las ubicaciones
    private View weatherFull;
    private LinearLayout weatherList;
    /** Ubicación que se enseña ahora en la tarjeta del tiempo (0 = la de la tablet). */
    private int placeIndex;
    private Swipe swipe;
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
            if (nightOverlay.getVisibility() != View.VISIBLE && clockFull.getVisibility() != View.VISIBLE) showNextPhoto();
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
        weatherCard = findViewById(R.id.weatherCard);
        weatherChart = (WeatherChartView) findViewById(R.id.weatherChart);
        clockFull = findViewById(R.id.clockFull);
        clockFullContent = findViewById(R.id.clockFullContent);
        bigClock = (TextClock) findViewById(R.id.bigClock);
        bigDate = (TextView) findViewById(R.id.bigDate);
        bigNow = (TextView) findViewById(R.id.bigNow);
        bigNowIcon = (WeatherIconView) findViewById(R.id.bigNowIcon);
        bigHourly = (LinearLayout) findViewById(R.id.bigHourly);
        seasonView = (SeasonView) findViewById(R.id.seasonView);
        weatherFull = findViewById(R.id.weatherFull);
        clockFaceHost = (FrameLayout) findViewById(R.id.clockFaceHost);
        clockFaceLabel = (TextView) findViewById(R.id.clockFaceLabel);
        // Tocar el reloj grande cambia de modelo
        clockFull.setOnClickListener(v -> changeClockStyle(+1));
        weatherList = (LinearLayout) findViewById(R.id.weatherList);
        Fonts.apply(findViewById(android.R.id.content));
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
        clockFull.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> handler.post(this::fitBigClock));
        // Tocar el reloj lo pone a pantalla completa (se sale con el botón Atrás)
        clockCard.setOnClickListener(v -> enterClock());
        // Tocar el tiempo enseña todas las ubicaciones
        weatherCard.setOnClickListener(v -> enterWeather());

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
        // Si se vuelve con el reloj grande abierto, su modelo puede haber cambiado en Ajustes
        if (clockFull.getVisibility() == View.VISIBLE) showClockStyle(settings.get(FrameSettings.CLOCK_STYLE), false);

        // Botón "Ver la animación ahora" de Ajustes
        if (settings.get(FrameSettings.SEASON_DEMO) == 1) {
            settings.set(FrameSettings.SEASON_DEMO, 0);
            handler.postDelayed(() -> seasonView.start(), 700);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(photoTick);
        handler.removeCallbacks(weatherTick);
        seasonView.stop();
        if (clockFace != null) clockFace.onHide();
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
        // El botón Atrás vuelve siempre al inicio; en el inicio no hace nada.
        closeScreen(screen());
    }

    // ───────────────────────── Gestos y pantallas ─────────────────────────
    // Pantallas en orden: 0 Inicio → 1 Reloj → 2 Foto → 3 Tiempo

    private static final int SCREEN_HOME = 0, SCREEN_CLOCK = 1, SCREEN_PHOTO = 2, SCREEN_WEATHER = 3;

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        if (swipe == null) swipe = new Swipe(getResources().getDisplayMetrics());
        int g = swipe.onTouch(e);
        // Con la pantalla negra nocturna, los toques solo sirven para despertarla
        if (g == Swipe.NONE || nightOverlay.getVisibility() == View.VISIBLE) return super.dispatchTouchEvent(e);

        int s = screen();
        boolean handled = true;
        if (g == Swipe.LEFT) forward();
        else if (g == Swipe.RIGHT) back();
        else if (s == SCREEN_HOME || s == SCREEN_PHOTO) stepPhoto(g == Swipe.UP);
        else if (s == SCREEN_CLOCK) changeClockStyle(g == Swipe.UP ? +1 : -1);
        else handled = false; // en el tiempo, arriba/abajo desplaza la lista

        if (!handled) return super.dispatchTouchEvent(e);
        MotionEvent c = Swipe.cancelOf(e); // que el gesto no cuente como un toque en un botón
        super.dispatchTouchEvent(c);
        c.recycle();
        return true;
    }

    private int screen() {
        if (weatherFull.getVisibility() == View.VISIBLE) return SCREEN_WEATHER;
        if (fullscreen) return SCREEN_PHOTO;
        if (clockFull.getVisibility() == View.VISIBLE) return SCREEN_CLOCK;
        return SCREEN_HOME;
    }

    private void forward() {
        int s = screen();
        int t = s + 1;
        if (t == SCREEN_PHOTO && currentPhoto == null) t = SCREEN_WEATHER;
        if (t > SCREEN_WEATHER) return;
        closeScreen(s);
        openScreen(t);
    }

    private void back() {
        int s = screen();
        if (s == SCREEN_HOME) return;
        int t = s - 1;
        if (t == SCREEN_PHOTO && currentPhoto == null) t = SCREEN_CLOCK;
        closeScreen(s);
        openScreen(t);
    }

    private void closeScreen(int s) {
        if (s == SCREEN_CLOCK) exitClock();
        else if (s == SCREEN_PHOTO) exitFullscreen();
        else if (s == SCREEN_WEATHER) exitWeather();
    }

    private void openScreen(int t) {
        if (t == SCREEN_CLOCK) enterClock();
        else if (t == SCREEN_PHOTO) enterFullscreen();
        else if (t == SCREEN_WEATHER) enterWeather();
    }

    /** Foto siguiente (↑) o anterior (↓). */
    private void stepPhoto(boolean next) {
        handler.removeCallbacks(photoTick);
        showPhoto(!next);
        handler.postDelayed(photoTick, settings.photoIntervalMs());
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
        bigDate.setText(capitalize(date));

        Calendar cal = Calendar.getInstance();
        int h = cal.get(Calendar.HOUR_OF_DAY);
        int minute = cal.get(Calendar.MINUTE);
        // Animación de temporada en punto, y cuarto, y media y menos cuarto
        if (minute % 15 == 0) maybeStartSeason();
        // El tiempo va pasando por las ubicaciones
        int rot = settings.weatherRotateMinutes();
        if (rot > 0 && minute % rot == 0 && screen() != SCREEN_WEATHER) nextPlace();
        greetingView.setText(h >= 6 && h < 13 ? "Buenos días" : (h >= 13 && h < 21 ? "Buenas tardes" : "Buenas noches"));

        applyNightMode();
        renderWeather();
        if (clockFace != null && clockFull.getVisibility() == View.VISIBLE) clockFace.update(cal);
        updateStatus();
    }

    /** Ajusta el tamaño de la hora para que ocupe todo lo posible en su tarjeta. */
    private void fitClock() {
        int availW = clockCard.getWidth() - clockCard.getPaddingLeft() - clockCard.getPaddingRight();
        int availH = clockCard.getHeight() - clockCard.getPaddingTop() - clockCard.getPaddingBottom()
                - greetingView.getHeight() - dateView.getHeight();
        if (availW <= 0 || availH <= 0) return;
        float size = Math.min(availH / 1.25f, availW / 3.0f);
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
        // Barra de arriba: siempre la ubicación de la tablet
        WeatherRepository.Snapshot dev = weather.snapshot(now);
        if (dev.valid) {
            topTempView.setText(deg(dev.temp));
            topIconView.setIcon(Wmo.icon(dev.code), dev.isDay);
        } else {
            topTempView.setText("--°");
            topIconView.setIcon(WeatherIconView.CLOUDY, true);
        }
        if (weatherFull.getVisibility() == View.VISIBLE) renderWeatherList();

        // Tarjeta y reloj grande: la ubicación que toca ahora
        List<WeatherRepository.Place> places = weather.places();
        if (placeIndex >= places.size()) placeIndex = 0;
        WeatherRepository.Snapshot s = weather.snapshot(places.get(placeIndex), now);
        String city = s.city != null ? s.city : "Buscando ubicación…";
        cityView.setText(city);

        if (!s.valid) {
            boolean online = WeatherRepository.isOnline(this);
            tempView.setText("--°");
            descView.setText(online ? "Cargando…" : "Sin datos");
            maxMinView.setText(online ? "" : "Se actualizará con wifi");
            weatherIconView.setIcon(WeatherIconView.CLOUDY, true);
            updatedView.setText(dots(places.size()));
            weatherChart.setPoints(null);
            setCardGradient(WeatherIconView.CLOUDY, true);
            renderClockWeather(dev);
            return;
        }

        String temp = deg(s.temp);
        String desc = Wmo.description(s.code, s.isDay);
        String maxMin = Double.isNaN(s.max) ? "" : "Máx. " + deg(s.max) + " · Mín. " + deg(s.min);
        int icon = Wmo.icon(s.code);
        tempView.setText(temp);
        descView.setText(desc);
        maxMinView.setText(maxMin);
        weatherIconView.setIcon(icon, s.isDay);
        setCardGradient(icon, s.isDay);

        if (now - s.fetchedAt > 60 * 60_000L) {
            boolean sameDay = new SimpleDateFormat("yyyyMMdd", ES).format(new Date(now))
                    .equals(new SimpleDateFormat("yyyyMMdd", ES).format(new Date(s.fetchedAt)));
            String when = new SimpleDateFormat(sameDay ? "HH:mm" : "d MMM HH:mm", ES).format(new Date(s.fetchedAt));
            updatedView.setText("Actualizado " + when);
        } else {
            updatedView.setText(dots(places.size()));
        }

        // Gráfica: ahora + las próximas horas
        List<WeatherChartView.Point> pts = new ArrayList<>();
        pts.add(new WeatherChartView.Point("Ahora", s.temp, icon, s.isDay, s.rainNow));
        for (WeatherRepository.Hour h : s.hours) {
            pts.add(new WeatherChartView.Point(WeatherChartView.hourLabel(h.time), h.temp, Wmo.icon(h.code), h.isDay, h.rain));
        }
        weatherChart.setPoints(pts);

        renderClockWeather(dev);
    }

    /** Reloj a pantalla completa: siempre el tiempo de donde está la tablet. */
    private void renderClockWeather(WeatherRepository.Snapshot d) {
        String city = d.city != null ? d.city : "Mi ubicación";
        clockInfo = d.valid ? city + " " + deg(d.temp) + "C" : "";
        if (clockFace != null) clockFace.setInfo(clockInfo);
        bigHourly.removeAllViews();
        if (!d.valid) {
            bigNowIcon.setIcon(WeatherIconView.CLOUDY, true);
            bigNow.setText(city + "  ·  " + (WeatherRepository.isOnline(this) ? "cargando el tiempo…" : "sin datos del tiempo"));
            return;
        }
        String maxMin = Double.isNaN(d.max) ? "" : "Máx. " + deg(d.max) + " · Mín. " + deg(d.min);
        bigNowIcon.setIcon(Wmo.icon(d.code), d.isDay);
        bigNow.setText(city + "  ·  " + deg(d.temp) + " " + Wmo.description(d.code, d.isDay)
                + (maxMin.isEmpty() ? "" : "  ·  " + maxMin));
        List<WeatherChartView.Point> pts = chartPoints(d);
        for (int i = 0; i < pts.size(); i += 2) {
            WeatherChartView.Point p = pts.get(i);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(70), LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.leftMargin = dp(10);
            clp.rightMargin = dp(10);

            TextView t = text(p.label, 15, 0x73FFFFFF);
            col.addView(t);
            WeatherIconView iv = new WeatherIconView(this);
            iv.setIcon(p.icon, p.day);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(36), dp(36));
            ilp.topMargin = dp(8);
            ilp.bottomMargin = dp(8);
            col.addView(iv, ilp);
            col.addView(text(deg(p.temp), 16, 0x59FFFFFF));
            bigHourly.addView(col, clp);
        }
    }

    /** Color de la tarjeta del tiempo según el cielo y si es de día o de noche. */
    private void setCardGradient(int icon, boolean day) {
        int key = icon * 2 + (day ? 1 : 0);
        if (key == cardGradientKey) return;
        cardGradientKey = key;
        int top, bottom;
        if (icon == WeatherIconView.RAIN || icon == WeatherIconView.STORM) {
            top = day ? 0xFF5B6B7E : 0xFF323C4A; bottom = day ? 0xFF2F3A48 : 0xFF161C25;
        } else if (icon == WeatherIconView.CLOUDY || icon == WeatherIconView.FOG) {
            top = day ? 0xFF7487A0 : 0xFF3A4556; bottom = day ? 0xFF46566B : 0xFF1C232E;
        } else if (icon == WeatherIconView.SNOW) {
            top = day ? 0xFF8EA6C2 : 0xFF46566E; bottom = day ? 0xFF5A7394 : 0xFF222C3B;
        } else { // despejado o poco nuboso
            top = day ? 0xFF3A8DEB : 0xFF24365C; bottom = day ? 0xFF16469A : 0xFF0D1730;
        }
        weatherCard.setBackground(gradient(top, bottom));
    }

    private GradientDrawable gradient(int top, int bottom) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{top, bottom});
        g.setCornerRadius(dp(26));
        return g;
    }

    /** El mismo color que la tarjeta del inicio, para cualquier ubicación. */
    private GradientDrawable gradientFor(int icon, boolean day) {
        int top, bottom;
        if (icon == WeatherIconView.RAIN || icon == WeatherIconView.STORM) {
            top = day ? 0xFF5B6B7E : 0xFF323C4A; bottom = day ? 0xFF2F3A48 : 0xFF161C25;
        } else if (icon == WeatherIconView.CLOUDY || icon == WeatherIconView.FOG) {
            top = day ? 0xFF7487A0 : 0xFF3A4556; bottom = day ? 0xFF46566B : 0xFF1C232E;
        } else if (icon == WeatherIconView.SNOW) {
            top = day ? 0xFF8EA6C2 : 0xFF46566E; bottom = day ? 0xFF5A7394 : 0xFF222C3B;
        } else {
            top = day ? 0xFF3A8DEB : 0xFF24365C; bottom = day ? 0xFF16469A : 0xFF0D1730;
        }
        return gradient(top, bottom);
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        Fonts.set(t, Fonts.REGULAR);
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
        showPhoto(false);
    }

    private void showPhoto(final boolean previous) {
        // Se decodifica al tamaño de la pantalla entera para que sirva también en pantalla completa
        View root = findViewById(android.R.id.content);
        final int w = Math.max(root.getWidth(), photoCard.getWidth());
        final int h = Math.max(root.getHeight(), photoCard.getHeight());
        final boolean dual = fullscreen && settings.dualPortrait() && w > h;
        final int token = ++photoToken;
        photoExecutor.execute(() -> {
            PhotoRepository.Photo p = null;
            try {
                p = previous ? photos.loadPrevious(w, h, dual) : photos.loadNext(w, h, dual);
            } catch (Throwable ignored) {
            }
            final PhotoRepository.Photo photo = p;
            handler.post(() -> {
                if (token != photoToken || isFinishing()) return;
                if (photo == null && previous) return; // no hay fotos anteriores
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
        seasonView.stop(); // la animación no sale sobre la foto a pantalla completa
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

    // ───────────────────────── Varias ubicaciones ─────────────────────────

    /** Puntitos que indican qué ubicación se está viendo: ● ○ ○ ○ */
    private String dots(int n) {
        if (n <= 1) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) b.append(i == placeIndex ? "●" : "○").append(i < n - 1 ? " " : "");
        return b.toString();
    }

    /** Pasa a la siguiente ubicación que tenga datos del tiempo. */
    private void nextPlace() {
        List<WeatherRepository.Place> places = weather.places();
        if (places.size() <= 1) return;
        long now = System.currentTimeMillis();
        int next = placeIndex;
        for (int i = 0; i < places.size(); i++) {
            next = (next + 1) % places.size();
            if (weather.snapshot(places.get(next), now).valid) break;
        }
        if (next == placeIndex) return;
        placeIndex = next;
        weatherCard.animate().cancel();
        weatherCard.animate().alpha(0f).setDuration(350).withEndAction(() -> {
            renderWeather();
            weatherCard.animate().alpha(1f).setDuration(450).start();
        }).start();
    }

    private void enterWeather() {
        if (weatherFull.getVisibility() == View.VISIBLE) return;
        renderWeatherList();
        weatherFull.setAlpha(0f);
        weatherFull.setVisibility(View.VISIBLE);
        weatherFull.animate().cancel();
        weatherFull.animate().alpha(1f).setDuration(350).start();
        updateWeather(); // por si hay ubicaciones nuevas sin datos
    }

    private void exitWeather() {
        weatherFull.animate().cancel();
        weatherFull.animate().alpha(0f).setDuration(300).withEndAction(() -> weatherFull.setVisibility(View.GONE)).start();
    }

    /** Una tarjeta por ubicación: datos de ahora a la izquierda y gráfica de 12 horas a la derecha. */
    private void renderWeatherList() {
        weatherList.removeAllViews();
        long now = System.currentTimeMillis();
        List<WeatherRepository.Place> places = weather.places();
        for (int i = 0; i < places.size(); i++) {
            final int index = i;
            WeatherRepository.Place place = places.get(i);
            WeatherRepository.Snapshot s = weather.snapshot(place, now);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setPadding(dp(18), dp(14), dp(14), dp(8));
            int icon = s.valid ? Wmo.icon(s.code) : WeatherIconView.CLOUDY;
            card.setBackground(gradientFor(icon, !s.valid || s.isDay));

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            String name = s.city != null ? s.city : place.name;
            TextView nameView = text((place.device ? "➤ " : "") + name, 18, 0xFFFFFFFF);
            Fonts.set(nameView, Fonts.MEDIUM);
            info.addView(nameView);
            TextView tempBig = text(s.valid ? deg(s.temp) : "--°", 44, 0xFFFFFFFF);
            Fonts.set(tempBig, Fonts.LIGHT);
            tempBig.setIncludeFontPadding(false);
            info.addView(tempBig);
            info.addView(text(s.valid ? Wmo.description(s.code, s.isDay)
                    : (WeatherRepository.isOnline(this) ? "Cargando…" : "Sin datos"), 15, 0xFFFFFFFF));
            if (s.valid && !Double.isNaN(s.max)) info.addView(text("Máx. " + deg(s.max) + " · Mín. " + deg(s.min), 13, 0xE6FFFFFF));
            card.addView(info, new LinearLayout.LayoutParams(dp(210), LinearLayout.LayoutParams.WRAP_CONTENT));

            WeatherChartView chart = new WeatherChartView(this);
            chart.setPoints(s.valid ? chartPoints(s) : null);
            card.addView(chart, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

            card.setOnClickListener(v -> {
                placeIndex = index;
                renderWeather();
                exitWeather();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(176));
            lp.bottomMargin = dp(12);
            weatherList.addView(card, lp);
        }
    }

    private List<WeatherChartView.Point> chartPoints(WeatherRepository.Snapshot s) {
        List<WeatherChartView.Point> pts = new ArrayList<>();
        pts.add(new WeatherChartView.Point("Ahora", s.temp, Wmo.icon(s.code), s.isDay, s.rainNow));
        for (WeatherRepository.Hour h : s.hours) {
            pts.add(new WeatherChartView.Point(WeatherChartView.hourLabel(h.time), h.temp, Wmo.icon(h.code), h.isDay, h.rain));
        }
        return pts;
    }

    // ───────────────────────── Reloj a pantalla completa ─────────────────────────

    private void enterClock() {
        if (clockFull.getVisibility() == View.VISIBLE) return;
        renderWeather();
        showClockStyle(settings.get(FrameSettings.CLOCK_STYLE), false);
        clockFull.setAlpha(0f);
        clockFull.setVisibility(View.VISIBLE);
        clockFull.animate().cancel();
        clockFull.animate().alpha(1f).setDuration(350).start();
    }

    private void exitClock() {
        if (clockFace != null) clockFace.onHide();
        clockFull.animate().cancel();
        clockFull.animate().alpha(0f).setDuration(300).withEndAction(() -> clockFull.setVisibility(View.GONE)).start();
        handler.removeCallbacks(photoTick);
        handler.post(photoTick);
    }

    /** Pasa al modelo de reloj siguiente (+1) o anterior (-1). */
    private void changeClockStyle(int delta) {
        int style = (settings.get(FrameSettings.CLOCK_STYLE) + delta + ClockFaces.COUNT) % ClockFaces.COUNT;
        settings.set(FrameSettings.CLOCK_STYLE, style);
        showClockStyle(style, true);
    }

    private void showClockStyle(int style, boolean animate) {
        if (clockFace != null) clockFace.onHide();
        clockFaceHost.removeAllViews();
        clockFace = ClockFaces.create(this, style);
        if (clockFace == null) { // Clásico
            clockFaceHost.setVisibility(View.GONE);
            clockFullContent.setVisibility(View.VISIBLE);
        } else {
            clockFaceHost.addView(clockFace.view(), new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            clockFace.setInfo(clockInfo);
            clockFace.update(Calendar.getInstance());
            clockFullContent.setVisibility(View.GONE);
            clockFaceHost.setVisibility(View.VISIBLE);
            clockFace.onShow();
        }
        if (animate) {
            View v = clockFace == null ? clockFullContent : clockFaceHost;
            v.setAlpha(0f);
            v.animate().alpha(1f).setDuration(400).start();
        }
        // Nombre del modelo y puntitos abajo, que se desvanecen
        StringBuilder dots = new StringBuilder();
        for (int i = 0; i < ClockFaces.COUNT; i++) dots.append(i == style ? "●" : "○").append(i < ClockFaces.COUNT - 1 ? " " : "");
        clockFaceLabel.setText(ClockFaces.NAMES[style] + "\n" + dots);
        clockFaceLabel.animate().cancel();
        clockFaceLabel.setAlpha(1f);
        clockFaceLabel.animate().alpha(0f).setStartDelay(2500).setDuration(800).start();
    }

    /** La hora grande ocupa todo lo que permite la pantalla. */
    private void fitBigClock() {
        int w = clockFull.getWidth(), h = clockFull.getHeight();
        if (w <= 0 || h <= 0) return;
        float size = Math.min(h * 0.34f, w / 3.4f);
        if (Math.abs(bigClock.getTextSize() - size) > 2f) bigClock.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
    }

    // ───────────────────────── Animación de temporada ─────────────────────────

    private void maybeStartSeason() {
        if (!settings.seasonFx() || fullscreen || seasonView.isRunning()) return;
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        boolean night = settings.nightMode() != FrameSettings.NIGHT_OFF && settings.isNightHour(hour)
                && System.currentTimeMillis() >= nightWakeUntil;
        if (night) return; // de noche no
        seasonView.start();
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
