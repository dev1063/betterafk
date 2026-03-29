package dev.betterafk;

import dev.betterafk.command.AFKCommand;
import dev.betterafk.listener.AFKListener;
import dev.betterafk.manager.AFKManager;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * BetterAFK – Main plugin class.
 *
 * Bootstraps all components:
 *   - AFKManager   : tracks player activity and AFK state
 *   - AFKListener  : listens for movement / interaction events
 *   - AFKCommand   : handles the /afk command
 */
public final class BetterAFK extends JavaPlugin {

    private AFKManager afkManager;

    // ── Lifecycle ──────────────────────────────────────────────────────────

    @Override
    public void onEnable() {
        // Write default config.yml if it does not yet exist
        saveDefaultConfig();

        // Initialise the central manager (must happen before listeners/commands)
        afkManager = new AFKManager(this);

        // Register event listener
        getServer().getPluginManager().registerEvents(new AFKListener(afkManager), this);

        // Register /afk command
        PluginCommand afkCmd = getCommand("afk");
        if (afkCmd != null) {
            afkCmd.setExecutor(new AFKCommand(afkManager));
        }

        // Start the periodic AFK-check scheduler
        afkManager.startScheduler();

        getLogger().info("BetterAFK v" + getDescription().getVersion() + " enabled.");
    }

    @Override
    public void onDisable() {
        if (afkManager != null) {
            afkManager.shutdown();
        }
        getLogger().info("BetterAFK disabled.");
    }

    // ── Accessors ──────────────────────────────────────────────────────────

    /** Returns the singleton AFKManager instance. */
    public AFKManager getAfkManager() {
        return afkManager;
    }
}
