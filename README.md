# Criba

App Android para limpiar fotos y vídeos deslizando: a la derecha se conservan, a la izquierda se marcan para borrar. Todo ocurre en el móvil y la app no tiene permiso de internet.

*Criba is an Android app (14+) to clean up your photos and videos by swiping, and to weed out duplicates and similar shots. It works fully offline and has no internet permission. The interface and docs are in Spanish.*

<p align="center">
  <img src="docs/img/demo.gif" width="300" alt="Demo: deslizar fotos a los lados, buscar duplicados y parecidas, y elegir en grande con cuál quedarse">
</p>

## Qué hace

- **Deslizar para decidir.** Solo cuenta si sueltas pasado el umbral, y el móvil vibra al cruzarlo. También hay botones y deshacer.
- **Nada se borra sin confirmar.** Lo descartado va a una lista que revisas al final. Al confirmar, pasa a la papelera de Android, de donde se puede recuperar durante 30 días. Si Android no consigue mover algo, Criba te pregunta si quieres borrarlo definitivamente.
- **Filtros y orden.** Fotos, vídeos o ambos, por fechas y álbumes. En orden aleatorio, por tamaño o por fecha.
- **Duplicados y parecidas.** Agrupa los archivos idénticos, las ráfagas y las versiones de una misma foto, como las que llegan por WhatsApp. En cada grupo te quedas con una, varias o todas.
- **Recuerda lo revisado.** Lo que ya conservaste no vuelve a salir, salvo que lo pidas.
- **Estadísticas.** Espacio enviado a la papelera, decisiones y cuánto queda por revisar.
- **Google Fotos a un gesto.** Desliza hacia abajo para abrir ahí la foto o el vídeo.

La [guía de uso](docs/GUIA.md) lo explica paso a paso.

![Inicio, tarjeta, fotos parecidas y comparación en grande](docs/img/capturas.png)

## Instalar

Necesitas Android 14 o superior.

1. Descarga el APK de la [última versión](https://github.com/pbayog00/criba/releases/latest).
2. Ábrelo en el móvil y permite la instalación desde esa app cuando Android lo pida.
3. Al abrir Criba, dale acceso a tus fotos y vídeos.

Para actualizar, instala la versión nueva encima, sin desinstalar la anterior. Si la desinstalas, pierdes las decisiones y las estadísticas guardadas, pero no tus fotos.

## Privacidad

- La app no declara el permiso de internet, y [el manifiesto](app/src/main/AndroidManifest.xml) lo elimina también si alguna librería lo pidiera.
- Solo pide acceso a fotos y vídeos. Puedes darle acceso a todos o elegir unos cuantos.
- Las decisiones y los filtros se guardan en el almacenamiento privado de la app. Para comparar fotos se guarda también ahí una miniatura de 16 × 16 puntos de cada una.
- La app lleva un registro de errores y tiempos, sin nombres, álbumes, rutas ni fechas. Solo sale del móvil si tú lo exportas.
- Si abres una foto en Google Fotos, a partir de ahí se aplica lo que haga esa app.

## Compilar

Hacen falta JDK 17 o superior y el SDK de Android con la plataforma 36. Indica dónde está el SDK con `ANDROID_HOME` o con `sdk.dir` en `local.properties`.

```sh
./gradlew installDebug         # compila e instala en el móvil conectado
./gradlew testDebugUnitTest    # pruebas; las capturas quedan en app/build/capturas
./gradlew assembleRelease      # APK de publicación
```

Sin clave de firma, `assembleRelease` genera un APK sin firmar, que Android no deja instalar. Para firmarlo, crea `keystore.properties` en la raíz:

```properties
storeFile=/ruta/absoluta/a/tu-clave.jks
alias=tu-alias
password=tu-contraseña
```

La clave y el almacén deben tener la misma contraseña. Git ignora `keystore.properties` y los `.jks`: no los subas nunca. Un APK firmado con otra clave no se puede instalar encima del oficial; hay que desinstalar antes.

## Cómo está hecho

Kotlin y Jetpack Compose, con Coil para las imágenes y Media3 para los vídeos.

| Dónde | Qué hay |
| --- | --- |
| `CribaViewModel.kt` | Estado de la app: cola, decisiones, deshacer |
| `MainActivity.kt` | Permisos, navegación y petición de borrado |
| `data/` | Lectura de la galería, filtros, duplicados y parecidas, estadísticas, registro y guardado |
| `ui/` | Pantallas, gesto de deslizar y reproductor de vídeo |

## Colaborar

Los fallos y las ideas van en [Issues](https://github.com/pbayog00/criba/issues). En un fallo, indica el móvil, la versión de Android y la de Criba, que sale junto al nombre en la pantalla de inicio. Ayuda mucho adjuntar el registro: en el inicio, **Informar de un fallo** y **Guardar**. Si adjuntas capturas, comprueba que no muestren fotos privadas.

Para proponer un cambio, abre un pull request y pasa antes las pruebas. Criba no debe pedir nunca permiso de internet.

## Licencia

Criba es software libre con licencia [GPL-3.0](LICENSE). Puedes usarla, estudiarla, modificarla y compartirla. Si distribuyes una versión modificada, tiene que llevar la misma licencia y su código debe estar disponible para quien la reciba.

Las fotos de la demo y las capturas son de sus autores, con licencia CC BY 2.0: ver [créditos](docs/CREDITOS.md).
