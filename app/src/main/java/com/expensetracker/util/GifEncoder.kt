package com.expensetracker.util

import java.io.ByteArrayOutputStream

/**
 * A small animated GIF (GIF89a) encoder for share images: one 256-colour palette shared by all
 * frames (median cut over the frames' colours), LZW compression and an endless loop.
 *
 * Frames are ARGB pixels, row by row. With [transparent], pixels whose alpha is below 128 become
 * see-through (GIF transparency is on or off, so soft edges become hard ones).
 */
object GifEncoder {
    class Frame(val pixels: IntArray, val delayMs: Int)

    private const val MAX_SAMPLES = 400_000

    fun encode(width: Int, height: Int, frames: List<Frame>, transparent: Boolean = false): ByteArray =
        encode(width, height, frames.size, frames.map { it.pixels }, transparent) { frames[it] }

    /**
     * Streaming form: [frame] is asked for frames one at a time, in order, so only one needs to be
     * in memory. The palette is built from [paletteFrames], which should hold every colour used.
     */
    fun encode(
        width: Int,
        height: Int,
        frameCount: Int,
        paletteFrames: List<IntArray>,
        transparent: Boolean = false,
        frame: (Int) -> Frame,
    ): ByteArray {
        require(width in 1..0xFFFF && height in 1..0xFFFF) { "Bad size $width×$height" }
        require(frameCount > 0 && paletteFrames.isNotEmpty()) { "No frames" }

        val transparentIndex = if (transparent) 255 else -1
        val palette = Palette.build(paletteFrames, if (transparent) 255 else 256, transparent)
        val out = ByteArrayOutputStream()
        out.writeAscii("GIF89a")
        // Logical screen: global colour table of 256 entries (size field 7 → 2^8).
        out.le16(width)
        out.le16(height)
        out.write(0xF7)
        out.write(0) // background colour index
        out.write(0) // square pixels
        for (i in 0 until 256) {
            val c = if (i < palette.size) palette.colors[i] else 0
            out.write((c shr 16) and 0xFF)
            out.write((c shr 8) and 0xFF)
            out.write(c and 0xFF)
        }
        // Loop forever (NETSCAPE2.0 application extension).
        out.write(0x21); out.write(0xFF); out.write(11)
        out.writeAscii("NETSCAPE2.0")
        out.write(3); out.write(1); out.le16(0); out.write(0)

        val indices = ByteArray(width * height)
        for (f in 0 until frameCount) {
            val frame = frame(f)
            require(frame.pixels.size == width * height) { "Frame size doesn't match $width×$height" }
            // Graphic control: delay in 1/100 s; transparent frames are cleared before the next one.
            out.write(0x21); out.write(0xF9); out.write(4)
            val disposal = if (transparent) 2 else 1
            out.write((disposal shl 2) or (if (transparent) 1 else 0))
            out.le16((frame.delayMs / 10).coerceIn(2, 0xFFFF))
            out.write(if (transparent) transparentIndex else 0)
            out.write(0)
            // Image descriptor: the whole screen, no local colour table.
            out.write(0x2C)
            out.le16(0); out.le16(0); out.le16(width); out.le16(height)
            out.write(0)
            for (i in indices.indices) {
                val argb = frame.pixels[i]
                indices[i] = if (transparent && (argb ushr 24) < 128) transparentIndex.toByte() else palette.indexOf(argb).toByte()
            }
            Lzw.write(out, indices, minCodeSize = 8)
        }
        out.write(0x3B)
        return out.toByteArray()
    }

    private fun ByteArrayOutputStream.le16(value: Int) {
        write(value and 0xFF)
        write((value shr 8) and 0xFF)
    }

    private fun ByteArrayOutputStream.writeAscii(text: String) = write(text.toByteArray(Charsets.US_ASCII))

    /** Up to 256 colours chosen by median cut over 15-bit colour bins, with a cached nearest-colour lookup. */
    private class Palette(val colors: IntArray, val size: Int) {
        private val lookup = IntArray(1 shl 15) { -1 }

        fun indexOf(argb: Int): Int {
            val key = key(argb)
            val cached = lookup[key]
            if (cached >= 0) return cached
            val r = (argb shr 16) and 0xFF
            val g = (argb shr 8) and 0xFF
            val b = argb and 0xFF
            var best = 0
            var bestDistance = Int.MAX_VALUE
            for (i in 0 until size) {
                val c = colors[i]
                val dr = ((c shr 16) and 0xFF) - r
                val dg = ((c shr 8) and 0xFF) - g
                val db = (c and 0xFF) - b
                val d = 2 * dr * dr + 4 * dg * dg + 3 * db * db
                if (d < bestDistance) {
                    bestDistance = d
                    best = i
                }
            }
            lookup[key] = best
            return best
        }

