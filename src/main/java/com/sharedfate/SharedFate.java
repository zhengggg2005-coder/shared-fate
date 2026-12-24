package com.sharedfate;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
public final class SharedFate implements ModInitializer {
    private static final Set<ServerPlayer> WAITING = Collections.newSetFromMap(new WeakHashMap<>());
    @Override public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, context, env) -> dispatcher.register(
            Commands.literal("sharedfate")
                .then(Commands.literal("giveup").executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    if (!DownedPlayers.finish(player)) {
                        c.getSource().sendFailure(DownedPlayers.localized(player, "shared_fate.not_downed", "You are not downed."));
                        return 0;
                    }
                    return 1;
                }))
                .then(Commands.literal("status").executes(c -> {
                    var s = c.getSource().getServer();
                    c.getSource().sendSuccess(() -> Component.literal(enabled(s) ? "命运共同体：已开启，当前共享成员 "+members(s).size()+" 人。" : "命运共同体：未开启。"), false);
                    return 1;
                }))
                .then(Commands.literal("enable").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(c -> {
                    if (!enable(c.getSource().getServer())) {
                        c.getSource().sendFailure(Component.literal("请让所有生存/冒险玩家清空背包、结束合成并关闭容器，再开启共享。"));
                        return 0;
                    }
                    c.getSource().sendSuccess(() -> Component.literal("命运共同体已开启：一人死亡，共同背包清空。"), true);
                    return 1;
                }))
                .then(Commands.literal("disable").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(c -> {
                    if (!disable(c.getSource().getServer())) {
                        c.getSource().sendFailure(Component.literal("请先处理所有倒地队友、清空共享背包并结束合成、关闭容器，才能关闭共享。"));
                        return 0;
                    }
                    c.getSource().sendSuccess(() -> Component.literal("命运共同体已关闭。"), true);
                    return 1;
                }))
        ));
        ServerTickEvents.END_SERVER_TICK.register(s -> { refresh(s); DownedPlayers.tick(s); });
        ServerPlayerEvents.JOIN.register(p -> { attach(p); DownedPlayers.recoverPending(p); });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            if (isActive(oldPlayer)) {
                // The respawn constructor may copy old slots; do not import those references twice.
                access(newPlayer).sharedfate$setBacking(SharedFateData.empty(), false);
                detach(oldPlayer, false);
            }
            attach(newPlayer);
        });
        ServerPlayerEvents.LEAVE.register(p -> {
            // Leave does not clear the shared list. Inventory.save suppresses individual snapshots.
            DownedPlayers.onLeave(p);
            WAITING.remove(p);
            if (isActive(p)) data(p.level().getServer()).observe();
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            DownedPlayers.stopping(s);
            var d = data(s);
            if (d.enabled) d.observe();
        });
    }
    static SharedFateData data(MinecraftServer s) { return s.getDataStorage().computeIfAbsent(SharedFateData.TYPE); }
    private static SharedInventoryAccess access(ServerPlayer p) { return (SharedInventoryAccess)(Object)p.getInventory(); }
    private static boolean eligible(ServerPlayer p) { return p.gameMode() == GameType.SURVIVAL || p.gameMode() == GameType.ADVENTURE; }
    public static boolean isActive(ServerPlayer p) { return access(p).sharedfate$isAttached(); }
    public static boolean enabled(MinecraftServer s) { return data(s).enabled; }
    public static List<ServerPlayer> members(MinecraftServer s) { return s.getPlayerList().getPlayers().stream().filter(SharedFate::isActive).toList(); }
    private static boolean safeMenu(ServerPlayer p) {
        return p.containerMenu == p.inventoryMenu && p.inventoryMenu.getCarried().isEmpty() && p.inventoryMenu.getCraftSlots().isEmpty();
    }
    private static boolean privateEmpty(ServerPlayer p) {
        return p.getInventory().getNonEquipmentItems().stream().allMatch(ItemStack::isEmpty);
    }
    public static boolean enable(MinecraftServer s) {
        SharedFateData d = data(s);
        if (d.enabled) return true;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (eligible(p) && (!privateEmpty(p) || !safeMenu(p))) return false;
        }
        if (!d.emptyBackpack()) return false; // A corrupted/unfinished old disabled state must not silently drop items.
        d.enabled = true;
        d.setDirty();
        refresh(s);
        return true;
    }
    public static boolean disable(MinecraftServer s) {
        SharedFateData d = data(s);
        if (!d.enabled) return true;
        if (DownedPlayers.hasDowned(s) || !d.emptyBackpack() || members(s).stream().anyMatch(p -> !safeMenu(p))) return false;
        for (ServerPlayer p : members(s)) detach(p, true);
        d.enabled = false;
        d.clearAllDowned();
        d.setDirty();
        WAITING.clear();
        return true;
    }
    public static void attach(ServerPlayer p) {
        if (isActive(p) || !eligible(p) || !p.isAlive()) return;
        SharedFateData d = data(p.level().getServer());
        if (!d.enabled) return;
        if (!privateEmpty(p) || !safeMenu(p)) {
            if (WAITING.add(p)) p.sendSystemMessage(Component.literal("命运共同体：请先把个人背包物品存入箱子，并关闭合成/容器，即可自动加入共享。"));
            return;
        }
        access(p).sharedfate$setBacking(d.slots,true);
        WAITING.remove(p);
        p.getInventory().setChanged();
        sync(p);
    }
    private static void detach(ServerPlayer p, boolean sync) {
        if (!isActive(p)) return;
        p.stopUsingItem();
        access(p).sharedfate$setBacking(SharedFateData.empty(),false);
        p.getInventory().setChanged();
        if (sync) sync(p);
    }
    public static void modeChanged(ServerPlayer p) {
        if (isActive(p) && !eligible(p)) {
            if (DownedPlayers.isDowned(p)) DownedPlayers.finish(p);
            // Never expose the common backpack to creative-mode item generation.
            boolean defaultMenu = p.containerMenu == p.inventoryMenu;
            if (p.connection != null) p.closeContainer(); else p.doCloseContainer();
            if (!defaultMenu) p.inventoryMenu.removed(p);
            data(p.level().getServer()).observe();
            detach(p,true);
        } else if (eligible(p)) attach(p);
    }
    public static void refresh(MinecraftServer s) {
        SharedFateData d = data(s);
        if (!d.enabled) return;
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (eligible(p)) { attach(p); DownedPlayers.recoverPending(p); }
            else if (isActive(p)) modeChanged(p);
        }
        d.observe();
    }
    public static void wipe(ServerPlayer deceased) {
        if (!isActive(deceased)) return;
        SharedFateData d = data(deceased.level().getServer());
        if (!d.enabled) return;
        d.slots.clear();
        d.observe();
        d.setDirty();
        Component message = Component.literal(deceased.getPlainTextName()+" 死亡，共同背包已清空！");
        for (ServerPlayer p : members(deceased.level().getServer())) {
            p.getInventory().setChanged();
            p.sendSystemMessage(message);
        }
    }
    private static void sync(ServerPlayer p) {
        if (p.connection != null) {
            p.containerMenu.broadcastFullState();
            if (p.containerMenu != p.inventoryMenu) p.inventoryMenu.broadcastFullState();
        }
    }
}

