package de.miraculixx.bmbm.commands

import de.miraculixx.bmbm.PluginManager
import de.miraculixx.bmbm.map.gui.storageBuilder
import de.miraculixx.bmbm.booking.ZoneManager
import de.miraculixx.bmbm.booking.model.Zone
import de.miraculixx.bmbm.booking.model.ZoneType
import de.miraculixx.bmbm.utils.messages.cHighlight
import de.miraculixx.bmbm.utils.messages.cMark
import de.miraculixx.kpaper.extensions.bukkit.cmp
import de.miraculixx.kpaper.extensions.bukkit.plus
import de.miraculixx.kpaper.items.customModel
import de.miraculixx.kpaper.items.itemStack
import de.miraculixx.kpaper.items.meta
import de.miraculixx.kpaper.items.name
import de.miraculixx.kpaper.localization.msg
import com.destroystokyo.paper.profile.PlayerProfile
import dev.jorel.commandapi.kotlindsl.commandTree
import dev.jorel.commandapi.kotlindsl.literalArgument
import dev.jorel.commandapi.kotlindsl.stringArgument
import dev.jorel.commandapi.kotlindsl.greedyStringArgument
import dev.jorel.commandapi.kotlindsl.playerExecutor
import dev.jorel.commandapi.kotlindsl.playerProfileArgument
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.OfflinePlayer
import org.bukkit.Sound
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.inventory.meta.SkullMeta
import org.bukkit.persistence.PersistentDataType
import java.util.UUID
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class OverviewCommand {
    private val dateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy").withZone(ZoneId.systemDefault())

    val command = commandTree("bmbanner") {
        withAliases("bmb")
        literalArgument("global") {
            withPermission("bmb.overview")
            playerExecutor { player, _ ->
                openGUI(player, null, ZoneManager.all())
            }
        }
        literalArgument("commercial") {
            stringArgument("id") {
                literalArgument("alias") {
                    greedyStringArgument("value") {
                        playerExecutor { player, args -> updateDetails(player, args["id"] as String, true, args["value"] as String) }
                    }
                }
                literalArgument("description") {
                    greedyStringArgument("value") {
                        playerExecutor { player, args -> updateDetails(player, args["id"] as String, false, args["value"] as String) }
                    }
                }
                literalArgument("clear-alias") {
                    playerExecutor { player, args -> updateDetails(player, args["id"] as String, true, null) }
                }
                literalArgument("clear-description") {
                    playerExecutor { player, args -> updateDetails(player, args["id"] as String, false, null) }
                }
            }
        }
        playerProfileArgument("target") {
            withPermission("bmb.overview")
            playerExecutor { player, args ->
                @Suppress("UNCHECKED_CAST")
                val profile = (args[0] as List<PlayerProfile>).firstOrNull()
                val targetUuid = profile?.id
                val targetName = profile?.name ?: "Unknown"
                if (targetUuid == null) {
                    player.sendMessage(msg("command.no-zones", listOf(targetName)))
                    return@playerExecutor
                }
                val zones = ZoneManager.zonesOf(targetUuid)
                if (zones.isEmpty()) {
                    player.sendMessage(msg("command.no-zones", listOf(targetName)))
                    return@playerExecutor
                }
                openGUI(player, Bukkit.getOfflinePlayer(targetUuid), zones)
            }
        }
    }

    private fun updateDetails(player: Player, id: String, alias: Boolean, value: String?) {
        if (!player.hasPermission("booking.commercial.place") && !player.hasPermission("booking.admin")) {
            player.sendMessage(msg("zone.no-permission"))
            return
        }
        val zone = runCatching { UUID.fromString(id) }.getOrNull()?.let { ZoneManager.zoneById(it) }
        if (zone == null || zone.type != ZoneType.COMMERCIAL) {
            player.sendMessage(msg("zone.commercial-not-found"))
            return
        }
        val text = value?.trim()?.takeIf { it.isNotEmpty() }
        if (text != null && text.length > (if (alias) 64 else 256)) {
            player.sendMessage(msg("zone.details-too-long"))
            return
        }
        ZoneManager.updateDetails(zone, if (alias) text else zone.alias, if (alias) zone.description else text)
        player.sendMessage(msg("zone.details-updated", listOf(zone.displayName)))
    }

    private fun openGUI(player: Player, target: OfflinePlayer?, zones: List<Zone>) {
        storageBuilder {
            title = cmp("Booking - ", cHighlight, bold = true) + cmp(target?.name ?: "Global", cHighlight)
            header = itemStack(Material.PLAYER_HEAD) {
                meta<SkullMeta> {
                    owningPlayer = target
                    name = cmp("${target?.name ?: "Global"} Zones", cHighlight, bold = true)
                    lore(listOf(cmp(target?.uniqueId?.toString() ?: "All zones", NamedTextColor.DARK_GRAY)))
                }
            }
            filterable = true
            items = zones.map { zone ->
                itemStack(Material.valueOf("${zone.color.name}_BANNER")) {
                    meta {
                        name = cmp(zone.displayName, cHighlight)
                        customModel = 1
                        persistentDataContainer.set(
                            NamespacedKey(PluginManager, "zone-id"),
                            PersistentDataType.STRING,
                            zone.id.toString()
                        )
                        val owner = zone.owner?.let { Bukkit.getOfflinePlayer(it).name ?: "?" } ?: if (zone.type == ZoneType.COMMERCIAL) "Commercial" else "State"
                        lore(
                            listOf(
                                cmp("ID: ", cMark) + cmp(zone.id.toString()),
                                cmp("World: ", cMark) + cmp(zone.world),
                                cmp("Owner: ", cMark) + cmp(owner),
                                cmp("Banners: ", cMark) + cmp(zone.banners.size.toString()),
                                cmp("Created: ", cMark) + cmp(dateFormat.format(zone.createdAt)),
                                Component.empty(),
                                cmp("Click » ") + cmp("Teleport", cMark),
                                cmp("Shift Click » ") + cmp("Delete Zone", cMark)
                            )
                        )
                    }
                }
            }
        }.open()
        player.playSound(player, Sound.BLOCK_ENDER_CHEST_OPEN, 1f, 1f)
    }
}
