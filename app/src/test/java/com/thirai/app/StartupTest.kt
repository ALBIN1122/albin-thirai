package com.thirai.app

import android.os.Looper
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Opens the app the way a phone does and lets the first frames run: it must not crash. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StartupTest {
    @Test fun opensWithoutCrashing() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        repeat(20) { shadowOf(Looper.getMainLooper()).idle() }
        assertTrue(!activity.isFinishing)
        assertTrue(FreeRepo.get(activity).films.value.size > 1000)
    }
}
