"""Resuelve la URL de audio de un vídeo con yt-dlp (respaldo cuando el cliente nativo falla)."""
import yt_dlp

_CLIENTS = ["android_vr", "tv"]  # no necesitan el motor de JavaScript que yt-dlp usa en el escritorio (Deno)


def _opts(cookie_file):
    opts = {
        "quiet": True,
        "no_warnings": True,
        "noplaylist": True,
        "skip_download": True,
        "extractor_args": {"youtube": {"player_client": _CLIENTS}},
    }
    if cookie_file:
        opts["cookiefile"] = cookie_file
    return opts


def stream_url(video_id, cookie_file=None):
    opts = _opts(cookie_file)
    opts["format"] = "bestaudio[ext=m4a]/bestaudio/best"
    with yt_dlp.YoutubeDL(opts) as ydl:
        info = ydl.extract_info("https://music.youtube.com/watch?v=" + video_id, download=False)
        return info["url"]


def version():
    return yt_dlp.version.__version__
