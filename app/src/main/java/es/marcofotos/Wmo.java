package es.marcofotos;

/** Códigos meteorológicos WMO (los que usa Open-Meteo) → texto en español e icono. */
public final class Wmo {
    private Wmo() {}

    public static String description(int code, boolean day) {
        switch (code) {
            case 0: return day ? "Soleado" : "Despejado";
            case 1: return "Mayormente despejado";
            case 2: return "Parcialmente nublado";
            case 3: return "Nublado";
            case 45: case 48: return "Niebla";
            case 51: case 53: return "Llovizna";
            case 55: return "Llovizna intensa";
            case 56: case 57: return "Llovizna helada";
            case 61: return "Lluvia débil";
            case 63: return "Lluvia";
            case 65: return "Lluvia fuerte";
            case 66: case 67: return "Lluvia helada";
            case 71: return "Nieve débil";
            case 73: return "Nieve";
            case 75: return "Nieve fuerte";
            case 77: return "Granizo fino";
            case 80: return "Chubascos débiles";
            case 81: return "Chubascos";
            case 82: return "Chubascos fuertes";
            case 85: case 86: return "Chubascos de nieve";
            case 95: return "Tormenta";
            case 96: case 99: return "Tormenta con granizo";
            default: return "—";
        }
    }

    public static int icon(int code) {
        if (code == 0 || code == 1) return WeatherIconView.CLEAR;
        if (code == 2) return WeatherIconView.PARTLY;
        if (code == 3) return WeatherIconView.CLOUDY;
        if (code == 45 || code == 48) return WeatherIconView.FOG;
        if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) return WeatherIconView.RAIN;
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return WeatherIconView.SNOW;
        if (code >= 95) return WeatherIconView.STORM;
        return WeatherIconView.CLOUDY;
    }
}
