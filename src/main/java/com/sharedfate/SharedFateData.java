package com.sharedfate;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
public final class SharedFateData extends SavedData {
    public static final int SIZE = 36;
    static record DownedMarker(String id, boolean glow, boolean noGravity) {
        static final Codec<DownedMarker> CODEC = RecordCodecBuilder.create(c -> c.group(
            Codec.STRING.fieldOf("id").forGetter(DownedMarker::id),
            Codec.BOOL.optionalFieldOf("glow", false).forGetter(DownedMarker::glow),
            Codec.BOOL.optionalFieldOf("no_gravity", false).forGetter(DownedMarker::noGravity)
        ).apply(c, DownedMarker::new));
    }
    private final Map<String, DownedMarker> pendingDowned = new LinkedHashMap<>();
    public static final Codec<SharedFateData> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.BOOL.optionalFieldOf("enabled", false).forGetter(d -> d.enabled),
        ItemStackWithSlot.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(SharedFateData::packed),
        DownedMarker.CODEC.listOf().optionalFieldOf("pending_downed", List.of()).forGetter(d -> List.copyOf(d.pendingDowned.values()))
    ).apply(i, SharedFateData::new));
    public static final SavedDataType<SharedFateData> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath("shared_fate", "backpack"), SharedFateData::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    boolean enabled;
    final NonNullList<ItemStack> slots = empty();
    private final NonNullList<ItemStack> last = empty();
    SharedFateData() {}
    private SharedFateData(boolean enabled, List<ItemStackWithSlot> entries, List<DownedMarker> markers) {
        for (DownedMarker marker : markers) pendingDowned.put(marker.id(), marker);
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
    void markDowned(UUID id, boolean glow, boolean noGravity) {
        pendingDowned.put(id.toString(), new DownedMarker(id.toString(), glow, noGravity));
        setDirty();
    }
    DownedMarker pending(UUID id) { return pendingDowned.get(id.toString()); }
    void clearDowned(UUID id) {
        if (pendingDowned.remove(id.toString()) != null) setDirty();
    }
    void clearAllDowned() {
        if (!pendingDowned.isEmpty()) { pendingDowned.clear(); setDirty(); }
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
