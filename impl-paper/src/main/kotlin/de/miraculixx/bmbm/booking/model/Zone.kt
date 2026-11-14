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

    private var zoneInclusion : Int = 0

    fun area(): Double {
        when (banners.size) {
            0 -> return 0.0
            1 -> return 1.0
            else -> {
                val vertexes : List<Point2> = ZonePolygon.build(collectZoneVertexes(banners))
                return ZonePolygon.area(vertexes)
            }
        }
    }

    fun collectZoneVertexes(banners: MutableList<ZoneBanner>): MutableList<Point2> {
        val points = mutableListOf<Point2>()
        if (banners.size == 2) {
            points.add(Point2(banners[0].x.toDouble(), banners[0].z.toDouble()))
            points.add(Point2(banners[0].x.toDouble(), banners[1].z.toDouble()))
            points.add(Point2(banners[1].x.toDouble(), banners[1].z.toDouble()))
            points.add(Point2(banners[1].x.toDouble(), banners[0].z.toDouble()))
        }
        else {
            banners.forEach { banner ->
                points.add(Point2(banner.x.toDouble(), banner.z.toDouble()))
            }
        }
        return points
    }

    // Зона считается включенной в другую если все её точки находятся внутри или на границе
    // большей зоны. Для проверки нужно попарно сравнить каждую сторону наружней зоны и
    // каждую сторну внутренней зоны на оси X и Z

    fun zoneInclusion(): Int = zoneInclusion

    fun calculateZoneInclusion() {
        zoneInclusion = 0
        for (zone in ZoneManager.all()) {
            if (zone == this || zone.area() > this.area() || zone.world != this.world) continue
            val innerZonePoints : MutableList<Point2> = collectZoneVertexes(zone.banners)
            val outerZonePoints : MutableList<Point2> = collectZoneVertexes(this.banners)
            var zoneIncluded = true


            for (i in innerZonePoints.indices) {
                for (j in outerZonePoints.indices) {
                    val innerBanner1 = innerZonePoints[i]
                    val innerBanner2 = innerZonePoints[(i + 1) % innerZonePoints.size]

                    val outerBanner1 = outerZonePoints[j]
                    val outerBanner2 = outerZonePoints[(j + 1) % outerZonePoints.size]
                    val allPointsInside = innerZonePoints.all {
                        ZonePolygon.containsPoint(outerZonePoints, it)
                    }
                    if (ZonePolygon.properlyIntersect(
                            innerBanner1,
                            innerBanner2,
                            outerBanner1,
                            outerBanner2) || !allPointsInside) zoneIncluded = false
                }
            }
            if (zoneIncluded) zoneInclusion += 1
        }
    }

    fun bannerAt(pos: BannerPos): ZoneBanner? =
        if (pos.world != world) null else banners.firstOrNull { it.x == pos.x && it.y == pos.y && it.z == pos.z }

    fun center2d() : Point2? {
       when (banners.size) {
           0 -> return null
           1 -> return Point2(banners.first().x.toDouble(), banners.first().z.toDouble())
           else -> {
               var centerX = 0
               var centerZ = 0
               banners.forEach { banner ->
                   centerX += banner.x
                   centerZ += banner.z
               }
               return Point2((centerX/banners.size).toDouble(), (centerZ/banners.size).toDouble())
           }
       }
    }
}

@Serializable
data class ZoneStorage(val version: Int = 1, val zones: MutableList<Zone> = mutableListOf())
