package dev.betterafk.manager;

import dev.betterafk.BetterAFK;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * AFKManager – central state manager for the BetterAFK plugin.
 *
 * Responsibilities:
 *  - Track the last-activity timestamp for every online player (UUID → epoch ms)
 *  - Maintain the set of currently-AFK players
 *  - Run the periodic check scheduler (every second)
 *  - Apply / remove VIP darkness effects
 *  - Kick AFK players when the kick system is enabled
 */
public final class AFKManager {

    // ── Constants ──────────────────────────────────────────────────────────

    /**
     * How often the darkness effect is refreshed for VIP AFK players (ticks).
     * The effect duration is set to DARKNESS_DURATION so it never expires between
     * scheduler runs; the scheduler re-applies it every second anyway.
     */
    private static final int DARKNESS_DURATION = 60;   // 3 s – safely refreshed every 1 s
    private static final int DARKNESS_AMPLIFIER = 0;   // level I

    // ── State ──────────────────────────────────────────────────────────────

    private final BetterAFK plugin;

    /** epoch-ms timestamp of the last detected activity per player UUID */
    private final Map<UUID, Long> lastActivity = new HashMap<>();

    /** UUIDs of players currently in AFK state */
    private final Set<UUID> afkPlayers = new HashSet<>();

    private BukkitTask schedulerTask;

    // ── Constructor ────────────────────────────────────────────────────────

    public AFKManager(BetterAFK plugin) {
        this.plugin = plugin;
    }

    // ── Scheduler ──────────────────────────────────────────────────────────

