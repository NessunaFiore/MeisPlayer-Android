"""Escribe etiquetas, portada y letra en m4a y mp3 con mutagen. Otros formatos se dejan tal cual."""
from mutagen.id3 import APIC, ID3, TALB, TIT2, TPE1, USLT, ID3NoHeaderError
from mutagen.mp4 import MP4, MP4Cover


def tag(path, title, artist, album, cover, lyrics):
    """cover: bytes JPEG o None; lyrics: texto (LRC o plano) o None. Devuelve True si etiquetó."""
    if path.lower().endswith(".mp3"):
        return _tag_mp3(path, title, artist, album, cover, lyrics)
    if not path.lower().endswith((".m4a", ".mp4")):
        return False
    f = MP4(path)
    f["\xa9nam"] = [title]
    f["\xa9ART"] = [artist]
    if album:
        f["\xa9alb"] = [album]
    if lyrics:
        f["\xa9lyr"] = [lyrics]
    if cover:
        f["covr"] = [MP4Cover(bytes(cover), imageformat=MP4Cover.FORMAT_JPEG)]
    f.save()
    return True


def _tag_mp3(path, title, artist, album, cover, lyrics):
    try:
        f = ID3(path)
    except ID3NoHeaderError:
        f = ID3()
    f.setall("TIT2", [TIT2(encoding=3, text=[title])])
    f.setall("TPE1", [TPE1(encoding=3, text=[artist])])
    if album:
        f.setall("TALB", [TALB(encoding=3, text=[album])])
    if lyrics:
        f.setall("USLT", [USLT(encoding=3, lang="und", desc="", text=lyrics)])
    if cover:
        f.setall("APIC", [APIC(encoding=3, mime="image/jpeg", type=3, desc="", data=bytes(cover))])
    # v2.3 es lo que mejor leen los reproductores de Android.
    f.save(path, v2_version=3)
    return True
