/*
 * YumaPlayer (2026) | Original work by MuwMix / GPL-3.0 License
 */

package moe.rukamori.archivetune.ui.screens.home.layout

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import moe.rukamori.archivetune.R

/**
 * A rearrangeable block of the YouTube Music home feed. [id] is persisted, so never rename one.
 * Category chips and the recap card are not blocks: they stay pinned to the top of the feed.
 */
enum class HomeBlock(
    val id: String,
    @StringRes val titleRes: Int,
) {
    QUICK_PICKS("quick_picks", R.string.quick_picks),
    GENRE_COLUMNS("genre_columns", R.string.home_block_genres_playlists),
    RECOMMENDATIONS("recommendations", R.string.home_block_for_you),
    COMMUNITY("community", R.string.home_block_community),
    SPEED_DIAL("speed_dial", R.string.speed_dial),
    KEEP_LISTENING("keep_listening", R.string.keep_listening),
    ACCOUNT_PLAYLISTS("account_playlists", R.string.home_block_account_playlists),
    FORGOTTEN_FAVORITES("forgotten_favorites", R.string.home_block_forgotten_favorites),
    SIMILAR("similar", R.string.home_block_similar),
    REMOTE_FEED("remote_feed", R.string.home_block_remote_feed),
    ;

    companion object {
        fun fromId(id: String): HomeBlock? = entries.firstOrNull { it.id == id }
    }
}

@Immutable
data class HomeLayout(
    val order: List<HomeBlock>,
    val hidden: Set<HomeBlock>,
) {
    val visibleOrder: List<HomeBlock> get() = order.filterNot { it in hidden }

    fun isVisible(block: HomeBlock): Boolean = block !in hidden

    fun move(from: Int, to: Int): HomeLayout {
        if (from !in order.indices || to !in order.indices || from == to) return this
        val mutable = order.toMutableList()
        mutable.add(to, mutable.removeAt(from))
        return copy(order = mutable)
    }

    fun withVisibility(block: HomeBlock, visible: Boolean): HomeLayout =
        copy(hidden = if (visible) hidden - block else hidden + block)

    fun serializeOrder(): String = order.joinToString(SEPARATOR) { it.id }

    fun serializeHidden(): String = hidden.sortedBy { it.ordinal }.joinToString(SEPARATOR) { it.id }

    companion object {
        private const val SEPARATOR = ","

        /** Mirrors the order the feed had before it became customizable. */
        val DefaultOrder: List<HomeBlock> =
            listOf(
                HomeBlock.QUICK_PICKS,
                HomeBlock.GENRE_COLUMNS,
                HomeBlock.RECOMMENDATIONS,
                HomeBlock.COMMUNITY,
                HomeBlock.SPEED_DIAL,
                HomeBlock.KEEP_LISTENING,
                HomeBlock.ACCOUNT_PLAYLISTS,
                HomeBlock.FORGOTTEN_FAVORITES,
                HomeBlock.SIMILAR,
                HomeBlock.REMOTE_FEED,
            )

        val Default = HomeLayout(DefaultOrder, emptySet())

        /** Blocks still shown while a category chip filters the feed (matches previous behaviour). */
        val FilterableBlocks: Set<HomeBlock> = setOf(HomeBlock.COMMUNITY, HomeBlock.REMOTE_FEED)

        /**
         * Parses a stored order. Unknown ids are dropped, duplicates collapse, and blocks missing from the
         * stored value (e.g. added in a later app version) are inserted after their nearest default
         * predecessor, so an update never loses a section or pushes it below the endless remote feed.
         */
        fun parse(storedOrder: String?, storedHidden: String?): HomeLayout {
            val parsed =
                storedOrder
                    .orEmpty()
                    .split(SEPARATOR)
                    .mapNotNull { HomeBlock.fromId(it.trim()) }
                    .distinct()
                    .toMutableList()

            if (parsed.isEmpty()) {
                parsed += DefaultOrder
            } else {
                DefaultOrder.forEachIndexed { defaultIndex, block ->
                    if (block in parsed) return@forEachIndexed
                    val predecessor =
                        DefaultOrder
                            .subList(0, defaultIndex)
                            .lastOrNull { it in parsed }
                    val insertAt = if (predecessor == null) 0 else parsed.indexOf(predecessor) + 1
                    parsed.add(insertAt, block)
                }
            }

            val hidden =
                storedHidden
                    .orEmpty()
                    .split(SEPARATOR)
                    .mapNotNull { HomeBlock.fromId(it.trim()) }
                    .toSet()

            return HomeLayout(parsed, hidden)
        }
    }
}
