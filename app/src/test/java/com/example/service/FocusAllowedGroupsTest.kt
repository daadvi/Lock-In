package com.example.service

import com.example.LockInApplication
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FocusAllowedGroupsTest {
    @Test fun threeGroupsPersistIndependentlyAndDoNotChangeTheCurrentSelection() {
        val app = LockInApplication.instance
        FocusTimeManager.setEmergencyAllowedPackages(app, listOf("current.app"))
        for (index in 0..2) {
            FocusTimeManager.saveAllowedAppGroup(app, index, "Situação $index",
                listOf("app.$index", "app.$index", "", "maps.$index", "chat.$index", "excess.$index"))
        }
        val groups = FocusTimeManager.getAllowedAppGroups(app)
        assertEquals(3, groups.size)
        groups.forEachIndexed { index, group ->
            assertEquals("Situação $index", group.name)
            assertEquals(listOf("app.$index", "maps.$index", "chat.$index"), group.packages)
        }
        assertEquals(listOf("current.app"), FocusTimeManager.getAllowedPackages(app))
        FocusTimeManager.setEmergencyAllowedPackages(app, groups[1].packages)
        FocusTimeManager.startFocusSession(app, 5, groups[1].packages)
        assertEquals(groups[1].packages.toSet(), FocusTimeManager.getAllowedPackages(app).toSet())
        FocusTimeManager.stopFocusSession(app)
    }
}
