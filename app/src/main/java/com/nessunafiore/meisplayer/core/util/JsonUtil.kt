package com.nessunafiore.meisplayer.core.util

import org.json.JSONArray
import org.json.JSONObject

/** Recorre un JSON y devuelve todos los objetos hijos bajo la clave dada (InnerTube anida mucho). */
fun JSONObject.findAll(key: String, out: MutableList<JSONObject> = mutableListOf()): List<JSONObject> {
    val names = keys()
    while (names.hasNext()) {
        val k = names.next()
        val v = opt(k)
        if (k == key && v is JSONObject) out.add(v)
        when (v) {
            is JSONObject -> v.findAll(key, out)
            is JSONArray -> v.findAllIn(key, out)
        }
    }
    return out
}

private fun JSONArray.findAllIn(key: String, out: MutableList<JSONObject>) {
    for (i in 0 until length()) {
        when (val v = opt(i)) {
            is JSONObject -> v.findAll(key, out)
            is JSONArray -> v.findAllIn(key, out)
        }
    }
}

/** Ruta tipo "a.b.0.c"; devuelve null si algo falta. */
fun JSONObject.path(path: String): Any? {
    var cur: Any? = this
    for (part in path.split('.')) {
        cur = when (cur) {
            is JSONObject -> cur.opt(part)
            is JSONArray -> part.toIntOrNull()?.let { cur.opt(it) }
            else -> null
        } ?: return null
    }
    return cur
}

fun JSONObject.pathString(path: String): String? = path(path) as? String

fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }
