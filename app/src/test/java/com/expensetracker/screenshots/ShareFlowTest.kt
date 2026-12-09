package com.expensetracker.screenshots

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.expensetracker.ExpenseApp
import com.expensetracker.MainActivity
import com.expensetracker.data.AppCurrency
import com.expensetracker.data.Category
import com.expensetracker.data.Expense
import com.expensetracker.ui.analytics.AnalyticsTab
import com.expensetracker.ui.analytics.AnalyticsTabs
import com.expensetracker.ui.share.ShareExporter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** Sharing a period's spending as a card, from Analytics to the Android share sheet. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h880dp")
class ShareFlowTest {
    @get:Rule(order = 0)
    val skipSetup = SkipFirstRunSetup()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    private val app get() = ApplicationProvider.getApplicationContext<ExpenseApp>()
    private val container get() = app.container

    @Before
    fun reset(): Unit = runBlocking {
        // FileProvider keeps each authority's folders in a static map, but every Robolectric test
        // gets a new cache folder: forget the last test's.
        FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }.let { (it.get(null) as MutableMap<*, *>).clear() }
        container.expenseRepository.clear()
        container.settingsRepository.setCurrency(AppCurrency.USD)
        AnalyticsTabs.selected.value = AnalyticsTab.SPENDING
        val today = LocalDate.now()
        listOf(
            Expense(amount = 24.50, category = Category.FOOD, note = "Dinner", date = today),
            Expense(amount = 60.00, category = Category.GROCERIES, note = "Market", date = today.withDayOfMonth(1)),
            Expense(amount = 12.00, category = Category.TRANSPORT, note = "Tuk-tuk", date = today),
        ).forEach { container.expenseRepository.add(it) }
    }

    /** Waits for work on other threads (exporting, DataStore) while letting the main thread run. */
    private fun waitFor(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 20_000
        while (!condition() && System.currentTimeMillis() < deadline) {
            compose.waitForIdle()
            Thread.sleep(20)
        }
        assertTrue(condition())
    }

    private fun openShare() {
        compose.waitUntilAtLeastOneExists(hasTestTag("nav_analytics"), timeoutMillis = 10_000)
        compose.onNode(hasTestTag("nav_analytics")).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("share_period"), timeoutMillis = 10_000)
        compose.onNode(hasTestTag("share_period")).performClick()
    }

    /** The send intent inside the share sheet the app opened. */
    private fun sharedIntent(): Intent {
        val activity = shadowOf(compose.activity)
        waitFor { activity.peekNextStartedActivity() != null }
        val chooser = activity.nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        assertNotNull(send)
        assertEquals(Intent.ACTION_SEND, send!!.action)
        assertTrue("the receiving app may read the file", send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        return send
    }

    private fun sharedFile(send: Intent): File {
        val uri = send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)!!
        assertEquals("content", uri.scheme)
        assertEquals("${app.packageName}.files", uri.authority)
        return File(File(app.cacheDir, ShareExporter.DIRECTORY), uri.lastPathSegment!!)
    }

    @Test
    fun thisMonthIsSharedAsAnAnimatedGif() {
        openShare()
        compose.waitUntilAtLeastOneExists(hasTestTag("share_style_name") and hasText("Classic"), timeoutMillis = 10_000)
        compose.onNode(hasTestTag("share_preview_classic")).assertExists()
        compose.onNode(hasTestTag("format_gif")).performClick()
        compose.onNode(hasTestTag("share_export")).performClick()

        val send = sharedIntent()
        assertEquals("image/gif", send.type)
        val bytes = sharedFile(send).readBytes()
        assertEquals("GIF89a", String(bytes, 0, 6, Charsets.US_ASCII))
    }

    @Test
    fun aStickerIsATransparentPng() {
        openShare()
        compose.waitUntilAtLeastOneExists(hasTestTag("style_sticker"), timeoutMillis = 10_000)
        compose.onNode(hasTestTag("format_gif")).performClick()
        compose.onNode(hasTestTag("style_sticker")).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("share_style_name") and hasText("Sticker"), timeoutMillis = 10_000)
        // GIF can't do soft see-through edges, so stickers are PNG only.
        compose.onNode(hasTestTag("format_gif")).assertIsNotEnabled()
        compose.onNode(hasTestTag("format_png")).assertIsEnabled()
        compose.onNode(hasText("Stickers are saved as PNG", substring = true)).assertExists()
        compose.onNode(hasTestTag("share_export")).performClick()

        val send = sharedIntent()
        assertEquals("image/png", send.type)
        val header = sharedFile(send).readBytes().take(4).map { it.toInt() and 0xFF }
        assertEquals(listOf(0x89, 'P'.code, 'N'.code, 'G'.code), header)
    }

    @Test
    fun aPeriodWithoutSpendingHasNothingToShare() {
        runBlocking { container.expenseRepository.clear() }
        openShare()
        compose.waitUntilAtLeastOneExists(hasText("Nothing to share yet"), timeoutMillis = 10_000)
        compose.onNode(hasTestTag("share_export")).assertDoesNotExist()
    }
}
