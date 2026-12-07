#Downloader.py (Android)
import spotipy
import os
import re
import glob
import json
import time
import base64
import hashlib
import secrets
import difflib
import tempfile
import threading
import urllib.error
import urllib.request
import yt_dlp
from http.server import BaseHTTPRequestHandler, HTTPServer
from urllib.parse import urlencode, urlparse, parse_qs
from ytmusicapi import YTMusic
from ScrapingSinApi import ScrapingSinApi

# Debe estar registrada tal cual en el panel de Spotify for Developers (la misma de la versión PC).
REDIRECT_URI = "http://127.0.0.1:8080/callback"
PUERTO_AUTORIZACION = 8080
SCOPE_SPOTIFY = "playlist-read-private"
MODO_API = "api"
MODO_SIN_API = "scraping"
ARTISTA_DESCONOCIDO = "desconocido"
_SIN_CACHE = object()
_directorio_datos = None


def obtener_directorio_datos():
    """
    Carpeta privada y escribible de la app. En Android 'ANDROID_DATA' apunta a /data,
    que la app NO puede escribir, por eso el config.json nunca se guardaba.
    """
    global _directorio_datos
    if _directorio_datos:
        return _directorio_datos

    candidatos = []
    try:
        from com.chaquo.python import Python
        candidatos.append(str(Python.getPlatform().getApplication().getFilesDir().getAbsolutePath()))
    except Exception:
        pass
    for variable in ("HOME", "TMPDIR"):
        if os.environ.get(variable):
            candidatos.append(os.environ[variable])
    candidatos.append(tempfile.gettempdir())

    for candidato in candidatos:
        try:
            os.makedirs(candidato, exist_ok=True)
            if os.access(candidato, os.W_OK):
                _directorio_datos = candidato
                return candidato
        except Exception:
            continue
    return os.path.abspath(".")


def obtener_ruta_config():
    return os.path.join(obtener_directorio_datos(), "config.json")


def _leer_config():
    try:
        with open(obtener_ruta_config(), "r", encoding="utf-8") as archivo:
            config = json.load(archivo)
            return config if isinstance(config, dict) else {}
    except Exception:
        return {}


def obtener_modo_spotify():
    config_path = obtener_ruta_config()
    if not os.path.exists(config_path):
        return MODO_SIN_API
    try:
        with open(config_path, "r", encoding="utf-8") as config_file:
            config = json.load(config_file)
            mode = config.get("SPOTIFY_MODE", MODO_SIN_API)
            return mode if mode in (MODO_API, MODO_SIN_API) else MODO_SIN_API
    except Exception:
        return MODO_SIN_API


def guardar_modo_spotify(mode):
    if mode not in (MODO_API, MODO_SIN_API):
        raise ValueError("El modo de Spotify indicado no es válido.")
    config_path = obtener_ruta_config()
    config = {}
    if os.path.exists(config_path):
        try:
            with open(config_path, "r", encoding="utf-8") as config_file:
                config = json.load(config_file)
        except Exception:
            pass
    config["SPOTIFY_MODE"] = mode
    with open(config_path, "w", encoding="utf-8") as config_file:
        json.dump(config, config_file, indent=4)


# ======================================================================
#  Autorización de Spotify (Authorization Code con PKCE)
#
#  En Android no se puede usar SpotifyOAuth (no hay navegador desde Python).
#  El flujo es: la app abre el navegador con la URL de autorización, Spotify
#  redirige a http://127.0.0.1:8080/callback y un mini servidor local
#  (levantado aquí, dentro de la propia app) recoge el código y lo cambia por
#  un token. PKCE no necesita el Client Secret.
# ======================================================================
class SpotifyNoAutorizado(Exception):
    """Falta autorizar la app (o la autorización fue revocada)."""


_auth_lock = threading.Lock()
_auth_estado = None


def _ruta_token():
    return os.path.join(obtener_directorio_datos(), ".spotify_token.json")


def _leer_token():
    try:
        with open(_ruta_token(), "r", encoding="utf-8") as archivo:
            datos = json.load(archivo)
            return datos if isinstance(datos, dict) else None
    except Exception:
        return None


