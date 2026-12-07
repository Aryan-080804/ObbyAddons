package me.obbyaddons.client.features.general.breadcrumbs

import java.awt.image.BufferedImage
import java.awt.image.DataBufferByte
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.function.IntBinaryOperator
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import javax.imageio.stream.MemoryCacheImageInputStream
import javax.imageio.stream.MemoryCacheImageOutputStream

internal object BreadcrumbJpeg {
    fun encode(width: Int, height: Int, pixel: IntBinaryOperator): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_3BYTE_BGR)
        val pixels = (image.raster.dataBuffer as DataBufferByte).data
        var index = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                val color = pixel.applyAsInt(x, y)
                pixels[index++] = color.toByte()
                pixels[index++] = (color ushr 8).toByte()
                pixels[index++] = (color ushr 16).toByte()
            }
        }
        val bytes = ByteArrayOutputStream()
        val writer = ImageIO.getImageWritersByFormatName("JPEG").next()
        try {
            MemoryCacheImageOutputStream(bytes).use { output ->
                writer.output = output
                val parameters = writer.defaultWriteParam
                parameters.compressionMode = ImageWriteParam.MODE_EXPLICIT
                parameters.compressionQuality = 0.85f
                writer.write(null, IIOImage(image, null, null), parameters)
            }
        } finally {
            writer.dispose()
        }
        return bytes.toByteArray()
    }

    fun thumbnail(input: InputStream): BufferedImage = decode(input, thumbnail = true)

    fun decode(input: InputStream, thumbnail: Boolean): BufferedImage {
        val reader = ImageIO.getImageReadersByFormatName("JPEG").next()
        try {
            return MemoryCacheImageInputStream(input).use { stream ->
                reader.setInput(stream, true)
                val parameters = reader.defaultReadParam
                if (thumbnail) {
                    val step = (maxOf(reader.getWidth(0), reader.getHeight(0)) - 1) / 320 + 1
                    parameters.setSourceSubsampling(step, step, 0, 0)
                }
                reader.read(0, parameters) ?: throw IOException("Invalid breadcrumb JPEG")
            }
        } finally {
            reader.dispose()
        }
    }
}