    /**
     * Starts the periodic AFK-check task.
     * Runs every 20 ticks (1 second) — light-weight: only iterates online players
     * and performs simple timestamp comparisons.
     */
    public void startScheduler() {
        schedulerTask = new BukkitRunnable() {
            @Override
            public void run() {
                checkAllPlayers();
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    /** Cancels the scheduler task during plugin shutdown. */
    public void shutdown() {
        if (schedulerTask != null && !schedulerTask.isCancelled()) {
            schedulerTask.cancel();
        }
    }

    // ── Public API ─────────────────────────────────────────────────────────

    /**
     * Records activity for {@code player} and removes AFK status if present.
     * Called by the listener on movement / interaction events.
     *
     * @param player the active player
     */
    public void updateActivity(Player player) {
        UUID uuid = player.getUniqueId();
        lastActivity.put(uuid, System.currentTimeMillis());

        if (afkPlayers.contains(uuid)) {
            removeAFK(player);
        }
    }

    /**
     * Marks {@code player} as AFK.
     * Broadcasts the configured AFK message and applies the darkness effect to VIP players.
     * No-op if the player is already AFK.
     *
     * @param player the player to mark as AFK
     */
    public void setAFK(Player player) {
        if (afkPlayers.contains(player.getUniqueId())) {
            return;
        }

        afkPlayers.add(player.getUniqueId());

        // Darkness effect for VIP players
        if (player.hasPermission("betterafk.vip")) {
            applyDarkness(player);
        }

        broadcastMessage(
                plugin.getConfig().getString("messages.afk", "&e{player} &7is now AFK."),
                player
        );
    }

    /**
     * Removes AFK status from {@code player}.
     * Broadcasts the return message and clears the darkness effect from VIP players.
     * No-op if the player is not AFK.
     *
     * @param player the player to un-mark as AFK
     */
    public void removeAFK(Player player) {
        if (!afkPlayers.remove(player.getUniqueId())) {
            return;
        }

        // Remove darkness effect from VIP players
        if (player.hasPermission("betterafk.vip")) {
            player.removePotionEffect(PotionEffectType.DARKNESS);
        }

        broadcastMessage(
                plugin.getConfig().getString("messages.back", "&e{player} &7is no longer AFK."),
                player
        );
    }

    /**
     * Toggles AFK state for {@code player} — used by the /afk command.
     * When manually returning from AFK the activity clock is reset so the
     * player will not be immediately flagged AFK again.
     *
     * @param player the player to toggle
     */
    public void toggleAFK(Player player) {
        if (isAFK(player)) {
            removeAFK(player);
            // Reset the idle clock so the player isn't re-flagged instantly
            lastActivity.put(player.getUniqueId(), System.currentTimeMillis());
        } else {
            // Force AFK immediately by back-dating the activity timestamp
            lastActivity.put(player.getUniqueId(), 0L);
            setAFK(player);
        }
    }

    /**
     * Returns {@code true} if the given player is currently AFK.
     *
     * @param player the player to test
     * @return AFK status
     */
    public boolean isAFK(Player player) {
        return afkPlayers.contains(player.getUniqueId());
    }

    // ── Session Hooks ──────────────────────────────────────────────────────

    /**
     * Called when a player joins — initialises their activity clock.
     *
     * @param uuid the joining player's UUID
     */
    public void handleJoin(UUID uuid) {
        lastActivity.put(uuid, System.currentTimeMillis());
    }

    /**
     * Called when a player quits — cleans up all stored state for that player.
     *
     * @param uuid the leaving player's UUID
     */
    public void handleQuit(UUID uuid) {
        lastActivity.remove(uuid);
        afkPlayers.remove(uuid);
    }

    // ── Private Helpers ────────────────────────────────────────────────────

    /**
     * Main periodic check. For each online player:
     *  1. Mark as AFK if idle for longer than {@code afk-time-seconds}.
     *  2. Reapply darkness to VIP AFK players (the effect has a short duration
     *     so it must be refreshed continuously to avoid flickering).
     *  3. Kick the player if the kick system is active, they are AFK, they lack
     *     the bypass permission, and they have exceeded {@code kick.time}.
     */
    private void checkAllPlayers() {
        long now = System.currentTimeMillis();

        // Read config values once per cycle to avoid repeated lookups
        long afkThresholdMs  = plugin.getConfig().getLong("afk-time-seconds", 300) * 1000L;
        boolean kickEnabled  = plugin.getConfig().getBoolean("kick.enabled", false);
        long kickThresholdMs = plugin.getConfig().getLong("kick.time", 600) * 1000L;

        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID uuid = player.getUniqueId();

            long idleMs = now - lastActivity.getOrDefault(uuid, now);

            // ── AFK detection ──────────────────────────────────────────────
            if (!afkPlayers.contains(uuid) && idleMs >= afkThresholdMs) {
                setAFK(player);
            }

            // ── VIP darkness refresh ───────────────────────────────────────
            if (afkPlayers.contains(uuid) && player.hasPermission("betterafk.vip")) {
                applyDarkness(player);
            }

            // ── Kick system ────────────────────────────────────────────────
            if (kickEnabled
                    && afkPlayers.contains(uuid)
                    && !player.hasPermission("betterafk.kick.bypass")
                    && idleMs >= kickThresholdMs) {

                String rawMsg = plugin.getConfig().getString(
                        "kick.message", "&cYou have been kicked for being AFK.");
                Component kickMessage = legacyToComponent(rawMsg);

                // Kicks must run on the main thread
                Bukkit.getScheduler().runTask(plugin, () -> player.kick(kickMessage));
            }
        }
    }

    /**
     * Applies the DARKNESS potion effect to {@code player}.
     * The effect is kept short ({@value DARKNESS_DURATION} ticks) and re-applied
     * every scheduler cycle so it stays active without persisting after the player
     * returns from AFK.
     *
     * @param player the target player
     */
    private void applyDarkness(Player player) {
        player.addPotionEffect(new PotionEffect(
                PotionEffectType.DARKNESS,
                DARKNESS_DURATION,
                DARKNESS_AMPLIFIER,
                false,   // ambient (no reduced particles)
                false,   // show particles
                false    // show icon
        ));
    }

    /**
     * Converts a raw message string (with {@code &} color codes and a
     * {@code {player}} placeholder) into a broadcast-ready {@link Component},
     * prepending the configured plugin prefix.
     *
     * @param raw    the raw message from config
     * @param player the player whose name replaces {@code {player}}
     */
    private void broadcastMessage(String raw, Player player) {
        if (raw == null || raw.isEmpty()) return;

        String prefix = plugin.getConfig().getString("prefix", "&8[&6BetterAFK&8] &r");
        String full   = prefix + raw.replace("{player}", player.getName());

        Component msg = legacyToComponent(full);
        Bukkit.broadcast(msg);
    }

    /**
     * Translates a legacy {@code &}-formatted string into an Adventure {@link Component}.
     *
     * @param text the text with {@code &} color codes
     * @return the equivalent Adventure component
     */
    private static Component legacyToComponent(String text) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(text);
    }
}
