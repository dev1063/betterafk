package dev.betterclans;

import dev.betterclans.command.AdminClanCommand;
import dev.betterclans.command.ClanCommand;
import dev.betterclans.listener.ChatListener;
import dev.betterclans.listener.GUIListener;
import dev.betterclans.listener.PlayerListener;
import dev.betterclans.manager.BankManager;
import dev.betterclans.manager.ChatInputManager;
import dev.betterclans.manager.ClanManager;
import dev.betterclans.manager.GUIManager;
import dev.betterclans.manager.TopClanManager;
import dev.betterclans.placeholder.BetterClansExpansion;
import dev.betterclans.util.MessageUtil;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public class BetterClans extends JavaPlugin {

    private static BetterClans instance;

    private ClanManager clanManager;
    private BankManager bankManager;
    private TopClanManager topClanManager;
    private GUIManager guiManager;
    private ChatInputManager chatInputManager;
    private MessageUtil messageUtil;
    private ClanCommand clanCommand;

    @Override
    public void onEnable() {
        instance = this;

        // Save default configs
        saveDefaultConfig();
        saveResource("messages.yml", false);

        // Initialize managers
        messageUtil = new MessageUtil(this);
        clanManager = new ClanManager(this);
        bankManager = new BankManager(this);
        topClanManager = new TopClanManager(this);
        guiManager = new GUIManager(this);
        chatInputManager = new ChatInputManager(this);

        // Load data
        clanManager.loadClans();

        // Setup economy
        if (!bankManager.setupEconomy()) {
            getLogger().warning("Vault economy not found! Bank features will be disabled.");
        }

        // Register commands
        clanCommand = new ClanCommand(this);
        PluginCommand clanCmd = getCommand("clan");
        if (clanCmd != null) {
            clanCmd.setExecutor(clanCommand);
            clanCmd.setTabCompleter(clanCommand);
        }

        AdminClanCommand adminCommand = new AdminClanCommand(this);
        PluginCommand adminCmd = getCommand("adminclan");
        if (adminCmd != null) {
            adminCmd.setExecutor(adminCommand);
            adminCmd.setTabCompleter(adminCommand);
        }

        // Register listeners
        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        getServer().getPluginManager().registerEvents(new ChatListener(this), this);
        getServer().getPluginManager().registerEvents(new GUIListener(this), this);

        // Start top clans update task
        topClanManager.startUpdateTask();

        // Register PlaceholderAPI expansion
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new BetterClansExpansion(this).register();
            getLogger().info("PlaceholderAPI expansion registered.");
        }

        getLogger().info("BetterClans v" + getDescription().getVersion() + " has been enabled!");
    }

    @Override
    public void onDisable() {
        if (clanManager != null) {
            clanManager.saveAll();
        }
        getLogger().info("BetterClans has been disabled!");
    }

    public static BetterClans getInstance() {
        return instance;
    }

    public ClanManager getClanManager() {
        return clanManager;
    }

    public BankManager getBankManager() {
        return bankManager;
    }

    public TopClanManager getTopClanManager() {
        return topClanManager;
    }

    public GUIManager getGUIManager() {
        return guiManager;
    }

    public MessageUtil getMessageUtil() {
        return messageUtil;
    }

    public ChatInputManager getChatInputManager() {
        return chatInputManager;
    }

    public ClanCommand getClanCommand() {
        return clanCommand;
    }
}
