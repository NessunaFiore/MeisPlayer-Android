package com.example.meisplayerandroid.model

data class Cancion(
    val id: Int,
    val name: String,
    val artist: String,
    val url: String,
    val durationStr: String,
    val coverUrl: String?,
    val rawJson: String,
    var isSelected: Boolean = true
)

data class HistorialItem(
    val tipo: String,
    val url: String,
    val nombre: String,
    val portada: String? = null
)
