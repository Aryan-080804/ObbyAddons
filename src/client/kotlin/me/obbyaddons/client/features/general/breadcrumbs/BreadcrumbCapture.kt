package me.obbyaddons.client.features.general.breadcrumbs

import com.mojang.blaze3d.systems.RenderSystem
import me.obbyaddons.client.gui.BreadcrumbNoteScreen
import net.minecraft.client.Minecraft
import net.minecraft.client.Screenshot
import net.minecraft.client.gui.screens.Screen
import java.time.Instant
import java.util.concurrent.CompletableFuture
import java.util.function.IntBinaryOperator

internal object BreadcrumbCapture {
    private var reading = false

    fun request(client: Minecraft, parent: Screen?) {
        if (reading) return
        RenderSystem.assertOnRenderThread()
        val timestamp = Instant.now()
        reading = true
        try {
            // This is the composed target used by Minecraft's global screenshot shortcut.
            Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget()) { image ->
                val jpeg = CompletableFuture<ByteArray>()
                BreadcrumbFeature.worker.execute {
                    try {
                        jpeg.complete(image.use {
                            BreadcrumbJpeg.encode(it.width, it.height, IntBinaryOperator(it::getPixel))
                        })
                    } catch (exception: Exception) {
                        BreadcrumbFeature.logger.warn("Could not encode breadcrumb screenshot", exception)
                        jpeg.completeExceptionally(exception)
                    }
                }
                client.schedule {
                    reading = false
                    if (client.gui.screen() === parent) {
                        client.gui.setScreen(BreadcrumbNoteScreen(parent, "", Breadcrumb.displayTimestamp(timestamp), true) { note, collections ->
                            BreadcrumbFeature.runTask(client, {
                                BreadcrumbFeature.storage.save(note, timestamp, jpeg.join(), collections)
                            }) { result ->
                                val message = when {
                                    result.isSuccess -> "Breadcrumb saved."
                                    result.exceptionOrNull() is BreadcrumbStorage.LimitReached ->
                                        "Screenshot limit reached (1,000 MB). Delete a breadcrumb to free space."
                                    else -> "Could not save the breadcrumb."
                                }
                                BreadcrumbFeature.notify(client, message)
                            }
                        })
                    }
                }
            }
        } catch (exception: RuntimeException) {
            reading = false
            BreadcrumbFeature.logger.warn("Could not capture breadcrumb screenshot", exception)
            BreadcrumbFeature.notify(client, "Could not capture the screenshot.")
        }
    }
}