        companion object {
            fun key(argb: Int) = (((argb shr 19) and 0x1F) shl 10) or (((argb shr 11) and 0x1F) shl 5) or ((argb shr 3) and 0x1F)

            fun build(frames: List<IntArray>, maxColors: Int, skipTransparent: Boolean): Palette {
                // Count each 15-bit bin and remember the real colours in it, so flat colours stay exact.
                val count = LongArray(1 shl 15)
                val sumR = LongArray(1 shl 15)
                val sumG = LongArray(1 shl 15)
                val sumB = LongArray(1 shl 15)
                val total = frames.sumOf { it.size.toLong() }
                val step = maxOf(1L, total / MAX_SAMPLES).toInt()
                for (pixels in frames) {
                    var i = 0
                    while (i < pixels.size) {
                        val argb = pixels[i]
                        if (!skipTransparent || (argb ushr 24) >= 128) {
                            val k = key(argb)
                            count[k]++
                            sumR[k] += ((argb shr 16) and 0xFF).toLong()
                            sumG[k] += ((argb shr 8) and 0xFF).toLong()
                            sumB[k] += (argb and 0xFF).toLong()
                        }
                        i += step
                    }
                }
                val bins = (0 until (1 shl 15)).filter { count[it] > 0 }.toIntArray()
                if (bins.isEmpty()) return Palette(IntArray(256), 1)

                // Median cut: split the box with the widest channel range at its weighted median.
                fun channel(k: Int, c: Int) = (k shr (10 - 5 * c)) and 0x1F
                val boxes = mutableListOf(bins.toMutableList())
                while (boxes.size < maxColors) {
                    var bestBox = -1
                    var bestRange = 0
                    var bestChannel = 0
                    boxes.forEachIndexed { index, box ->
                        if (box.size < 2) return@forEachIndexed
                        for (c in 0..2) {
                            var lo = 31
                            var hi = 0
                            for (k in box) {
                                val v = channel(k, c)
                                if (v < lo) lo = v
                                if (v > hi) hi = v
                            }
                            if (hi - lo > bestRange) {
                                bestRange = hi - lo
                                bestBox = index
                                bestChannel = c
                            }
                        }
                    }
                    if (bestBox < 0) break
                    val box = boxes.removeAt(bestBox)
                    box.sortBy { channel(it, bestChannel) }
                    val half = box.sumOf { count[it] } / 2
                    var running = 0L
                    var split = 1
                    for (i in box.indices) {
                        running += count[box[i]]
                        if (running >= half) {
                            split = (i + 1).coerceIn(1, box.size - 1)
                            break
                        }
                    }
                    boxes += box.subList(0, split).toMutableList()
                    boxes += box.subList(split, box.size).toMutableList()
                }
                val colors = IntArray(256)
                boxes.forEachIndexed { i, box ->
                    var n = 0L
                    var r = 0L
                    var g = 0L
                    var b = 0L
                    for (k in box) {
                        n += count[k]; r += sumR[k]; g += sumG[k]; b += sumB[k]
                    }
                    colors[i] = (0xFF shl 24) or ((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt()
                }
                return Palette(colors, boxes.size)
            }
        }
    }

    /** GIF's variable-length LZW, written as data sub-blocks of at most 255 bytes. */
    private object Lzw {
        fun write(out: ByteArrayOutputStream, indices: ByteArray, minCodeSize: Int) {
            out.write(minCodeSize)
            val clearCode = 1 shl minCodeSize
            val eoiCode = clearCode + 1
            val block = ByteArray(255)
            var blockSize = 0
            var bits = 0
            var bitCount = 0
            var codeSize = minCodeSize + 1
            var nextCode = eoiCode + 1
            // Dictionary keyed by (prefix code << 8 | next index); entries are valid for one generation.
            val table = IntArray(1 shl 20)
            val stamp = IntArray(1 shl 20)
            var generation = 1

            fun flushBlock() {
                if (blockSize > 0) {
                    out.write(blockSize)
                    out.write(block, 0, blockSize)
                    blockSize = 0
                }
            }

            fun emit(code: Int) {
                bits = bits or (code shl bitCount)
                bitCount += codeSize
                while (bitCount >= 8) {
                    block[blockSize++] = (bits and 0xFF).toByte()
                    bits = bits ushr 8
                    bitCount -= 8
                    if (blockSize == 255) flushBlock()
                }
            }

            emit(clearCode)
            var prefix = indices[0].toInt() and 0xFF
            for (i in 1 until indices.size) {
                val k = indices[i].toInt() and 0xFF
                val key = (prefix shl 8) or k
                if (stamp[key] == generation) {
                    prefix = table[key]
                    continue
                }
                emit(prefix)
                if (nextCode == 4096) {
                    emit(clearCode)
                    generation++
                    nextCode = eoiCode + 1
                    codeSize = minCodeSize + 1
                } else {
                    if (nextCode >= (1 shl codeSize)) codeSize++
                    table[key] = nextCode++
                    stamp[key] = generation
                }
                prefix = k
            }
            emit(prefix)
            emit(eoiCode)
            if (bitCount > 0) {
                block[blockSize++] = (bits and 0xFF).toByte()
                if (blockSize == 255) flushBlock()
            }
            flushBlock()
            out.write(0) // block terminator
        }
    }
}
