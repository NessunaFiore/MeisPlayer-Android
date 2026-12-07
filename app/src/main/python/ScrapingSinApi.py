#ScrapingSinApi (Android)
import re
import json
import html as html_lib
from html.parser import HTMLParser
from urllib.error import HTTPError, URLError
from urllib.parse import urlparse, quote
from urllib.request import Request, urlopen


class _PlaylistHTMLParser(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.tracks = []
        self.cover_url = None
        self._track = None
        self._capture = None
        self._inside_explicit_tag = False

    def handle_starttag(self, tag, attrs):
        attributes = dict(attrs)
        test_id = attributes.get("data-testid", "")

        if tag == "img" and self.cover_url is None:
            self.cover_url = attributes.get("src")

        if tag == "li" and re.fullmatch(r"tracklist-row-\d+", test_id):
            self._track = {
                "name": "",
                "artist": "",
                "duration_str": "",
                "cover_url": None,
                "track_id": "",
            }

        if self._track is None:
            return

        if tag == "img" and self._track.get("cover_url") is None:
            self._track["cover_url"] = attributes.get("src")

        # ID de la canción, para poder pedir su portada oficial por oEmbed.
        if tag == "a" and not self._track["track_id"]:
            coincidencia = re.search(r"/track/([A-Za-z0-9]+)", attributes.get("href") or "")
            if coincidencia:
                self._track["track_id"] = coincidencia.group(1)

        if tag == "span" and test_id == "tag":
            self._inside_explicit_tag = True
        elif tag == "h3":
            self._capture = "name"
        elif tag == "h4":
            self._capture = "artist"
        elif tag == "div" and test_id == "duration-cell":
            self._capture = "duration_str"

    def handle_endtag(self, tag):
        if tag == "span" and self._inside_explicit_tag:
            self._inside_explicit_tag = False
        elif tag in ("h3", "h4"):
            self._capture = None
        elif tag == "div" and self._capture == "duration_str":
            self._capture = None
        elif tag == "li" and self._track is not None:
            name = self._track["name"].strip()
            artist = self._track["artist"].strip()
            duration_str = self._track["duration_str"].strip()
            duration_ms = _duration_to_milliseconds(duration_str)
            if name and artist and duration_ms is not None:
                self._track["duration_ms"] = duration_ms
                self.tracks.append(self._track)
            self._track = None
            self._capture = None
            self._inside_explicit_tag = False

    def handle_data(self, data):
        if self._track is not None and self._capture is not None and not self._inside_explicit_tag:
            self._track[self._capture] += data


def _duration_to_milliseconds(duration):
    parts = duration.split(":")
    if not parts or any(not part.isdigit() for part in parts):
        return None
    seconds = 0
    for part in parts:
        seconds = seconds * 60 + int(part)
    return seconds * 1000


def _duration_to_str(milliseconds):
    if not milliseconds:
        return "--:--"
    minutes, seconds = divmod(int(milliseconds) // 1000, 60)
    return f"{minutes}:{seconds:02d}"


def _limpiar_texto(texto):
    if not isinstance(texto, str):
        return ""
    return html_lib.unescape(texto).replace("\xa0", " ").strip()


def _id_desde_uri(uri):
    """'spotify:track:XXXX' -> 'XXXX' (o '' si no es una canción)."""
    if isinstance(uri, str):
        coincidencia = re.fullmatch(r"spotify:track:([A-Za-z0-9]+)", uri.strip())
        if coincidencia:
            return coincidencia.group(1)
    return ""


class ScrapingSinApi:
    MAX_PLAYLIST_TRACKS = 100
    USER_AGENT = (
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
        "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36"
    )

    # ------------------------------------------------------------------ URL
    @staticmethod
    def spotify_resource_from_url(url):
        spotify_uri = re.fullmatch(
            r"spotify:(playlist|album|track):([A-Za-z0-9]+)",
            url.strip().split("?", 1)[0],
            re.IGNORECASE,
        )
        if spotify_uri:
            return spotify_uri.group(1).lower(), spotify_uri.group(2)

        parsed_url = urlparse(url)
        if parsed_url.netloc.lower() not in {"open.spotify.com", "www.spotify.com"}:
            return None, None

        match = re.match(
            r"^/(?:intl-[a-z]{2}(?:-[A-Z]{2})?/)?"
            r"(playlist|album|track)/([A-Za-z0-9]+)(?:/|$)",
            parsed_url.path,
            re.IGNORECASE,
        )
        if not match:
            return None, None
        return match.group(1).lower(), match.group(2)

    @classmethod
    def supports_url(cls, url):
        resource_type, _ = cls.spotify_resource_from_url(url)
        return resource_type in ("playlist", "album", "track")

    # -------------------------------------------------------------- helpers
    def _abrir_url(self, url, timeout=15, accept="*/*"):
        request = Request(
            url,
            headers={
                "User-Agent": self.USER_AGENT,
                "Accept": accept,
                "Accept-Language": "es,en;q=0.8",
            },
        )
        with urlopen(request, timeout=timeout) as response:
            return response.read().decode("utf-8", errors="replace")

    def _oembed(self, spotify_url):
        """oEmbed devuelve el nombre real del recurso y su portada."""
        try:
            data = self._abrir_url(
                "https://open.spotify.com/oembed?url=" + quote(spotify_url, safe=""),
                timeout=10,
                accept="application/json",
                )
            resultado = json.loads(data)
            return resultado if isinstance(resultado, dict) else {}
        except Exception:
            return {}

    def portada_de_track(self, track_url):
        """Portada oficial de una canción de Spotify (vía oEmbed), o None."""
        if not track_url:
            return None
        return self._oembed(track_url).get("thumbnail_url") or None

    @staticmethod
    def _next_data_entity(html):
        """La página embed trae un JSON (__NEXT_DATA__) con el nombre, artistas y lista de pistas."""
        match = re.search(
            r'<script[^>]*id="__NEXT_DATA__"[^>]*>(.*?)</script>',
            html,
            re.DOTALL,
        )
        if not match:
            return {}
        try:
            data = json.loads(match.group(1))
            entity = data["props"]["pageProps"]["state"]["data"]["entity"]
            return entity if isinstance(entity, dict) else {}
        except (ValueError, KeyError, TypeError):
            return {}

    @staticmethod
    def _meta_og_title(html):
        for tag in re.findall(r"<meta\b[^>]*>", html, re.IGNORECASE):
            if re.search(r'property=["\']og:title["\']', tag, re.IGNORECASE):
                match = re.search(r'content="([^"]*)"|content=\'([^\']*)\'', tag, re.IGNORECASE)
                if match:
                    return match.group(1) or match.group(2)
        return None

    @staticmethod
    def _cover_de_entity(entity):
        cover = entity.get("coverArt")
        if not isinstance(cover, dict):
            return None
        fuentes = cover.get("sources")
        if not isinstance(fuentes, list):
            return None
        validas = [f for f in fuentes if isinstance(f, dict) and f.get("url")]
        if not validas:
            return None
        mejor = max(validas, key=lambda f: (f.get("width") or 0) * (f.get("height") or 0))
        return mejor["url"]

    @staticmethod
    def _artista_de_entity(entity):
        artistas = entity.get("artists")
        if isinstance(artistas, list):
            for artista in artistas:
                if isinstance(artista, dict) and artista.get("name"):
                    return _limpiar_texto(artista["name"])
        return _limpiar_texto(entity.get("subtitle"))

    @staticmethod
    def _tracks_desde_entity(entity):
        tracks = []
        for item in entity.get("trackList") or []:
            if not isinstance(item, dict):
                continue
            name = _limpiar_texto(item.get("title"))
            artist = _limpiar_texto(item.get("subtitle"))
            duration = item.get("duration")
            if name and artist and isinstance(duration, (int, float)):
                tracks.append({
                    "name": name,
                    "artist": artist,
                    "duration_ms": int(duration),
                    "cover_url": None,
                    "track_id": _id_desde_uri(item.get("uri")),
                })
        return tracks

    @staticmethod
    def _ids_por_titulo(entity):
        """Mapa título -> ID de canción, sacado del JSON de la página (respaldo del parser HTML)."""
        ids = {}
        for item in entity.get("trackList") or []:
            if not isinstance(item, dict):
                continue
            titulo = _limpiar_texto(item.get("title")).casefold()
            track_id = _id_desde_uri(item.get("uri"))
            if titulo and track_id and titulo not in ids:
                ids[titulo] = track_id
        return ids

    def _titulo_recurso(self, resource_type, oembed, html, entity):
        candidatos = [
            oembed.get("title"),
            self._meta_og_title(html),
            entity.get("name"),
            entity.get("title"),
        ]
        for candidato in candidatos:
            texto = _limpiar_texto(candidato)
            if texto and texto.lower() != "spotify":
                return texto
        return f"{resource_type.capitalize()} de Spotify"

    # ---------------------------------------------------------------- track
    def _buscar_track(self, track_url, embed_url):
        oembed = self._oembed(track_url)

        entity = {}
        try:
            html = self._abrir_url(embed_url, timeout=10, accept="text/html")
            entity = self._next_data_entity(html)
        except Exception:
            pass

        name = _limpiar_texto(oembed.get("title")) or _limpiar_texto(entity.get("name")) \
               or _limpiar_texto(entity.get("title"))
        if not name:
            raise RuntimeError("No se pudieron obtener los metadatos de la canción.")

        artist = (
                _limpiar_texto(oembed.get("author_name"))
                or self._artista_de_entity(entity)
                or "Desconocido"
        )
        duration = entity.get("duration")
        duration_ms = int(duration) if isinstance(duration, (int, float)) else 0
        cover_url = oembed.get("thumbnail_url") or self._cover_de_entity(entity)

        return {
            "type": "track",
            "title": name,
            "cover_url": cover_url,
            "songs": [{
                "name": name,
                "artist": artist,
                "url": track_url,
                "track_url": track_url,
                "album": "Desconocido",
                "duration_ms": duration_ms,
                "duration_str": _duration_to_str(duration_ms),
                "year": "Desconocido",
                "cover_url": cover_url,
                "metadata_source": "spotify_public_track",
            }],
        }

    # ------------------------------------------------------------- búsqueda
    def search_songs(self, url):
        resource_type, resource_id = self.spotify_resource_from_url(url)
        if resource_type not in ("playlist", "album", "track"):
            raise ValueError(
                "El modo sin API solo admite enlaces públicos a playlists, "
                "álbumes o canciones individuales de Spotify."
            )

        spotify_url = f"https://open.spotify.com/{resource_type}/{resource_id}"
        embed_url = f"https://open.spotify.com/embed/{resource_type}/{resource_id}"

        if resource_type == "track":
            return self._buscar_track(spotify_url, embed_url)

        oembed = self._oembed(spotify_url)

        try:
            html = self._abrir_url(embed_url, timeout=20, accept="text/html")
        except HTTPError as error:
            raise RuntimeError(f"Spotify respondió con HTTP {error.code}") from error
        except URLError as error:
            raise RuntimeError(f"No se pudo conectar con la página pública: {error.reason}") from error

        entity = self._next_data_entity(html)

        parser = _PlaylistHTMLParser()
        parser.feed(html)
        parser.close()

        tracks = parser.tracks or self._tracks_desde_entity(entity)
        if not tracks:
            raise RuntimeError("Spotify no mostró canciones. Puede ser privado o estar vacío.")

        titulo = self._titulo_recurso(resource_type, oembed, html, entity)
        portada_coleccion = (
                oembed.get("thumbnail_url")
                or self._cover_de_entity(entity)
                or parser.cover_url
        )

        if resource_type == "playlist":
            tracks = tracks[: self.MAX_PLAYLIST_TRACKS]
        metadata_source = f"spotify_public_{resource_type}"
        ids_respaldo = self._ids_por_titulo(entity)

        songs = []
        for track in tracks:
            if resource_type == "album":
                cover = portada_coleccion
            else:
                # En playlists cada canción trae su propia carátula (si no, se completa luego
                # con YouTube Music y, como último recurso, con la portada oficial de Spotify).
                cover = track.get("cover_url")

            track_id = track.get("track_id") or ids_respaldo.get(track["name"].strip().casefold())
            songs.append({
                "name": track["name"],
                "artist": track["artist"],
                "url": spotify_url,
                "track_url": f"https://open.spotify.com/track/{track_id}" if track_id else None,
                "album": "Desconocido",
                "duration_ms": track["duration_ms"],
                "duration_str": _duration_to_str(track["duration_ms"]),
                "year": "Desconocido",
                "cover_url": cover,
                "metadata_source": metadata_source,
            })

        return {
            "type": resource_type,
            "title": titulo,
            "cover_url": portada_coleccion,
            "songs": songs,
        }