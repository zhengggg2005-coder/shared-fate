package com.sharedfate.mixin;

import com.sharedfate.DownedPlayers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class DownedPoseMixin {
    @Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
    private void sharedfate$forceCrawl(CallbackInfo ci) {
        if ((Object)this instanceof ServerPlayer p && DownedPlayers.isDowned(p)) {
            p.setPose(Pose.SWIMMING);
            ci.cancel();
        }
    }
}
