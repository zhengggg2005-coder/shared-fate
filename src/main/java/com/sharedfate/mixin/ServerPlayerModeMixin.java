package com.sharedfate.mixin;
import com.sharedfate.SharedFate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerModeMixin {
    @Inject(method="setGameMode", at=@At("RETURN"))
    private void sharedfate$updateMode(GameType mode, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue()) SharedFate.modeChanged((ServerPlayer)(Object)this);
    }
}
