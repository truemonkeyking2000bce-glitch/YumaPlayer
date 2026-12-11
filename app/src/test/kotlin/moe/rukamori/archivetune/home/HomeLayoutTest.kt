/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.home

import moe.rukamori.archivetune.ui.screens.home.layout.HomeBlock
import moe.rukamori.archivetune.ui.screens.home.layout.HomeLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutTest {
    @Test
    fun emptyStorage_yieldsDefaultLayout() {
        assertEquals(HomeLayout.Default, HomeLayout.parse(null, null))
        assertEquals(HomeLayout.Default, HomeLayout.parse("", ""))
    }

    @Test
    fun serializeThenParse_roundTrips() {
        val layout =
            HomeLayout.Default
                .move(from = 9, to = 0)
                .withVisibility(HomeBlock.SPEED_DIAL, visible = false)
        val restored = HomeLayout.parse(layout.serializeOrder(), layout.serializeHidden())
        assertEquals(layout, restored)
        assertEquals(HomeBlock.REMOTE_FEED, restored.order.first())
        assertFalse(restored.isVisible(HomeBlock.SPEED_DIAL))
    }

    @Test
    fun unknownAndDuplicateIds_areDropped() {
        val layout = HomeLayout.parse("speed_dial,bogus,speed_dial,quick_picks", "nope")
        assertEquals(HomeBlock.SPEED_DIAL, layout.order[0])
        assertEquals(HomeBlock.entries.size, layout.order.size)
        assertEquals(layout.order.size, layout.order.toSet().size)
        assertTrue(layout.hidden.isEmpty())
    }

    @Test
    fun missingBlocks_areInsertedAfterTheirDefaultPredecessor() {
        // Simulates a layout saved before GENRE_COLUMNS / RECOMMENDATIONS existed.
        val legacy = "quick_picks,community,speed_dial,keep_listening,account_playlists,forgotten_favorites,similar,remote_feed"
        val layout = HomeLayout.parse(legacy, null)
        assertEquals(HomeLayout.DefaultOrder, layout.order)
    }

    @Test
    fun missingBlocks_followUserReordering() {
        val layout = HomeLayout.parse("remote_feed,quick_picks", null)
        assertEquals(HomeBlock.REMOTE_FEED, layout.order[0])
        assertEquals(HomeBlock.QUICK_PICKS, layout.order[1])
        assertEquals(HomeBlock.GENRE_COLUMNS, layout.order[2])
        assertEquals(HomeBlock.entries.size, layout.order.size)
    }

    @Test
    fun move_ignoresOutOfRangeIndices() {
        assertEquals(HomeLayout.Default, HomeLayout.Default.move(-1, 3))
        assertEquals(HomeLayout.Default, HomeLayout.Default.move(0, 99))
    }

    @Test
    fun visibleOrder_excludesHiddenBlocks() {
        val layout = HomeLayout.Default.withVisibility(HomeBlock.COMMUNITY, visible = false)
        assertFalse(HomeBlock.COMMUNITY in layout.visibleOrder)
        assertEquals(HomeLayout.DefaultOrder.size - 1, layout.visibleOrder.size)
        assertEquals(HomeLayout.Default, layout.withVisibility(HomeBlock.COMMUNITY, visible = true))
    }
}
