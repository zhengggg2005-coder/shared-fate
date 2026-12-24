package com.sharedfate;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
public final class SharedFateData extends SavedData {
    public static final int SIZE = 36;
    public static final Codec<SharedFateData> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.BOOL.optionalFieldOf("enabled", false).forGetter(d -> d.enabled),
        ItemStackWithSlot.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(SharedFateData::packed)
    ).apply(i, SharedFateData::new));
    public static final SavedDataType<SharedFateData> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath("shared_fate", "backpack"), SharedFateData::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    boolean enabled;
    final NonNullList<ItemStack> slots = empty();
    private final NonNullList<ItemStack> last = empty();
    SharedFateData() {}
    private SharedFateData(boolean enabled, List<ItemStackWithSlot> entries) {
        this.enabled = enabled;
        for (ItemStackWithSlot entry : entries) {
            if (entry.isValidInContainer(SIZE)) {
                slots.set(entry.slot(), entry.stack());
                last.set(entry.slot(), entry.stack().copy());
            }
        }
    }
    static NonNullList<ItemStack> empty() { return NonNullList.withSize(SIZE, ItemStack.EMPTY); }
    private List<ItemStackWithSlot> packed() {
        List<ItemStackWithSlot> out = new ArrayList<>();
        for (int i = 0; i < SIZE; i++) if (!slots.get(i).isEmpty()) out.add(new ItemStackWithSlot(i, slots.get(i)));
        return out;
    }
    boolean emptyBackpack() { return slots.stream().allMatch(ItemStack::isEmpty); }
    void observe() {
        // In-place count/durability mutations need dirty tracking as well as slot replacements.
        boolean changed = false;
        for (int i = 0; i < SIZE; i++) {
            ItemStack stack = slots.get(i);
            if (!ItemStack.matches(stack, last.get(i))) {
                last.set(i, stack.copy());
                changed = true;
            }
        }
        if (changed) setDirty();
    }
}
