package es.marcofotos;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.os.Environment;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Lee las fotos de la carpeta {@link Config#PHOTO_FOLDER} (memoria interna y tarjeta SD),
 * las baraja y las va devolviendo ya decodificadas al tamaño de la pantalla.
 * Funciona sin conexión.
 */
public class PhotoRepository {

    public static class Photo {
        public final Bitmap bitmap;
        public final String title;
        public final String caption;
        /** Fecha corta para la pantalla completa: "1 diciembre 2026". */
        public final String shortDate;

        Photo(Bitmap bitmap, String title, String caption, String shortDate) {
            this.bitmap = bitmap;
            this.title = title;
            this.caption = caption;
            this.shortDate = shortDate;
        }
    }

    private static final Locale ES = new Locale("es", "ES");
    private static final String[] EXTENSIONS = {".jpg", ".jpeg", ".png", ".webp"};

    private final Context ctx;
    private final List<File> queue = new ArrayList<>();
    private int index;
    private long lastScan;
    private File lastShown;

    public PhotoRepository(Context context) {
        ctx = context.getApplicationContext();
    }

    /** Fuerza a releer la carpeta en la próxima foto (p. ej. tras conceder permisos). */
    public synchronized void invalidate() {
        queue.clear();
        index = 0;
        lastScan = 0;
    }

    /** Devuelve la siguiente foto lista para mostrar, o null si no hay ninguna. Llamar en segundo plano. */
    public synchronized Photo loadNext(int width, int height) {
        for (int attempt = 0; attempt < 5; attempt++) {
            File f = nextFile();
            if (f == null) return null;

            ExifInterface exif = null;
            try {
                exif = new ExifInterface(f.getAbsolutePath());
            } catch (Exception ignored) {
            }

            Bitmap bmp = decode(f.getAbsolutePath(), width, height, rotationOf(exif));
            if (bmp != null) {
                Date date = dateOf(exif, f);
                return new Photo(bmp, titleFor(f, date), captionFor(date),
                        new SimpleDateFormat("d MMMM yyyy", ES).format(date));
            }
        }
        return null;
    }

    // ───────────────────────── Lista de ficheros ─────────────────────────

    private File nextFile() {
        long now = System.currentTimeMillis();
        if (index >= queue.size() || now - lastScan > Config.RESCAN_MS) scan();
        if (queue.isEmpty()) return null;
        File f = queue.get(index++);
        lastShown = f;
        return f;
    }

    private void scan() {
        queue.clear();
        index = 0;
        lastScan = System.currentTimeMillis();
        Set<String> seen = new LinkedHashSet<>();
        for (File dir : photoDirs(ctx)) collect(dir, 0, seen);
        Collections.shuffle(queue);
        // Evita repetir la última foto justo al empezar una nueva vuelta
        if (queue.size() > 1 && queue.get(0).equals(lastShown)) Collections.swap(queue, 0, queue.size() - 1);
    }

    private void collect(File dir, int depth, Set<String> seen) {
        if (depth > 6) return;
        File[] list = dir.listFiles();
        if (list == null) return;
        for (File f : list) {
            if (f.getName().startsWith(".")) continue;
            if (f.isDirectory()) {
                collect(f, depth + 1, seen);
            } else if (isImage(f.getName()) && f.length() > 0) {
                String key = canonical(f);
                if (seen.add(key)) queue.add(f);
            }
        }
    }

    /** Todas las carpetas MarcoFotos existentes (memoria interna + tarjetas SD). */
    public static List<File> photoDirs(Context ctx) {
        List<File> roots = new ArrayList<>();
        roots.add(Environment.getExternalStorageDirectory());
        try {
            File[] appDirs = ctx.getExternalFilesDirs(null);
            if (appDirs != null) {
                for (File d : appDirs) {
                    if (d == null) continue;
                    String p = d.getAbsolutePath();
                    int i = p.indexOf("/Android/data/");
                    if (i > 0) roots.add(new File(p.substring(0, i)));
                }
            }
        } catch (Exception ignored) {
        }
        // Rutas típicas de tarjetas SD en tablets antiguas
        for (String p : new String[]{"/storage/sdcard1", "/storage/extSdCard", "/mnt/extSdCard",
                "/mnt/external_sd", "/storage/external_SD", "/mnt/sdcard2"}) {
            roots.add(new File(p));
        }

        List<File> dirs = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (File root : roots) {
            File dir = new File(root, Config.PHOTO_FOLDER);
            if (dir.isDirectory() && seen.add(canonical(dir))) dirs.add(dir);
        }
        return dirs;
    }

    private static String canonical(File f) {
        try {
            return f.getCanonicalPath();
        } catch (Exception e) {
            return f.getAbsolutePath();
        }
    }

    private static boolean isImage(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        for (String e : EXTENSIONS) if (n.endsWith(e)) return true;
        return false;
    }

    // ───────────────────────── Decodificación ─────────────────────────

    private static int rotationOf(ExifInterface exif) {
        if (exif == null) return 0;
        int o = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        switch (o) {
            case ExifInterface.ORIENTATION_ROTATE_90: return 90;
            case ExifInterface.ORIENTATION_ROTATE_180: return 180;
            case ExifInterface.ORIENTATION_ROTATE_270: return 270;
            default: return 0;
        }
    }

    /** Decodifica reduciendo la resolución para no agotar la memoria de una tablet antigua. */
    static Bitmap decode(String path, int reqW, int reqH, int rotation) {
        reqW = Math.max(reqW, 1);
        reqH = Math.max(reqH, 1);

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

        int srcW = bounds.outWidth, srcH = bounds.outHeight;
        if (rotation == 90 || rotation == 270) {
            int t = srcW;
            srcW = srcH;
            srcH = t;
        }

        int sample = 1;
        while (srcW / (sample * 2) >= reqW && srcH / (sample * 2) >= reqH) sample *= 2;

        for (int tries = 0; tries < 3; tries++) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            o.inPreferredConfig = Bitmap.Config.ARGB_8888;
            try {
                Bitmap b = BitmapFactory.decodeFile(path, o);
                if (b == null) return null;
                if (rotation != 0) {
                    Matrix m = new Matrix();
                    m.postRotate(rotation);
                    Bitmap r = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
                    if (r != b) b.recycle();
                    b = r;
                }
                return b;
            } catch (OutOfMemoryError e) {
                sample *= 2;
                System.gc();
            }
        }
        return null;
    }

    // ───────────────────────── Textos ─────────────────────────

    private static Date dateOf(ExifInterface exif, File f) {
        if (exif != null) {
            String s = exif.getAttribute("DateTimeOriginal");
            if (s == null) s = exif.getAttribute(ExifInterface.TAG_DATETIME);
            if (s != null) {
                try {
                    Date d = new SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).parse(s);
                    if (d != null && d.getTime() > 0) return d;
                } catch (Exception ignored) {
                }
            }
        }
        return new Date(f.lastModified());
    }

    private static String captionFor(Date date) {
        return new SimpleDateFormat("d 'de' MMMM 'de' yyyy", ES).format(date);
    }

    private static String titleFor(File f, Date date) {
        Calendar now = Calendar.getInstance();
        Calendar d = Calendar.getInstance();
        d.setTime(date);
        if (now.get(Calendar.MONTH) == d.get(Calendar.MONTH)
                && now.get(Calendar.DAY_OF_MONTH) == d.get(Calendar.DAY_OF_MONTH)) {
            int years = now.get(Calendar.YEAR) - d.get(Calendar.YEAR);
            if (years == 0) return "Hoy";
            if (years > 0) return "En este día · hace " + years + (years == 1 ? " año" : " años");
        }
        File parent = f.getParentFile();
        if (parent != null && !parent.getName().equals(Config.PHOTO_FOLDER)) return parent.getName();
        return "Mis fotos";
    }
}
