package com.nessunafiore.meisplayer

import com.nessunafiore.meisplayer.feature.explore.CardKind
import com.nessunafiore.meisplayer.streaming.Card
import com.nessunafiore.meisplayer.streaming.InnerTubeParser
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardKindTest {
    private fun kind(id: String) = CardKind.of(Card("", "", null, null, id, null))

    @Test fun eachIdentifierHasItsKind() {
        assertEquals(CardKind.ALBUM, kind("MPREb_abc"))
        assertEquals(CardKind.ARTIST, kind("UCabc"))
        assertEquals(CardKind.PLAYLIST, kind("VLRDCLAK5uy"))
        assertEquals(CardKind.PLAYLIST, kind("VLPLabc"))
        assertNull(kind("MPEDabc"))
    }

    @Test fun theKindIsNotWritten() {
        assertEquals("Miles Bellamy", InnerTubeParser.withoutKind("Single • Miles Bellamy"))
        assertEquals("", InnerTubeParser.withoutKind("EP"))
        assertEquals("Bad Bunny, KAROL G", InnerTubeParser.withoutKind("Bad Bunny, KAROL G"))
    }

    @Test fun theArtistOfASongIsNotItsViews() {
        fun artist(subtitle: String): String? {
            val item = """{"title":{"runs":[{"text":"Tema"}]},"subtitle":{"runs":[{"text":"$subtitle"}]},"navigationEndpoint":{"watchEndpoint":{"videoId":"abcdefghijk"}}}"""
            val shelf = """{"musicCarouselShelfRenderer":{"header":{"musicCarouselShelfBasicHeaderRenderer":{"title":{"runs":[{"text":"Inicio"}]}}},"contents":[{"musicTwoRowItemRenderer":$item}]}}"""
            return InnerTubeParser.shelves(JSONObject(shelf)).single().cards.single().track?.artist
        }
        assertEquals("Phoebe Bridgers", artist("Phoebe Bridgers • 52 K visualizaciones"))
        assertEquals("Phoebe Bridgers", artist("Canción • Phoebe Bridgers"))
    }
}
