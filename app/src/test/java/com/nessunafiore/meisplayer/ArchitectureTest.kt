package com.nessunafiore.meisplayer

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Mantiene separadas las capas de la app. */
class ArchitectureTest {
    private val root = File("src/main/java/com/nessunafiore/meisplayer")
    private fun offenders(where: (String) -> Boolean, bad: Regex) = root.walk().filter { it.extension == "kt" }
        .filter { where(it.relativeTo(root).invariantSeparatorsPath) && bad.containsMatchIn(it.readText()) }
        .map { it.name }.toList()

    @Test
    fun onlyTheActivityKnowsTheScreens() =
        assertEquals(emptyList<String>(), offenders({ !it.startsWith("feature/") && it != "MainActivity.kt" }, Regex("import com\\.nessunafiore\\.meisplayer\\.feature\\.")))

    /** Las pantallas piden lo que necesitan a su ViewModel; solo la raíz reparte el grafo. */
    @Test
    fun screensDoNotTouchTheGraph() =
        assertEquals(emptyList<String>(), offenders({ it.startsWith("feature/") && it != "feature/shell/MeisRoot.kt" }, Regex("\\b(LocalGraph|AppGraph)\\b")))
}
