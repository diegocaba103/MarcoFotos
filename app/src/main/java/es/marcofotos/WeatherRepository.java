package es.marcofotos;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Bundle;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * El tiempo: ubicación del dispositivo → Open-Meteo (gratis, sin clave).
 * Todo se guarda en caché, así que sin wifi se sigue mostrando la última
 * previsión descargada (hasta 3 días), avanzando hora a hora.
 */
public class WeatherRepository {

    public static class Hour {
        public final Date time;
        public final double temp;
        public final int code;
        public final boolean isDay;
        /** Probabilidad de lluvia en %, o -1 si no se sabe. */
        public final int rain;

        Hour(Date time, double temp, int code, boolean isDay, int rain) {
            this.time = time;
            this.temp = temp;
            this.code = code;
            this.isDay = isDay;
            this.rain = rain;
        }
    }

    public static class Snapshot {
        public String city;
        public boolean valid;
        public double temp = Double.NaN;
        public int code = 3;
        public boolean isDay = true;
        public int rainNow = -1;
        public double max = Double.NaN, min = Double.NaN;
        public final List<Hour> hours = new ArrayList<>();
        public long fetchedAt;
    }

    private static final Locale ES = new Locale("es", "ES");
    private static final long HOUR = 3_600_000L;

    private final Context ctx;
    private final SharedPreferences prefs;
    private String cachedRaw;
    private JSONObject cachedJson;

    public WeatherRepository(Context context) {
        ctx = context.getApplicationContext();
        prefs = ctx.getSharedPreferences("weather", Context.MODE_PRIVATE);
    }

    public boolean isStale(long maxAgeMs) {
        return System.currentTimeMillis() - prefs.getLong("fetchedAt", 0) > maxAgeMs;
    }

    // ───────────────────────── Actualización (segundo plano) ─────────────────────────

    /** Descarga el tiempo para la ubicación actual. Bloqueante: llamar fuera del hilo principal. */
    public void update() {
        if (!isOnline(ctx)) return;

        double[] ll = null;
        String city = null;

        Location loc = deviceLocation();
        if (loc != null) {
            ll = new double[]{loc.getLatitude(), loc.getLongitude()};
        } else {
            // Sin GPS/ubicación de red: ubicación aproximada por la IP de la conexión
            String ip = httpGet("http://ip-api.com/json/?lang=es&fields=status,lat,lon,city");
            if (ip != null) {
                try {
                    JSONObject o = new JSONObject(ip);
                    if ("success".equals(o.optString("status"))) {
                        ll = new double[]{o.getDouble("lat"), o.getDouble("lon")};
                        city = emptyToNull(o.optString("city"));
                    }
                } catch (Exception ignored) {
                }
            }
        }
        if (ll == null && prefs.contains("lat")) {
            ll = savedLatLon();
            city = prefs.getString("city", null);
        }
        if (ll == null) return;

        if (city == null) {
            String prevCity = prefs.getString("city", null);
            double[] prev = savedLatLon();
            if (prevCity != null && prev != null && distanceKm(prev, ll) < 3) city = prevCity;
            else city = reverseGeocode(ll[0], ll[1]);
        }
        if (city == null) city = "Mi ubicación";

        String query = "api.open-meteo.com/v1/forecast"
                + "?latitude=" + String.format(Locale.US, "%.3f", ll[0])
                + "&longitude=" + String.format(Locale.US, "%.3f", ll[1])
                + "&current=temperature_2m,weather_code,is_day"
                + "&hourly=temperature_2m,weather_code,precipitation_probability"
                + "&daily=temperature_2m_max,temperature_2m_min,sunrise,sunset"
                + "&timezone=auto&forecast_days=3";

        // Android 5/6 no confía en algunos certificados modernos: si HTTPS falla, se usa HTTP.
        String json = httpGet("https://" + query);
        if (json == null) json = httpGet("http://" + query);
        if (json == null) return;

        try {
            if (!new JSONObject(json).has("hourly")) return;
        } catch (Exception e) {
            return;
        }

        prefs.edit()
                .putString("json", json)
                .putLong("fetchedAt", System.currentTimeMillis())
                .putLong("lat", Double.doubleToRawLongBits(ll[0]))
                .putLong("lon", Double.doubleToRawLongBits(ll[1]))
                .putString("city", city)
                .apply();
    }

