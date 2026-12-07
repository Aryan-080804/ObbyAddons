package me.obbyaddons.client.features.general.breadcrumbs

import java.time.Instant
import java.util.UUID

internal data class BreadcrumbCollection(
    val id: UUID,
    val name: String,
    val createdAt: Instant,
    val coverId: UUID?,
    val members: List<UUID>,
) {
    fun without(breadcrumb: UUID): BreadcrumbCollection =
        if (breadcrumb in members || coverId == breadcrumb) {
            copy(coverId = coverId.takeUnless { it == breadcrumb }, members = members - breadcrumb)
        } else this

    companion object {
        const val MAX_NAME_LENGTH = 64

        fun validName(name: String): Boolean =
            name.isNotBlank() && name.length <= MAX_NAME_LENGTH && name.none { it.isISOControl() }
    }
}
