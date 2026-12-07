#puente(android)
import os
import json
import threading
from Downloader import (
    MusicDownloader,
    MODO_API,
    MODO_SIN_API,
    SpotifyNoAutorizado,
    guardar_modo_spotify,
    obtener_ruta_config,
    obtener_modo_spotify,
    estado_spotify_autorizado,
    iniciar_autorizacion_spotify,
    esperar_autorizacion_spotify,
    cancelar_autorizacion_spotify,
    cerrar_sesion_spotify,
)

try:
    from DownloaderYT import MusicDownloaderYT
except Exception:  # el modo YouTube queda deshabilitado si el módulo no carga
    MusicDownloaderYT = None

_lock = threading.Lock()
_descargadores = {}
_descargador_yt = None


def _obtener_descargador(modo):
    """
    Crea cada MusicDownloader UNA sola vez. Antes se creaba uno nuevo por canción
    (cada YTMusic() hace peticiones de red al iniciar y la caché se perdía), y eso
    hacía la descarga mucho más lenta.
    """
    clave = MODO_API if modo == MODO_API else MODO_SIN_API
    with _lock:
        descargador = _descargadores.get(clave)
        if descargador is None:
            descargador = MusicDownloader(mode=clave)
            _descargadores[clave] = descargador
        return descargador


def _obtener_descargador_yt():
    global _descargador_yt
    if MusicDownloaderYT is None:
        raise RuntimeError("El módulo de YouTube no está disponible.")
    with _lock:
        if _descargador_yt is None:
            _descargador_yt = MusicDownloaderYT()
        return _descargador_yt


def _es_youtube(url):
    return "youtube.com" in url or "youtu.be" in url


def _leer_config():
    path = obtener_ruta_config()
    if os.path.exists(path):
        try:
            with open(path, "r", encoding="utf-8") as f:
                config = json.load(f)
                if isinstance(config, dict):
                    return config
        except Exception:
            pass
    return {}


# ----------------------------------------------------------------- configuración
def obtener_configuracion_actual():
    config = _leer_config()
    return json.dumps({
        "modo": obtener_modo_spotify(),
        "client_id": config.get("CLIENT_ID", ""),
        "client_secret": config.get("CLIENT_SECRET", ""),
    })


def guardar_configuracion(modo, client_id, client_secret):
    try:
        anterior = _leer_config().get("CLIENT_ID", "")
        guardar_modo_spotify(modo)
        config = _leer_config()
        if client_id:
            config["CLIENT_ID"] = client_id
        if client_secret:
            config["CLIENT_SECRET"] = client_secret
        with open(obtener_ruta_config(), "w", encoding="utf-8") as f:
            json.dump(config, f, indent=4)

        # Si cambió el Client ID, la autorización anterior ya no sirve.
        if client_id and client_id != anterior:
            cerrar_sesion_spotify()

        with _lock:
            _descargadores.clear()  # para que el nuevo modo/llaves se apliquen
        return json.dumps({"ok": True})
    except Exception as e:
        return json.dumps({"ok": False, "error": str(e)})


# ----------------------------------------------------------------- autorización de Spotify
def estado_spotify():
    try:
        return json.dumps({"autorizado": bool(estado_spotify_autorizado())})
    except Exception:
        return json.dumps({"autorizado": False})


def iniciar_autorizacion():
    """Devuelve la URL que la app debe abrir en el navegador."""
    try:
        return json.dumps({"ok": True, "url": iniciar_autorizacion_spotify()})
    except Exception as e:
        return json.dumps({"ok": False, "error": str(e)})


def esperar_autorizacion(timeout_s=120):
    """Bloquea hasta que Spotify redirige de vuelta a la app (o se agota el tiempo)."""
    try:
        esperar_autorizacion_spotify(int(timeout_s))
        return json.dumps({"ok": True})
    except Exception as e:
        return json.dumps({"ok": False, "error": str(e)})


def cancelar_autorizacion():
    try:
        cancelar_autorizacion_spotify()
    except Exception:
        pass
    return json.dumps({"ok": True})


def cerrar_sesion():
    try:
        cerrar_sesion_spotify()
        return json.dumps({"ok": True})
    except Exception as e:
        return json.dumps({"ok": False, "error": str(e)})


# ----------------------------------------------------------------- búsqueda y descarga
def buscar(url, modo=None):
    try:
        if _es_youtube(url):
            canciones = _obtener_descargador_yt().search_songs(url)
            portada_yt = None
            for cancion in canciones:
                if cancion.get("cover_url"):
                    portada_yt = cancion["cover_url"]
                    break
            return json.dumps({
                "ok": True,
                "data": {
                    "type": "youtube",
                    "title": "Video de YouTube",
                    "cover_url": portada_yt,
                    "songs": canciones,
                },
            })

        descargador = _obtener_descargador(modo)
        resultado = descargador.search_songs(url)

        if isinstance(resultado, dict) and "songs" in resultado:
            canciones = resultado["songs"]
            tipo = resultado.get("type", "playlist")
            titulo = resultado.get("title") or f"{tipo.capitalize()} de Spotify"
            portada = resultado.get("cover_url")
        elif isinstance(resultado, list):
            canciones = resultado
            tipo = descargador.scraper_sin_api.spotify_resource_from_url(url)[0] or "playlist"
            titulo = f"{tipo.capitalize()} de Spotify"
            portada = None
        else:
            return json.dumps({"ok": False, "error": "Formato no reconocido."})

        if not canciones:
            return json.dumps({"ok": False, "error": "No se encontraron canciones en el enlace."})

        if tipo == "track":
            # Una sola canción: se completan artista, duración y portada ya en la búsqueda.
            try:
                descargador.enriquecer_cancion(canciones[0], completo=False)
            except Exception:
                pass
            titulo = canciones[0]["name"]
            portada = canciones[0].get("cover_url") or portada

        return json.dumps({
            "ok": True,
            "data": {"type": tipo, "title": titulo, "cover_url": portada, "songs": canciones},
        })
    except SpotifyNoAutorizado as e:
        return json.dumps({"ok": False, "error": str(e), "requiere_autorizacion": True})
    except Exception as e:
        return json.dumps({"ok": False, "error": str(e)})


