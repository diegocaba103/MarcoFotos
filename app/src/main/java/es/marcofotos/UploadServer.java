package es.marcofotos;

import android.os.Environment;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Mini servidor web para subir fotos al marco desde el móvil o el ordenador,
 * por la misma red wifi: abre http://IP-DE-LA-TABLET:8080 en el navegador.
 * Las fotos se guardan en MarcoFotos/Subidas.
 */
public class UploadServer {

    public interface Listener {
        /** Se llama en un hilo en segundo plano. */
        void onPhotoReceived(File file);
    }

    private static final long MAX_BYTES = 60L * 1024 * 1024;

    private final Listener listener;
    private volatile boolean running;
    private ServerSocket server;

    public UploadServer(Listener listener) {
        this.listener = listener;
    }

    public synchronized boolean isRunning() {
        return running;
    }

    public synchronized void start() {
        if (running) return;
        running = true;
        new Thread(this::loop, "upload-server").start();
    }

    public synchronized void stop() {
        running = false;
        try {
            if (server != null) server.close();
        } catch (IOException ignored) {
        }
        server = null;
    }

    private void loop() {
        ServerSocket ss = null;
        try {
            ss = new ServerSocket();
            ss.setReuseAddress(true);
            ss.bind(new InetSocketAddress(Config.UPLOAD_PORT));
            synchronized (this) {
                if (!running) {
                    ss.close();
                    return;
                }
                server = ss;
            }
            while (running) {
                final Socket s = ss.accept();
                new Thread(() -> handle(s), "upload-client").start();
            }
        } catch (IOException ignored) {
            // Socket cerrado al parar, o puerto ocupado
        } finally {
            synchronized (this) {
                if (server == ss) {
                    server = null;
                    running = false;
                }
            }
        }
    }

