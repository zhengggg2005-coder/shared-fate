package com.sharedfate.mixin;

import com.sharedfate.DownedPlayers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class DownedPickupMixin {
    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void sharedfate$blockPickup(Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer p && DownedPlayers.isDowned(p)) ci.cancel();
    }
}
