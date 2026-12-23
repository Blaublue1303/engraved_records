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

    /** Komparator: 0 leer, 1 leere Platte, 15 gravierte Platte. */
    public int getComparatorOutput() {
        return record.isEmpty() ? 0 : hasBlankRecord() ? 1 : 15;
    }

    public boolean isBusy() {
        return busyBy != null;
    }

    @Nullable
    public UUID getBusyBy() {
        return busyBy;
    }

    public void setBusy(@Nullable UUID player) {
        boolean changed = (this.busyBy == null) != (player == null);
        this.busyBy = player;
        if (changed) {
            sync();   // damit der Client den Schneidkopf animieren kann
        }
    }

    // ------------------------------------------------------------------ Animation (nur Client)
    /** Schneidkopf in Ruhestellung (x in Pixeln); beim Gravieren faehrt er von aussen nach innen ueber die Platte. */
    public static final float CARRIAGE_REST = 13.5F, CARRIAGE_OUTER = 11.2F, CARRIAGE_INNER = 8.2F;
    /** Vom Server mitgeschickt: wird gerade graviert? */
    private boolean clientBusy;
    public float spin, prevSpin;
    private float spinSpeed;
    public float carriage = CARRIAGE_REST, prevCarriage = CARRIAGE_REST;

    /** Laeuft die Maschine gerade (Graveur: es wird hochgeladen; Mikrofon: es wird aufgenommen)? */
    protected boolean isRunning() {
        return clientBusy;
    }

    public void clientTick() {
        if (level == null) {
            return;
        }
        prevSpin = spin;
        prevCarriage = carriage;
        boolean running = isRunning();
        spinSpeed += ((running ? 14F : 0F) - spinSpeed) * 0.07F;
        if (!running && spinSpeed < 0.02F) {
            spinSpeed = 0F;
        }
        spin += spinSpeed;
        if (spin >= 360F) {
            spin -= 360F;
            prevSpin -= 360F;
        }
        float target = CARRIAGE_REST;
        if (running) {
            float t = (level.getGameTime() % 100) / 100F;
            target = CARRIAGE_OUTER + (CARRIAGE_INNER - CARRIAGE_OUTER) * t;
        }
        carriage += (target - carriage) * (running ? 0.4F : 0.12F);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putBoolean("Busy", busyBy != null);
        return tag;
    }

    public void setRecord(ItemStack stack) {
        this.record = stack;
        updateBlockState();
        if (level != null && !level.isClientSide) {
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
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
        clientBusy = tag.getBoolean("Busy");
    }
}
