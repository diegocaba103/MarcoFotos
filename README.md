# Marco de Fotos — launcher para tablet Android (5.0 o superior)

Convierte una tablet antigua en un marco inteligente: al encenderla se abre directamente
una pantalla con **la hora, la fecha, el tiempo y tus fotos**, al estilo CarPlay.

- Arranca sola al encender la tablet (es la *pantalla de inicio* del sistema).
- **Funciona sin wifi**: las fotos están en la tablet y el tiempo muestra la última previsión guardada (hasta 3 días, avanzando hora a hora).
- Con wifi, el tiempo se actualiza cada 30 minutos según **la ubicación de la tablet** (si no hay ubicación, la calcula por la conexión a internet).
- Fotos con fundido y zoom lento.
- **Tocar la foto la pone a pantalla completa**: solo la imagen, con la fecha en pequeño abajo a la derecha ("1 diciembre 2026"). Las fotos siguen pasando. Se sale **solo con el botón Atrás**.
- **La pantalla no se apaga nunca** mientras el marco está abierto (en el inicio y en pantalla completa), y aparece por encima del bloqueo al encender.
- "En este día · hace N años" cuando una foto se hizo un día como hoy; las subcarpetas aparecen como álbumes.
- Brillo bajo por la noche (de 23:00 a 7:00) y pantalla siempre encendida.
- Botón de **apps** (arriba a la izquierda) para abrir otras aplicaciones, ir a Ajustes o cambiar de launcher.
- Sin librerías externas ni claves de API (el tiempo viene de Open-Meteo, que es gratuito).

---

## 1. Compilar la app (en tu ordenador)

1. Instala **Android Studio** (gratis): https://developer.android.com/studio
2. *File → Open* y elige la carpeta `MarcoFotos`. Espera a que termine "Gradle sync"
   (la primera vez descarga cosas y tarda unos minutos). Si te propone actualizar Gradle o el plugin de Android, puedes aceptar.
3. *Build → Build App Bundle(s) / APK(s) → Build APK(s)*.
4. El fichero queda en `app/build/outputs/apk/debug/app-debug.apk`.

## 2. Instalarla en la tablet

**Opción A, por cable (recomendada):**
En la tablet: *Ajustes → Información del dispositivo* → toca 7 veces "Número de compilación" →
*Opciones de desarrollador* → activa **Depuración USB**. Conecta la tablet al PC y pulsa ▶ *Run* en Android Studio.

**Opción B, copiando el APK:**
Copia `app-debug.apk` a la tablet, actívale *Ajustes → Seguridad → Orígenes desconocidos* y ábrelo desde el gestor de archivos.

## 3. Copiar las fotos

Conecta la tablet al PC y crea una carpeta llamada **`MarcoFotos`** en la memoria interna
(o en la raíz de la tarjeta SD). Copia ahí tus fotos (JPG, PNG o WEBP).

```
MarcoFotos/
├── foto1.jpg
├── Vacaciones 2019/      ← se mostrará como "Vacaciones 2019"
│   └── ...
└── Navidad/
    └── ...
```

Consejo: las fotos de 1–3 MB van mejor en tablets antiguas que las de 10 MB o más.
Las fotos nuevas aparecen solas como mucho en 30 minutos (o al reiniciar la tablet).

## 4. Ponerlo como pantalla de inicio

1. Abre **Marco de Fotos** y **acepta los permisos** (fotos y ubicación).
2. Pulsa el botón **Inicio (Home)** de la tablet → elige **Marco de Fotos** → **Siempre**.
3. Activa la ubicación: *Ajustes → Ubicación → Modo "Ahorro de batería"* (por red, basta para el tiempo).
4. Apaga y enciende la tablet: debe arrancar directamente en el marco.

La app mantiene la pantalla siempre encendida, así que **deja la tablet enchufada**.
Recomendado además: *Ajustes → Seguridad → Bloqueo de pantalla → Ninguno*, para que tras un reinicio no pida PIN ni deslizar.
El botón de encendido físico sí apaga la pantalla (eso no lo puede impedir una app).

**Para volver al launcher original:** botón de apps (arriba a la izquierda) → **Cambiar launcher**.

## 5. Personalizar

Todo está en `app/src/main/java/es/marcofotos/Config.java` (cambia y vuelve a compilar):

| Ajuste | Por defecto |
|---|---|
| `PHOTO_FOLDER` | `MarcoFotos` |
| `PHOTO_INTERVAL_MS` | 20 segundos por foto |
| `FULLSCREEN_CROP` | `false`: foto entera con bandas negras · `true`: llena la pantalla recortando bordes |
| `KEN_BURNS` | zoom lento activado (desactívalo si la tablet va lenta) |
| `WEATHER_REFRESH_MS` | 30 minutos |
| `HOURLY_COUNT` | 4 horas de previsión |
| `NIGHT_DIM`, `NIGHT_START_HOUR`, `NIGHT_END_HOUR`, `NIGHT_BRIGHTNESS` | brillo mínimo de 23:00 a 7:00 |

Colores y diseño: `app/src/main/res/drawable/` (fondos y tarjetas) y `res/layout/activity_main.xml`.

## Problemas frecuentes

- **"No hay fotos todavía"**: comprueba que la carpeta se llama exactamente `MarcoFotos` y que aceptaste el permiso de fotos
  (*Ajustes → Aplicaciones → Marco de Fotos → Permisos*).
- **El tiempo no sale**: necesita wifi la primera vez. Si sale la ciudad equivocada, activa la ubicación de la tablet;
  sin ella, la ciudad se deduce de la conexión a internet y puede ser la de tu operador.
- **Android 5/6 y HTTPS**: algunas tablets antiguas no reconocen certificados modernos; la app lo detecta y usa HTTP para el tiempo.
