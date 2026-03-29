package dev.betterafk.command;

import dev.betterafk.manager.AFKManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * AFKCommand – executor for the {@code /afk} command.
 *
 * Behaviour:
 *  - Console / command-block senders receive an informative error.
 *  - Players without the {@code betterafk.command.afk} permission are denied.
 *  - All other players have their AFK state toggled via {@link AFKManager#toggleAFK}.
 */
public final class AFKCommand implements CommandExecutor {

    private final AFKManager afkManager;

    public AFKCommand(AFKManager afkManager) {
        this.afkManager = afkManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Guard: players only
        if (!(sender instanceof Player player)) {
            sender.sendMessage(
                    Component.text("This command can only be used by players.", NamedTextColor.RED)
            );
            return true;
        }

        // Guard: permission check
        if (!player.hasPermission("betterafk.command.afk")) {
            player.sendMessage(
                    Component.text("You don't have permission to use this command.", NamedTextColor.RED)
            );
            return true;
        }

        // Toggle AFK state — broadcast messages are handled inside AFKManager
        afkManager.toggleAFK(player);
        return true;
    }
}
