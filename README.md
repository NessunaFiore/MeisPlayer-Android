# Mei's Player (Android)

![Android](https://img.shields.io/badge/Android-7.0+-green?logo=android)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-purple?logo=kotlin)
![Compose](https://img.shields.io/badge/Jetpack-Compose-blue?logo=android)
![Media3](https://img.shields.io/badge/Media3-ExoPlayer-orange)
![Python](https://img.shields.io/badge/Python-3.11_(Chaquopy)-yellow?logo=python)
![License](https://img.shields.io/badge/License-MIT-green)
[![PC Version](https://img.shields.io/badge/Desktop_Version-GitHub-blue?logo=github)](https://github.com/NessunaFiore/MeisPlayer)
[![Ko-fi](https://img.shields.io/badge/Ko--fi-Support-ff5e5b?logo=ko-fi)](https://ko-fi.com/xannystar)

**[Español](#español) | [English](#english)**

### 🌐 [meisplayer.pages.dev](https://meisplayer.pages.dev)

> [!IMPORTANT]
> **Español:** [meisplayer.pages.dev](https://meisplayer.pages.dev) es nuestra única página oficial. MeisPlayer es gratis: si alguien te lo vende, no lo compres ni lo instales, porque no es una copia oficial y podría estar modificada. Descárgalo solo desde nuestra página o desde las Releases de NessunaFiore en GitHub.
>
> **English:** [meisplayer.pages.dev](https://meisplayer.pages.dev) is our only official website. MeisPlayer is free: if someone tries to sell it to you, don't buy or install it, because it isn't an official copy and could have been modified. Only download it from our website or from the NessunaFiore Releases on GitHub.

---

## Español

**Mei's Player para Android** es un reproductor de música de código abierto: une la música de tu teléfono con música en línea, letras sincronizadas y descargas. Es la versión móvil de [Mei's Player para PC](https://github.com/NessunaFiore/MeisPlayer).

### Capturas

| Explorar | Buscar | Reproductor |
| :---: | :---: | :---: |
| <img src="docs/screenshots/explorar.jpg" width="240" alt="Explorar"/> | <img src="docs/screenshots/buscar.jpg" width="240" alt="Buscar"/> | <img src="docs/screenshots/reproductor.jpg" width="240" alt="Reproductor"/> |

| Artistas | Ecualizador | Ajustes |
| :---: | :---: | :---: |
| <img src="docs/screenshots/artistas.jpg" width="240" alt="Artistas"/> | <img src="docs/screenshots/ecualizador.jpg" width="240" alt="Ecualizador"/> | <img src="docs/screenshots/ajustes.jpg" width="240" alt="Ajustes"/> |

### Funciones

* **Biblioteca:** canciones, listas, álbumes, artistas y carpetas del dispositivo, con búsqueda y orden. Las fotos de los artistas se buscan solas y se pueden cambiar.
* **Música en línea:** [Audius](https://audius.co) sin cuenta y YouTube Music, que se puede desactivar.
* **Explorar:** tus artistas y el inicio de YouTube Music, con la misma distribución que en PC. El historial se guarda solo en tu teléfono y se puede apagar o borrar.
* **Radio y cola:** radio a partir de cualquier canción. Al terminar la cola se añaden canciones parecidas.
* **Letras sincronizadas:** vista previa bajo la portada, pantalla de karaoke, ajuste de sincronía y archivos `.lrc` propios.
* **Descargas:** por enlace de YouTube o YouTube Music. Reconoce la canción aunque el video tenga otro título y guarda título, artista, álbum, portada y letra.
* **Cuenta de YouTube Music (opcional):** inicio de sesión en la app, elección de perfil y acceso a tus listas.
* **Spotify:** copia tus listas con tu propio Client ID.
* **Ecualizador:** graves, agudos, bandas y 9 preajustes.
* **Apariencia:** 5 temas y uno personalizado con selector de color. En español, inglés, portugués e italiano.
* **Segundo plano:** controles en la notificación, la pantalla de bloqueo y los auriculares.
* **Vincular con la PC:** ver y controlar lo que suena en MeisPlayer de PC y pasar la música de uno a otro, por la red Wi-Fi y sin servidores. Se vincula una vez con un QR.
* **Party en casa:** los invitados escanean un QR y desde una página web en la misma red Wi-Fi agregan, ordenan y quitan canciones.
* **Party online:** una cola compartida entre personas con MeisPlayer, en PC o Android, cada una en su casa. Un servidor pequeño reparte los avisos; la música no pasa por él.
* **Historial de YouTube Music (opcional, apagado):** cuenta lo que escuchas en tu cuenta.

### Instalación

1. Descarga el `.apk` más reciente desde **Releases**.
2. Ábrelo en tu dispositivo (Android 7.0 o superior) y permite instalar aplicaciones de fuentes desconocidas si lo pide.

Si tenías la versión 1.0, la 2 se instala como una aplicación aparte; puedes desinstalar la anterior.

### Compilar

Necesitas Android Studio, el SDK 37 y Python 3.11.

1. Clona el repositorio:
   ```bash
   git clone https://github.com/NessunaFiore/MeisPlayer-Android.git
   ```
2. En `app/build.gradle.kts`, cambia la ruta de `buildPython` por la de tu Python 3.11.
   Opcional: añade `meis.youtubeWebKey=` con la clave web de YouTube a `local.properties` para activar uno de los métodos de respaldo. Sin ella la app funciona con los demás.
3. Compila:
   ```bash
   ./gradlew assembleDebug
   ```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`. Para pasar los tests usa `./gradlew testDebugUnitTest`; con la variable `MEIS_LIVE=1` también se ejecutan los que usan internet.

### Conectar Spotify

1. Crea una aplicación en el [panel de desarrolladores de Spotify](https://developer.spotify.com/dashboard).
2. Añade la URI de redirección `meisplayer://spotify-callback`.
3. En la app, ve a **Configuración → Spotify**, pega el Client ID y conecta. No hace falta el Client Secret.

### Arquitectura

Programación orientada a objetos por capas, con MVVM en las pantallas que cargan datos.

* **`MusicSource`** es la interfaz de los catálogos en línea: la cumplen `AudiusClient` y `YtMusic`, y `MusicCatalog` los reúne.
* **`StreamMethod`** es la clase abstracta de cada forma de obtener el audio. `StreamResolver` las prueba en orden hasta que una responde.
* **Los ViewModel** preparan los datos y las pantallas de Compose solo los dibujan.
* **`AppGraph`** crea los objetos y entrega a cada clase lo que necesita por el constructor.
* **`SecretVault`** guarda sesiones y claves cifradas con el Keystore de Android.

```
app/src/main/java/com/nessunafiore/meisplayer/
  model/  data/                 modelos, base de datos, biblioteca y ajustes
  streaming/source/             catálogos de música
  streaming/method/             formas de obtener el audio
  player/  download/  lyrics/   reproducción, descargas y letras
  spotify/  account/  artists/  taste/
  feature/                      pantallas y sus ViewModel
  core/                         temas, componentes, cifrado y utilidades
  AppGraph.kt                   composición de dependencias
app/src/main/python/meis/       yt-dlp y etiquetas
```

### Limitaciones

* YouTube puede pedir una verificación o rechazar una canción; la app muestra qué falló.
* Audius tiene sobre todo artistas independientes.
* Las descargas conservan el formato original, normalmente `m4a`, sin convertir a MP3.
* Spotify solo se usa para copiar listas: la música se busca en YouTube Music.

### Descargo de responsabilidad

Mei's Player se creó con **fines educativos y de uso personal**. No está afiliado, patrocinado ni respaldado por YouTube, Spotify o Audius. Cada usuario es responsable de cumplir los términos de servicio de cada plataforma y los derechos de autor.

### Agradecimientos

* [yt-dlp](https://github.com/yt-dlp/yt-dlp), [mutagen](https://github.com/quodlibet/mutagen), [Chaquopy](https://chaquo.com/chaquopy/), [Media3](https://github.com/androidx/media), [Coil](https://github.com/coil-kt/coil), [OkHttp](https://github.com/square/okhttp), [LRCLIB](https://lrclib.net), [Audius](https://audius.co) y la documentación de [BgUtils](https://github.com/LuanRT/BgUtils).
* Muchas gracias a Mei, por inspirarme cada día y aportarme la idea para emprender este proyecto, hecho y pensado para ella. Te quiero, te amo y te adoro.

---

## English

**Mei's Player for Android** is an open source music player that brings together the music on your phone, online music, synced lyrics and downloads. It is the mobile version of [Mei's Player for PC](https://github.com/NessunaFiore/MeisPlayer). See the [screenshots](#capturas) above.

### Features

* **Library:** songs, playlists, albums, artists and device folders, with search and sorting. Artist photos are found automatically and can be changed.
* **Online music:** [Audius](https://audius.co) with no account, and YouTube Music, which can be turned off.
* **Explore:** your artists and the YouTube Music home, laid out as on the PC version. Your history stays on your phone and can be turned off or erased.
* **Radio and queue:** start a radio from any song. Similar songs are added when the queue ends.
* **Synced lyrics:** preview under the cover, karaoke screen, sync adjustment and your own `.lrc` files.
* **Downloads:** from YouTube or YouTube Music links. Recognizes the song even if the video has another title, and saves title, artist, album, cover and lyrics.
* **YouTube Music account (optional):** in-app sign-in, profile selection and access to your playlists.
* **Spotify:** copies your playlists using your own Client ID.
* **Equalizer:** bass, treble, bands and 9 presets.
* **Appearance:** 5 themes plus a custom one with a color picker. Available in Spanish, English, Portuguese and Italian.
* **Background playback:** controls in the notification, lock screen and headphones.
* **Link with your PC:** see and control what plays on MeisPlayer for PC and move the music between them, over Wi-Fi and without servers. Pair once with a QR code.
* **Party at home:** guests scan a QR code and add, reorder and remove songs from a web page on the same Wi-Fi network.
* **Online party:** a shared queue between people with MeisPlayer, on PC or Android, each at their own place. A small server passes the notices along; music never goes through it.
* **YouTube Music history (optional, off by default):** counts what you play in your account.

### Installation

1. Download the latest `.apk` from **Releases**.
2. Open it on your device (Android 7.0 or later) and allow installs from unknown sources if asked.

If you had version 1.0, version 2 installs as a separate app; you can uninstall the old one.

### Build

You need Android Studio, SDK 37 and Python 3.11.

1. Clone the repository:
   ```bash
   git clone https://github.com/NessunaFiore/MeisPlayer-Android.git
   ```
2. In `app/build.gradle.kts`, change the `buildPython` path to your own Python 3.11.
   Optional: add `meis.youtubeWebKey=` with YouTube's web key to `local.properties` to enable one of the fallback methods. Without it the app uses the others.
3. Build:
   ```bash
   ./gradlew assembleDebug
   ```

The APK is created at `app/build/outputs/apk/debug/app-debug.apk`. Run the tests with `./gradlew testDebugUnitTest`; setting `MEIS_LIVE=1` also runs the ones that use the internet.

### Connect Spotify

1. Create an app in the [Spotify developer dashboard](https://developer.spotify.com/dashboard).
2. Add the redirect URI `meisplayer://spotify-callback`.
3. In the app, open **Settings → Spotify**, paste the Client ID and connect. No Client Secret is needed.

### Architecture

Layered object-oriented design, with MVVM in the screens that load data. `MusicSource` is the interface for online catalogs, `StreamMethod` is the abstract class for each way of getting the audio, `AppGraph` wires dependencies through constructors, and `SecretVault` encrypts sessions and keys with the Android Keystore. The folder map is in the [Spanish section](#arquitectura).

### Limitations

* YouTube may ask for verification or reject a song; the app shows what failed.
* Audius mostly has independent artists.
* Downloads keep their original format, usually `m4a`, with no MP3 conversion.
* Spotify is only used to copy playlists: the music is found on YouTube Music.

### Disclaimer

Mei's Player was created for **educational and personal use**. It is not affiliated with, sponsored or endorsed by YouTube, Spotify or Audius. Users are responsible for complying with each platform's terms of service and with copyright.

### Acknowledgements

* The projects listed in the [Spanish section](#agradecimientos).
* Many thanks to Mei, for inspiring me every day and giving me the idea to start this project, made and thought for her. I love you, I adore you.
