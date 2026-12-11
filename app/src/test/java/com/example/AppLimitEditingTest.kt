package com.example

import android.app.Application
import androidx.room.Room
import com.example.data.local.LockInDatabase
import com.example.data.local.RestrictedAppEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AppLimitEditingTest {
    private lateinit var database: LockInDatabase
    private val dao get() = database.lockInDao()
    private val fresh = RestrictedAppEntity("com.google.android.youtube", "YouTube", useAbsoluteTime = false,
        hasShortVideoContent = true, hasVideoContent = true,
        individualLimitMinutes = 60, individualRemainingSeconds = 3600,
        shortVideoLimitMinutes = 20, shortVideoRemainingSeconds = 1200,
        longVideoLimitMinutes = 40, longVideoRemainingSeconds = 2400)

    @Before fun prepare() {
        database = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), LockInDatabase::class.java).build()
    }

    @After fun close() = database.close()

    @Test fun exhaustedShortsLockEditingButKeepLongVideosAvailable() {
        val spent = fresh.copy(shortVideoRemainingSeconds = 0)
        assertTrue(spent.isLimitEditingLocked)
        assertFalse(spent.isLimitDepleted)
        assertEquals(2400L, spent.totalAvailableSeconds)
    }

    @Test fun eitherUsedBucketLocksEditingWithoutDependingOnTheCombinedBalance() {
        assertTrue(fresh.copy(shortVideoRemainingSeconds = 1199).isLimitEditingLocked)
        assertTrue(fresh.copy(longVideoRemainingSeconds = 0).isLimitEditingLocked)
        assertTrue(fresh.copy(shortVideoRemainingSeconds = 0, longVideoRemainingSeconds = 3600).isLimitEditingLocked)
        assertFalse(fresh.isLimitEditingLocked)
    }

    @Test fun inactiveVideoRulesDoNotLockAnUnusedLimit() {
        assertFalse(fresh.copy(shortVideoLimitMinutes = 0, shortVideoRemainingSeconds = 0).isLimitEditingLocked)
        assertFalse(fresh.copy(isLimited = false, shortVideoRemainingSeconds = 0).isLimitEditingLocked)
    }

    @Test fun exhaustedAbsoluteLimitRequiresUnlock() {
        assertTrue(fresh.copy(useAbsoluteTime = true, individualRemainingSeconds = 0).isLimitEditingLocked)
        assertTrue(fresh.copy(useAbsoluteTime = true, isBlocked = true).isLimitEditingLocked)
    }

    @Test fun staleEditorCannotRefillShortsOrDisableMonitoring() = runBlocking {
        dao.insertOrUpdateApp(fresh.copy(shortVideoRemainingSeconds = 0, individualRemainingSeconds = 2400))
        assertFalse(dao.saveAppConfiguration(fresh.copy(shortVideoLimitMinutes = 25, shortVideoRemainingSeconds = 1500)))
        assertFalse(dao.saveAppConfiguration(fresh.copy(isLimited = false)))
        assertFalse(dao.saveAppConfiguration(fresh.copy(useAbsoluteTime = true)))
        val saved = dao.getApp(fresh.packageName)!!
        assertEquals(0L, saved.shortVideoRemainingSeconds)
        assertEquals(20, saved.shortVideoLimitMinutes)
        assertEquals(2400L, saved.longVideoRemainingSeconds)
        assertTrue(saved.isLimited)
        assertFalse(saved.useAbsoluteTime)
    }

    @Test fun staleEditorCannotRefillAnExhaustedLongVideoLimit() = runBlocking {
        dao.insertOrUpdateApp(fresh.copy(longVideoRemainingSeconds = 0))
        assertFalse(dao.saveAppConfiguration(fresh.copy(longVideoLimitMinutes = 45, longVideoRemainingSeconds = 2700)))
        assertEquals(0L, dao.getApp(fresh.packageName)!!.longVideoRemainingSeconds)
        assertEquals(1200L, dao.getApp(fresh.packageName)!!.shortVideoRemainingSeconds)
    }

    @Test fun removalIsRejectedUntilTheExistingUnlockResetOccurs() = runBlocking {
        dao.insertOrUpdateApp(fresh.copy(shortVideoRemainingSeconds = 0))
        assertFalse(dao.removeAppConfiguration(fresh.packageName))
        assertNotNull(dao.getApp(fresh.packageName))
        dao.resetAppTimer(fresh.packageName)
        assertTrue(dao.saveAppConfiguration(fresh.copy(shortVideoLimitMinutes = 25, shortVideoRemainingSeconds = 1500)))
        assertTrue(dao.removeAppConfiguration(fresh.packageName))
        assertNull(dao.getApp(fresh.packageName))
    }

    @Test fun newAndUnusedLimitsRemainEditable() = runBlocking {
        assertTrue(dao.saveAppConfiguration(fresh))
        assertTrue(dao.saveAppConfiguration(fresh.copy(shortVideoLimitMinutes = 25, shortVideoRemainingSeconds = 1500)))
        assertEquals(25, dao.getApp(fresh.packageName)!!.shortVideoLimitMinutes)
    }
}
