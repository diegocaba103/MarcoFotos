# Marco de Fotos — launcher para tablet Android (5.0 o superior)

Convierte una tablet antigua en un marco inteligente: al encenderla se abre directamente
una pantalla con **la hora, la fecha, el tiempo y tus fotos**, al estilo CarPlay.

- Arranca sola al encender la tablet (es la *pantalla de inicio* del sistema).
- **Funciona sin wifi**: las fotos están en la tablet y el tiempo muestra la última previsión guardada (hasta 3 días, avanzando hora a hora).
- Con wifi, el tiempo se actualiza cada 30 minutos según **la ubicación de la tablet** (si no hay ubicación, la calcula por la conexión a internet).
- Fotos con transiciones (fundido, deslizar, zoom o al azar) y zoom lento.
- **Tocar la foto la pone a pantalla completa**: solo la imagen, con la fecha en pequeño abajo a la derecha ("1 diciembre 2026"). Las fotos siguen pasando. Se sale **solo con el botón Atrás**.
- **La pantalla no se apaga nunca** mientras el marco está abierto (en el inicio y en pantalla completa), y aparece por encima del bloqueo al encender.
- "En este día · hace N años" cuando una foto se hizo un día como hoy; las subcarpetas aparecen como álbumes.
- **Modo noche**: brillo mínimo o pantalla negra (tocando se ve el marco 2 minutos), con horario configurable.
- **Dos fotos verticales juntas** en pantalla completa, en vez de bandas negras.
- **Subir fotos por wifi** desde el móvil o el ordenador: abre en el navegador la dirección que aparece en Ajustes (p. ej. `http://192.168.1.20:8080`). Se guardan en `MarcoFotos/Subidas` y salen en el siguiente cambio de foto.
- **Pantalla de ajustes** en la propia tablet (botón de arriba a la izquierda con las barras).
- Botón de **apps** (arriba a la izquierda) para abrir otras aplicaciones, ir a Ajustes o cambiar de launcher.
- Sin librerías externas ni claves de API (el tiempo viene de Open-Meteo, que es gratuito).

---

## Gestos

| Gesto | Qué hace |
|---|---|
| ← deslizar a la izquierda | Pantalla siguiente: Inicio → Reloj → Foto → Tiempo |
| → deslizar a la derecha | Pantalla anterior (en Ajustes y Apps: salir) |
| ↑ deslizar hacia arriba | Foto siguiente (en el reloj: siguiente modelo de reloj) |
| ↓ deslizar hacia abajo | Foto anterior (en el reloj: modelo anterior) |
| Botón Atrás | Vuelve al inicio |

Tocar el reloj abre el reloj grande, tocar la foto la pone a pantalla completa y tocar el tiempo enseña todas las ubicaciones.

## Modelos de reloj

Clásico (con el tiempo), Minimalista, Calendario (hoja de taco con día y mes), Retro (fichas que dan la vuelta),
En palabras ("Son las diez y cuarto") y De temporada (Navidad con árboles y luces, invierno, primavera, verano y otoño,
con cuenta atrás). Se cambian deslizando arriba/abajo o tocando el reloj, o en Ajustes → Reloj.

## El tiempo en varias ubicaciones

La primera ubicación es siempre la de la tablet; el resto se añaden o quitan en **Ajustes → El tiempo**.
La tarjeta del inicio va pasando de una a otra cada 5 minutos (configurable).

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

Desde la tablet: botón de **ajustes** (arriba a la izquierda, el segundo) → tiempo por foto, transición, zoom lento,
pantalla completa, dos fotos verticales, modo noche y horario, subida por wifi.

Valores fijos (carpeta, puerto, brillo nocturno…): `app/src/main/java/es/marcofotos/Config.java`.

## Problemas frecuentes

- **"No hay fotos todavía"**: comprueba que la carpeta se llama exactamente `MarcoFotos` y que aceptaste el permiso de fotos
  (*Ajustes → Aplicaciones → Marco de Fotos → Permisos*).
- **El tiempo no sale**: necesita wifi la primera vez. Si sale la ciudad equivocada, activa la ubicación de la tablet;
  sin ella, la ciudad se deduce de la conexión a internet y puede ser la de tu operador.
- **Android 5/6 y HTTPS**: algunas tablets antiguas no reconocen certificados modernos; la app lo detecta y usa HTTP para el tiempo.
- **No puedo abrir la página de subir fotos**: el móvil/PC tiene que estar en el mismo wifi que la tablet y el marco tiene que estar en pantalla.
  Desde iPhone, las fotos se envían como JPG automáticamente.
