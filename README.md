# KDownloader <img width="40" height="40" alt="icon" src="https://github.com/user-attachments/assets/c268091a-597f-4d69-9dd5-2ba6efca7c31" />


**KDownloader** es una aplicación multiplataforma para previsualizar y descargar contenido audiovisual propio, con licencia libre o sobre el que tengas permiso, desarrollada con **Kotlin Multiplatform (KMP)** y **Compose Multiplatform**, impulsada por el motor **yt-dlp**.

Permite analizar enlaces de sitios compatibles con `yt-dlp`, consultar las resoluciones y formatos de audio disponibles, previsualizar la miniatura y realizar descargas reales con monitoreo de progreso en tiempo real.

---

## Aviso Legal

KDownloader es una interfaz gráfica para `yt-dlp`; no aloja, distribuye ni promociona contenido de terceros. Úsala únicamente con material propio, con licencia libre o para el que cuentes con autorización expresa.

- Eres responsable de respetar los derechos de autor y los términos de servicio de cada sitio.
- La app no está afiliada, patrocinada ni respaldada por ninguna plataforma de video.
- Los autores del proyecto no se hacen responsables del uso indebido de la herramienta.

El aviso completo está en [DISCLAIMER.md](DISCLAIMER.md).

---

## Descargas

Las versiones publicadas están en [GitHub Releases](https://github.com/anachuri/KDownloader/releases):

| Plataforma | Formato |
| :--- | :--- |
| Android | APK universal firmado |
| Linux | `.deb` (amd64) |
| Windows | `.msi` (x64) |
| macOS | `.dmg` (Apple Silicon, sin notarizar) |

Cada release incluye `SHA256SUMS`, una firma GPG opcional (`SHA256SUMS.asc`) y atestaciones de procedencia de GitHub. Las instrucciones para verificar descargas y para publicar nuevas versiones están en [.github/RELEASING.md](.github/RELEASING.md).

---

## Características Principales

- **Análisis de Enlaces & Previsualización**: Inspecciona URLs para obtener información del video, duración, resoluciones de video disponibles y opciones de audio con vista previa de miniatura.
- **Descargas Reales con yt-dlp**: Integración nativa con `yt-dlp` para descargas de alta velocidad en escritorio y móvil.
- **Progreso en Tiempo Real**: Muestra porcentaje de avance, velocidad de descarga, tiempo estimado (ETA) y registros del proceso en vivo.
- **Gestión de Destino**: Permite elegir la carpeta de guardado e incluye la función **"Mostrar en carpeta"** integrada con el gestor de archivos nativo de tu sistema (Windows Explorer, macOS Finder, Linux File Manager, Android Downloads).
- **Manejo Inteligente de Errores**: Mapea fallos comunes de yt-dlp (errores 403, verificación de bots, contenido privado o geo-restringido, falta de FFmpeg) a mensajes explicativos y sugerencias en español.
- **Diseño Moderno & Adaptativo**: Creado con **Material 3**, con soporte para temas claros/oscuros y diseño adaptativo para móviles y escritorio.

---

## Estado por Plataforma

| Plataforma | Estado de Descarga | Motor de Descarga | Notas |
| :--- | :--- | :--- | :--- |
| **Escritorio (Windows / macOS / Linux)** | 🟢 Real | `yt-dlp` integrado (vía `ProcessBuilder`) | El instalador incluye `yt-dlp` y `ffmpeg` verificados; no hay que instalar nada. `yt-dlp` se autoactualiza a los datos de usuario (máx. una vez al día). |
| **Android** | 🟢 Real | `youtubedl-android` (Python + FFmpeg integrados) | Descarga automática e instalación interna de herramientas. Auto-actualización diaria de yt-dlp. |
| **Web (Wasm / JS)** | 🟡 Prototipo UI | Simulación | Interfaz interactiva para probar el flujo de análisis y selección. |
| **iOS** | 🟡 Prototipo UI | Simulación | Integración Compose/SwiftUI. |

---

## Requisitos Previos

### Para Escritorio (JVM):
No hace falta instalar nada: los instaladores publicados incluyen `yt-dlp` y `ffmpeg` verificados por checksum, y `yt-dlp` se mantiene al día automáticamente. Para desarrollo, `./gradlew :desktopApp:run` descarga esas herramientas (~120 MB) la primera vez en `desktopApp/build/desktopTools/`.

Si quieres usar tu propia versión de `yt-dlp`, define `YT_DLP_PATH`; para builds más pequeños sin ffmpeg usa `-Pkdownloader.bundleFfmpeg=false`. Las versiones empaquetadas se fijan en `gradle.properties` (`kdownloader.ytdlp.version`, `kdownloader.ffmpeg.version`).

### Para Android:
- No requiere instalar herramientas adicionales: la app empaqueta su propia versión de Python y FFmpeg.

---

## Cómo Ejecutar la Aplicación

Puedes ejecutar las distintas versiones del proyecto mediante los siguientes comandos Gradle:

### Escritorio (Desktop)
```bash
# Modo estándar
./gradlew :desktopApp:run

# Modo con Hot Reload (recarga automática al guardar cambios)
./gradlew :desktopApp:hotRun --auto
```

### Android
```bash
./gradlew :androidApp:assembleDebug
```

### Web Browser
```bash
# Target Wasm (Navegadores modernos, mayor rendimiento)
./gradlew :webApp:wasmJsBrowserDevelopmentRun

# Target JS (Navegadores legados)
./gradlew :webApp:jsBrowserDevelopmentRun
```

### iOS
Abre la carpeta `iosApp/` en **Xcode** y ejecuta el proyecto en el simulador o dispositivo.

---

## Ejecución de Pruebas (Tests)

Puedes correr las pruebas unitarias de la lógica compartida mediante Gradle:

```bash
# Pruebas en Desktop (JVM)
./gradlew :shared:jvmTest

# Pruebas en Android
./gradlew :shared:testAndroidHostTest

# Pruebas Web (Karma + Chrome Headless)
./gradlew :shared:wasmJsTest
./gradlew :shared:jsTest

# Pruebas iOS Simulator (Solo macOS)
./gradlew :shared:iosSimulatorArm64Test
```

---

## Estructura del Proyecto

```text
KDownloader/
├── shared/          # Módulo principal Kotlin Multiplatform (UI Compose, modelos, platform expect/actual)
│   ├── commonMain/  # Lógica compartida, UI HomeScreen, análisis de URLs y parser de yt-dlp
│   ├── jvmMain/     # Implementación ejecutable de yt-dlp y revelación de archivos para Desktop
│   ├── androidMain/ # Integración con youtubedl-android, Scoped Storage y App Context
│   └── webMain/     # Adaptación para JS y WebAssembly
├── androidApp/      # Punto de entrada de la aplicación Android (MainActivity)
├── desktopApp/      # Punto de entrada de la aplicación Desktop JVM (main.kt)
├── webApp/          # Configuración Web (index.html, JS/Wasm main)
└── iosApp/          # Proyecto Xcode y código SwiftUI para iOS
```

---

## Tecnologías Utilizadas

- **Lenguaje**: Kotlin 2.x
- **UI Framework**: Compose Multiplatform (Material 3)
- **Concurrencia**: Kotlin Coroutines & Flows
- **Descargas**: `yt-dlp` / `youtubedl-android`
- **Gestión de dependencias**: Gradle Version Catalog (`gradle/libs.versions.toml`)

---

## Licencia

Copyright (C) 2026 Maxi Anachuri.

KDownloader se distribuye bajo la **GNU General Public License v3.0 o posterior** (`GPL-3.0-or-later`). El texto completo está en [LICENSE](LICENSE).

La licencia es GPLv3 y no una licencia permisiva porque la app de Android enlaza `youtubedl-android`, que es GPL-3.0, y empaqueta un FFmpeg compilado con `--enable-gpl`. Una licencia permisiva como MIT no puede cubrir ese binario: sería una distribución de una obra derivada sin respetar la GPL. El detalle de cada dependencia y su licencia está en [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

Esto implica que:

- Puedes usar, estudiar, modificar y redistribuir el proyecto, también comercialmente y también con cambios, siempre que el resultado se distribuya bajo GPLv3 y con el código fuente disponible.
- Si publicas un binario modificado (por ejemplo un APK propio), debes ofrecer el código fuente correspondiente a esa versión.
- Cada release publicada se construye desde un tag `v*` de este repositorio, que es el código fuente de ese binario.

La GPL no cambia la titularidad del copyright ni concede derechos sobre el nombre o el icono del proyecto.
