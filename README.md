# Mei's Player (Android)

![Android](https://img.shields.io/badge/Platform-Android-green?logo=android)
![Kotlin](https://img.shields.io/badge/Kotlin-1.9+-purple?logo=kotlin)
![Compose](https://img.shields.io/badge/Jetpack-Compose-blue?logo=android)
![Python](https://img.shields.io/badge/Python-3.11_(Chaquopy)-yellow?logo=python)
![FFmpegKit](https://img.shields.io/badge/FFmpeg-FFmpegKit-red)
![License](https://img.shields.io/badge/License-MIT-green)
![yt-dlp](https://img.shields.io/badge/yt--dlp-API-red)
[![PC Version](https://img.shields.io/badge/Desktop_Version-GitHub-blue?logo=github)](https://github.com/NessunaFiore/MeisPlayer)

**[English](#english) | [Español](#español)**

---

## English

**Mei's Player for Android** is an Open Source mobile application built with **Kotlin**, **Jetpack Compose**, and embedded **Python (Chaquopy)**. It is designed for digital music preservation, allowing you to download Spotify playlists, albums, and tracks directly to your Android device in **MP3** format with full metadata, lyrics, and embedded album art for offline listening.

*📌 This is the mobile port of the original desktop app: [Mei's Player (Desktop)](https://github.com/NessunaFiore/MeisPlayer)*

---

### Features

* **Search by Link or URI:** Paste Spotify playlist, album, or track links, as well as YouTube and YouTube Music URLs directly.
* **Dual Spotify Reading Modes:**
  * **Official API Mode (OAuth PKCE):** Connect with your Spotify Developer account for full pagination and personal library access. Includes custom browser authorization flow.
  * **No-API Scraping Mode:** Extract public playlists (up to 100 tracks) and public albums without requiring a Spotify Developer key.
* **YouTube & YouTube Music Audio Extraction:** Searches track audio on YouTube Music with a 6-second duration matching tolerance. If restricted or blocked, it seamlessly falls back to regular YouTube via `yt-dlp`.
* **Full Metadata & Cover Embedding:** Automatically embeds Title, Artist, Album, Release Year, and high-resolution Cover Art directly into MP3 files using `Mutagen` and `FFmpegKit`.
* **Synchronized & Unsynchronized Lyrics:** Downloads track lyrics automatically. Generates `.lrc` files alongside the audio and embeds ID3 synchronized lyrics (`SYLT`) in MP3 files.
* **Batch Downloads & Management:**
  * Select or deselect individual songs or whole batches.
  * Parallel background metadata fetching powered by Kotlin Coroutines & Semaphores.
  * Full download controls: **Pause**, **Resume**, and **Stop** batch downloads with active progress tracking and success/failure indicators.
* **Search History & Session Recovery:**
  * Keeps a history of past searches with thumbnails for one-tap re-searching.
  * Automatically saves current batch state so you can resume where you left off.
* **Android MediaStore Storage Integration:** Saves MP3 files directly to `Downloads/MeiPlayer` on your device, making audio files immediately accessible by any music player app.
* **System Notifications:** Low-priority background notifications report progress while downloads are in progress.
* **Modern Material 3 Interface:** Designed with Jetpack Compose featuring Light, Dark, and System theme modes, with bottom navigation tabs (**Inicio**, **Historial**, **Ajustes**).

---

### App Screenshots

| Home & Search | Search History | Settings & Theme |
| :---: | :---: | :---: |
| <img src="docs/screenshots/home.png" width="240" alt="Home Screen"/> | <img src="docs/screenshots/history.png" width="240" alt="Search History"/> | <img src="docs/screenshots/settings.png" width="240" alt="Settings Screen"/> |

---

### Tech Stack & Architecture

* **Language:** Kotlin & Python 3.11
* **UI Framework:** Jetpack Compose (Material 3)
* **Python Engine:** [Chaquopy](https://chaquo.com/chaquopy/) (Embedded Python for Android)
* **Audio & Metadata Processing:** `yt-dlp`, `spotipy`, `ytmusicapi`, `mutagen`, `Pillow`
* **Media Conversion & Tagging:** `FFmpegKit` (`dev.ffmpegkit-maintained:ffmpeg-kit-full`)
* **Image Loading:** Coil (`coil-compose`)
* **Async & Concurrency:** Kotlin Coroutines & Flow

---

### Installation & Build Setup

#### Option A: Download APK (Releases)
1. Go to the **Releases** section on GitHub.
2. Download the latest `.apk` file.
3. Install it on your Android device (ensure "Install from unknown sources" is enabled if prompted).

#### Option B: Build from Source
1. Clone this repository:
   ```bash
   git clone https://github.com/your-username/MeisPlayerAndroid.git
   ```
2. Open the project in **Android Studio** (2024.1+ recommended).
3. Ensure Python 3.11+ is installed on your host machine for Chaquopy compilation.
4. Build and run on an emulator or connected Android device (`minSdk 24`, Android 7.0+).

---

### Spotify Developer Setup (API Mode)

If you wish to use the official Spotify API:
1. Go to the [Spotify Developer Dashboard](https://developer.spotify.com/dashboard).
2. Create an App and copy your **Client ID** and **Client Secret**.
3. In the app settings on Spotify Developer Dashboard, add a Redirect URI (e.g. `http://localhost:8888/callback`).
4. Enter your Client ID and Client Secret in the **Ajustes** tab of Mei's Player.

---

### Known Limitations

* **Spotify Development Mode:** Spotify API accounts in Development mode are restricted to 5 authorized user emails and require a Spotify Premium account for the API key owner.
* **No-API Mode:** Public scraping relies on public web pages and may be subject to changes by Spotify.

---

### Disclaimer

Mei's Player is created strictly for **educational and personal digital music preservation purposes**.
* The developer is not responsible for any misuse of this software.
* This application is not affiliated with, sponsored, or endorsed by Spotify or YouTube.
* Users are responsible for complying with the Terms of Service of the respective platforms.

---

### Acknowledgements & Related Projects

* **Desktop Version:** Check out [Mei's Player (PC Version)](https://github.com/NessunaFiore/MeisPlayer) built with Python.
* Many thanks to Mei, for inspiring me every day and giving me the idea to start this project, made and thought for her. I love you, I adore you.

---

## Español

**Mei's Player para Android** es una aplicación móvil Open Source desarrollada con **Kotlin**, **Jetpack Compose** y **Python embebido (Chaquopy)**. Diseñada para la conservación de música digital, te permite descargar playlists, álbumes y canciones de Spotify directamente en tu dispositivo Android en formato **MP3** con metadatos completos, letras y portadas incrustadas para escuchar sin conexión.

*📌 Esta es la versión para móviles basada en el proyecto original de escritorio: [Mei's Player (PC)](https://github.com/NessunaFiore/MeisPlayer)*

---

### Características

* **Búsqueda por enlace o URI:** Pega enlaces de playlists, álbumes o canciones de Spotify, así como enlaces directos de YouTube y YouTube Music.
* **Doble modo de lectura de Spotify:**
  * **Modo API Oficial (OAuth PKCE):** Conéctate con tu cuenta de desarrollador de Spotify para paginación completa y acceso a tu biblioteca personal. Incluye flujo de autorización mediante el navegador.
  * **Modo Scraping sin API:** Obtén playlists públicas (hasta 100 canciones) y álbumes públicos sin necesidad de registrar llaves de desarrollador.
* **Extracción de audio desde YouTube y YouTube Music:** Busca el audio en YouTube Music verificando la duración con un margen de 6 segundos. Si la canción tiene restricciones, busca automáticamente una versión alternativa en YouTube mediante `yt-dlp`.
* **Metadatos completos y portadas incrustadas:** Incrusta automáticamente título, artista, álbum, año y carátula en alta resolución dentro de los archivos MP3 utilizando `Mutagen` y `FFmpegKit`.
* **Letras sincronizadas y no sincronizadas:** Descarga la letra de la canción automáticamente. Genera archivos `.lrc` junto al audio e incrusta letras sincronizadas ID3 (`SYLT`) en archivos MP3.
* **Descarga masiva y control de lotes:**
  * Selecciona o deselecciona canciones individuales o lotes completos.
  * Obtención de metadatos en segundo plano mediante Kotlin Coroutines y Semáforos.
  * Controles de descarga: **Pausar**, **Reanudar** y **Detener** la descarga activa con barra de progreso e indicadores de éxitos y fallos.
* **Historial de búsquedas y recuperación de sesión:**
  * Guarda el historial de búsquedas recientes con miniaturas para volver a buscar con un solo toque.
  * Guarda el estado de la lista actual para reanudar descargas tras cerrar la app.
* **Integración con Almacenamiento MediaStore de Android:** Guarda las canciones en formato MP3 directamente en la carpeta `Descargas/MeiPlayer` (`Downloads/MeiPlayer`), haciéndolas disponibles al instante en cualquier reproductor de música.
* **Notificaciones del sistema:** Muestra el progreso de la descarga activa mediante notificaciones en segundo plano (`NotificationChannel`).
* **Interfaz moderna en Material 3:** Desarrollada con Jetpack Compose en paleta ciruela y rosa, compatible con tema Claro, Oscuro y de Sistema, con navegación por pestañas inferiores (**Inicio**, **Historial**, **Ajustes**).

---

### Capturas de Pantalla

| Inicio y Búsqueda | Historial de Búsquedas | Ajustes y Tema |
| :---: | :---: | :---: |
| <img src="docs/screenshots/home.png" width="240" alt="Pantalla de Inicio"/> | <img src="docs/screenshots/history.png" width="240" alt="Historial de Búsquedas"/> | <img src="docs/screenshots/settings.png" width="240" alt="Pantalla de Ajustes"/> |

---

### Arquitectura y Tecnologías

* **Lenguaje:** Kotlin & Python 3.11
* **Interfaz de Usuario:** Jetpack Compose (Material 3)
* **Motor Python Embebido:** [Chaquopy](https://chaquo.com/chaquopy/)
* **Procesamiento de Audio y Metadatos:** `yt-dlp`, `spotipy`, `ytmusicapi`, `mutagen`, `Pillow`
* **Conversión de Medios y Etiquetas:** `FFmpegKit` (`dev.ffmpegkit-maintained:ffmpeg-kit-full`)
* **Carga de Imágenes:** Coil (`coil-compose`)
* **Concurrencia Asíncrona:** Kotlin Coroutines & Flow

---

### Instalación y Compilación

#### Opción A: Descargar APK (Sección Releases)
1. Ve a la sección de **Releases** en GitHub.
2. Descarga el archivo `.apk` más reciente.
3. Instálalo en tu dispositivo Android (asegúrate de permitir "Instalar aplicaciones de fuentes desconocidas" si se solicita).

#### Opción B: Compilar desde el Código Fuente
1. Clona este repositorio:
   ```bash
   git clone https://github.com/tu-usuario/MeisPlayerAndroid.git
   ```
2. Abre el proyecto en **Android Studio** (2024.1+ recomendado).
3. Asegúrate de tener instalado Python 3.11+ en tu computadora para la compilación de Chaquopy.
4. Compila y ejecuta en un emulador o dispositivo Android conectado (`minSdk 24`, Android 7.0+).

---

### Configuración de API de Spotify (Modo API)

Si deseas utilizar la API oficial de Spotify:
1. Ingresa al [Panel de Desarrolladores de Spotify](https://developer.spotify.com/dashboard).
2. Crea una aplicación y copia tu **Client ID** y **Client Secret**.
3. En la configuración de la app en Spotify Dashboard, agrega una URI de Redirección (ej. `http://localhost:8888/callback`).
4. Introduce tu Client ID y Client Secret en la pestaña **Ajustes** de Mei's Player.

---

### Limitaciones Conocidas

* **Modo Desarrollo de Spotify:** Las cuentas en modo desarrollo están limitadas por Spotify a un máximo de 5 correos de usuario autorizados y requieren una cuenta Spotify Premium para el dueño de las API keys.
* **Modo sin API:** La lectura pública depende del formato web de Spotify y puede verse afectada si Spotify modifica dichas páginas.

---

### Descargo de Responsabilidad

Mei's Player ha sido creado únicamente con **fines educativos y de conservación personal de música digital**.
* El desarrollador no se hace responsable del uso indebido que se le dé a este software.
* Esta aplicación no está afiliada, patrocinada ni respaldada por Spotify o YouTube.
* El usuario asume la responsabilidad total de cumplir con los Términos de Servicio de cada plataforma.

---

### Agradecimientos y Proyectos Relacionados

* **Versión de Escritorio:** Visita la versión original en Python: [Mei's Player (PC)](https://github.com/NessunaFiore/MeisPlayer).
* Muchas gracias a Mei, por inspirarme cada día y aportarme la idea para emprender este proyecto, hecho y pensado para ella. Te quiero, te amo y te adoro.
