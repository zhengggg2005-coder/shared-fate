package com.sharedfate.mixin;
import com.sharedfate.SharedInventoryAccess;
import net.minecraft.core.NonNullList;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Inventory.class)
public abstract class InventoryMixin implements SharedInventoryAccess {
    @Shadow @Final @Mutable private NonNullList<ItemStack> items;
    @Unique private boolean sharedfate$attached;
    @Override public boolean sharedfate$isAttached() { return sharedfate$attached; }
    @Override public void sharedfate$setBacking(NonNullList<ItemStack> slots, boolean attached) {
        items = slots;
        sharedfate$attached = attached;
    }
    // The single world SavedData is authoritative. Never serialize a duplicate shared backpack per player.
    @Inject(method="save", at=@At("HEAD"), cancellable=true)
    private void sharedfate$omitSharedBackpack(ValueOutput.TypedOutputList<ItemStackWithSlot> out, CallbackInfo ci) {
        if (sharedfate$attached) ci.cancel();
    }
}