    private double[] savedLatLon() {
        if (!prefs.contains("lat")) return null;
        return new double[]{
                Double.longBitsToDouble(prefs.getLong("lat", 0)),
                Double.longBitsToDouble(prefs.getLong("lon", 0))};
    }

    private static double distanceKm(double[] a, double[] b) {
        float[] r = new float[1];
        Location.distanceBetween(a[0], a[1], b[0], b[1], r);
        return r[0] / 1000.0;
    }

    private Location deviceLocation() {
        boolean coarse = ctx.checkCallingOrSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean fine = ctx.checkCallingOrSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        if (!coarse && !fine) return null;

        LocationManager lm = (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) return null;

        Location best = null;
        try {
            for (String p : lm.getProviders(true)) {
                Location l = lm.getLastKnownLocation(p);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            }
        } catch (SecurityException ignored) {
        }
        if (best != null && System.currentTimeMillis() - best.getTime() < 3 * HOUR) return best;

        Location fresh = requestFreshLocation(lm, fine);
        return fresh != null ? fresh : best;
    }

    private Location requestFreshLocation(LocationManager lm, boolean fine) {
        String provider = null;
        try {
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) provider = LocationManager.NETWORK_PROVIDER;
            else if (fine && lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) provider = LocationManager.GPS_PROVIDER;
        } catch (Exception ignored) {
        }
        if (provider == null) return null;

