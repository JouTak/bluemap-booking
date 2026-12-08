package de.miraculixx.bmbm.api

import de.miraculixx.bmbm.booking.ZoneManager
import de.miraculixx.bmbm.booking.geometry.Point2
import de.miraculixx.bmbm.booking.geometry.ZonePolygon
import de.miraculixx.bmbm.booking.model.Zone
import de.miraculixx.bmbm.booking.model.ZoneType
import org.bukkit.event.Event
import org.bukkit.event.HandlerList
import java.util.Collections
import java.util.UUID

data class ZonePoint(val x: Double, val z: Double)

data class ZoneSnapshot(
    val id: UUID,
    val name: String,
    val type: ZoneType,
    val world: String,
    val owner: UUID?,
    val boundaries: List<ZonePoint>,
    val valid: Boolean,
    val displayName: String,
    val description: String?
) {
    fun contains(world: String, x: Double, z: Double): Boolean =
        valid && this.world == world && ZonePolygon.containsPoint(boundaries.map { Point2(it.x, it.z) }, Point2(x, z))

    companion object {
        fun from(zone: Zone): ZoneSnapshot {
            val points = zone.outline()
            return ZoneSnapshot(zone.id, zone.name, zone.type, zone.world, zone.owner,
                Collections.unmodifiableList(points.map { ZonePoint(it.x, it.z) }),
                points.size >= 3 && ZonePolygon.area(points) > 0.0, zone.displayName, zone.description)
        }
    }
}

object BookingAPI {
    @Volatile private var available = false
    @JvmStatic fun isAvailable(): Boolean = available
    internal fun setAvailable(value: Boolean) { available = value }
    fun zones(): List<ZoneSnapshot> = ZoneManager.all().map { ZoneSnapshot.from(it) }
    fun zone(id: UUID): ZoneSnapshot? = ZoneManager.zoneById(id)?.let { ZoneSnapshot.from(it) }
}

class ZoneChangedEvent(val zone: ZoneSnapshot, val deleted: Boolean) : Event() {
    override fun getHandlers(): HandlerList = HANDLER_LIST

    companion object {
        private val HANDLER_LIST = HandlerList()
        @JvmStatic fun getHandlerList(): HandlerList = HANDLER_LIST
    }
}
