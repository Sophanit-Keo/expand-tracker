package com.expensetracker.ui.share

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import com.expensetracker.util.GifEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class ShareFormat(val mime: String, val extension: String) {
    PNG("image/png", "png"),
    GIF("image/gif", "gif"),
}

/** Turns a card into a PNG or an animated GIF file, and hands it to other apps or to Photos. */
class ShareExporter(private val context: Context) {
    private val renderer = ShareCardRenderer(context)

    /** Writes the card to the app's cache (replacing earlier exports) and returns the file. */
    suspend fun export(style: ShareStyle, format: ShareFormat, card: ShareCard, texts: ShareTexts): File = withContext(Dispatchers.Default) {
        val dir = File(context.cacheDir, DIRECTORY).apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "expense-tracker-${style.name.lowercase()}-${System.currentTimeMillis()}.${format.extension}")
        when (format) {
            ShareFormat.PNG -> {
                val bitmap = render(style, card, texts, style.width, style.height, 1f)
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bitmap.recycle()
            }
            ShareFormat.GIF -> file.writeBytes(gif(style, card, texts))
        }
        file
    }

    fun render(style: ShareStyle, card: ShareCard, texts: ShareTexts, width: Int, height: Int, progress: Float): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        renderer.draw(Canvas(bitmap), style, card, texts, width, height, progress)
        return bitmap
    }

    /** The card's animation at half size: [FRAMES] steps, then the finished card held for a few seconds. */
    fun gif(style: ShareStyle, card: ShareCard, texts: ShareTexts): ByteArray {
        val width = style.width / 2
        val height = style.height / 2
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pixels = IntArray(width * height)
        fun frameAt(progress: Float): IntArray {
            bitmap.eraseColor(Color.TRANSPARENT)
            renderer.draw(canvas, style, card, texts, width, height, progress)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            return pixels
        }
        // Colours of the finished card and of the halfway point (fading text, growing bars).
        val palette = listOf(frameAt(1f).copyOf(), frameAt(0.5f).copyOf())
        val bytes = GifEncoder.encode(width, height, FRAMES + 1, palette, style.transparent) { i ->
            GifEncoder.Frame(frameAt(i / FRAMES.toFloat()), if (i == FRAMES) HOLD_MS else FRAME_MS)
        }
        bitmap.recycle()
        return bytes
    }

    fun shareIntent(file: File, format: ShareFormat, chooserTitle: String): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = format.mime
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    /** Copies the file into Pictures/Expense Tracker. Needs Android 10, which needs no storage permission. */
    @RequiresApi(Build.VERSION_CODES.Q)
    suspend fun saveToPhotos(file: File, format: ShareFormat): Uri? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
            put(MediaStore.Images.Media.MIME_TYPE, format.mime)
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Expense Tracker")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values) ?: return@withContext null
        runCatching {
            resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } } ?: error("No output stream")
            resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            uri
        }.getOrElse {
            resolver.delete(uri, null, null)
            null
        }
    }

    companion object {
        const val DIRECTORY = "shared"
        const val FRAMES = 24
        const val FRAME_MS = 60
        const val HOLD_MS = 3000
    }
}
