package dev.betterclans.listener;

import dev.betterclans.BetterClans;
import dev.betterclans.command.ClanCommand;
import dev.betterclans.manager.ClanManager;
import dev.betterclans.manager.GUIManager;
import dev.betterclans.model.Clan;
import dev.betterclans.util.ColorUtil;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.UUID;

public class PlayerListener implements Listener {

    private final BetterClans plugin;

    public PlayerListener(BetterClans plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Clan clan = plugin.getClanManager().getPlayerClan(player);

        if (clan != null) {
            player.sendMessage(ColorUtil.translate(
                    "&8[&6BetterClans&8] &aWelcome back to clan &e" + clan.getDisplayName() + "&a!"));
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();

        // Clean up pending invites and chat toggle via ClanCommand
        ClanCommand clanCommand = plugin.getClanCommand();
        if (clanCommand != null) {
            clanCommand.getPendingInvites().remove(uuid);
            clanCommand.getChatToggle().remove(uuid);
        }

        // Clean up GUI tracking
        GUIManager guiManager = plugin.getGUIManager();
        guiManager.removePlayer(uuid);
        guiManager.clearPendingConfirmation(uuid);
        guiManager.setAwaitingClanName(uuid, false);
        guiManager.setAwaitingBankAmount(uuid, false, false);
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();

        if (killer == null) {
            return;
        }

        ClanManager clanManager = plugin.getClanManager();

        // Track kills for the killer's clan
        Clan killerClan = clanManager.getPlayerClan(killer);
        if (killerClan != null) {
            killerClan.addKill(killer.getUniqueId());
            clanManager.saveClan(killerClan);
        }

        // Track deaths for the victim's clan
        Clan victimClan = clanManager.getPlayerClan(victim);
        if (victimClan != null) {
            victimClan.addDeath(victim.getUniqueId());
            clanManager.saveClan(victimClan);
        }
    }
}