def _guardar_token(datos):
    with open(_ruta_token(), "w", encoding="utf-8") as archivo:
        json.dump(datos, archivo)


def cerrar_sesion_spotify():
    """Borra el token guardado (hay que volver a autorizar)."""
    try:
        os.remove(_ruta_token())
    except OSError:
        pass


def _pedir_token(parametros):
    solicitud = urllib.request.Request(
        "https://accounts.spotify.com/api/token",
        data=urlencode(parametros).encode("utf-8"),
        headers={"Content-Type": "application/x-www-form-urlencoded"},
    )
    try:
        with urllib.request.urlopen(solicitud, timeout=15) as respuesta:
            return json.loads(respuesta.read().decode("utf-8"))
    except urllib.error.HTTPError as error:
        detalle = error.read().decode("utf-8", errors="replace")[:200]
        raise RuntimeError(f"Spotify rechazó la solicitud de token (HTTP {error.code}): {detalle}") from error
    except urllib.error.URLError as error:
        raise RuntimeError(f"No se pudo conectar con Spotify: {error.reason}") from error


class GestorTokenSpotify:
    """Administrador de token compatible con spotipy (auth_manager). Renueva el token solo."""

    def __init__(self, client_id):
        self.client_id = client_id

    def autorizado(self):
        token = _leer_token()
        return bool(
            token
            and token.get("client_id") == self.client_id
            and token.get("refresh_token")
        )

    def get_access_token(self, as_dict=True, check_cache=True):
        token = _leer_token()
        if (
                not token
                or token.get("client_id") != self.client_id
                or not token.get("refresh_token")
        ):
            raise SpotifyNoAutorizado("Falta autorizar la app en Spotify.")

        if float(token.get("expires_at", 0)) - 60 <= time.time():
            try:
                respuesta = _pedir_token({
                    "grant_type": "refresh_token",
                    "refresh_token": token["refresh_token"],
                    "client_id": self.client_id,
                })
            except RuntimeError as error:
                if "invalid_grant" in str(error):
                    cerrar_sesion_spotify()
                    raise SpotifyNoAutorizado("La autorización de Spotify caducó o fue revocada.") from error
                raise
            token["access_token"] = respuesta["access_token"]
            token["refresh_token"] = respuesta.get("refresh_token") or token["refresh_token"]
            token["expires_at"] = time.time() + int(respuesta.get("expires_in", 3600))
            _guardar_token(token)

        return token if as_dict else token["access_token"]


def estado_spotify_autorizado():
    client_id = _leer_config().get("CLIENT_ID")
    return bool(client_id) and GestorTokenSpotify(client_id).autorizado()


def _cancelar_autorizacion_pendiente_locked():
    global _auth_estado
    if _auth_estado is not None:
        _auth_estado["cancelado"] = True
        try:
            _auth_estado["servidor"].server_close()
        except Exception:
            pass
        _auth_estado = None


def cancelar_autorizacion_spotify():
    with _auth_lock:
        _cancelar_autorizacion_pendiente_locked()


_PAGINA_OK = (
    "<html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'>"
    "<title>Mei's Player</title></head>"
    "<body style='font-family:sans-serif;text-align:center;padding:48px 16px'>"
    "<h2>Autorización completada</h2><p>Ya puedes volver a la aplicación.</p></body></html>"
)
_PAGINA_ERROR = (
    "<html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'>"
    "<title>Mei's Player</title></head>"
    "<body style='font-family:sans-serif;text-align:center;padding:48px 16px'>"
    "<h2>No se pudo autorizar</h2><p>Vuelve a la aplicación e inténtalo de nuevo.</p></body></html>"
)


