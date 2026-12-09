package com.expensetracker.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Encodes with [GifEncoder] and decodes with the JDK's own GIF reader. */
class GifEncoderTest {
    private class Decoded(val frames: List<JdkGif.Frame>, val delays: List<Int>, val transparentFlags: List<Boolean>, val loops: Boolean)

    private fun decode(bytes: ByteArray): Decoded {
        val gif = JdkGif.read(bytes)
        return Decoded(gif.frames, gif.frames.map { it.delay }, gif.frames.map { it.transparent }, gif.loopsForever)
    }

    private fun solid(width: Int, height: Int, color: (Int, Int) -> Int) = IntArray(width * height) { color(it % width, it / width) }

    @Test
    fun flatColoursFramesAndTimingSurviveExactly() {
        val red = 0xFFE53935.toInt()
        val blue = 0xFF2F7BFF.toInt()
        val white = 0xFFFFFFFF.toInt()
        val w = 16
        val h = 8
        val frames = listOf(
            GifEncoder.Frame(solid(w, h) { x, _ -> if (x < 8) red else blue }, 60),
            GifEncoder.Frame(solid(w, h) { _, y -> if (y < 4) white else red }, 60),
            GifEncoder.Frame(solid(w, h) { _, _ -> blue }, 3000),
        )
        val decoded = decode(GifEncoder.encode(w, h, frames))

        assertEquals(3, decoded.frames.size)
        assertEquals(listOf(6, 6, 300), decoded.delays)
        assertTrue("loops forever", decoded.loops)
        assertEquals(listOf(false, false, false), decoded.transparentFlags)
        frames.forEachIndexed { f, frame ->
            val image = decoded.frames[f]
            assertEquals(w, image.width)
            assertEquals(h, image.height)
            for (y in 0 until h) for (x in 0 until w) {
                assertEquals("frame $f at $x,$y", frame.pixels[y * w + x], image.rgb(x, y))
            }
        }
    }

    @Test
    fun seeThroughPixelsStayTransparent() {
        val w = 10
        val h = 10
        val pixels = solid(w, h) { x, y -> if (x in 3..6 && y in 3..6) 0xFFFFFFFF.toInt() else 0x00000000 }
        val decoded = decode(GifEncoder.encode(w, h, listOf(GifEncoder.Frame(pixels, 100)), transparent = true))
        val image = decoded.frames.single()
        assertEquals(listOf(true), decoded.transparentFlags)
        assertEquals(0, image.rgb(0, 0) ushr 24)
        assertEquals(0xFFFFFFFF.toInt(), image.rgb(5, 5))
        // Half-transparent edges become solid or clear (GIF has no partial transparency).
        val soft = solid(w, h) { _, _ -> 0x80FFFFFF.toInt() }
        assertEquals(0xFFFFFFFF.toInt(), decode(GifEncoder.encode(w, h, listOf(GifEncoder.Frame(soft, 100)), transparent = true)).frames.single().rgb(1, 1))
    }

    @Test
    fun bigNoisyImagesStayCloseToTheOriginal() {
        // Enough detail to fill the 4096-entry LZW table several times, and far more than 256 colours.
        val w = 400
        val h = 300
        var seed = 42L
        fun noise(): Int {
            seed = seed * 6364136223846793005L + 1442695040888963407L
            return ((seed ushr 33) % 24).toInt()
        }
        val pixels = solid(w, h) { x, y ->
            val r = (x * 255 / (w - 1) + noise()).coerceAtMost(255)
            val g = (y * 255 / (h - 1) + noise()).coerceAtMost(255)
            val b = ((x + y) * 255 / (w + h - 2))
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        val bytes = GifEncoder.encode(w, h, listOf(GifEncoder.Frame(pixels, 100)))
        val image = decode(bytes).frames.single()
        var worst = 0
        var sum = 0L
        for (y in 0 until h) for (x in 0 until w) {
            val a = pixels[y * w + x]
            val b = image.rgb(x, y)
            val d = maxOf(abs((a shr 16 and 0xFF) - (b shr 16 and 0xFF)), abs((a shr 8 and 0xFF) - (b shr 8 and 0xFF)), abs((a and 0xFF) - (b and 0xFF)))
            worst = maxOf(worst, d)
            sum += d
        }
        assertTrue("average error ${sum / (w * h)}", sum / (w * h) <= 12)
        assertTrue("worst error $worst", worst <= 48)
    }

    @Test
    fun streamingAsksForEachFrameOnceInOrder() {
        val asked = mutableListOf<Int>()
        val w = 4
        val h = 4
        val palette = listOf(solid(w, h) { x, _ -> if (x < 2) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() })
        val bytes = GifEncoder.encode(w, h, 5, palette) { i ->
            asked += i
            GifEncoder.Frame(solid(w, h) { x, _ -> if (x < i % 3) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }, 50)
        }
        assertEquals(listOf(0, 1, 2, 3, 4), asked)
        assertEquals(5, decode(bytes).frames.size)
    }
}
