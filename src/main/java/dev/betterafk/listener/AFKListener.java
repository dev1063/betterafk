package dev.betterafk.listener;

import dev.betterafk.manager.AFKManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * AFKListener – captures in-game events used to determine player activity.
 *
 * Events handled:
 *  - {@link PlayerMoveEvent}     : position change (camera-only rotation is ignored)
 *  - {@link PlayerInteractEvent} : block / air interactions
 *  - {@link PlayerJoinEvent}     : initialise activity tracking
 *  - {@link PlayerQuitEvent}     : clean up stored state
 */
public final class AFKListener implements Listener {

    private final AFKManager afkManager;

    public AFKListener(AFKManager afkManager) {
        this.afkManager = afkManager;
    }

    // ── Movement ───────────────────────────────────────────────────────────

    /**
     * Fires whenever a player's location or orientation changes.
     *
     * We deliberately filter out pure head-rotation (same X/Y/Z) so that a
     * player who is only moving the camera is still considered idle — this
     * prevents clients from spoofing activity with look packets.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        // hasChangedPosition() returns true only when X, Y, or Z changes
        if (!event.hasChangedPosition()) {
            return;
        }
        afkManager.updateActivity(event.getPlayer());
    }

    // ── Interaction ────────────────────────────────────────────────────────

    /**
     * Fires whenever a player right-clicks a block, entity, or air.
     * Cancelled events are still counted as activity so that clicking a locked
     * chest or a protected block still resets the AFK timer.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        afkManager.updateActivity(player);
    }

    // ── Session ────────────────────────────────────────────────────────────

    /** Initialises the activity clock for a newly-joined player. */
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        afkManager.handleJoin(event.getPlayer().getUniqueId());
    }

    /** Removes all stored state for a player when they disconnect. */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        afkManager.handleQuit(event.getPlayer().getUniqueId());
    }
}
