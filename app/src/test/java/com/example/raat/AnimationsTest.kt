package com.example.raat

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.LottieDrawable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Every animation in res/raw loads in Android's Lottie player with nothing it cannot draw, and draws something.
 *  Frames go to app/build/animations, to compare with the same files in a browser. */
@RunWith(RobolectricTestRunner::class)
class AnimationsTest {
    private val animations = mapOf(
        "welcome" to R.raw.welcome, "permissions" to R.raw.permissions, "waiting" to R.raw.waiting,
        "searching" to R.raw.searching, "coming" to R.raw.coming, "helped" to R.raw.helped, "mail" to R.raw.mail,
    )

    @Test fun allPlayOnAndroid() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val out = File("build/animations").apply { mkdirs() }
        for ((name, id) in animations) {
            val result = LottieCompositionFactory.fromRawResSync(context, id)
            val composition = result.value
            assertNotNull("$name did not load: ${result.exception}", composition)
            assertEquals("$name uses things Android cannot draw", emptyList<String>(), composition!!.warnings.toList())
            if (name == "welcome") assertNotNull("welcome needs its loop marker", composition.getMarker("loop"))
            if (name == "mail") for (part in listOf("ask", "open", "code")) assertNotNull("mail needs its $part part", composition.getMarker(part))
            val frames = listOf(0f, composition.endFrame * .3f, composition.endFrame * .6f, composition.endFrame - 1)
            for (frame in frames) {
                val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap).apply { drawColor(0xFF0B3A2E.toInt()) }
                LottieDrawable().apply {
                    setComposition(composition)
                    setBounds(0, 0, 400, 400)
                    this.frame = frame.toInt()
                    draw(canvas)
                }
                val drawn = (0 until 400 step 8).sumOf { x -> (0 until 400 step 8).count { y -> bitmap.getPixel(x, y) != 0xFF0B3A2E.toInt() } }
                assertTrue("$name frame $frame drew nothing", drawn > 100)
                File(out, "$name-${frame.toInt()}.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }
}
