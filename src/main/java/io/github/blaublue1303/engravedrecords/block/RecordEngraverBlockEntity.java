package io.github.blaublue1303.engravedrecords.block;

import io.github.blaublue1303.engravedrecords.ModContent;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Haelt die Platte, die gerade im Graveur liegt. */
public class RecordEngraverBlockEntity extends SyncedBlockEntity {
    private ItemStack record = ItemStack.EMPTY;
    /** Wer gerade hochlaedt (nur Server, wird nicht gespeichert). */
    @Nullable
    private UUID busyBy;

    public RecordEngraverBlockEntity(BlockPos pos, BlockState state) {
        this(ModContent.RECORD_ENGRAVER_BE.get(), pos, state);
    }

    protected RecordEngraverBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public ItemStack getRecord() {
        return record;
    }

    public boolean isEmpty() {
        return record.isEmpty();
    }

    public boolean hasBlankRecord() {
        return record.is(ModContent.BLANK_RECORD.get());
    }

    public boolean isBusy() {
        return busyBy != null;
    }

    @Nullable
    public UUID getBusyBy() {
        return busyBy;
    }

    public void setBusy(@Nullable UUID player) {
        this.busyBy = player;
    }

    public void setRecord(ItemStack stack) {
        this.record = stack;
        updateBlockState();
        sync();
    }

    /** Nimmt die Platte heraus (nicht moeglich, waehrend jemand hochlaedt). */
    public ItemStack takeRecord() {
        if (isBusy()) {
            return ItemStack.EMPTY;
        }
        ItemStack out = record;
        setRecord(ItemStack.EMPTY);
        return out;
    }

    public void engrave(TrackInfo track) {
        ItemStack stack = new ItemStack(ModContent.ENGRAVED_RECORD.get());
        stack.set(ModContent.TRACK.get(), track);
        setRecord(stack);
    }

    private void updateBlockState() {
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            if (state.hasProperty(RecordEngraverBlock.HAS_RECORD)
                    && state.getValue(RecordEngraverBlock.HAS_RECORD) == record.isEmpty()) {
                level.setBlock(worldPosition, state.setValue(RecordEngraverBlock.HAS_RECORD, !record.isEmpty()), 3);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!record.isEmpty()) {
            tag.put("Record", record.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        record = tag.contains("Record") ? ItemStack.parse(registries, tag.getCompound("Record")).orElse(ItemStack.EMPTY)
                : ItemStack.EMPTY;
    }
}