    /** Dirección para escribir en el navegador, o null si la tablet no tiene red. */
    public static String address() {
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address && !a.isLoopbackAddress()) {
                        return "http://" + a.getHostAddress() + ":" + Config.UPLOAD_PORT;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    // ───────────────────────── Peticiones ─────────────────────────

    private void handle(Socket s) {
        try {
            s.setSoTimeout(30_000);
            InputStream in = new BufferedInputStream(s.getInputStream());
            OutputStream out = s.getOutputStream();

            String requestLine = readLine(in);
            if (requestLine == null) return;
            String[] parts = requestLine.split(" ");
            if (parts.length < 2) return;
            String method = parts[0], path = parts[1];

            Map<String, String> headers = new HashMap<>();
            String line;
            while ((line = readLine(in)) != null && !line.isEmpty()) {
                int i = line.indexOf(':');
                if (i > 0) headers.put(line.substring(0, i).trim().toLowerCase(Locale.ROOT), line.substring(i + 1).trim());
            }

            if ("GET".equals(method) && (path.equals("/") || path.startsWith("/?"))) {
                send(out, 200, "text/html; charset=utf-8", PAGE);
            } else if ("POST".equals(method) && path.startsWith("/upload")) {
                receive(in, out, headers);
            } else {
                send(out, 404, "text/plain; charset=utf-8", "No encontrado");
            }
        } catch (Exception ignored) {
        } finally {
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }
    }

    private void receive(InputStream in, OutputStream out, Map<String, String> headers) throws IOException {
        long length;
        try {
            length = Long.parseLong(headers.get("content-length"));
        } catch (Exception e) {
            send(out, 411, "text/plain; charset=utf-8", "Falta el tamaño");
            return;
        }
        if (length <= 0 || length > MAX_BYTES) {
            send(out, 413, "text/plain; charset=utf-8", "Archivo demasiado grande");
            return;
        }

        String name = headers.get("x-filename");
        try {
            name = name == null ? "" : URLDecoder.decode(name, "UTF-8");
        } catch (Exception e) {
            name = "";
        }
        name = name.replaceAll(".*[/\\\\]", "").replaceAll("[^\\w .()-]", "_").trim();
        String lower = name.toLowerCase(Locale.ROOT);
        if (!(lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp"))) {
            send(out, 415, "text/plain; charset=utf-8", "Formato no admitido (usa JPG o PNG)");
            return;
        }

        File dir = new File(new File(Environment.getExternalStorageDirectory(), Config.PHOTO_FOLDER), Config.UPLOAD_FOLDER);
        if (!dir.isDirectory() && !dir.mkdirs()) {
            send(out, 500, "text/plain; charset=utf-8", "No se puede escribir en la tablet (revisa los permisos)");
            return;
        }
        File target = new File(dir, name);
        int dot = name.lastIndexOf('.');
        for (int n = 2; target.exists(); n++) {
            target = new File(dir, name.substring(0, dot) + " (" + n + ")" + name.substring(dot));
        }

        File tmp = new File(dir, ".subiendo-" + System.nanoTime());
        boolean ok = false;
        FileOutputStream fos = new FileOutputStream(tmp);
        try {
            byte[] buf = new byte[64 * 1024];
            long remaining = length;
            while (remaining > 0) {
                int r = in.read(buf, 0, (int) Math.min(buf.length, remaining));
                if (r < 0) break;
                fos.write(buf, 0, r);
                remaining -= r;
            }
            ok = remaining == 0;
        } finally {
            fos.close();
        }
        if (!ok || !tmp.renameTo(target)) {
            tmp.delete();
            send(out, 500, "text/plain; charset=utf-8", "Error al guardar");
            return;
        }
        send(out, 200, "text/plain; charset=utf-8", "ok");
        if (listener != null) listener.onPhotoReceived(target);
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') break;
            if (c != '\r') b.write(c);
            if (b.size() > 8192) throw new IOException("Cabecera demasiado larga");
        }
        if (c == -1 && b.size() == 0) return null;
        return b.toString("ISO-8859-1");
    }

    private static void send(OutputStream out, int code, String type, String body) throws IOException {
        byte[] data = body.getBytes("UTF-8");
        String head = "HTTP/1.1 " + code + " OK\r\n"
                + "Content-Type: " + type + "\r\n"
                + "Content-Length: " + data.length + "\r\n"
                + "Connection: close\r\n\r\n";
        out.write(head.getBytes("ISO-8859-1"));
        out.write(data);
        out.flush();
    }

    // ───────────────────────── Página web ─────────────────────────

    private static final String PAGE = "<!DOCTYPE html><html lang='es'><head><meta charset='utf-8'>"
            + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
            + "<title>Marco de Fotos</title><style>"
            + "body{margin:0;font-family:-apple-system,Roboto,sans-serif;background:linear-gradient(135deg,#0A1424,#1D3957);color:#fff;min-height:100vh}"
            + ".w{max-width:520px;margin:0 auto;padding:28px 20px}"
            + "h1{font-weight:600;font-size:26px;margin:0 0 6px}p{opacity:.75;margin:0 0 24px}"
            + "label.b{display:block;text-align:center;padding:26px;border-radius:22px;background:#2F8BF0;font-size:20px;font-weight:600;cursor:pointer}"
            + "input{display:none}ul{list-style:none;padding:0;margin:22px 0 0}"
            + "li{background:rgba(255,255,255,.12);border-radius:14px;padding:12px 16px;margin-bottom:8px;display:flex;justify-content:space-between;gap:10px;font-size:15px}"
            + "li span:first-child{overflow:hidden;text-overflow:ellipsis;white-space:nowrap}"
            + ".ok{color:#7CE38B}.err{color:#FF8A80}#s{margin-top:16px;font-size:17px;text-align:center}"
            + "</style></head><body><div class='w'>"
            + "<h1>Marco de Fotos</h1><p>Elige fotos de este dispositivo para enviarlas al marco.</p>"
            + "<label class='b'>Elegir fotos<input id='f' type='file' accept='image/*' multiple></label>"
            + "<div id='s'></div><ul id='l'></ul></div><script>"
            + "var f=document.getElementById('f'),l=document.getElementById('l'),s=document.getElementById('s');"
            + "f.onchange=function(){var files=[].slice.call(f.files),i=0,ok=0;"
            + "function next(){if(i>=files.length){s.textContent=ok+' de '+files.length+' fotos enviadas';f.value='';return;}"
            + "var file=files[i++],li=document.createElement('li'),a=document.createElement('span'),b=document.createElement('span');"
            + "a.textContent=file.name;b.textContent='enviando…';li.appendChild(a);li.appendChild(b);l.insertBefore(li,l.firstChild);"
            + "s.textContent='Enviando '+i+' de '+files.length+'…';"
            + "var x=new XMLHttpRequest();x.open('POST','/upload');x.setRequestHeader('X-Filename',encodeURIComponent(file.name));"
            + "x.onload=function(){if(x.status==200){ok++;b.textContent='✓';b.className='ok';}else{b.textContent=x.responseText||'error';b.className='err';}next();};"
            + "x.onerror=function(){b.textContent='error';b.className='err';next();};x.send(file);}"
            + "next();};</script></body></html>";
}