def iniciar_autorizacion_spotify():
    """
    Prepara el servidor local de retorno y devuelve la URL que hay que abrir en el navegador.
    Después hay que llamar a esperar_autorizacion_spotify().
    """
    global _auth_estado
    client_id = _leer_config().get("CLIENT_ID")
    if not client_id:
        raise ValueError("Guarda primero el Client ID de Spotify en Ajustes.")

    with _auth_lock:
        _cancelar_autorizacion_pendiente_locked()

        verificador = secrets.token_urlsafe(64)
        desafio = base64.urlsafe_b64encode(
            hashlib.sha256(verificador.encode("ascii")).digest()
        ).rstrip(b"=").decode("ascii")
        estado = secrets.token_urlsafe(16)
        resultado = {"code": None, "error": None}

        class _Manejador(BaseHTTPRequestHandler):
            def do_GET(self):
                ruta = urlparse(self.path)
                if ruta.path != "/callback":
                    self.send_response(404)
                    self.end_headers()
                    return
                params = parse_qs(ruta.query)
                if params.get("state", [None])[0] != estado:
                    resultado["error"] = "state_invalido"
                elif params.get("error"):
                    resultado["error"] = params["error"][0]
                elif params.get("code"):
                    resultado["code"] = params["code"][0]
                else:
                    resultado["error"] = "sin_codigo"

                pagina = _PAGINA_OK if resultado["code"] else _PAGINA_ERROR
                cuerpo = pagina.encode("utf-8")
                self.send_response(200)
                self.send_header("Content-Type", "text/html; charset=utf-8")
                self.send_header("Content-Length", str(len(cuerpo)))
                self.end_headers()
                self.wfile.write(cuerpo)

            def log_message(self, formato, *args):
                pass

        try:
            servidor = HTTPServer(("127.0.0.1", PUERTO_AUTORIZACION), _Manejador)
        except OSError as error:
            raise RuntimeError(
                f"No se pudo abrir el puerto {PUERTO_AUTORIZACION} para recibir la autorización: {error}"
            ) from error

        _auth_estado = {
            "servidor": servidor,
            "resultado": resultado,
            "verificador": verificador,
            "client_id": client_id,
            "cancelado": False,
        }

    return "https://accounts.spotify.com/authorize?" + urlencode({
        "client_id": client_id,
        "response_type": "code",
        "redirect_uri": REDIRECT_URI,
        "scope": SCOPE_SPOTIFY,
        "code_challenge_method": "S256",
        "code_challenge": desafio,
        "state": estado,
    })


def esperar_autorizacion_spotify(timeout=120):
    """Bloquea hasta que Spotify redirige a la app (o se agota el tiempo) y guarda el token."""
    global _auth_estado
    with _auth_lock:
        estado = _auth_estado
    if estado is None:
        raise RuntimeError("No hay una autorización en curso.")

    servidor = estado["servidor"]
    resultado = estado["resultado"]
    limite = time.time() + float(timeout)

    try:
        servidor.timeout = 1
        while (
                time.time() < limite
                and not estado["cancelado"]
                and not resultado["code"]
                and not resultado["error"]
        ):
            servidor.handle_request()
    except Exception:
        # El socket se cerró desde otra autorización o cancelación.
        estado["cancelado"] = True
    finally:
        with _auth_lock:
            if _auth_estado is estado:
                _auth_estado = None
        try:
            servidor.server_close()
        except Exception:
            pass

    if estado["cancelado"]:
        raise RuntimeError("La autorización fue cancelada.")
    if resultado["error"]:
        if resultado["error"] == "access_denied":
            raise RuntimeError("Rechazaste la autorización en Spotify.")
        raise RuntimeError(f"Spotify devolvió un error de autorización: {resultado['error']}")
    if not resultado["code"]:
        raise RuntimeError("Se agotó el tiempo de espera para autorizar en Spotify.")

    respuesta = _pedir_token({
        "grant_type": "authorization_code",
        "code": resultado["code"],
        "redirect_uri": REDIRECT_URI,
        "client_id": estado["client_id"],
        "code_verifier": estado["verificador"],
    })
    _guardar_token({
        "client_id": estado["client_id"],
        "access_token": respuesta["access_token"],
        "refresh_token": respuesta.get("refresh_token", ""),
        "expires_at": time.time() + int(respuesta.get("expires_in", 3600)),
    })
    return True


