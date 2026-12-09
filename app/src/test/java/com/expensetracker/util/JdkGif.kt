package com.expensetracker.util

import java.io.ByteArrayInputStream

/**
 * Reads GIFs with the JDK's own decoder (javax.imageio), an independent check of [GifEncoder].
 * Called by reflection: Android unit tests compile against android.jar, which doesn't have it.
 */
object JdkGif {
    class Frame(val width: Int, val height: Int, val argb: IntArray, val delay: Int, val transparent: Boolean, val disposal: String) {
        fun rgb(x: Int, y: Int) = argb[y * width + x]
    }

    class Gif(val frames: List<Frame>, val loopsForever: Boolean)

    fun read(bytes: ByteArray): Gif {
        val imageIO = Class.forName("javax.imageio.ImageIO")
        val readerClass = Class.forName("javax.imageio.ImageReader")
        val metadataClass = Class.forName("javax.imageio.metadata.IIOMetadata")
        val nodeClass = Class.forName("javax.imageio.metadata.IIOMetadataNode")
        val imageClass = Class.forName("java.awt.image.BufferedImage")
        val int = Int::class.javaPrimitiveType

        val reader = (imageIO.getMethod("getImageReadersByFormatName", String::class.java).invoke(null, "gif") as Iterator<*>).next()
        val input = imageIO.getMethod("createImageInputStream", Any::class.java).invoke(null, ByteArrayInputStream(bytes))
        readerClass.getMethod("setInput", Any::class.java).invoke(reader, input)
        val count = readerClass.getMethod("getNumImages", Boolean::class.javaPrimitiveType).invoke(reader, true) as Int

        fun children(node: Any?): Sequence<Any> =
            generateSequence(nodeClass.getMethod("getFirstChild").invoke(node)) { nodeClass.getMethod("getNextSibling").invoke(it) }
        fun name(node: Any) = nodeClass.getMethod("getNodeName").invoke(node) as String
        fun attribute(node: Any, key: String) = nodeClass.getMethod("getAttribute", String::class.java).invoke(node, key) as String

        var loops = false
        val frames = (0 until count).map { i ->
            val image = readerClass.getMethod("read", int).invoke(reader, i)
            val width = imageClass.getMethod("getWidth").invoke(image) as Int
            val height = imageClass.getMethod("getHeight").invoke(image) as Int
            val argb = imageClass.getMethod("getRGB", int, int, int, int, IntArray::class.java, int, int)
                .invoke(image, 0, 0, width, height, null, 0, width) as IntArray
            val metadata = readerClass.getMethod("getImageMetadata", int).invoke(reader, i)
            val tree = metadataClass.getMethod("getAsTree", String::class.java).invoke(metadata, "javax_imageio_gif_image_1.0")
            val control = children(tree).first { name(it) == "GraphicControlExtension" }
            children(tree).filter { name(it) == "ApplicationExtensions" }.flatMap { children(it) }.forEach { app ->
                if (attribute(app, "applicationID") == "NETSCAPE") {
                    // Sub-block 1 holds the loop count; 0 means forever.
                    val data = nodeClass.getMethod("getUserObject").invoke(app) as ByteArray
                    loops = data.size >= 3 && data[0].toInt() == 1 && data[1].toInt() == 0 && data[2].toInt() == 0
                }
            }
            Frame(
                width,
                height,
                argb,
                delay = attribute(control, "delayTime").toInt(),
                transparent = attribute(control, "transparentColorFlag") == "TRUE",
                disposal = attribute(control, "disposalMethod"),
            )
        }
        return Gif(frames, loops)
    }
}
