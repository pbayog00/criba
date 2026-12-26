# Criba

App Android personal para limpiar fotos y vídeos deslizando. Sin permiso de internet. Android 14 o superior.

- Compilar: `./gradlew assembleRelease` (necesita `keystore.properties` con `storeFile`, `alias` y `password`).
- Probar: `./gradlew testDebugUnitTest`. Las capturas quedan en `app/build/capturas`.

Hay que firmar siempre con la misma clave: con otra, Android obliga a desinstalar y se pierden las decisiones guardadas.
