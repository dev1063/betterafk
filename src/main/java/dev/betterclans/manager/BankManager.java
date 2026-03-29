package dev.betterclans.manager;

import dev.betterclans.BetterClans;
import dev.betterclans.model.Clan;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

public class BankManager {

    private final BetterClans plugin;
    private Economy economy;

    public BankManager(BetterClans plugin) {
        this.plugin = plugin;
    }

    /**
     * Attempts to register the Vault economy service.
     *
     * @return true if the economy was found and registered
     */
    public boolean setupEconomy() {
        if (plugin.getServer().getPluginManager().getPlugin("Vault") == null) {
            return false;
        }
        RegisteredServiceProvider<Economy> rsp =
                plugin.getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) {
            return false;
        }
        economy = rsp.getProvider();
        return economy != null;
    }

    /**
     * Deposits money from a player's balance into the clan bank.
     * Validates min/max amounts from config, checks the player has sufficient funds,
     * deducts from the player, and adds to the clan balance.
     *
     * @param player the depositing player
     * @param clan   the clan to deposit into
     * @param amount the amount to deposit
     * @return true if the deposit succeeded
     */
    public boolean deposit(Player player, Clan clan, double amount) {
        if (economy == null) {
            return false;
        }

        double minDeposit = plugin.getConfig().getDouble("economy.min-deposit", 100.0);
        double maxDeposit = plugin.getConfig().getDouble("economy.max-deposit", 1000000.0);

        if (amount < minDeposit) {
            plugin.getMessageUtil().send(player, "clan-bank-min-deposit",
                    "{amount}", String.format("%.2f", minDeposit));
            return false;
        }
        if (amount > maxDeposit) {
            plugin.getMessageUtil().send(player, "clan-bank-max-deposit",
                    "{amount}", String.format("%.2f", maxDeposit));
            return false;
        }

        if (!economy.has(player, amount)) {
            plugin.getMessageUtil().send(player, "clan-not-enough-money",
                    "{amount}", String.format("%.2f", amount));
            return false;
        }

        EconomyResponse response = economy.withdrawPlayer(player, amount);
        if (!response.transactionSuccess()) {
            plugin.getMessageUtil().send(player, "clan-not-enough-money",
                    "{amount}", String.format("%.2f", amount));
            return false;
        }

        clan.deposit(amount);
        plugin.getClanManager().saveClan(clan);

        plugin.getMessageUtil().send(player, "clan-bank-deposit",
                "{amount}", String.format("%.2f", amount));
        return true;
    }

    /**
     * Withdraws money from the clan bank and gives it to the player.
     * Validates min/max amounts from config, checks the clan has sufficient funds,
     * deducts from the clan, and deposits to the player.
     *
     * @param player the withdrawing player
     * @param clan   the clan to withdraw from
     * @param amount the amount to withdraw
     * @return true if the withdrawal succeeded
     */
    public boolean withdraw(Player player, Clan clan, double amount) {
        if (economy == null) {
            return false;
        }

        double minWithdraw = plugin.getConfig().getDouble("economy.min-withdraw", 100.0);
        double maxWithdraw = plugin.getConfig().getDouble("economy.max-withdraw", 1000000.0);

        if (amount < minWithdraw) {
            plugin.getMessageUtil().send(player, "clan-bank-min-withdraw",
                    "{amount}", String.format("%.2f", minWithdraw));
            return false;
        }
        if (amount > maxWithdraw) {
            plugin.getMessageUtil().send(player, "clan-bank-max-withdraw",
                    "{amount}", String.format("%.2f", maxWithdraw));
            return false;
        }

        if (!clan.withdraw(amount)) {
            plugin.getMessageUtil().send(player, "clan-bank-not-enough");
            return false;
        }

        EconomyResponse response = economy.depositPlayer(player, amount);
        if (!response.transactionSuccess()) {
            // Rollback: return funds to clan
            clan.deposit(amount);
            return false;
        }

        plugin.getClanManager().saveClan(clan);

        plugin.getMessageUtil().send(player, "clan-bank-withdraw",
                "{amount}", String.format("%.2f", amount));
        return true;
    }

    /**
     * Returns the Vault economy instance, or null if not set up.
     *
     * @return the Economy, or null
     */
    public Economy getEconomy() {
        return economy;
    }
}