def preparar_cancion(cancion_json, completo=True):
    """
    Completa los metadatos de una canción (artista, álbum, año, portada, duración).
    completo=False -> rápido, para la vista previa. completo=True -> al descargar.
    """
    try:
        cancion = json.loads(cancion_json)
        if not _es_youtube(cancion.get("url", "")):
            _obtener_descargador(MODO_SIN_API).enriquecer_cancion(cancion, completo=bool(completo))
        cancion["cover_candidatos"] = MusicDownloader.candidatos_portada(cancion.get("cover_url"))
        return json.dumps({"ok": True, "cancion": cancion})
    except Exception as e:
        return json.dumps({"ok": False, "error": str(e)})


def descargar_audio(cancion_json, carpeta_destino):
    """Descarga solo el audio crudo (la conversión y los metadatos los hace la app con FFmpeg)."""
    descargador = None
    try:
        cancion = json.loads(cancion_json)
        if _es_youtube(cancion.get("url", "")):
            descargador = _obtener_descargador_yt()
        else:
            descargador = _obtener_descargador(MODO_SIN_API)

        ruta = descargador.descargar_audio_crudo(cancion, carpeta_destino)
        if ruta:
            return json.dumps({"ok": True, "ruta_cruda": ruta})
        return json.dumps({"ok": False, "error": descargador.last_error or "No se pudo descargar el audio."})
    except Exception as e:
        return json.dumps({"ok": False, "error": str(e)})


def verificar_cancion_existente(cancion_json, carpeta_destino):
    """
    Inspecciona archivos .mp3/.m4a en carpeta_destino usando mutagen
    para comprobar si los metadatos (título y artista) ya existen.
    """
    try:
        cancion = json.loads(cancion_json)
        target_name = (cancion.get("name") or "").strip().lower()
        target_artist = (cancion.get("artist") or "").strip().lower()

        if not target_name or not os.path.exists(carpeta_destino):
            return json.dumps({"existe": False})

        import mutagen

        for f in os.listdir(carpeta_destino):
            if not (f.endswith(".mp3") or f.endswith(".m4a")):
                continue
            filepath = os.path.join(carpeta_destino, f)
            try:
                audio = mutagen.File(filepath)
                if audio is None or not audio.tags:
                    continue
                title = ""
                artist = ""
                if f.endswith(".mp3"):
                    title = str(audio.tags.get("TIT2", "")).strip().lower()
                    artist = str(audio.tags.get("TPE1", "")).strip().lower()
                elif f.endswith(".m4a"):
                    title = str(audio.tags.get("©nam", [""])[0]).strip().lower()
                    artist = str(audio.tags.get("©ART", [""])[0]).strip().lower()

                if title and target_name in title and (not target_artist or target_artist in artist):
                    return json.dumps({"existe": True, "ruta": filepath, "archivo": f})
            except Exception:
                continue

        return json.dumps({"existe": False})
    except Exception as e:
        return json.dumps({"existe": False, "error": str(e)})


def buscar_letra(artista, titulo, duracion_ms=0):
    """Devuelve la letra sincronizada (formato LRC) o '' si no hay."""
    try:
        import requests

        cabeceras = {"User-Agent": "MeiPlayerAndroid/1.0"}
        duracion = int(duracion_ms or 0) // 1000
        artista_valido = bool(artista) and artista.strip().lower() != "desconocido"

        # 1) Coincidencia exacta por artista + título + duración
        if artista_valido and duracion > 0:
            respuesta = requests.get(
                "https://lrclib.net/api/get",
                params={"artist_name": artista, "track_name": titulo, "duration": duracion},
                headers=cabeceras,
                timeout=8,
            )
            if respuesta.status_code == 200:
                letra = (respuesta.json() or {}).get("syncedLyrics")
                if letra:
                    return letra

        # 2) Búsqueda general (los parámetros se codifican bien, a diferencia de armar la URL a mano)
        consulta = f"{artista} {titulo}" if artista_valido else titulo
        respuesta = requests.get(
            "https://lrclib.net/api/search",
            params={"q": consulta},
            headers=cabeceras,
            timeout=8,
        )
        if respuesta.status_code == 200:
            con_letra = [i for i in (respuesta.json() or []) if i.get("syncedLyrics")]
            if duracion > 0:
                cercanos = [i for i in con_letra if abs(float(i.get("duration") or 0) - duracion) <= 5]
                if cercanos:
                    return cercanos[0]["syncedLyrics"]
            if con_letra:
                return con_letra[0]["syncedLyrics"]
        return ""
    except Exception:
        return ""