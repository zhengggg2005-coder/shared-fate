package com.sharedfate.mixin;

import com.sharedfate.DownedPlayers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.network.protocol.game.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class DownedInputMixin {
    @Shadow public ServerPlayer player;
    private static final String ON_SERVER = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V";

    @Inject(method="handleMovePlayer", at=@At(value="INVOKE", target=ON_SERVER, shift=At.Shift.AFTER), cancellable=true)
    private void sharedfate$lockMovement(ServerboundMovePlayerPacket pkt, CallbackInfo ci) {
        if (DownedPlayers.rejectMovement(player, pkt.getX(player.getX()), pkt.getY(player.getY()),
                pkt.getZ(player.getZ()), pkt.getYRot(player.getYRot()), pkt.getXRot(player.getXRot()))) ci.cancel();
    }

    @Inject(method={"handleAttack","handleInteract","handleContainerClick","handleContainerButtonClick",
        "handlePlaceRecipe","handlePickItemFromBlock","handlePickItemFromEntity","handleBundleItemSelectedPacket",
        "handleSetCreativeModeSlot","handleSetCarriedItem","handlePlayerCommand","handleMoveVehicle",
        "handleEditBook","handleSelectTrade","handleRenameItem","handleSetBeaconPacket"},
        at=@At(value="INVOKE", target=ON_SERVER, shift=At.Shift.AFTER), cancellable=true)
    private void sharedfate$lockInteractions(CallbackInfo ci) {
        if (DownedPlayers.isDowned(player)) {
            DownedPlayers.resyncInventory(player);
            ci.cancel();
        }
    }

    @Inject(method="handlePlayerAction", at=@At(value="INVOKE", target=ON_SERVER, shift=At.Shift.AFTER), cancellable=true)
    private void sharedfate$lockAction(ServerboundPlayerActionPacket pkt, CallbackInfo ci) {
        if (DownedPlayers.isDowned(player)) {
            ((ServerGamePacketListenerImpl)(Object)this).ackBlockChangesUpTo(pkt.getSequence());
            DownedPlayers.resyncInventory(player);
            ci.cancel();
        }
    }

    @Inject(method="handleUseItemOn", at=@At(value="INVOKE", target=ON_SERVER, shift=At.Shift.AFTER), cancellable=true)
    private void sharedfate$lockUseBlock(ServerboundUseItemOnPacket pkt, CallbackInfo ci) {
        if (DownedPlayers.isDowned(player)) {
            ((ServerGamePacketListenerImpl)(Object)this).ackBlockChangesUpTo(pkt.sequence());
            DownedPlayers.resyncInventory(player);
            ci.cancel();
        }
    }

    @Inject(method="handleUseItem", at=@At(value="INVOKE", target=ON_SERVER, shift=At.Shift.AFTER), cancellable=true)
    private void sharedfate$lockUseItem(ServerboundUseItemPacket pkt, CallbackInfo ci) {
        if (DownedPlayers.isDowned(player)) {
            ((ServerGamePacketListenerImpl)(Object)this).ackBlockChangesUpTo(pkt.sequence());
            DownedPlayers.resyncInventory(player);
            ci.cancel();
        }
    }
}
