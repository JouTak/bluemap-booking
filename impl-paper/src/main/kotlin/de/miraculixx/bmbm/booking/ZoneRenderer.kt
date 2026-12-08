package de.miraculixx.bmbm.booking

import com.flowpowered.math.vector.Vector2d
import de.bluecolored.bluemap.api.BlueMapAPI
import de.bluecolored.bluemap.api.markers.Marker
import de.bluecolored.bluemap.api.markers.MarkerSet
import de.bluecolored.bluemap.api.markers.POIMarker
import de.bluecolored.bluemap.api.markers.ShapeMarker
import de.bluecolored.bluemap.api.math.Color
import de.bluecolored.bluemap.api.math.Shape
import de.miraculixx.bmbm.booking.geometry.ZonePolygon
import de.miraculixx.bmbm.booking.model.Zone
import de.miraculixx.bmbm.booking.model.ZoneType
import de.miraculixx.bmbm.utils.cache.bannerImages
import de.miraculixx.bmbm.utils.config.ConfigManager
import de.miraculixx.bmbm.utils.config.Configs
import de.miraculixx.bmbm.utils.messages.cError
import de.miraculixx.bmbm.utils.messages.plainSerializer
import de.miraculixx.bmbm.utils.messages.prefix
import de.miraculixx.kpaper.extensions.bukkit.cmp
import de.miraculixx.kpaper.extensions.bukkit.plus
import de.miraculixx.kpaper.extensions.console
import de.miraculixx.kpaper.extensions.worlds
import de.miraculixx.kpaper.localization.msg
import org.bukkit.Bukkit
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

object ZoneRenderer {
    private val markerSets = mutableMapOf<String, MarkerSet>()
    private val commercialMarkerSets = mutableMapOf<String, MarkerSet>()
    private val dateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy").withZone(ZoneId.systemDefault())

    fun connect(api: BlueMapAPI) {
        val config = ConfigManager.getConfig(Configs.SETTINGS)
        worlds.forEach { world ->
            val set = MarkerSet.builder()
                .label(config.getString("booking.marker-set.label") ?: "Territories")
                .toggleable(config.getBoolean("booking.marker-set.toggleable", true))
                .defaultHidden(!config.getBoolean("booking.marker-set.visible", true))
                .build()
            val commercialSet = MarkerSet.builder()
                .label(config.getString("booking.commercial-marker-set.label") ?: "Особые экономические зоны")
                .toggleable(config.getBoolean("booking.commercial-marker-set.toggleable", true))
                .defaultHidden(!config.getBoolean("booking.commercial-marker-set.visible", true))
                .build()
            markerSets[world.name] = set
            commercialMarkerSets[world.name] = commercialSet
            api.getWorld(world.uid).ifPresent { bmWorld ->
                bmWorld.maps.forEach { map ->
                    map.markerSets["BOOKING_${world.name}"] = set
                    map.markerSets["BOOKING_COMMERCIAL_${world.name}"] = commercialSet
                }
            }
        }
        ZoneManager.all().forEach { render(it) }
    }

    fun disconnect() {
        markerSets.clear()
        commercialMarkerSets.clear()
    }

    fun render(zone: Zone) {
        val set = (if (zone.type == ZoneType.COMMERCIAL) commercialMarkerSets else markerSets)[zone.world] ?: return
        val marker = buildMarker(zone)
        if (marker == null) {
            set.markers.remove("zone-${zone.id}")
            if (zone.banners.isNotEmpty()) {
                console.sendMessage(prefix + cmp("Failed to render zone '${zone.name}' in world ${zone.world}", cError))
            }
            return
        }
        set.markers["zone-${zone.id}"] = marker
    }

    fun remove(zone: Zone) {
        (if (zone.type == ZoneType.COMMERCIAL) commercialMarkerSets else markerSets)[zone.world]?.markers?.remove("zone-${zone.id}")
    }

    private fun buildMarker(zone: Zone): Marker? = when (zone.banners.size) {
        0 -> null
        1 -> buildPoi(zone)
        else -> buildShape(zone)
    }

    private fun buildPoi(zone: Zone): Marker? {
        val banner = zone.banners.first()
        val icon = bannerImages[zone.color] ?: return null
        return POIMarker.builder()
            .label(zone.displayName)
            .icon(icon.content, icon.width / 2, icon.height)
            .position(banner.x + 0.5, zone.markerHeight.toDouble(), banner.z + 0.5)
            .detail(detailHtml(zone, 1))
            .build()
    }

    private fun buildShape(zone: Zone): Marker {
        val config = ConfigManager.getConfig(Configs.SETTINGS)
        val styleKey = when (zone.type) {
            ZoneType.STATE -> "state"
            ZoneType.COMMERCIAL -> "commercial"
            ZoneType.PLAYER -> "player"
        }
        val fillOpacity = config.getDouble("booking.style.$styleKey.fill-opacity", if (zone.type == ZoneType.COMMERCIAL) 0.45 else 0.3).toFloat()
        val lineOpacity = config.getDouble("booking.style.$styleKey.line-opacity", if (zone.type == ZoneType.COMMERCIAL) 1.0 else 0.85).toFloat()
        val lineWidth = config.getInt("booking.style.$styleKey.line-width", if (zone.type == ZoneType.COMMERCIAL) 4 else 2)

        val points = zone.outline()
        val area = ZonePolygon.area(points).roundToInt()

        val color = zone.color.color
        return ShapeMarker.builder()
            .label(zone.displayName)
            .depthTestEnabled(false)
            .shape(Shape(points.map { Vector2d(it.x, it.z) }), zone.markerHeight)
            .fillColor(Color(color.red, color.green, color.blue, fillOpacity))
            .lineColor(Color(color.red, color.green, color.blue, lineOpacity))
            .lineWidth(lineWidth)
            .detail(detailHtml(zone, area))
            .build()
    }

    private fun detailHtml(zone: Zone, area: Int): String {
        val type = msgString(when (zone.type) {
            ZoneType.STATE -> "zone.detail.type-state"
            ZoneType.COMMERCIAL -> "zone.detail.type-commercial"
            ZoneType.PLAYER -> "zone.detail.type-player"
        })
        val expiresAt = ZoneManager.protectionExpiresAt(zone)
        val protection = if (expiresAt == null){
            msgString("zone.detail.protection-permanent")
        } else {
            msgString(
                "zone.detail.protection-until",
                listOf(dateFormat.format(expiresAt))
            )
        }


        val lines = mutableListOf("<b>${zone.displayName.escapeHtml()}</b>", type)
        zone.description?.let { lines.add(it.escapeHtml().replace("\n", "<br>")) }
        zone.owner?.let { owner ->
            val name = Bukkit.getOfflinePlayer(owner).name ?: owner.toString().take(8)
            lines.add(msgString("zone.detail.owner", listOf(name.escapeHtml())))
        }
        lines.add(msgString("zone.detail.founded", listOf(dateFormat.format(zone.createdAt))))
        lines.add(msgString("zone.detail.size", listOf(zone.banners.size.toString(), area.toString())))
        lines.add(msgString("zone.detail.protection", listOf(protection)))
        return lines.joinToString("<br>")
    }

    private fun msgString(key: String, input: List<String> = emptyList()): String =
        plainSerializer.serialize(msg(key, input))

    private fun String.escapeHtml() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}
