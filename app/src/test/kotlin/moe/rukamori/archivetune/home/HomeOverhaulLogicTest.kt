/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.home

import moe.rukamori.archivetune.ui.screens.home.foryou.ForYouContent
import moe.rukamori.archivetune.ui.screens.home.genres.chunkIntoGenreColumns
import moe.rukamori.archivetune.ui.screens.home.services.MusicService
import moe.rukamori.archivetune.ui.screens.home.services.ServiceSwitcherState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeOverhaulLogicTest {
    @Test
    fun switcher_hidesSpotifyUntilConnected() {
        val state = ServiceSwitcherState.resolve(spotifyConnected = false, useSpotifyHome = true)
        assertEquals(listOf(MusicService.YOUTUBE_MUSIC, MusicService.LOCAL), state.services)
        // A stale "use Spotify home" flag must not select a service that is not connected.
        assertEquals(MusicService.YOUTUBE_MUSIC, state.active)
    }

    @Test
    fun switcher_activatesSpotifyWhenConnectedAndChosen() {
        val state = ServiceSwitcherState.resolve(spotifyConnected = true, useSpotifyHome = true)
        assertEquals(listOf(MusicService.YOUTUBE_MUSIC, MusicService.SPOTIFY, MusicService.LOCAL), state.services)
        assertEquals(MusicService.SPOTIFY, state.active)
    }

    @Test
    fun switcher_neverMarksLocalActive() {
        listOf(true, false).forEach { connected ->
            listOf(true, false).forEach { useSpotify ->
                val state = ServiceSwitcherState.resolve(connected, useSpotify)
                assertTrue(state.active != MusicService.LOCAL)
            }
        }
    }

    @Test
    fun genreColumns_firstColumnLeavesRoomForSwapControl() {
        val columns = chunkIntoGenreColumns((1..9).toList(), tilesPerColumn = 3)
        assertEquals(listOf(1, 2), columns[0])
        assertEquals(listOf(3, 4, 5), columns[1])
        assertEquals(listOf(6, 7, 8), columns[2])
        assertEquals(listOf(9), columns[3])
    }

    @Test
    fun genreColumns_alwaysHaveAFirstColumnForTheSwapControl() {
        assertEquals(listOf(emptyList<Int>()), chunkIntoGenreColumns(emptyList<Int>()))
        assertEquals(listOf(listOf(1)), chunkIntoGenreColumns(listOf(1)))
    }

    @Test
    fun forYou_isEmptyWithoutData() {
        assertTrue(ForYouContent.from(emptyList(), emptyList()).isEmpty)
    }
}
