package io.github.bonfiglioalessio.openlauncher.util

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeLongSwipeActionTest {

    @Test
    fun `fromId round-trips every action and falls back to the default`() {
        HomeLongSwipeAction.entries.forEach { action ->
            assertEquals(action, HomeLongSwipeAction.fromId(action.id))
        }
        assertEquals(HomeLongSwipeAction.DEFAULT, HomeLongSwipeAction.fromId(null))
        assertEquals(HomeLongSwipeAction.DEFAULT, HomeLongSwipeAction.fromId(""))
        assertEquals(HomeLongSwipeAction.DEFAULT, HomeLongSwipeAction.fromId("bogus"))
        assertEquals(HomeLongSwipeAction.ALL_APPS, HomeLongSwipeAction.DEFAULT)
        assertEquals(HomeLongSwipeAction.ALL_APPS, HomeLongSwipeAction.fromId("all_apps"))
        assertEquals(HomeLongSwipeAction.NONE, HomeLongSwipeAction.fromId("none"))
    }

    @Test
    fun `ids are exactly the documented storage values`() {
        assertEquals("search", HomeLongSwipeAction.SEARCH.id)
        assertEquals("all_apps", HomeLongSwipeAction.ALL_APPS.id)
        assertEquals("none", HomeLongSwipeAction.NONE.id)
    }
}
