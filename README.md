# CastDeck

Mando universal y modular para Chromecast (Android nativo, Kotlin + Jetpack Compose):
envío de vídeo, HLS, audio, fotos, webs mediante DashCast y archivos locales con
servidor HTTP integrado, con controles remotos, cola, historial y favoritos.

## APK

Cada push a `main` compila el APK debug en GitHub Actions y lo publica en la
release `latest` de este repositorio, listo para descargar e instalar en el móvil.

## Compilar localmente

Requiere JDK 17 y Android SDK. Con Gradle instalado:

```bash
gradle wrapper --gradle-version 9.3.1
./gradlew assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/`.
