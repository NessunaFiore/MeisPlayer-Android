#DownloaderYT(android)
import os
import sys
import time
import re
import yt_dlp
import subprocess
import io
import urllib.request
import difflib
from PIL import Image
from ytmusicapi import YTMusic

class MusicDownloaderYT:
    def __init__(self):
        self.last_error = None
        self.ytmusic = YTMusic()

    @staticmethod
    def _normalizar_titulo(titulo):
        titulo = re.sub(r"\([^)]*\)|\[[^]]*\]", " ", titulo.lower())
        titulo = re.sub(r"\b(official|video|audio|lyrics|lyric|visualizer|hd|4k|music|topic)\b", " ", titulo)
        return " ".join(re.sub(r"[^\w\s]", " ", titulo).split())

    @staticmethod
    def _duracion_a_segundos(duracion):
        if isinstance(duracion, (int, float)):
            return int(duracion)
        if not isinstance(duracion, str) or not duracion.strip():
            return None
        try:
            partes = [int(parte) for parte in duracion.split(":")]
            segundos = 0
            for parte in partes:
                segundos = segundos * 60 + parte
            return segundos
        except ValueError:
            return None

    @staticmethod
    def _url_portada_alta_resolucion(url):
        if not url:
            return url
        return re.sub(r'=(?:w\d+-h\d+|s\d+)(?:-[a-zA-Z0-9-]+)?(?=$|[?&#])', '=s0', url, count=1)

    @classmethod
    def _urls_portada_alta_resolucion(cls, miniaturas):
        miniaturas = sorted(miniaturas or [], key=lambda imagen: (imagen.get('width') or 0) * (imagen.get('height') or 0), reverse=True)
        urls = []
        for imagen in miniaturas:
            url = imagen.get('url')
            if not url:
                continue
            alta_resolucion = cls._url_portada_alta_resolucion(url)
            for candidata in (alta_resolucion, url):
                if candidata not in urls:
                    urls.append(candidata)
        return urls

    def search_songs(self, url):
        es_playlist_real = "list=" in url and "list=RD" not in url
        songs = []
        if es_playlist_real:
            ydl_opts = {'quiet': True, 'no_warnings': True, 'skip_download': True, 'extract_flat': True, 'ignoreerrors': True}
            try:
                with yt_dlp.YoutubeDL(ydl_opts) as ydl:
                    info = ydl.extract_info(url, download=False)
                if 'entries' in info:
                    for entry in info['entries'] or ():
                        if entry is None: continue
                        titulo = entry.get('title', 'Desconocido')
                        artista = entry.get('uploader', 'Desconocido')
                        if artista.endswith(" - Topic"): artista = artista[:-8]
                        duration = entry.get('duration', 0) or 0
                        video_id = entry.get('id')
                        if not video_id: continue
                        thumbnail = entry.get('thumbnail') or f"https://i.ytimg.com/vi/{video_id}/hqdefault.jpg"
                        songs.append({'name': titulo, 'artist': artista, 'url': f"https://www.youtube.com/watch?v={video_id}", 'album': 'YouTube', 'duration_ms': int(duration) * 1000, 'duration_str': time.strftime('%M:%S', time.gmtime(int(duration))), 'year': 'Desconocido', 'cover_url': thumbnail})
                return songs
            except Exception as e:
                raise RuntimeError(f"No se pudo cargar la playlist de YouTube: {e}") from e
        else:
            match = re.search(r'(?:v=|youtu\.be/)([a-zA-Z0-9_-]{11})', url)
            if not match: return []
            video_id = match.group(1)
            url_limpia = f"https://www.youtube.com/watch?v={video_id}"
            ydl_opts = {'quiet': True, 'no_warnings': True, 'skip_download': True, 'noplaylist': True}
            try:
                with yt_dlp.YoutubeDL(ydl_opts) as ydl:
                    info = ydl.extract_info(url_limpia, download=False)
                titulo = info.get('title', 'Desconocido')
                artista = info.get('uploader', 'Desconocido')
                if artista.endswith(" - Topic"): artista = artista[:-8]
                thumbnail = info.get('thumbnail') or f"https://i.ytimg.com/vi/{video_id}/hqdefault.jpg"
                return [{'name': titulo, 'artist': artista, 'url': url_limpia, 'album': 'YouTube', 'duration_ms': int(info.get('duration', 0) or 0) * 1000, 'duration_str': time.strftime('%M:%S', time.gmtime(int(info.get('duration', 0) or 0))), 'year': 'Desconocido', 'cover_url': thumbnail}]
            except Exception as e:
                raise RuntimeError(f"No se pudo cargar el video de YouTube: {e}") from e

    def descargar_audio_crudo(self, song_dict, carpeta_destino):
        self.last_error = None
        try:
            safe_title = "".join([c for c in song_dict['name'] if c.isalpha() or c.isdigit() or c in ' -_,']).rstrip()
            if not safe_title: safe_title = "audio_youtube"
            filename = f"{safe_title}.webm"
            output_path = os.path.join(carpeta_destino, filename)

            ydl_opts = {
                'format': 'bestaudio/best',
                'outtmpl': output_path,
                'quiet': True,
                'no_warnings': True,
                'noplaylist': True,
                'retries': 3,
            }

            with yt_dlp.YoutubeDL(ydl_opts) as ydl:
                ydl.download([song_dict['url']])

            for ext in ['.webm', '.m4a', '.opus']:
                possible_path = os.path.join(carpeta_destino, f"{safe_title}{ext}")
                if os.path.exists(possible_path):
                    return possible_path

            if os.path.exists(output_path):
                return output_path

            raise Exception("No se encontró el archivo descargado en bruto.")
        except Exception as e:
            self.last_error = str(e)
            return None