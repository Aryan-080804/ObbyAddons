package me.obbyaddons.client.features.general.breadcrumbs

import com.mojang.blaze3d.platform.InputConstants
import me.obbyaddons.client.gui.BreadcrumbNoteScreen
import me.obbyaddons.client.gui.BreadcrumbMembershipScreen
import me.obbyaddons.client.gui.BreadcrumbCollectionNameScreen
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.toasts.SystemToast
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonInfo
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_F8
import org.slf4j.LoggerFactory
import java.util.concurrent.Executors

internal object BreadcrumbFeature {
    private lateinit var mapping: KeyMapping
    private val toastId = SystemToast.SystemToastId(3500)
    internal val logger = LoggerFactory.getLogger("ObbyAddons/Breadcrumbs")
    internal val storage by lazy {
        BreadcrumbStorage(FabricLoader.getInstance().configDir.resolve("obbyaddons/breadcrumbs"))
    }
    internal val collections by lazy { BreadcrumbCollectionManager(storage) }
    internal val worker = Executors.newSingleThreadExecutor { task ->
        Thread(task, "ObbyAddons Breadcrumbs").apply { isDaemon = true }
    }

    @JvmStatic
    fun registerKeybind() {
        val category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("obbyaddons", "breadcrumbs"))
        mapping = KeyMappingHelper.registerKeyMapping(
            KeyMapping("key.obbyaddons.breadcrumbs", InputConstants.Type.KEYBOARD, SDL_SCANCODE_F8, category),
        )
    }

    @JvmStatic
    fun onKey(client: Minecraft, action: Int, event: KeyEvent): Boolean =
        action == InputConstants.PRESS && ::mapping.isInitialized && mapping.matches(event) && capture(client)

    @JvmStatic
    fun onMouse(client: Minecraft, action: Int, event: MouseButtonInfo): Boolean =
        action == InputConstants.PRESS && ::mapping.isInitialized &&
            mapping.matches(InputConstants.Type.MOUSE.getOrCreate(event.button())) && capture(client)

    private fun capture(client: Minecraft): Boolean {
        val parent = client.gui.screen()
        if (!client.isWindowActive || parent is KeyBindsScreen || parent is BreadcrumbNoteScreen ||
            parent is BreadcrumbMembershipScreen || parent is BreadcrumbCollectionNameScreen
        ) return false
        BreadcrumbCapture.request(client, parent)
        return true
    }

    internal fun notify(client: Minecraft, message: String) {
        SystemToast.addOrUpdate(client.gui.toastManager(), toastId, Component.literal("Breadcrumbs"),
            Component.literal(message))
    }

    internal fun <T> runTask(client: Minecraft, work: () -> T, completed: (Result<T>) -> Unit) {
        worker.execute {
            val result = try {
                Result.success(work())
            } catch (exception: Exception) {
                if (exception !is BreadcrumbStorage.LimitReached) logger.warn("Breadcrumb operation failed", exception)
                Result.failure(exception)
            }
            client.execute { completed(result) }
        }
    }
}
