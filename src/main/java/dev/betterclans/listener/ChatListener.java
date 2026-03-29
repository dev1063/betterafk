package dev.betterclans.listener;

import dev.betterclans.BetterClans;
import dev.betterclans.command.ClanCommand;
import dev.betterclans.manager.ClanManager;
import dev.betterclans.manager.GUIManager;
import dev.betterclans.model.Clan;
import dev.betterclans.util.ColorUtil;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

import java.util.UUID;

public class ChatListener implements Listener {

    private final BetterClans plugin;

    public ChatListener(BetterClans plugin) {
        this.plugin = plugin;
    }

    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.LOW)
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        GUIManager guiManager = plugin.getGUIManager();

        // Handle awaiting clan name input for creation
        if (guiManager.isAwaitingClanName(uuid)) {
            event.setCancelled(true);
            guiManager.setAwaitingClanName(uuid, false);

            String clanName = event.getMessage().trim();
            ClanManager clanManager = plugin.getClanManager();

            // Validate the clan name
            String validationError = clanManager.validateName(clanName);
            if (validationError != null) {
                plugin.getServer().getScheduler().runTask(plugin, () ->
                        plugin.getMessageUtil().send(player, validationError,
                                "{min}", String.valueOf(plugin.getConfig().getInt("clan.name-min-length", 3)),
                                "{max}", String.valueOf(plugin.getConfig().getInt("clan.name-max-length", 16))));
                return;
            }

            // Check and deduct creation cost, then create clan on main thread
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                double cost = plugin.getConfig().getDouble("clan.creation-cost", 0.0);
                Economy economy = plugin.getBankManager().getEconomy();

                if (cost > 0 && economy != null) {
                    if (!economy.has(player, cost)) {
                        plugin.getMessageUtil().send(player, "clan-not-enough-money",
                                "{amount}", String.format("%.2f", cost));
                        return;
                    }
                    economy.withdrawPlayer(player, cost);
                }

                boolean created = clanManager.createClan(clanName, clanName, player);
                if (created) {
                    plugin.getMessageUtil().send(player, "clan-created", "{clan}", clanName);
                } else {
                    // Refund if creation failed
                    if (cost > 0 && economy != null) {
                        economy.depositPlayer(player, cost);
                    }
                    plugin.getMessageUtil().send(player, "clan-already-exists");
                }
            });
            return;
        }

        // Handle awaiting bank amount input
        if (guiManager.isAwaitingBankAmount(uuid)) {
            event.setCancelled(true);
            boolean isDeposit = guiManager.isAwaitingDeposit(uuid);
            guiManager.setAwaitingBankAmount(uuid, false, false);

            String input = event.getMessage().trim();
            double amount;
            try {
                amount = Double.parseDouble(input);
            } catch (NumberFormatException e) {
                player.sendMessage(ColorUtil.translate("&cInvalid amount. Please enter a number."));
                return;
            }

            if (amount <= 0) {
                player.sendMessage(ColorUtil.translate("&cAmount must be greater than zero."));
                return;
            }

            // Run economy operations on the main thread
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                Clan clan = plugin.getClanManager().getPlayerClan(player);
                if (clan == null) {
                    plugin.getMessageUtil().send(player, "clan-not-in");
                    return;
                }
                if (isDeposit) {
                    plugin.getBankManager().deposit(player, clan, amount);
                } else {
                    plugin.getBankManager().withdraw(player, clan, amount);
                }
            });
            return;
        }

        // Handle clan chat toggle
        ClanCommand clanCommand = plugin.getClanCommand();
        if (clanCommand != null && clanCommand.getChatToggle().contains(uuid)) {
            ClanManager clanManager = plugin.getClanManager();
            Clan clan = clanManager.getPlayerClan(player);

            if (clan == null) {
                // Player is no longer in a clan, remove toggle
                clanCommand.getChatToggle().remove(uuid);
                return;
            }

            event.setCancelled(true);

            // Format the clan chat message
            String format = plugin.getConfig().getString("chat.format",
                    "&8[&6Clan&8] &a{player}&7: &f{message}");
            String formatted = format
                    .replace("{player}", player.getName())
                    .replace("{message}", event.getMessage());
            String coloredMessage = ColorUtil.translate(formatted);

            // Send to all online clan members
            for (Player member : clan.getOnlineMembers()) {
                member.sendMessage(coloredMessage);
            }
        }
    }
}
