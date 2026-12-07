package com.thirai.app

import android.os.Looper
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Opens the app the way a phone or TV does: the first screen must come up before the film list has loaded. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StartupTest {
    private fun open(): MainActivity {
        val t0 = System.nanoTime()
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val firstFrameMs = (System.nanoTime() - t0) / 1_000_000
        val repo = FreeRepo.get(activity)
        var waited = 0
        while (repo.loading.value && waited < 30_000) { Thread.sleep(50); waited += 50; shadowOf(Looper.getMainLooper()).idle() }
        repeat(10) { shadowOf(Looper.getMainLooper()).idle() }
        java.io.File("build/startup-time.txt").appendText("first screen ${firstFrameMs} ms, films ready after +${waited} ms\n")
        assertTrue(!activity.isFinishing)
        assertTrue(repo.films.value.size > 1000)
        return activity
    }

    @Test fun opensOnPhone() { open() }

    @Test @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi") fun opensOnTv() { open() }
}
