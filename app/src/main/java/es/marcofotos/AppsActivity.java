package es.marcofotos;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Lista de aplicaciones instaladas, para poder salir del marco cuando haga falta. */
public class AppsActivity extends Activity {

    static class AppEntry {
        String label;
        Drawable icon;
        ComponentName component;
    }

    private GridView grid;
    private Swipe swipe;

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        if (swipe == null) swipe = new Swipe(getResources().getDisplayMetrics());
        if (swipe.onTouch(e) == Swipe.RIGHT) { // → atrás
            android.view.MotionEvent c = Swipe.cancelOf(e);
            super.dispatchTouchEvent(c);
            c.recycle();
            finish();
            overridePendingTransition(android.R.anim.slide_in_left, android.R.anim.slide_out_right);
            return true;
        }
        return super.dispatchTouchEvent(e);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_apps);
        Fonts.apply(findViewById(android.R.id.content));
        grid = (GridView) findViewById(R.id.grid);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnSystemSettings).setOnClickListener(v -> open(new Intent(Settings.ACTION_SETTINGS)));
        findViewById(R.id.btnLauncher).setOnClickListener(v -> {
            // Pantalla del sistema para elegir otra app de inicio
            if (!open(new Intent(Settings.ACTION_HOME_SETTINGS))) open(new Intent(Settings.ACTION_SETTINGS));
        });

        grid.setOnItemClickListener((parent, view, position, id) -> {
            AppEntry a = (AppEntry) parent.getItemAtPosition(position);
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            i.setComponent(a.component);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            open(i);
        });

        new Thread(() -> {
            final List<AppEntry> apps = loadApps();
            runOnUiThread(() -> grid.setAdapter(new AppsAdapter(apps)));
        }).start();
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

    private boolean open(Intent i) {
        try {
            startActivity(i);
            return true;
        } catch (Exception e) {
            Toast.makeText(this, "No se puede abrir", Toast.LENGTH_SHORT).show();
            return false;
        }
    }

    private List<AppEntry> loadApps() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<AppEntry> apps = new ArrayList<>();
        for (ResolveInfo ri : pm.queryIntentActivities(main, 0)) {
            if (getPackageName().equals(ri.activityInfo.packageName)) continue;
            AppEntry e = new AppEntry();
            e.label = String.valueOf(ri.loadLabel(pm));
            e.icon = ri.loadIcon(pm);
            e.component = new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name);
            apps.add(e);
        }
        final Collator collator = Collator.getInstance();
        Collections.sort(apps, (a, b) -> collator.compare(a.label, b.label));
        return apps;
    }

    private class AppsAdapter extends BaseAdapter {
        private final List<AppEntry> apps;

        AppsAdapter(List<AppEntry> apps) {
            this.apps = apps;
        }

        @Override public int getCount() { return apps.size(); }
        @Override public Object getItem(int position) { return apps.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(AppsActivity.this).inflate(R.layout.item_app, parent, false);
            AppEntry a = apps.get(position);
            ((ImageView) v.findViewById(R.id.icon)).setImageDrawable(a.icon);
            TextView label = (TextView) v.findViewById(R.id.label);
            label.setText(a.label);
            Fonts.set(label, Fonts.REGULAR);
            return v;
        }
    }
}
