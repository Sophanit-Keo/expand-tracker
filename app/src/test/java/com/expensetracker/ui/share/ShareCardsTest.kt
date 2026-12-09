package com.expensetracker.ui.share

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.expensetracker.R
import com.expensetracker.data.AppCurrency
import com.expensetracker.data.Category
import com.expensetracker.ui.labelRes
import com.expensetracker.util.JdkGif
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Locale
import kotlin.math.abs

/**
 * Share cards: every style, the PNG and GIF files. Sample images go to app/build/share-samples, and
 * into docs/share when recording screenshots (./gradlew recordRoborazziDebug).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ShareCardsTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val exporter by lazy { ShareExporter(context) }

    private val texts by lazy { textsIn(context) }

    private fun textsIn(context: Context) =
        ShareTexts(
            appName = context.getString(R.string.app_name),
            period = if (context.resources.configuration.locales[0].language == "km") "វិច្ឆិកា 2026" else "November 2026",
            spent = context.getString(R.string.total_spent),
            change = context.getString(R.string.share_change_down, 8, context.getString(R.string.compared_previous_month)),
            chartTitle = context.getString(R.string.share_daily),
            topCategories = context.getString(R.string.top_categories),
            transactions = context.getString(R.string.transactions),
            dailyAverage = context.getString(R.string.daily_average),
            topCategory = context.getString(R.string.share_top_category),
            total = context.getString(R.string.share_total),
            thanks = context.getString(R.string.share_thanks),
            other = context.getString(R.string.cat_other),
        )

    private val card by lazy { cardIn(context) }

    private fun cardIn(context: Context): ShareCard {
        val amounts = listOf(
            Category.FOOD to 412.30,
            Category.HOUSING to 350.00,
            Category.TRANSPORT to 168.75,
            Category.SHOPPING to 142.20,
            Category.BILLS to 96.40,
            Category.ENTERTAINMENT to 64.85,
            Category.HEALTH to 50.00,
        )
        val total = amounts.sumOf { it.second }
        // A month of days: everyday spending, rent on the 1st, bills mid-month, a quiet weekend or two.
        val days = listOf(
            362.0, 18.5, 22.0, 9.75, 31.2, 0.0, 12.0, 26.4, 41.0, 15.3,
            8.0, 19.9, 0.0, 0.0, 104.6, 23.1, 17.0, 29.8, 36.25, 11.0,
            48.9, 0.0, 14.2, 52.3, 27.0, 33.4, 9.1, 61.7, 20.0, 33.15,
        )
        return ShareCard(
            currency = AppCurrency.USD,
            total = total,
            changePercent = -8.2,
            count = 46,
            dailyAverage = total / 30,
            categories = amounts.map { (category, amount) -> ShareCategory(category, context.getString(category.labelRes), amount, (amount / total).toFloat()) },
            series = days,
        )
    }

    private val recording get() = System.getProperty("roborazzi.test.record") == "true"

    private fun sample(name: String, write: (File) -> Unit) {
        val dir = File("build/share-samples").apply { mkdirs() }
        val file = File(dir, name).also(write)
        if (recording) file.copyTo(File("../docs/share/$name").apply { parentFile?.mkdirs() }, overwrite = true)
    }

    private fun Bitmap.save(file: File) = file.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }

    private fun Bitmap.pixels() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

    @Test
    fun everyStyleDrawsAFullCard() {
        ShareStyle.entries.forEach { style ->
            val bitmap = exporter.render(style, card, texts, style.width, style.height, 1f)
            assertEquals(style.width, bitmap.width)
            assertEquals(style.height, bitmap.height)
            val pixels = bitmap.pixels()
            assertTrue("$style has detail", pixels.toSet().size > 200)
            val clear = pixels.count { Color.alpha(it) == 0 }
            if (style.transparent) {
                // A sticker: mostly see-through, with solid text and bars.
                assertEquals(0, Color.alpha(bitmap.getPixel(0, 0)))
                assertEquals(0, Color.alpha(bitmap.getPixel(style.width - 1, style.height - 1)))
                assertTrue("$style is mostly clear", clear > pixels.size / 2)
                assertTrue("$style has solid parts", pixels.count { Color.alpha(it) == 255 } > pixels.size / 50)
            } else {
                assertEquals("$style has a full background", 0, clear)
            }
            sample("${style.name.lowercase()}.png") { bitmap.save(it) }
            exporter.render(style, card, texts, style.width / 2, style.height / 2, 0.45f).save(File("build/share-samples/${style.name.lowercase()}-halfway.png"))
        }
    }

    @Test
    fun aStickerSitsOnAPhoto() {
        // A stand-in photo: an evening sky over hills.
        val photo = Bitmap.createBitmap(1080, 1350, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(photo)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, 0f, 1350f, intArrayOf(0xFF1E3A8A.toInt(), 0xFF7C3AED.toInt(), 0xFFF97316.toInt(), 0xFFFDBA74.toInt()), floatArrayOf(0f, 0.45f, 0.8f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, 1080f, 1350f, paint)
        paint.shader = null
        paint.color = 0xFF3B1F4A.toInt()
        canvas.drawPath(Path().apply { moveTo(0f, 1150f); quadTo(300f, 980f, 620f, 1160f); quadTo(860f, 1040f, 1080f, 1120f); lineTo(1080f, 1350f); lineTo(0f, 1350f); close() }, paint)
        paint.color = 0xFF24122E.toInt()
        canvas.drawPath(Path().apply { moveTo(0f, 1260f); quadTo(420f, 1120f, 1080f, 1250f); lineTo(1080f, 1350f); lineTo(0f, 1350f); close() }, paint)
        val clearSpot = photo.getPixel(1060, 1100)
        val sticker = exporter.render(ShareStyle.STICKER, card, texts, 1080, 1080, 1f)
        canvas.drawBitmap(sticker, 0f, 90f, null)
        // Where the sticker is clear, the photo shows through untouched.
        assertEquals(clearSpot, photo.getPixel(1060, 1100))
        sample("sticker-on-photo.png") { photo.save(it) }
    }

    @Test
    fun cardsCanBeInKhmer() {
        val khmer = context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag("km")) })
        val texts = textsIn(khmer)
        assertEquals("ចំណាយសរុប", texts.spent)
        val card = cardIn(khmer)
        ShareStyle.entries.forEach { style ->
            val bitmap = exporter.render(style, card, texts, style.width / 2, style.height / 2, 1f)
            assertTrue(bitmap.pixels().toSet().size > 100)
            bitmap.save(File("build/share-samples/${style.name.lowercase()}-km.png"))
        }
    }

    @Test
    fun theAnimationBuildsUpToTheFinishedCard() {
        ShareStyle.entries.forEach { style ->
            val start = exporter.render(style, card, texts, 540, style.height / 2, 0f)
            val middle = exporter.render(style, card, texts, 540, style.height / 2, 0.5f)
            val end = exporter.render(style, card, texts, 540, style.height / 2, 1f)
            assertFalse("$style moves", start.sameAs(end))
            assertFalse("$style moves", middle.sameAs(end))
            // Past the end nothing changes any more.
            assertTrue(exporter.render(style, card, texts, 540, style.height / 2, 1.5f).sameAs(end))
        }
    }

    @Test
    fun amountsCanBeHidden() {
        val hidden = card.copy(showAmounts = false)
        ShareStyle.entries.forEach { style ->
            val shown = exporter.render(style, card, texts, 540, style.height / 2, 1f)
            assertFalse("$style hides amounts", exporter.render(style, hidden, texts, 540, style.height / 2, 1f).sameAs(shown))
        }
        sample("classic-private.png") { exporter.render(ShareStyle.CLASSIC, hidden, texts, 1080, 1350, 1f).save(it) }
    }

    @Test
    fun onlyTheTopCategoriesAreNamed() {
        val top = card.top(3, "Other")
        assertEquals(listOf(Category.FOOD, Category.HOUSING, null), top.map { it.category })
        assertEquals("Other", top.last().label)
        assertEquals(card.total - 412.30 - 350.00, top.last().amount, 1e-9)
        assertEquals(1f, top.sumOf { it.share.toDouble() }.toFloat(), 1e-4f)
        assertEquals(card.categories, card.top(7, "Other"))
        assertNull(card.top(6, "Other").last().category)
    }

    @Test
    fun aStickerPngKeepsItsTransparency() {
        val file = runBlocking { exporter.export(ShareStyle.STICKER, ShareFormat.PNG, card, texts) }
        assertTrue(file.name.endsWith(".png"))
        val header = file.readBytes().take(4).map { it.toInt() and 0xFF }
        assertEquals(listOf(0x89, 'P'.code, 'N'.code, 'G'.code), header)
        val image = BitmapFactory.decodeFile(file.path)
        assertEquals(1080, image.width)
        assertEquals(1080, image.height)
        assertTrue(image.hasAlpha())
        assertEquals(0, Color.alpha(image.getPixel(0, 0)))
    }

    @Test
    fun aGifIsTheAnimationOnALoop() {
        val file = runBlocking { exporter.export(ShareStyle.CLASSIC, ShareFormat.GIF, card, texts) }
        val bytes = file.readBytes()
        assertEquals("GIF89a", String(bytes, 0, 6, Charsets.US_ASCII))
        assertTrue("small enough to share: ${bytes.size / 1024} KB", bytes.size < 3_000_000)

        val gif = JdkGif.read(bytes)
        val frames = gif.frames.size
        assertEquals(ShareExporter.FRAMES + 1, frames)
        assertTrue("loops forever", gif.loopsForever)
        assertEquals(List(ShareExporter.FRAMES) { ShareExporter.FRAME_MS / 10 } + ShareExporter.HOLD_MS / 10, gif.frames.map { it.delay })

        // The last frame is the finished card (within the 256-colour palette).
        val last = gif.frames.last()
        assertEquals(540, last.width)
        assertEquals(675, last.height)
        val expected = exporter.render(ShareStyle.CLASSIC, card, texts, 540, 675, 1f)
        var error = 0L
        for (y in 0 until 675 step 3) for (x in 0 until 540 step 3) {
            val a = expected.getPixel(x, y)
            val b = last.rgb(x, y)
            error += abs(Color.red(a) - (b shr 16 and 0xFF)) + abs(Color.green(a) - (b shr 8 and 0xFF)) + abs(Color.blue(a) - (b and 0xFF))
        }
        val average = error / (180 * 225 * 3.0)
        assertTrue("average colour error $average", average < 4)
        sample("classic.gif") { file.copyTo(it, overwrite = true) }
    }

    @Test
    fun eachExportReplacesTheLastOne() {
        runBlocking {
            exporter.export(ShareStyle.NIGHT, ShareFormat.PNG, card, texts)
            val second = exporter.export(ShareStyle.OCEAN, ShareFormat.GIF, card, texts)
            assertEquals(listOf(second.name), File(context.cacheDir, ShareExporter.DIRECTORY).list()!!.toList())
            sample("ocean.gif") { second.copyTo(it, overwrite = true) }
        }
    }
}
