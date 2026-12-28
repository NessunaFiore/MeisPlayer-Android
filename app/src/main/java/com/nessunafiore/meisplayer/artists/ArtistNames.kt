package com.nessunafiore.meisplayer.artists

/** Comparación de nombres de artista (mismas reglas que artists/find.rs del escritorio). */
object ArtistNames {
    private val separators = listOf(",", ";", " & ", " feat", " ft.", " x ")

    /** Solo letras y números en minúscula: "Ana-María" equivale a "ana maría". */
    fun plain(text: String): String = text.lowercase().filter(Char::isLetterOrDigit)

    /** "A, B", "A & B" o "A feat. B": el primero es el principal. */
    fun main(name: String): String {
        val lower = name.lowercase()
        val cut = separators.map { lower.indexOf(it) }.filter { it > 0 }.minOrNull() ?: name.length
        return name.take(cut).trim()
    }

    /** Foto del resultado cuyo nombre coincide de verdad; nunca la de uno parecido. */
    fun pick(name: String, found: List<ArtistResult>): String? = matches(name, found).firstOrNull { it.photo != null }?.photo

    /** Página del artista: la misma de la que sale su foto. */
    fun page(name: String, found: List<ArtistResult>): ArtistResult? =
        matches(name, found).filter { it.id.isNotEmpty() }.let { all -> all.firstOrNull { it.photo != null } ?: all.firstOrNull() }

    private fun matches(name: String, found: List<ArtistResult>): List<ArtistResult> {
        val wanted = setOf(plain(name), plain(main(name))) - ""
        return found.filter { plain(it.name) in wanted }
    }
}

/** YouTube suele dar como portada la foto de perfil recortada a lo ancho: solo cambia lo que va tras el "=". */
fun sameImage(banner: String, photo: String?) = photo != null && photo.substringBefore('=') == banner.substringBefore('=')

data class ArtistResult(val name: String, val detail: String, val photo: String?, val id: String = "")
