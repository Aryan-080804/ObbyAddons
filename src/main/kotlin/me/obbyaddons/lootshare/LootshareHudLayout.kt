package me.obbyaddons.lootshare

import kotlin.math.ceil

@JvmRecord
data class LootshareHudLayout(val x: Int, val y: Int, val scale: Float, val width: Int, val height: Int) {
    companion object {
        const val CONTENT_WIDTH = 222
        const val DEFAULT_X = 170
        const val DEFAULT_Y = 120
        const val DEFAULT_SCALE = 1f

        @JvmStatic
        fun contentHeight(lineHeight: Int): Int =
            (LootshareHudSummary.ITEM_LIMIT + 1) * (lineHeight + 3) + lineHeight + 15

        @JvmStatic
        fun preferredScale(scale: Float): Float =
            if (scale.isFinite()) Math.clamp(scale, 0.5f, 3f) else DEFAULT_SCALE

        @JvmStatic
        fun fit(x: Int, y: Int, scale: Float, screenWidth: Int, screenHeight: Int, lineHeight: Int): LootshareHudLayout {
            val availableWidth = maxOf(1, screenWidth)
            val availableHeight = maxOf(1, screenHeight)
            val contentHeight = contentHeight(lineHeight)
            val fittedScale = minOf(preferredScale(scale),
                minOf(availableWidth.toFloat() / CONTENT_WIDTH, availableHeight.toFloat() / contentHeight))
            val width = minOf(availableWidth, ceil((CONTENT_WIDTH * fittedScale).toDouble()).toInt())
            val height = minOf(availableHeight, ceil((contentHeight * fittedScale).toDouble()).toInt())
            return LootshareHudLayout(x.coerceIn(0, availableWidth - width),
                y.coerceIn(0, availableHeight - height), fittedScale, width, height)
        }
    }

    fun contains(mouseX: Double, mouseY: Double): Boolean =
        mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height

    fun onResizeHandle(mouseX: Double, mouseY: Double): Boolean =
        contains(mouseX, mouseY) && mouseX >= x + width - 10 && mouseY >= y + height - 10
}
