"""Descarga el audio de un vídeo a una carpeta temporal. El etiquetado y el guardado final los hace Kotlin."""
import os
import yt_dlp

from meis.resolve import _opts

_FORMATS = {
    "best": "bestaudio[ext=m4a]/bestaudio",
    "data": "bestaudio[ext=m4a][abr<=70]/worstaudio[ext=m4a]/worstaudio",
}


def download(video_id, out_dir, quality, cookie_file, progress):
    """progress: objeto Java con accept(int) para el porcentaje. Devuelve la ruta del archivo."""
    opts = _opts(cookie_file)
    opts.update({
        "skip_download": False,
        "format": _FORMATS.get(quality, _FORMATS["best"]),
        "outtmpl": os.path.join(out_dir, "%(id)s.%(ext)s"),
        "concurrent_fragment_downloads": 4,
        "progress_hooks": [lambda d: _hook(d, progress)],
    })
    with yt_dlp.YoutubeDL(opts) as ydl:
        info = ydl.extract_info("https://music.youtube.com/watch?v=" + video_id, download=True)
        path = info.get("requested_downloads", [{}])[0].get("filepath") or ydl.prepare_filename(info)
    return path


def _hook(d, progress):
    if d.get("status") != "downloading":
        return
    total = d.get("total_bytes") or d.get("total_bytes_estimate") or 0
    if total:
        progress.accept(int(d.get("downloaded_bytes", 0) * 100 / total))