        final Location[] result = new Location[1];
        final CountDownLatch latch = new CountDownLatch(1);
        LocationListener listener = new LocationListener() {
            @Override public void onLocationChanged(Location l) { result[0] = l; latch.countDown(); }
            @Override public void onStatusChanged(String p, int s, Bundle b) {}
            @Override public void onProviderEnabled(String p) {}
            @Override public void onProviderDisabled(String p) {}
        };
        try {
            lm.requestSingleUpdate(provider, listener, Looper.getMainLooper());
            latch.await(20, TimeUnit.SECONDS);
        } catch (SecurityException | IllegalArgumentException | InterruptedException ignored) {
        } finally {
            try {
                lm.removeUpdates(listener);
            } catch (SecurityException ignored) {
            }
        }
        return result[0];
    }

    private String reverseGeocode(double lat, double lon) {
        try {
            if (Geocoder.isPresent()) {
                List<Address> list = new Geocoder(ctx, ES).getFromLocation(lat, lon, 1);
                if (list != null && !list.isEmpty()) {
                    Address a = list.get(0);
                    String c = firstNonEmpty(a.getLocality(), a.getSubAdminArea(), a.getAdminArea());
                    if (c != null) return c;
                }
            }
        } catch (Exception ignored) {
        }
        String json = httpGet("https://api.bigdatacloud.net/data/reverse-geocode-client?latitude="
                + String.format(Locale.US, "%.4f", lat) + "&longitude=" + String.format(Locale.US, "%.4f", lon)
                + "&localityLanguage=es");
        if (json != null) {
            try {
                JSONObject o = new JSONObject(json);
                return firstNonEmpty(o.optString("city"), o.optString("locality"), o.optString("principalSubdivision"));
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    // ───────────────────────── Lectura de la caché ─────────────────────────

    /** Lo que hay que pintar ahora mismo, calculado desde la caché (no necesita red). */
    public Snapshot snapshot(long now) {
        Snapshot s = new Snapshot();
        s.city = prefs.getString("city", null);
        s.fetchedAt = prefs.getLong("fetchedAt", 0);
        String raw = prefs.getString("json", null);
        if (raw == null) return s;

        try {
            if (!raw.equals(cachedRaw)) {
                cachedJson = new JSONObject(raw);
                cachedRaw = raw;
            }
            JSONObject o = cachedJson;
            SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US);
            SimpleDateFormat dayFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

            JSONObject hourly = o.getJSONObject("hourly");
            JSONArray times = hourly.getJSONArray("time");
            JSONArray temps = hourly.getJSONArray("temperature_2m");
            JSONArray codes = hourly.getJSONArray("weather_code");
            JSONArray rains = hourly.optJSONArray("precipitation_probability");
            JSONObject daily = o.optJSONObject("daily");

            int current = -1;
            long currentTime = 0;
            for (int i = 0; i < times.length(); i++) {
                long t = iso.parse(times.getString(i)).getTime();
                if (t <= now) {
                    current = i;
                    currentTime = t;
                } else break;
            }
            if (current < 0 || now - currentTime > 2 * HOUR) return s; // caché demasiado antigua

            s.valid = true;
            s.rainNow = rains != null ? rains.optInt(current, -1) : -1;
            JSONObject cur = o.optJSONObject("current");
            if (cur != null && now - s.fetchedAt < 45 * 60_000L) {
                s.temp = cur.optDouble("temperature_2m", temps.optDouble(current, Double.NaN));
                s.code = cur.optInt("weather_code", codes.optInt(current, 3));
                s.isDay = cur.optInt("is_day", 1) == 1;
            } else {
                s.temp = temps.optDouble(current, Double.NaN);
                s.code = codes.optInt(current, 3);
                s.isDay = isDay(daily, new Date(currentTime + 30 * 60_000L), iso, dayFmt);
            }

            if (daily != null) {
                String today = dayFmt.format(new Date(now));
                JSONArray dt = daily.getJSONArray("time");
                for (int i = 0; i < dt.length(); i++) {
                    if (today.equals(dt.getString(i))) {
                        s.max = daily.getJSONArray("temperature_2m_max").optDouble(i, Double.NaN);
                        s.min = daily.getJSONArray("temperature_2m_min").optDouble(i, Double.NaN);
                        break;
                    }
                }
            }

            for (int i = current + 1; i < times.length() && s.hours.size() < Config.HOURLY_COUNT; i++) {
                Date t = iso.parse(times.getString(i));
                s.hours.add(new Hour(t, temps.optDouble(i, Double.NaN), codes.optInt(i, 3), isDay(daily, t, iso, dayFmt),
                        rains != null ? rains.optInt(i, -1) : -1));
            }
        } catch (Exception e) {
            s.valid = false;
        }
        return s;
    }

    private static boolean isDay(JSONObject daily, Date t, SimpleDateFormat iso, SimpleDateFormat dayFmt) {
        try {
            if (daily != null) {
                String day = dayFmt.format(t);
                JSONArray dt = daily.getJSONArray("time");
                for (int i = 0; i < dt.length(); i++) {
                    if (day.equals(dt.getString(i))) {
                        long rise = iso.parse(daily.getJSONArray("sunrise").getString(i)).getTime();
                        long set = iso.parse(daily.getJSONArray("sunset").getString(i)).getTime();
                        return t.getTime() >= rise && t.getTime() < set;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        int h = t.getHours();
        return h >= 8 && h < 19;
    }

    // ───────────────────────── Utilidades ─────────────────────────

    public static boolean isOnline(Context ctx) {
        ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        NetworkInfo ni = cm.getActiveNetworkInfo();
        return ni != null && ni.isConnected();
    }

    static String httpGet(String url) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(10_000);
            c.setReadTimeout(15_000);
            c.setRequestProperty("User-Agent", "MarcoFotos/1.0 (Android)");
            c.setRequestProperty("Accept", "application/json");
            if (c.getResponseCode() != 200) return null;
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            return sb.toString();
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static String emptyToNull(String s) {
        return s == null || s.trim().isEmpty() ? null : s.trim();
    }

    private static String firstNonEmpty(String... values) {
        for (String v : values) {
            String t = emptyToNull(v);
            if (t != null) return t;
        }
        return null;
    }
}