# ======================================================================
#  Descargador
# ======================================================================
class MusicDownloader:
    def __init__(self, mode=None):
        self.last_error = None
        config = _leer_config()

        self.mode = mode or obtener_modo_spotify()
        if self.mode == MODO_API and not config.get("CLIENT_ID"):
            self.mode = MODO_SIN_API

        self.sp = None
        if self.mode == MODO_API:
            try:
                self.sp = spotipy.Spotify(
                    auth_manager=GestorTokenSpotify(config["CLIENT_ID"]),
                    requests_timeout=20,
                    retries=3,
                )
            except Exception:
                self.sp = None
                self.mode = MODO_SIN_API

        self.scraper_sin_api = ScrapingSinApi()
        self.ytmusic = YTMusic()
        self._ytmusic_album_cache = {}
        self._ytmusic_result_cache = {}
        self._ytmusic_lock = threading.Lock()

    # ------------------------------------------------------------- Spotify
    @staticmethod
    def _primera_imagen(images):
        for imagen in images or []:
            if isinstance(imagen, dict) and imagen.get("url"):
                return imagen["url"]
        return None

    def search_songs(self, url):
        """Devuelve siempre un dict {type, title, cover_url, songs}."""
        if self.mode == MODO_SIN_API or self.sp is None:
            return self.scraper_sin_api.search_songs(url)

        resource_type, resource_id = self.scraper_sin_api.spotify_resource_from_url(url)

        if resource_type == "playlist":
            titulo, portada = "Playlist de Spotify", None
            try:
                info = self.sp.playlist(resource_id, fields="name,images")
                titulo = info.get("name") or titulo
                portada = self._primera_imagen(info.get("images"))
            except SpotifyNoAutorizado:
                raise
            except Exception:
                pass

            results = self.sp.playlist_items(resource_id)
            tracks = results["items"]
            while results["next"]:
                time.sleep(1.5)
                results = self.sp.next(results)
                tracks.extend(results["items"])
            songs = [
                song for item in tracks
                if (item.get("track") or item.get("item"))
                   and (song := self._spotify_track_to_song(item.get("track") or item.get("item")))
            ]
            return {"type": "playlist", "title": titulo, "cover_url": portada, "songs": songs}

        if resource_type == "album":
            album = self.sp.album(resource_id)
            results = self.sp.album_tracks(resource_id)
            tracks = results["items"]
            while results["next"]:
                time.sleep(1.5)
                results = self.sp.next(results)
                tracks.extend(results["items"])
            songs = []
            for track in tracks:
                track_with_album = dict(track)
                track_with_album["album"] = album
                song = self._spotify_track_to_song(track_with_album)
                if song:
                    songs.append(song)
            return {
                "type": "album",
                "title": album.get("name") or "Álbum de Spotify",
                "cover_url": self._primera_imagen(album.get("images")),
                "songs": songs,
            }

        if resource_type == "track":
            track = self.sp.track(resource_id)
            song = self._spotify_track_to_song(track) if track else None
            return {
                "type": "track",
                "title": song["name"] if song else "Canción de Spotify",
                "cover_url": song.get("cover_url") if song else None,
                "songs": [song] if song else [],
            }
        return {"type": "playlist", "title": "Spotify", "cover_url": None, "songs": []}

    @staticmethod
    def _spotify_track_to_song(track):
        try:
            duration_ms = track.get("duration_ms", 0)
            duration_seconds = duration_ms // 1000
            minutes, seconds = divmod(duration_seconds, 60)
            album_info = track.get("album", {})
            images = album_info.get("images", [])
            release_date = album_info.get("release_date", "")
            return {
                "name": track.get("name", "Desconocido"),
                "artist": (track["artists"][0]["name"] if track.get("artists") else "Desconocido"),
                "url": track.get("external_urls", {}).get("spotify", ""),
                "album": album_info.get("name", "Desconocido"),
                "duration_ms": duration_ms,
                "duration_str": f"{minutes}:{seconds:02d}",
                "year": release_date[:4] if release_date else "Desconocido",
                "cover_url": images[0].get("url") if images else None,
            }
        except (KeyError, IndexError, TypeError, AttributeError):
            return None

    # --------------------------------------------------------- utilidades
    @staticmethod
    def _mejor_url_miniatura(thumbnails):
        miniaturas_validas = [t for t in thumbnails or [] if isinstance(t, dict) and t.get("url")]
        if not miniaturas_validas:
            return None
        mejor = max(miniaturas_validas, key=lambda t: (t.get("width", 0) * t.get("height", 0)))
        return mejor["url"]

    @staticmethod
    def _mejorar_url_yt(url):
        """Las miniaturas de YT Music vienen en 60/120 px; googleusercontent permite pedir otro tamaño."""
        if not url:
            return url
        return re.sub(r"=w\d+-h\d+", "=w544-h544", url, count=1)

    @staticmethod
    def candidatos_portada(url):
        """URLs a probar para incrustar la portada, de mejor a peor calidad."""
        if not url:
            return []
        candidatos = []
        mejorada = re.sub(r"ab67616d0000(?:4851|1e02)", "ab67616d0000b273", url)
        if mejorada != url:
            candidatos.append(mejorada)
        candidatos.append(url)
        return candidatos

    @staticmethod
    def _es_metadatos_publicos_sin_api(song_dict):
        source = song_dict.get("metadata_source") or ""
        url = song_dict.get("url", "")
        return source.startswith("spotify_public_") or (
                ("/playlist/" in url or "/album/" in url) and song_dict.get("album") == "Desconocido"
        )

    @staticmethod
    def _artista_desconocido(song_dict):
        artista = (song_dict.get("artist") or "").strip().casefold()
        return not artista or artista == ARTISTA_DESCONOCIDO

    @staticmethod
    def _artista_desde_resultado(resultado):
        for artista in (resultado or {}).get("artists") or []:
            if isinstance(artista, dict) and artista.get("name"):
                return artista["name"]
        return None

    @staticmethod
    def _normalizar_titulo(titulo):
        """Quita (feat. X), [Live], '- Remastered 2011', etc. para comparar títulos."""
        texto = (titulo or "").casefold()
        texto = re.sub(r"[\(\[].*?[\)\]]", " ", texto)
        texto = re.sub(r"\s-\s.*$", " ", texto)
        texto = re.sub(r"\b(feat|ft)\.?\s.*$", " ", texto)
        texto = re.sub(r"[^\w\s]", " ", texto)
        return re.sub(r"\s+", " ", texto).strip()

    def _titulos_similares(self, a, b):
        na, nb = self._normalizar_titulo(a), self._normalizar_titulo(b)
        if not na or not nb:
            return False
        if na == nb:
            return True
        if min(len(na), len(nb)) >= 4 and (na in nb or nb in na):
            return True
        return difflib.SequenceMatcher(None, na, nb).ratio() >= 0.80

    def _resultado_es_confiable(self, song_dict, resultado):
        """Decide si un resultado de YouTube Music corresponde a la canción (tolerante con sufijos)."""
        if not resultado:
            return False
        if self._titulos_similares(song_dict.get("name", ""), resultado.get("title", "")):
            return True

        # Duración casi idéntica + títulos medianamente parecidos
        a = self._normalizar_titulo(song_dict.get("name", ""))
        b = self._normalizar_titulo(resultado.get("title", ""))
        similitud = difflib.SequenceMatcher(None, a, b).ratio()
        duracion = resultado.get("duration_seconds")
        objetivo = (song_dict.get("duration_ms") or 0) / 1000
        return bool(
            duracion is not None
            and objetivo
            and abs(duracion - objetivo) <= 3
            and similitud >= 0.5
        )

    def _completar_portada(self, song_dict):
        """Respaldo: portada oficial de Spotify (oEmbed) si la canción sigue sin ninguna."""
        if song_dict.get("cover_url"):
            return
        track_url = song_dict.get("track_url")
        if not track_url:
            return
        portada = self.scraper_sin_api.portada_de_track(track_url)
        if portada:
            song_dict["cover_url"] = portada

    @staticmethod
    def _nombre_archivo_seguro(texto):
        seguro = re.sub(r'[\\/:*?"<>|\x00-\x1f]', "", texto or "").strip().rstrip(".")
        return (seguro or "audio")[:80]

    # ----------------------------------------------------------- YT Music
    def _ytmusic_cache_key(self, song_dict):
        return (
            song_dict.get("name", "").casefold(),
            song_dict.get("artist", "").casefold(),
            song_dict.get("duration_ms", 0),
        )

    def _buscar_resultado_ytmusic(self, song_dict):
        clave = self._ytmusic_cache_key(song_dict)
        with self._ytmusic_lock:
            if clave in self._ytmusic_result_cache:
                return self._ytmusic_result_cache[clave]

        # Si no se conoce el artista se busca solo por título (sin la palabra "Desconocido").
        if self._artista_desconocido(song_dict):
            consulta = song_dict["name"]
        else:
            consulta = f"{song_dict['artist']} {song_dict['name']}"

        # La búsqueda de red va fuera del lock para poder hacer varias a la vez.
        resultados = self.ytmusic.search(consulta, filter="songs", limit=5) or []
        duracion = (song_dict.get("duration_ms") or 0) / 1000
        elegido = None
        if duracion > 0:
            elegido = next(
                (r for r in resultados
                 if r.get("videoId")
                 and r.get("duration_seconds") is not None
                 and abs(r["duration_seconds"] - duracion) < 10),
                None,
            )
        if elegido is None:
            elegido = next((r for r in resultados if r.get("videoId")), None)

        with self._ytmusic_lock:
            self._ytmusic_result_cache[clave] = elegido
        return elegido

    def _detalles_album(self, album_id):
        with self._ytmusic_lock:
            detalles = self._ytmusic_album_cache.get(album_id, _SIN_CACHE)
        if detalles is not _SIN_CACHE:
            return detalles
        try:
            detalles = self.ytmusic.get_album(album_id)
        except Exception as error:
            print(f"Aviso: no se pudieron obtener los detalles del álbum {album_id}: {error}")
            detalles = None
        with self._ytmusic_lock:
            self._ytmusic_album_cache[album_id] = detalles
        return detalles

    def _actualizar_metadatos_desde_ytmusic(self, song_dict, resultado, completo=True):
        album_resultado = resultado.get("album") or {}
        album = album_resultado.get("name") if isinstance(album_resultado, dict) else None
        album_id = album_resultado.get("id") if isinstance(album_resultado, dict) else None
        year = resultado.get("year") or resultado.get("release_year")
        cover_yt = self._mejorar_url_yt(self._mejor_url_miniatura(resultado.get("thumbnails")))

        # completo=True (al descargar) consulta el álbum para obtener año y portada grande.
        if completo and album_id:
            detalles = self._detalles_album(album_id)
            if isinstance(detalles, dict):
                album = detalles.get("title") or album
                year = detalles.get("year") or year
                cover_yt = self._mejorar_url_yt(
                    self._mejor_url_miniatura(detalles.get("thumbnails"))
                ) or cover_yt

        # El artista que no pudo dar el scraping se toma de YouTube Music.
        if self._artista_desconocido(song_dict):
            artista = self._artista_desde_resultado(resultado)
            if artista:
                song_dict["artist"] = artista

        # Duración (los tracks sueltos del scraping no la traen).
        if not song_dict.get("duration_ms"):
            segundos = resultado.get("duration_seconds")
            if segundos:
                song_dict["duration_ms"] = int(segundos) * 1000
                minutos, resto = divmod(int(segundos), 60)
                song_dict["duration_str"] = f"{minutos}:{resto:02d}"

        if album:
            song_dict["album"] = album
        if year:
            song_dict["year"] = str(year)
        # Se conserva la portada que ya trae Spotify; YouTube Music solo rellena si falta.
        if not song_dict.get("cover_url") and cover_yt:
            song_dict["cover_url"] = cover_yt

    def enriquecer_cancion(self, song_dict, completo=True):
        """
        Completa artista, álbum, año, portada y duración. Modifica song_dict.
        Cadena de respaldo para la portada: Spotify (si ya la trae) -> YouTube Music -> oEmbed de Spotify.
        Devuelve True si hubo coincidencia confiable en YouTube Music.
        """
        if not self._es_metadatos_publicos_sin_api(song_dict):
            return False

        coincidencia = False
        try:
            resultado = self._buscar_resultado_ytmusic(song_dict)
        except Exception as error:
            print(f"Aviso: falló la búsqueda en YouTube Music: {error}")
            resultado = None

        if self._resultado_es_confiable(song_dict, resultado):
            clave_anterior = self._ytmusic_cache_key(song_dict)
            self._actualizar_metadatos_desde_ytmusic(song_dict, resultado, completo)
            clave_nueva = self._ytmusic_cache_key(song_dict)
            if clave_nueva != clave_anterior:
                # Reutiliza el resultado con la clave nueva (ya con artista/duración) para no repetir la búsqueda.
                with self._ytmusic_lock:
                    self._ytmusic_result_cache[clave_nueva] = resultado
            coincidencia = True

        if not song_dict.get("cover_url"):
            self._completar_portada(song_dict)

        return coincidencia

    # ----------------------------------------------------------- descarga
    @staticmethod
    def _ruta_desde_info(info, ydl):
        if not info:
            return None
        if info.get("entries"):
            entradas = [e for e in info["entries"] if e]
            if not entradas:
                return None
            info = entradas[0]
        for descarga in info.get("requested_downloads") or []:
            ruta = descarga.get("filepath") or descarga.get("filename")
            if ruta and os.path.exists(ruta):
                return ruta
        try:
            ruta = ydl.prepare_filename(info)
            if ruta and os.path.exists(ruta):
                return ruta
        except Exception:
            pass
        return None

    @staticmethod
    def _archivos_con_base(carpeta, base):
        patron = os.path.join(carpeta, glob.escape(base) + ".*")
        return [p for p in glob.glob(patron) if not p.endswith((".part", ".ytdl", ".temp"))]

    def _descargar(self, objetivo, opciones, carpeta, base):
        with yt_dlp.YoutubeDL(opciones) as ydl:
            info = ydl.extract_info(objetivo, download=True)
            ruta = self._ruta_desde_info(info, ydl)
        if not ruta:
            candidatos = self._archivos_con_base(carpeta, base)
            ruta = candidatos[0] if candidatos else None
        return ruta

    def descargar_audio_crudo(self, song_dict, carpeta_destino):
        """Descarga el audio sin convertir. Devuelve la ruta o None (el motivo queda en last_error)."""
        self.last_error = None
        try:
            os.makedirs(carpeta_destino, exist_ok=True)

            try:
                self.enriquecer_cancion(song_dict, completo=True)
            except Exception as error:
                print(f"Aviso: no se pudieron completar los metadatos: {error}")

            base = self._nombre_archivo_seguro(song_dict.get("name", ""))
            for restante in self._archivos_con_base(carpeta_destino, base):
                try:
                    os.remove(restante)
                except Exception:
                    pass

            opciones = {
                'format': 'bestaudio/best',
                # yt-dlp pone la extensión real; '%' del título se escapa para no romper la plantilla.
                'outtmpl': os.path.join(carpeta_destino, base.replace("%", "%%") + ".%(ext)s"),
                'quiet': True,
                'no_warnings': True,
                'noplaylist': True,
                'noprogress': True,
                'retries': 3,
                'fragment_retries': 3,
                'socket_timeout': 20,
                'concurrent_fragment_downloads': 4,
            }

            errores = []
            ruta = None

            try:
                resultado = self._buscar_resultado_ytmusic(song_dict)
                if resultado and resultado.get("videoId"):
                    ruta = self._descargar(
                        f"https://www.youtube.com/watch?v={resultado['videoId']}",
                        opciones, carpeta_destino, base,
                    )
            except Exception as error:
                errores.append(f"YouTube Music: {error}")

            if not ruta:
                nombre = song_dict.get("name", "").replace('-', ' ').replace('_', ' ')
                if self._artista_desconocido(song_dict):
                    consulta = nombre
                else:
                    artista = song_dict["artist"].replace('-', ' ').replace('_', ' ')
                    consulta = f"{artista} {nombre}"
                try:
                    ruta = self._descargar(f"ytsearch1:{consulta}", opciones, carpeta_destino, base)
                except Exception as error:
                    errores.append(f"Búsqueda alternativa: {error}")

            if not ruta:
                raise Exception("; ".join(errores) or "No se encontró el archivo descargado.")
            return ruta
        except Exception as error:
            self.last_error = str(error)
            return None