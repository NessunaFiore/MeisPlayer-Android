package com.nessunafiore.meisplayer.spotify

import java.io.IOException

/** Por qué no se pudo leer algo de Spotify. */
enum class SpotifyProblem { PERMISSION, AUTH, NETWORK, WAIT, PRIVATE, LINK, OTHER }

class SpotifyException(val problem: SpotifyProblem) : IOException(problem.name)

/** Motivo de una respuesta fallida. Un 403 es falta de Premium en la app o una cuenta sin autorizar en ella. */
fun spotifyHttpError(code: Int) = SpotifyException(
    when (code) {
        401 -> SpotifyProblem.AUTH
        403 -> SpotifyProblem.PERMISSION
        404 -> SpotifyProblem.PRIVATE
        429 -> SpotifyProblem.WAIT
        else -> SpotifyProblem.OTHER
    },
)

fun Throwable.spotifyProblem(): SpotifyProblem = when (this) {
    is SpotifyException -> problem
    is IOException -> SpotifyProblem.NETWORK
    else -> SpotifyProblem.OTHER
}
