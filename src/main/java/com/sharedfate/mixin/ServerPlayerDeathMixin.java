package com.sharedfate.mixin;

import com.sharedfate.DeathReset;
import com.sharedfate.DownedPlayers;
import net.minecraft.server.level.ServerLevel;
import com.sharedfate.SharedFate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerDeathMixin {
    @Unique private boolean sharedfate$deathHandled;
    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void sharedfate$onDeath(DamageSource source, CallbackInfo ci) {
        ServerPlayer self = (ServerPlayer)(Object)this;
        if (sharedfate$deathHandled) {
            // Do not run vanilla death drops against the current live shared pool
            // if a mod invokes die twice on this already-dead object.
            ci.cancel();
            return;
        }
        if (!SharedFate.isActive(self)) return;
        if (DownedPlayers.intercept(self, source)) {
            ci.cancel();
            return;
        }
        sharedfate$deathHandled = true;
        DeathReset.onDeath(self);
    }

    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void sharedfate$protectDowned(ServerLevel level, DamageSource source, float damage, CallbackInfoReturnable<Boolean> cir) {
        if (DownedPlayers.isDowned((ServerPlayer)(Object)this) && !source.is(DamageTypes.GENERIC_KILL) && !source.is(DamageTypes.FELL_OUT_OF_WORLD)) cir.setReturnValue(false);
    }

    // Beacon and dead-player merchant closures can call drop directly, instead
    // of returning the input through Inventory. Suppress only this one scoped
    // closure, never normal item drops or ordinary unshared death loot.
    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZLnet/minecraft/util/Prediction;)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("HEAD"), cancellable = true)
    private void sharedfate$discardTransientDrop(ItemStack stack, boolean random, Prediction prediction,
                                                 CallbackInfoReturnable<ItemEntity> cir) {
        if (DeathReset.discardingFor((ServerPlayer)(Object)this)) cir.setReturnValue(null);
    }
}