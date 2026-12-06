# My Radio

App de radio en streaming para Android (App Lite, `arm64-v8a`).

## Versión 1.2

- **Alarma:** hora, días de la semana y emisora configurables; programada con `AlarmManager` para abrir la app y reproducir la emisora.
- **Tiempo hasta apagar:** temporizador de 15, 30, 45, 60, 90 minutos o personalizado, con cuenta regresiva real.
- **Modo del reloj:** mantiene la pantalla encendida y resalta el reloj del reproductor expandido.
- **Modo interfaz:** Noche, Día o Automático (Sistema).

## Publicar un APK

Al publicar un Release en GitHub, el workflow `.github/workflows/release.yml` compila el APK y lo adjunta como `My-Radio-<tag>.apk`.
