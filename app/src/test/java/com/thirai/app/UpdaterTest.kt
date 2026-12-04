package com.thirai.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test fun versions() {
        assertTrue(Updater.isNewer("1.6", "1.5"))
        assertTrue(Updater.isNewer("1.10", "1.9"))
        assertTrue(Updater.isNewer("2.0", "1.9.9"))
        assertFalse(Updater.isNewer("1.5", "1.5"))
        assertFalse(Updater.isNewer("1.4", "1.5"))
        assertFalse(Updater.isNewer("1.5.0", "1.5"))
    }
}
