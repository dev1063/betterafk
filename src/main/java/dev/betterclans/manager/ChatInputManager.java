package dev.betterclans.manager;

import dev.betterclans.BetterClans;

import java.util.*;
import java.util.function.Consumer;

/**
 * Manages pending chat inputs from players.
 * When a GUI action requires text (clan name, invite target, bank amount, description, tag),
 * the inventory closes and the player types in chat. This manager tracks pending inputs.
 */
public class ChatInputManager {

    public enum InputType {
        CLAN_NAME,
        INVITE_PLAYER,
        BANK_DEPOSIT,
        BANK_WITHDRAW,
        EDIT_DESCRIPTION,
        EDIT_TAG,
        HOME_NAME
    }

    private final BetterClans plugin;
    // Maps player UUID -> their pending input type
    private final Map<UUID, InputType> pendingInputs;
    // Maps player UUID -> callback to execute with the input string
    private final Map<UUID, Consumer<String>> pendingCallbacks;
    // Invite cooldowns: player UUID -> last invite timestamp
    private final Map<UUID, Long> inviteCooldowns;

    public ChatInputManager(BetterClans plugin) {
        this.plugin = plugin;
        this.pendingInputs = new HashMap<>();
        this.pendingCallbacks = new HashMap<>();
        this.inviteCooldowns = new HashMap<>();
    }

    /**
     * Sets a player as awaiting chat input.
     * @param uuid the player UUID
     * @param type the type of input expected
     * @param callback executed on main thread with the player's chat message
     */
    public void awaitInput(UUID uuid, InputType type, Consumer<String> callback) {
        pendingInputs.put(uuid, type);
        pendingCallbacks.put(uuid, callback);
    }

    /**
     * Checks if a player has pending input.
     */
    public boolean hasPendingInput(UUID uuid) {
        return pendingInputs.containsKey(uuid);
    }

    /**
     * Gets the pending input type for a player.
     */
    public InputType getPendingType(UUID uuid) {
        return pendingInputs.get(uuid);
    }

    /**
     * Processes the chat input: removes the pending state and runs the callback on the main thread.
     * @return true if there was a pending input that was processed
     */
    public boolean processInput(UUID uuid, String message) {
        InputType type = pendingInputs.remove(uuid);
        Consumer<String> callback = pendingCallbacks.remove(uuid);
        if (type == null || callback == null) {
            return false;
        }
        // Run callback on main thread since chat events are async
        plugin.getServer().getScheduler().runTask(plugin, () -> callback.accept(message.trim()));
        return true;
    }

    /**
     * Clears any pending input for a player (e.g. on disconnect).
     */
    public void clearPending(UUID uuid) {
        pendingInputs.remove(uuid);
        pendingCallbacks.remove(uuid);
    }

    /**
     * Checks if a player is on invite cooldown.
     * @param cooldownSeconds the cooldown duration from config
     */
    public boolean isOnInviteCooldown(UUID uuid, int cooldownSeconds) {
        Long lastInvite = inviteCooldowns.get(uuid);
        if (lastInvite == null) return false;
        return (System.currentTimeMillis() - lastInvite) < (cooldownSeconds * 1000L);
    }

    /**
     * Returns remaining cooldown seconds for invites.
     */
    public int getRemainingCooldown(UUID uuid, int cooldownSeconds) {
        Long lastInvite = inviteCooldowns.get(uuid);
        if (lastInvite == null) return 0;
        long elapsed = System.currentTimeMillis() - lastInvite;
        long remaining = (cooldownSeconds * 1000L) - elapsed;
        return remaining > 0 ? (int) Math.ceil(remaining / 1000.0) : 0;
    }

    /**
     * Records an invite timestamp for cooldown tracking.
     */
    public void recordInvite(UUID uuid) {
        inviteCooldowns.put(uuid, System.currentTimeMillis());
    }

    /**
     * Cleans up cooldown data for a player.
     */
    public void clearCooldown(UUID uuid) {
        inviteCooldowns.remove(uuid);
    }
}
