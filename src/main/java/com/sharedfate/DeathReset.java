package com.sharedfate;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;

/** Discards temporary menu contents only while a team's death reset is running.
 *  Existing block inventories, ender chests, and other persistent containers are
 *  deliberately not traversed or cleared.
 */
public final class DeathReset {
    private static final ThreadLocal<ServerPlayer> DISCARDING_MENU = new ThreadLocal<>();

    private DeathReset() {}

    public static boolean discardingFor(ServerPlayer player) {
        return DISCARDING_MENU.get() == player;
    }

    /** Called before vanilla death drops, even when keepInventory is enabled. */
    public static void onDeath(ServerPlayer dead) {
        if (!SharedFate.isActive(dead)) return;
        List<ServerPlayer> players = new ArrayList<>(SharedFate.members(dead.level().getServer()));
        if (!players.contains(dead)) players.add(dead);

        for (ServerPlayer player : players) {
            // Abort use of any former shared food/bow stack before it can finish.
            player.stopUsingItem();
            ServerPlayer previous = DISCARDING_MENU.get();
            DISCARDING_MENU.set(player);
            try {
                // Vanilla closure removes cursor and transient crafting/anvil/trade
                // input stacks but leaves persistent chest/furnace slots alone.
                // The scoped mixins discard those returned stacks rather than
                // permitting them to overflow onto the ground or repopulate the
                // team inventory after the reset.
                if (player.containerMenu != player.inventoryMenu) {
                    if (player.connection != null && player.isAlive()) {
                        player.closeContainer();
                    } else {
                        player.doCloseContainer();
                    }
                }
                // Do not send a close packet for the default inventory menu:
                // the client would dismiss even a chat/settings/respawn screen.
                player.inventoryMenu.removed(player);
            } finally {
                if (previous == null) DISCARDING_MENU.remove();
                else DISCARDING_MENU.set(previous);
            }
        }

        SharedFate.wipe(dead);

        for (ServerPlayer player : players) {
            // Container packets are vanilla; no separate client mod needed.
            if (player.connection != null) player.inventoryMenu.broadcastFullState();
        }
    }
}