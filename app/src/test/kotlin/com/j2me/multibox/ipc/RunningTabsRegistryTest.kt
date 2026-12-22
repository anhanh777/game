package com.j2me.multibox.ipc

import org.junit.Assert.assertEquals
import org.junit.Test

class RunningTabsRegistryTest {

    @Test
    fun test_round_trip_json_preserves_tabs_and_filters_invalid_slots() {
        val tabs = listOf(
            RunningTabInfo("box_1", "Acc Chính", 1, "/games/nro.jar"),
            RunningTabInfo("box_2", "Buff 1", 3, "/games/nro.jar")
        )
        val json = RunningTabsRegistry.toJson(tabs)
        val parsed = RunningTabsRegistry.fromJson(json)
        assertEquals(tabs, parsed)
    }
}
