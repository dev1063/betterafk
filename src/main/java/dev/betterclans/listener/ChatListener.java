package dev.betterclans.listener;

import dev.betterclans.BetterClans;
import dev.betterclans.command.ClanCommand;
import dev.betterclans.manager.ChatInputManager;
import dev.betterclans.manager.ClanManager;
import dev.betterclans.model.Clan;
import dev.betterclans.util.ColorUtil;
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

        // Handle all pending chat inputs via ChatInputManager
        ChatInputManager chatInput = plugin.getChatInputManager();
        if (chatInput.hasPendingInput(uuid)) {
            event.setCancelled(true);
            chatInput.processInput(uuid, event.getMessage());
            return;
        }

        // Handle clan chat toggle
        ClanCommand clanCommand = plugin.getClanCommand();
        if (clanCommand != null && clanCommand.getChatToggle().contains(uuid)) {
            ClanManager clanManager = plugin.getClanManager();
            Clan clan = clanManager.getPlayerClan(player);

            if (clan == null) {
                clanCommand.getChatToggle().remove(uuid);
                return;
            }

            event.setCancelled(true);

            String format = plugin.getConfig().getString("chat.format",
                    "&8[&6Clan&8] &a{player}&7: &f{message}");
            String formatted = format
                    .replace("{player}", player.getName())
                    .replace("{message}", event.getMessage());
            String coloredMessage = ColorUtil.translate(formatted);

            for (Player member : clan.getOnlineMembers()) {
                member.sendMessage(coloredMessage);
            }
        }
    }
}
