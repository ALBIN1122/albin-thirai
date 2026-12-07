package com.thirai.app

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders screens at phone sizes into build/shots, to check the layout by eye. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h851dp-port-xxhdpi")
class ScreenshotTest {
    private fun shot(name: String, tab: Int = 0, film: String? = null, fontScale: Float = 1f, folder: String? = null, year: Int? = null) {
        RuntimeEnvironment.setFontScale(fontScale)
        val i = Intent(RuntimeEnvironment.getApplication(), MainActivity::class.java).putExtra("tab", tab)
        if (film != null) i.putExtra("film", film)
        if (folder != null) i.putExtra("folder", folder)
        if (year != null) i.putExtra("year", year)
        val a = Robolectric.buildActivity(MainActivity::class.java, i).setup().get()
        val repo = FreeRepo.get(a)
        var waited = 0
        while (repo.loading.value && waited < 30_000) { Thread.sleep(50); waited += 50; shadowOf(Looper.getMainLooper()).idle() }
        repeat(30) { shadowOf(Looper.getMainLooper()).idle() }
        val v = a.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        File("build/shots").mkdirs()
        File("build/shots/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    // Small, standard, large and tall phones, a phone on its side, and tablets; large system text.
    @Test @Config(qualifiers = "w320dp-h640dp-port-hdpi") fun p320() = all("320")
    @Test @Config(qualifiers = "w360dp-h780dp-port-xhdpi") fun p360() = all("360")
    @Test @Config(qualifiers = "w393dp-h851dp-port-xxhdpi") fun p393() = all("393")
    @Test @Config(qualifiers = "w412dp-h915dp-port-xxhdpi") fun p412() = all("412")
    @Test @Config(qualifiers = "w851dp-h393dp-land-xxhdpi") fun landscape() = all("land")
    @Test @Config(qualifiers = "w600dp-h960dp-port-xhdpi") fun tablet7() = all("600")
    @Test @Config(qualifiers = "w800dp-h1280dp-port-xhdpi") fun tablet10() = all("800")

    // Tall windows so the folders below the header are in the picture.
    @Test @Config(qualifiers = "w360dp-h1500dp-port-xhdpi") fun folders() {
        shot("folders-top", fontScale = 1.3f)
        shot("folders-malayalam", folder = "ML", fontScale = 1.3f)
        shot("folders-year", folder = "ML", year = 1986, fontScale = 1.3f)
    }
    @Test @Config(qualifiers = "w960dp-h1200dp-land-xhdpi") fun foldersWide() {
        shot("folders-wide-top")
        shot("folders-wide-tamil", folder = "TA")
    }

    private fun all(tag: String) {
        shot("$tag-free", fontScale = 1.3f)
        shot("$tag-classics", tab = 1, fontScale = 1.3f)
        shot("$tag-detail", tab = 1, film = "kannathil-muthamittal", fontScale = 1.3f)
    }
}
