package com.sharedfate.mixin;

import com.sharedfate.DeathReset;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Inventory.class)
public abstract class InventoryReturnMixin {
    // Both vanilla return overloads funnel through this signature.
    @Inject(method = "placeItemBackInInventory(Lnet/minecraft/world/item/ItemStack;ZLnet/minecraft/util/Prediction;)V",
            at = @At("HEAD"), cancellable = true)
    private void sharedfate$discardTransientReturn(ItemStack stack, boolean sendPacket, Prediction prediction,
                                                   CallbackInfo ci) {
        Inventory inventory = (Inventory)(Object)this;
        if (inventory.player instanceof ServerPlayer player && DeathReset.discardingFor(player)) ci.cancel();
    }
}