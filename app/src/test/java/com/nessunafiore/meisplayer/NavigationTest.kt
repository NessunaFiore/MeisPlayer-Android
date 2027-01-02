package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.feature.shell.Tab
import com.nessunafiore.meisplayer.feature.shell.orderedTabs
import com.nessunafiore.meisplayer.feature.shell.visibleTabs
import org.junit.Assert.assertEquals
import org.junit.Test

class NavigationTest {
    @Test
    fun withoutChoicesTheMenuIsTheDefault() = assertEquals(Tab.entries.toList(), visibleTabs(emptyList(), emptySet()))

    @Test
    fun theChosenOrderRules() =
        assertEquals(listOf(Tab.DOWNLOADS, Tab.EXPLORE, Tab.LIBRARY, Tab.KARAOKE), orderedTabs(listOf("DOWNLOADS", "EXPLORE", "LIBRARY", "KARAOKE")))

    /** Una versión futura puede quitar o añadir pestañas: lo desconocido se ignora y lo nuevo va al final. */
    @Test
    fun anOldOrderStillWorks() =
        assertEquals(listOf(Tab.KARAOKE, Tab.LIBRARY, Tab.EXPLORE, Tab.DOWNLOADS), orderedTabs(listOf("KARAOKE", "RADIO", "LIBRARY", "KARAOKE")))

    /** Siempre queda a dónde volver. */
    @Test
    fun exploreCannotBeHidden() = assertEquals(listOf(Tab.EXPLORE), visibleTabs(emptyList(), Tab.entries.map { it.name }.toSet()))
}
