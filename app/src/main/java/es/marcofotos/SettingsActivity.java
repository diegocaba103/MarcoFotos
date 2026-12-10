package es.marcofotos;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

/** Ajustes del marco, pensados para tocar con el dedo: cada fila cambia de valor al pulsarla. */
public class SettingsActivity extends Activity {

    private FrameSettings settings;
    private WeatherRepository weather;
    private LinearLayout placesBox;
    private Swipe swipe;
    private LinearLayout list;
    private TextView addressView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new FrameSettings(this);
        weather = new WeatherRepository(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundResource(R.drawable.bg_screen);
        scroll.setFillViewport(true);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setGravity(Gravity.CENTER_HORIZONTAL);
        outer.setPadding(dp(20), dp(20), dp(20), dp(40));
        scroll.addView(outer);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        outer.addView(list, new LinearLayout.LayoutParams(Math.min(dp(720), getResources().getDisplayMetrics().widthPixels - dp(40)),
                LinearLayout.LayoutParams.WRAP_CONTENT));

        // Cabecera
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.ic_back);
        back.setBackgroundResource(R.drawable.bg_circle_button);
        back.setPadding(dp(12), dp(12), dp(12), dp(12));
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView title = text("Ajustes del marco", 26, 0xFFFFFFFF, true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(16);
        header.addView(title, tlp);
        list.addView(header);

        section("Fotos");
        choice("Tiempo por foto", FrameSettings.PHOTO_SECONDS,
                new int[]{10, 20, 30, 60, 120, 300},
                new String[]{"10 segundos", "20 segundos", "30 segundos", "1 minuto", "2 minutos", "5 minutos"});
        choice("Transición entre fotos", FrameSettings.TRANSITION,
                new int[]{FrameSettings.TR_FADE, FrameSettings.TR_SLIDE, FrameSettings.TR_ZOOM, FrameSettings.TR_RANDOM},
                new String[]{"Fundido", "Deslizar", "Zoom", "Al azar"});
        choice("Zoom lento sobre la foto", FrameSettings.KEN_BURNS, new int[]{1, 0}, new String[]{"Sí", "No"});

        choice("Animación de temporada", FrameSettings.SEASON_FX, new int[]{1, 0}, new String[]{"Sí", "No"});
        note("Sale en punto, y cuarto, y media y menos cuarto: nieve en invierno y Navidad, pétalos en primavera, "
                + "rayos de sol en verano y hojas en otoño.");
        action("Ver la animación ahora", () -> {
            settings.set(FrameSettings.SEASON_DEMO, 1);
            finish();
        });

        section("Reloj");
        int[] styles = new int[ClockFaces.COUNT];
        for (int i = 0; i < styles.length; i++) styles[i] = i;
        choice("Modelo de reloj", FrameSettings.CLOCK_STYLE, styles, ClockFaces.NAMES);
        note("En el reloj a pantalla completa también se cambia deslizando arriba o abajo, o tocando la pantalla.");

        section("El tiempo");
        choice("Cambiar de ubicación cada", FrameSettings.WEATHER_ROTATE, new int[]{5, 15, 0},
                new String[]{"5 minutos", "15 minutos", "No cambiar"});
        note("Toca una ubicación para quitarla. La primera siempre es la de la tablet.");
        placesBox = new LinearLayout(this);
        placesBox.setOrientation(LinearLayout.VERTICAL);
        list.addView(placesBox);
        refreshPlaces();
        action("+  Añadir ubicación", this::askNewPlace);

        section("Pantalla completa (al tocar la foto)");
        choice("Ajuste de la foto", FrameSettings.FULL_CROP, new int[]{0, 1},
                new String[]{"Foto entera", "Llenar pantalla"});
        choice("Dos fotos verticales juntas", FrameSettings.DUAL, new int[]{1, 0}, new String[]{"Sí", "No"});

        section("Noche");
        choice("Modo noche", FrameSettings.NIGHT_MODE,
                new int[]{FrameSettings.NIGHT_DIM, FrameSettings.NIGHT_BLACK, FrameSettings.NIGHT_OFF},
                new String[]{"Bajar el brillo", "Pantalla negra", "Desactivado"});
        int[] startHours = {19, 20, 21, 22, 23, 0, 1, 2};
        choice("Empieza a las", FrameSettings.NIGHT_START, startHours, hourLabels(startHours));
        int[] endHours = {5, 6, 7, 8, 9, 10};
        choice("Termina a las", FrameSettings.NIGHT_END, endHours, hourLabels(endHours));
        note("Con la pantalla negra, toca la pantalla para ver el marco 2 minutos.");

        section("Subir fotos por wifi");
        choice("Recibir fotos por wifi", FrameSettings.WIFI_UPLOAD, new int[]{1, 0}, new String[]{"Sí", "No"});
        addressView = note("");
        updateAddress();

        section("Gestos");
        note("←  Deslizar hacia la izquierda: pantalla siguiente (Inicio → Reloj → Foto → Tiempo)\n"
                + "→  Deslizar hacia la derecha: pantalla anterior (en Ajustes y Apps, salir)\n"
                + "↑  Deslizar hacia arriba: foto siguiente (en el reloj: otro modelo de reloj)\n"
                + "↓  Deslizar hacia abajo: foto anterior (en el reloj: modelo anterior)");

        section("Sistema");
        button("Ajustes de Android", new Intent(android.provider.Settings.ACTION_SETTINGS));
        button("Cambiar de launcher", new Intent(android.provider.Settings.ACTION_HOME_SETTINGS));

        Fonts.apply(scroll);
        setContentView(scroll);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }
    }

    private void updateAddress() {
        if (!settings.wifiUpload()) {
            addressView.setText("Desactivado.");
            return;
        }
        String a = UploadServer.address();
        addressView.setText(a == null
                ? "Conecta la tablet al wifi para poder enviarle fotos."
                : "Desde el móvil o el ordenador, conectado al mismo wifi, abre en el navegador:\n" + a);
    }

    // ───────────────────────── Piezas de la pantalla ─────────────────────────

    // ───────────────────────── Ubicaciones del tiempo ─────────────────────────

    private void refreshPlaces() {
        placesBox.removeAllViews();
        for (final WeatherRepository.Place p : weather.places()) {
            LinearLayout row = row();
            TextView name = text(p.name, 18, 0xFFFFFFFF, false);
            row.addView(name, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(text(p.device ? "Ubicación de la tablet" : "Quitar", 15, p.device ? 0x99FFFFFF : 0xFFFF8A80, false));
            if (!p.device) {
                row.setOnClickListener(v -> new AlertDialog.Builder(this)
                        .setTitle("¿Quitar " + p.name + "?")
                        .setPositiveButton("Quitar", (d, w) -> {
                            weather.removePlace(p.key);
                            refreshPlaces();
                        })
                        .setNegativeButton("Cancelar", null)
                        .show());
            }
            Fonts.apply(row);
            placesBox.addView(row, rowParams());
        }
    }

    private void askNewPlace() {
        final EditText input = new EditText(this);
        input.setHint("Pueblo o ciudad");
        input.setSingleLine(true);
        new AlertDialog.Builder(this)
                .setTitle("Añadir ubicación")
                .setView(input)
                .setPositiveButton("Buscar", (d, w) -> searchPlace(input.getText().toString()))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void searchPlace(final String query) {
        if (query.trim().isEmpty()) return;
        Toast.makeText(this, "Buscando…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            final List<WeatherRepository.Place> found = WeatherRepository.search(query);
            runOnUiThread(() -> {
                if (isFinishing()) return;
                if (found.isEmpty()) {
                    Toast.makeText(this, WeatherRepository.isOnline(this)
                            ? "No se ha encontrado \"" + query + "\"" : "Hace falta conexión a internet", Toast.LENGTH_LONG).show();
                    return;
                }
                String[] labels = new String[found.size()];
                for (int i = 0; i < labels.length; i++) labels[i] = found.get(i).label;
                new AlertDialog.Builder(this)
                        .setTitle("Elige la ubicación")
                        .setItems(labels, (d, which) -> {
                            weather.addPlace(found.get(which));
                            refreshPlaces();
                        })
                        .setNegativeButton("Cancelar", null)
                        .show();
            });
        }).start();
    }

    private void action(String label, final Runnable r) {
        LinearLayout row = row();
        row.addView(text(label, 18, 0xFF7FC0FF, true));
        row.setOnClickListener(v -> r.run());
        list.addView(row, rowParams());
    }

    // ───────────────────────── Gestos ─────────────────────────

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        if (swipe == null) swipe = new Swipe(getResources().getDisplayMetrics());
        if (swipe.onTouch(e) == Swipe.RIGHT) { // → atrás
            MotionEvent c = Swipe.cancelOf(e);
            super.dispatchTouchEvent(c);
            c.recycle();
            finish();
            overridePendingTransition(android.R.anim.slide_in_left, android.R.anim.slide_out_right);
            return true;
        }
        return super.dispatchTouchEvent(e);
    }

    private void section(String name) {
        TextView t = text(name.toUpperCase(new Locale("es", "ES")), 14, 0x99FFFFFF, true);
        t.setPadding(dp(8), dp(28), 0, dp(8));
        list.addView(t);
    }

    private TextView note(String s) {
        TextView t = text(s, 15, 0xB3FFFFFF, false);
        t.setPadding(dp(8), dp(6), dp(8), dp(4));
        list.addView(t);
        return t;
    }

    private void choice(String label, final String key, final int[] values, final String[] labels) {
        LinearLayout row = row();
        TextView name = text(label, 18, 0xFFFFFFFF, false);
        row.addView(name, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        final TextView value = text("", 18, 0xFF7FC0FF, true);
        row.addView(value);

        int current = indexOf(values, settings.get(key));
        if (current < 0) current = Math.max(0, indexOf(values, FrameSettings.def(key)));
        value.setText(labels[current]);
        final int[] idx = {current};

        row.setOnClickListener(v -> {
            idx[0] = (idx[0] + 1) % values.length;
            settings.set(key, values[idx[0]]);
            value.setText(labels[idx[0]]);
            if (FrameSettings.WIFI_UPLOAD.equals(key)) updateAddress();
        });
        list.addView(row, rowParams());
    }

    private void button(String label, final Intent intent) {
        LinearLayout row = row();
        row.addView(text(label, 18, 0xFFFFFFFF, false));
        row.setOnClickListener(v -> {
            try {
                startActivity(intent);
            } catch (Exception e) {
                try {
                    startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));
                } catch (Exception e2) {
                    Toast.makeText(this, "No se puede abrir", Toast.LENGTH_SHORT).show();
                }
            }
        });
        list.addView(row, rowParams());
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_row);
        row.setPadding(dp(20), dp(18), dp(20), dp(18));
        row.setClickable(true);
        return row;
    }

    private LinearLayout.LayoutParams rowParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        return lp;
    }

    private TextView text(String s, int sp, int color, boolean medium) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (medium) t.setTag("medium");
        return t;
    }

    private static String[] hourLabels(int[] hours) {
        String[] out = new String[hours.length];
        for (int i = 0; i < hours.length; i++) out[i] = String.format(Locale.US, "%02d:00", hours[i]);
        return out;
    }

    private static int indexOf(int[] values, int v) {
        for (int i = 0; i < values.length; i++) if (values[i] == v) return i;
        return -1;
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
