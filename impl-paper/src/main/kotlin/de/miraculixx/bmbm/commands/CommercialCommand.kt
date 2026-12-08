package de.miraculixx.bmbm.commands

import de.miraculixx.bmbm.booking.ZoneManager
import de.miraculixx.bmbm.booking.model.Zone
import de.miraculixx.bmbm.booking.model.ZoneType
import de.miraculixx.kpaper.localization.msg
import dev.jorel.commandapi.kotlindsl.commandTree
import dev.jorel.commandapi.kotlindsl.literalArgument
import dev.jorel.commandapi.kotlindsl.playerExecutor
import io.papermc.paper.dialog.Dialog
import io.papermc.paper.registry.data.dialog.ActionButton
import io.papermc.paper.registry.data.dialog.DialogBase
import io.papermc.paper.registry.data.dialog.action.DialogAction
import io.papermc.paper.registry.data.dialog.body.DialogBody
import io.papermc.paper.registry.data.dialog.input.DialogInput
import io.papermc.paper.registry.data.dialog.input.TextDialogInput
import io.papermc.paper.registry.data.dialog.type.DialogType
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickCallback
import org.bukkit.entity.Player
import java.util.UUID

class CommercialCommand {
    val command = commandTree("booking") {
        literalArgument("commercial") {
            literalArgument("edit") {
                playerExecutor { player, _ -> showList(player) }
            }
        }
    }

    private fun permitted(player: Player): Boolean {
        if (player.hasPermission("booking.commercial.place") || player.hasPermission("booking.admin")) return true
        player.sendMessage(msg("zone.no-permission"))
        return false
    }

    private fun showList(player: Player) {
        if (!permitted(player)) return
        val playerId = player.uniqueId
        val zones = ZoneManager.all().filter { it.type == ZoneType.COMMERCIAL }
        if (zones.isEmpty()) {
            player.sendMessage(msg("commercial-dialog.empty"))
            return
        }
        val buttons = zones.map { zone ->
            val id = zone.id
            ActionButton.builder(Component.text(zone.displayName))
                .action(DialogAction.customClick({ _, audience ->
                    val actor = audience as? Player ?: return@customClick
                    if (actor.uniqueId != playerId || !permitted(actor)) return@customClick
                    val current = ZoneManager.zoneById(id)
                    if (current == null || current.type != ZoneType.COMMERCIAL) {
                        actor.sendMessage(msg("zone.commercial-not-found"))
                    } else {
                        showEditor(actor, current)
                    }
                }, ClickCallback.Options.builder().uses(1).build()))
                .build()
        }
        player.showDialog(Dialog.create { builder ->
            builder.empty()
                .base(DialogBase.builder(msg("commercial-dialog.list-title")).build())
                .type(DialogType.multiAction(buttons).columns(1)
                    .exitAction(ActionButton.builder(msg("commercial-dialog.cancel")).build()).build())
        })
    }

    private fun showEditor(player: Player, zone: Zone) {
        val id: UUID = zone.id
        val playerId = player.uniqueId
        val save = DialogAction.customClick({ response, audience ->
            val actor = audience as? Player ?: return@customClick
            if (actor.uniqueId != playerId || !permitted(actor)) return@customClick
            val current = ZoneManager.zoneById(id)
            if (current == null || current.type != ZoneType.COMMERCIAL) {
                actor.sendMessage(msg("zone.commercial-not-found"))
                return@customClick
            }
            val alias = response.getText("alias") ?: return@customClick
            val description = response.getText("description") ?: return@customClick
            if (alias.length > 64 || description.length > 256) {
                actor.sendMessage(msg("zone.details-too-long"))
                return@customClick
            }
            ZoneManager.updateDetails(current, alias.trim().takeIf { it.isNotEmpty() }, description.trim().takeIf { it.isNotEmpty() })
            actor.sendMessage(msg("zone.details-updated", listOf(current.displayName)))
        }, ClickCallback.Options.builder().uses(1).build())
        player.showDialog(Dialog.create { builder ->
            builder.empty()
                .base(DialogBase.builder(msg("commercial-dialog.edit-title"))
                    .body(listOf(DialogBody.plainMessage(msg("commercial-dialog.original", listOf(zone.name)))))
                    .inputs(listOf(
                        DialogInput.text("alias", msg("commercial-dialog.alias")).initial(zone.alias ?: "").maxLength(64).build(),
                        DialogInput.text("description", msg("commercial-dialog.description")).initial(zone.description ?: "")
                            .maxLength(256).multiline(TextDialogInput.MultilineOptions.create(null, 80)).build()
                    )).build())
                .type(DialogType.confirmation(
                    ActionButton.builder(msg("commercial-dialog.save")).action(save).build(),
                    ActionButton.builder(msg("commercial-dialog.cancel")).build()
                ))
        })
    }
}
