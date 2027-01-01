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
* **Música en línea:** [Audius](https://audius.co) sin cuenta y YouTube Music.
* **Explorar:** tus artistas y el inicio de YouTube Music, con la misma distribución que en PC. El historial se guarda solo en tu teléfono y se puede apagar o borrar.
* **Radio y cola:** radio a partir de cualquier canción. La cola conserva lo que ya escuchaste y muestra debajo las siguientes recomendaciones, que suenan al terminar.
* **Letras sincronizadas:** vista previa bajo la portada, pantalla de karaoke, ajuste de sincronía y archivos `.lrc` propios.
* **Descargas:** por enlace de YouTube o YouTube Music. Reconoce la canción aunque el video tenga otro título y guarda título, artista, álbum, portada y letra.
* **Cuenta de YouTube Music (opcional):** inicio de sesión en la app, elección de perfil y acceso a tus listas.
* **Spotify:** copia tus listas con tu propio Client ID.
* **Ecualizador:** graves, agudos, bandas y 9 preajustes.
* **Apariencia:** 5 temas y uno personalizado con selector de color. En español, inglés, portugués e italiano.
* **Tema Casete:** una grabadora que reproduce la música de tu teléfono, sin internet salvo para la letra. Está en Configuración, en «Temas personalizados».
* **Tema MP3:** un reproductor de bolsillo con rueda para recorrer tu música, en cuatro colores. Funciona igual que el casete: sin internet salvo para la letra.
* **Segundo plano:** controles en la notificación, la pantalla de bloqueo y los auriculares.
* **Vincular con la PC:** un solo reproductor y una sola cola para los dos: lo que eliges en cualquiera suena donde está la música, se ve y se controla en ambos, y puedes pasarla de uno a otro, por tu Wi-Fi o, desde otra red, por internet con cifrado de extremo a extremo. Se vincula una vez con un QR o un código.
* **Listas sincronizadas:** con la PC vinculada, Favoritos y tus listas se mantienen iguales en los dos, también al borrar. Los archivos de música no se tocan.
* **Party en casa:** los invitados escanean un QR y desde una página web en la misma red Wi-Fi agregan, ordenan y quitan canciones.
* **Party online:** una cola compartida entre personas con MeisPlayer, en PC o Android, cada una en su casa. Un servidor pequeño reparte los avisos; la música no pasa por él.
* **Historial de YouTube Music:** con la sesión iniciada, cuenta lo que escuchas en tu cuenta. Se puede apagar en Ajustes.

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

### Errores

Qué significa cada aviso que puede ver el usuario. El detalle técnico no se muestra: queda en logcat con la etiqueta `MeisStream`.

**Al reproducir**

| Mensaje | Qué significa | Qué hacer |
| :--- | :--- | :--- |
| Sin conexión. Reintentando… | El teléfono no llega a internet. La app insiste sola, cada vez más espaciado. | Nada: el aviso se quita cuando vuelve la conexión. |
| Sin conexión a internet. Revisa tu red y pulsa reproducir. | Se agotaron los intentos automáticos. | Revisar el Wi-Fi o los datos y pulsar reproducir. |
| No se pudo cargar la canción. Inténtalo otra vez en unos segundos. | Hay internet, pero YouTube o Audius no respondieron bien. | Reintentar en unos segundos o probar otra canción. |
| YouTube pide verificar que no eres un robot para esta canción. Prueba con otra o inténtalo más tarde. | YouTube desconfía de esa conexión. Es más común con VPN, emuladores o redes compartidas. | Quitar la VPN, cambiar de red o esperar. |
| YouTube bloquea esta red sin una cuenta. Inicia sesión con Google para reproducir. | Lo mismo que el anterior, pero sin cuenta iniciada. | Iniciar sesión desde el aviso. |
| Esta canción no está disponible para reproducir. | El video es privado, fue borrado, tiene restricción de edad o no se permite en ese país. | Buscar otra versión de la canción. |
| No se pudo reproducir la canción. | Falló por un motivo que la app no reconoce. | Reintentar. Si se repite, abrir un issue con el nombre de la canción. |

**Al copiar listas de Spotify**

| Mensaje | Qué significa | Qué hacer |
| :--- | :--- | :--- |
| Spotify no dio permiso. La cuenta que creó la app necesita Premium, y la tuya debe estar en «User Management» de esa app. | Spotify rechazó la cuenta, normalmente porque falta Premium o permiso. | Añadir la cuenta en «User Management» o usar el modo sin claves. |
| Spotify no aceptó la conexión. Desconecta en Ajustes y vuelve a poner tu Client ID. | La conexión caducó o el Client ID no es correcto. | Desconectar y volver a conectar. |
| Esa lista es privada o ya no existe. | Spotify no deja ver esa lista. | Hacerla pública en Spotify. |
| No hay conexión con Spotify. Revisa tu internet. | No se llegó a Spotify. | Revisar internet. |
| Demasiadas peticiones seguidas. Espera unos minutos. | Spotify limitó las peticiones por un rato. | Esperar unos minutos. |
| Ese no es un enlace de Spotify. Cópialo desde Compartir → Copiar enlace. | Lo pegado no es un enlace de una lista. | Copiarlo desde Compartir. |
| Spotify no respondió bien. Inténtalo de nuevo. | Spotify respondió con un error propio. | Reintentar más tarde. |

**PC, party y actualizaciones**

| Mensaje | Qué significa | Qué hacer |
| :--- | :--- | :--- |
| No se encontró ninguna PC. Escribe la dirección que muestra la PC. | No hay ninguna PC con MeisPlayer visible en esa red. | Usar la misma red o escribir la dirección. |
| El código no es correcto o ya caducó. Genera otro en la PC. | El código de vínculo está mal escrito o caducó. | Generar otro en la PC. |
| No se pudo conectar con la PC. Revisa que las dos estén en la misma red. | Se encontró la PC, pero no respondió. | Revisar la red y el firewall de la PC. |
| Ese código no existe o la party ya terminó. | El código de la party no existe o ya terminó. | Pedir uno nuevo. |
| No se pudo conectar. Revisa tu internet. | No se llegó al servidor de la party. | Revisar internet. |
| Se perdió la conexión con la party. | Se cortó la party y no se pudo volver a entrar. | Entrar otra vez con el código. |
| No se pudo actualizar. Inténtalo de nuevo. | Falló la descarga o la instalación de la versión nueva. | Reintentar o bajar el APK desde Releases. |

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
* **Online music:** [Audius](https://audius.co) with no account, and YouTube Music.
* **Explore:** your artists and the YouTube Music home, laid out as on the PC version. Your history stays on your phone and can be turned off or erased.
* **Radio and queue:** start a radio from any song. The queue keeps what you already played and shows the next recommendations below it, which play when it ends.
* **Synced lyrics:** preview under the cover, karaoke screen, sync adjustment and your own `.lrc` files.
* **Downloads:** from YouTube or YouTube Music links. Recognizes the song even if the video has another title, and saves title, artist, album, cover and lyrics.
* **YouTube Music account (optional):** in-app sign-in, profile selection and access to your playlists.
* **Spotify:** copies your playlists using your own Client ID.
* **Equalizer:** bass, treble, bands and 9 presets.
* **Appearance:** 5 themes plus a custom one with a color picker. Available in Spanish, English, Portuguese and Italian.
* **Cassette theme:** a tape recorder that plays the music on your phone, offline except for lyrics. Find it in Settings, under “Custom themes”.
* **MP3 theme:** a pocket player with a wheel to browse your music, in four colors. Like the cassette, it works offline except for lyrics.
* **Background playback:** controls in the notification, lock screen and headphones.
* **Link with your PC:** one player and one queue for both: whatever you pick on either plays where the music is, both show and control it, and you can move it between them, over your Wi-Fi or, from another network, over the internet with end-to-end encryption. Pair once with a QR code or a code.
* **Synced playlists:** with your PC linked, Favorites and your playlists stay the same on both, including deletions. Music files are never touched.
* **Party at home:** guests scan a QR code and add, reorder and remove songs from a web page on the same Wi-Fi network.
* **Online party:** a shared queue between people with MeisPlayer, on PC or Android, each at their own place. A small server passes the notices along; music never goes through it.
* **YouTube Music history:** when signed in, counts what you play in your account. It can be turned off in Settings.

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

### Errors

What each notice shown to the user means. The technical detail isn't displayed: it goes to logcat under the `MeisStream` tag.

**Playback**

| Message | Meaning | What to do |
| :--- | :--- | :--- |
| No connection. Retrying… | The phone can't reach the internet. The app keeps trying, waiting longer each time. | Nothing: the notice goes away when the connection returns. |
| No internet connection. Check your network and press play. | The automatic attempts ran out. | Check Wi-Fi or mobile data and press play. |
| The song couldn't be loaded. Try again in a few seconds. | There is internet, but YouTube or Audius didn't answer properly. | Retry in a few seconds or try another song. |
| YouTube is asking to verify you're not a robot for this song. Try another one or retry later. | YouTube distrusts that connection. More common with VPNs, emulators or shared networks. | Turn off the VPN, switch networks or wait. |
| YouTube blocks this network without an account. Sign in with Google to play. | Same as above, but with no account signed in. | Sign in from the notice. |
| This song isn't available to play. | The video is private, deleted, age-restricted or not allowed in that country. | Look for another version of the song. |
| The song couldn't be played. | It failed for a reason the app doesn't recognize. | Retry. If it keeps happening, open an issue with the song's name. |

**Copying Spotify playlists**

| Message | Meaning | What to do |
| :--- | :--- | :--- |
| Spotify denied permission. The account that created the app needs Premium, and yours must be in that app's “User Management”. | Spotify refused the account, usually because Premium or permission is missing. | Add the account in "User Management" or use the mode without keys. |
| Spotify did not accept the connection. Disconnect in Settings and enter your Client ID again. | The connection expired or the Client ID is wrong. | Disconnect and connect again. |
| That playlist is private or no longer exists. | Spotify doesn't allow access to that playlist. | Make it public on Spotify. |
| Can't reach Spotify. Check your internet connection. | Spotify couldn't be reached. | Check the internet connection. |
| Too many requests in a row. Wait a few minutes. | Spotify limited the requests for a while. | Wait a few minutes. |
| That is not a Spotify link. Copy it from Share → Copy link. | What was pasted isn't a playlist link. | Copy it from Share. |
| Spotify did not respond properly. Try again. | Spotify answered with an error of its own. | Retry later. |

**PC, party and updates**

| Message | Meaning | What to do |
| :--- | :--- | :--- |
| No PC was found. Type the address shown on the PC. | No PC with MeisPlayer is visible on that network. | Use the same network or type the address. |
| The code is wrong or has expired. Create another one on the PC. | The pairing code is mistyped or expired. | Create a new one on the PC. |
| Could not connect to the PC. Check that both are on the same network. | The PC was found but didn't answer. | Check the network and the PC's firewall. |
| That code doesn't exist or the party is over. | The party code doesn't exist or the party ended. | Ask for a new one. |
| Couldn't connect. Check your internet. | The party server couldn't be reached. | Check the internet connection. |
| The connection to the party was lost. | The party was cut off and couldn't be rejoined. | Join again with the code. |
| The update failed. Try again. | Downloading or installing the new version failed. | Retry or get the APK from Releases. |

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
