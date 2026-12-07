package me.obbyaddons.client.gui

import com.mojang.blaze3d.platform.NativeImage
import me.obbyaddons.client.features.general.breadcrumbs.Breadcrumb
import me.obbyaddons.client.features.general.breadcrumbs.BreadcrumbFeature
import me.obbyaddons.client.features.general.breadcrumbs.BreadcrumbJpeg
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.resources.Identifier
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicLong

internal class BreadcrumbImage(private val client: Minecraft, private val breadcrumb: Breadcrumb) {
    private val textureId = Identifier.fromNamespaceAndPath("obbyaddons", "breadcrumbs/${nextTexture.incrementAndGet()}")
    @Volatile private var released = false
    private var loaded = false
    private var imageWidth = 0
    private var imageHeight = 0
    var status = "Loading screenshot…"
        private set

    fun load(thumbnail: Boolean) {
        BreadcrumbFeature.runTask(client, {
            if (released) null else Files.newInputStream(BreadcrumbFeature.storage.screenshot(breadcrumb.id)).use {
                val decoded = BreadcrumbJpeg.decode(it, thumbnail)
                val pixels = IntArray(decoded.width)
                val image = NativeImage(decoded.width, decoded.height, false)
                try {
                    for (y in 0 until image.height) {
                        decoded.getRGB(0, y, image.width, 1, pixels, 0, image.width)
                        for (x in pixels.indices) image.setPixel(x, y, pixels[x])
                    }
                    image
                } catch (exception: RuntimeException) {
                    image.close()
                    throw exception
                }
            }
        }) { result ->
            val image = result.getOrNull()
            if (image == null) {
                status = "Screenshot unavailable"
            } else if (released) {
                image.close()
            } else {
                upload(image)
            }
        }
    }

    private fun upload(image: NativeImage) {
        var texture: DynamicTexture? = null
        try {
            imageWidth = image.width
            imageHeight = image.height
            texture = DynamicTexture({ "ObbyAddons Breadcrumb" }, image)
            client.textureManager.register(textureId, texture)
            loaded = true
        } catch (exception: RuntimeException) {
            if (texture == null) image.close() else texture.close()
            status = "Screenshot unavailable"
            BreadcrumbFeature.logger.warn("Could not upload breadcrumb screenshot", exception)
        }
    }

    fun draw(graphics: GuiGraphicsExtractor, x: Int, y: Int, width: Int, height: Int): Boolean {
        if (!loaded) return false
        val scale = minOf(width.toDouble() / imageWidth, height.toDouble() / imageHeight)
        val w = (imageWidth * scale).toInt().coerceAtLeast(1)
        val h = (imageHeight * scale).toInt().coerceAtLeast(1)
        val left = x + (width - w) / 2
        val top = y + (height - h) / 2
        graphics.blit(textureId, left, top, left + w, top + h, 0f, 1f, 0f, 1f)
        return true
    }

    fun release() {
        released = true
        if (loaded) {
            client.textureManager.release(textureId)
            loaded = false
        }
    }
    private companion object {
        val nextTexture = AtomicLong()
    }
}

internal fun drawBreadcrumbCover(
    graphics: GuiGraphicsExtractor, font: Font, image: BreadcrumbImage?, fallback: String,
    x: Int, y: Int, width: Int, height: Int,
) {
    if (image?.draw(graphics, x, y, width, height) == true) return
    graphics.fill(x, y, x + width, y + height, 0xFF261B35.toInt())
    if (height >= font.lineHeight) {
        val label = if (image?.status == "Loading screenshot…") "Loading cover…" else fallback
        graphics.centeredText(font, font.plainSubstrByWidth(label, width - 4),
            x + width / 2, y + (height - font.lineHeight) / 2, 0xFFE1D5EE.toInt())
    }
}
