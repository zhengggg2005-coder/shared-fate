package com.sharedfate;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
public interface SharedInventoryAccess {
    boolean sharedfate$isAttached();
    void sharedfate$setBacking(NonNullList<ItemStack> slots, boolean attached);
}
