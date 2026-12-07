package me.obbyaddons.client.features.general.breadcrumbs

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.UUID

internal data class Breadcrumb(val id: UUID, val note: String, val timestamp: Instant) {
    fun displayTimestamp(): String = displayTimestamp(timestamp)

    companion object {
        fun displayTimestamp(timestamp: Instant): String =
            timestampFormat.withZone(ZoneId.systemDefault()).format(timestamp)

        private val timestampFormat = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
    }
}
