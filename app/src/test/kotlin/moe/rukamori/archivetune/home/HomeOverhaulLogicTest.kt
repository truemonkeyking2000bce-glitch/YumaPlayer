/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.home

import moe.rukamori.archivetune.ui.screens.home.foryou.ForYouContent
import moe.rukamori.archivetune.ui.screens.home.genres.chunkIntoGenreColumns
import moe.rukamori.archivetune.ui.screens.home.services.MusicService
import moe.rukamori.archivetune.ui.screens.home.services.ServiceSelectionAction
import moe.rukamori.archivetune.ui.screens.home.services.ServiceSwitcherState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeOverhaulLogicTest {
    private val allServices = listOf(MusicService.YOUTUBE_MUSIC, MusicService.SPOTIFY, MusicService.LOCAL)

    @Test
    fun switcher_alwaysListsEveryProvider() {
        listOf(true, false).forEach { connected ->
            assertEquals(allServices, ServiceSwitcherState.resolve(connected, useSpotifyHome = false).services)
        }
    }

    @Test
    fun switcher_disconnectedSpotify_offersConnectAndStaysOnYouTube() {
        val state = ServiceSwitcherState.resolve(spotifyConnected = false, useSpotifyHome = true)
        // A stale "use Spotify home" flag must not select a service that is not connected.
        assertEquals(MusicService.YOUTUBE_MUSIC, state.active)
        assertEquals(ServiceSelectionAction.CONNECT_SPOTIFY, state.actionFor(MusicService.SPOTIFY))
    }

    @Test
    fun switcher_connectedSpotify_switchesHomeFeeds() {
        val youtube = ServiceSwitcherState.resolve(spotifyConnected = true, useSpotifyHome = false)
        assertEquals(ServiceSelectionAction.SHOW_SPOTIFY_HOME, youtube.actionFor(MusicService.SPOTIFY))
        val spotify = ServiceSwitcherState.resolve(spotifyConnected = true, useSpotifyHome = true)
        assertEquals(MusicService.SPOTIFY, spotify.active)
        assertEquals(ServiceSelectionAction.SHOW_YOUTUBE_HOME, spotify.actionFor(MusicService.YOUTUBE_MUSIC))
        assertEquals(ServiceSelectionAction.NONE, spotify.actionFor(MusicService.SPOTIFY))
    }

    @Test
    fun switcher_localOpensLibraryAndIsNeverActive() {
        listOf(true, false).forEach { connected ->
            listOf(true, false).forEach { useSpotify ->
                val state = ServiceSwitcherState.resolve(connected, useSpotify)
                assertTrue(state.active != MusicService.LOCAL)
                assertEquals(ServiceSelectionAction.OPEN_LOCAL, state.actionFor(MusicService.LOCAL))
            }
        }
    }

    @Test
    fun swipe_belowThreshold_staysPut() {
        val state = ServiceSwitcherState.resolve(spotifyConnected = true, useSpotifyHome = false)
        assertEquals(MusicService.YOUTUBE_MUSIC, state.swipeTarget(dragPx = 20f, thresholdPx = 50f, nearestIndexToDraggedHighlight = 0))
    }

    @Test
    fun swipe_shortDrag_movesOneStepInTheDragDirection() {
        val state = ServiceSwitcherState.resolve(spotifyConnected = true, useSpotifyHome = true) // active = Spotify (index 1)
        assertEquals(MusicService.LOCAL, state.swipeTarget(dragPx = 60f, thresholdPx = 50f, nearestIndexToDraggedHighlight = 1))
        assertEquals(MusicService.YOUTUBE_MUSIC, state.swipeTarget(dragPx = -60f, thresholdPx = 50f, nearestIndexToDraggedHighlight = 1))
    }

    @Test
    fun swipe_longDrag_landsUnderTheHighlight_andClampsAtTheEnds() {
        val state = ServiceSwitcherState.resolve(spotifyConnected = true, useSpotifyHome = false) // active = YouTube (index 0)
        assertEquals(MusicService.LOCAL, state.swipeTarget(dragPx = 400f, thresholdPx = 50f, nearestIndexToDraggedHighlight = 2))
        assertEquals(MusicService.YOUTUBE_MUSIC, state.swipeTarget(dragPx = -400f, thresholdPx = 50f, nearestIndexToDraggedHighlight = 0))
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
