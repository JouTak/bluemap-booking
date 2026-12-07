package de.miraculixx.bmbm.booking.model

import de.miraculixx.bmbm.booking.ZoneManager
import de.miraculixx.bmbm.booking.geometry.Point2
import de.miraculixx.bmbm.booking.geometry.ZonePolygon
import de.miraculixx.bmbm.utils.serializer.DyeColorSerializer
import de.miraculixx.bmbm.utils.serializer.InstantSerializer
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable
import org.bukkit.DyeColor
import java.time.Instant
import java.util.UUID

enum class ZoneType { PLAYER, STATE }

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
    val banners: MutableList<ZoneBanner> = mutableListOf()
) {
    val color: DyeColor get() = banners.maxByOrNull { it.placedAt }?.dye ?: DyeColor.WHITE

    private var zoneInclusion = 0

    fun outline(): List<Point2> = when (banners.size) {
        0 -> emptyList()
        1 -> banners.map { Point2(it.x + 0.5, it.z + 0.5) }
        2 -> ZonePolygon.rectangle(
            Point2(banners.minOf { it.x }.toDouble(), banners.minOf { it.z }.toDouble()),
            Point2(banners.maxOf { it.x } + 1.0, banners.maxOf { it.z } + 1.0)
        )
        else -> ZonePolygon.build(banners.sortedBy { it.placedAt }.map { Point2(it.x + 0.5, it.z + 0.5) })
    }

    fun zoneInclusion(): Int = zoneInclusion

    fun calculateZoneInclusion() {
        val outer = outline()
        val outerArea = ZonePolygon.area(outer)
        zoneInclusion = if (outerArea == 0.0) 0 else ZoneManager.all().count { zone ->
            if (zone === this || zone.world != world) return@count false
            val inner = zone.outline()
            inner.isNotEmpty() && ZonePolygon.area(inner) < outerArea && ZonePolygon.containsShape(outer, inner)
        }
    }

    fun bannerAt(pos: BannerPos): ZoneBanner? =
        if (pos.world != world) null else banners.firstOrNull { it.x == pos.x && it.y == pos.y && it.z == pos.z }

}

@Serializable
data class ZoneStorage(val version: Int = 1, val zones: MutableList<Zone> = mutableListOf())
