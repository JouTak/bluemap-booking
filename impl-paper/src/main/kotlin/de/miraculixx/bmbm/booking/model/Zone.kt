package de.miraculixx.bmbm.booking.model

import de.miraculixx.bmbm.booking.geometry.Point2
import de.miraculixx.bmbm.booking.geometry.ZonePolygon
import de.miraculixx.bmbm.utils.serializer.DyeColorSerializer
import de.miraculixx.bmbm.utils.serializer.InstantSerializer
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import org.bukkit.DyeColor
import java.time.Instant
import java.util.UUID

enum class ZoneType { PLAYER, STATE, COMMERCIAL }

@Serializable
data class BannerPos(val world: String, val x: Int, val y: Int, val z: Int)

@Serializable
data class ZoneBanner(
    val x: Int,
    val y: Int,
    val z: Int,
    @Serializable(with = DyeColorSerializer::class) val dye: DyeColor,
    @Serializable(with = InstantSerializer::class) val placedAt: Instant,
    @Contextual val placedBy: UUID
)

@Serializable
data class Zone(
    @Contextual val id: UUID,
    val name: String,
    val type: ZoneType,
    @Contextual val owner: UUID?,
    val world: String,
    @Serializable(with = InstantSerializer::class) var createdAt: Instant,
    val banners: MutableList<ZoneBanner> = mutableListOf(),
    var alias: String? = null,
    var description: String? = null
) {
    val displayName: String get() = alias ?: name
    val color: DyeColor get() = banners.maxByOrNull { it.placedAt }?.dye ?: DyeColor.WHITE

    @Transient
    var enclosingZones: List<Zone> = emptyList()
        private set

    @Transient
    var markerHeight: Float = 0f

    @Transient
    var nestingDepth: Int = 0

    fun outline(): List<Point2> = when (banners.size) {
        0 -> emptyList()
        1 -> banners.map { Point2(it.x + 0.5, it.z + 0.5) }
        2 -> ZonePolygon.rectangle(
            Point2(banners.minOf { it.x }.toDouble(), banners.minOf { it.z }.toDouble()),
            Point2(banners.maxOf { it.x } + 1.0, banners.maxOf { it.z } + 1.0)
        )
        else -> ZonePolygon.build(banners.sortedBy { it.placedAt }.map { Point2(it.x + 0.5, it.z + 0.5) })
    }

    fun calculateZoneInclusion(zones: List<Zone>) {
        val inner = outline()
        val innerArea = ZonePolygon.area(inner)
        enclosingZones = if (inner.isEmpty()) emptyList() else zones.filter { zone ->
            if (zone === this || zone.world != world || zone.banners.size < 2) return@filter false
            val outer = zone.outline()
            ZonePolygon.area(outer) > innerArea && ZonePolygon.containsShape(outer, inner)
        }
    }

    fun bannerAt(pos: BannerPos): ZoneBanner? =
        if (pos.world != world) null else banners.firstOrNull { it.x == pos.x && it.y == pos.y && it.z == pos.z }

}

@Serializable
data class ZoneStorage(val version: Int = 1, val zones: MutableList<Zone> = mutableListOf())
