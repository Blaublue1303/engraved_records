package io.github.blaublue1303.engravedrecords.block;

import io.github.blaublue1303.engravedrecords.ModContent;
import io.github.blaublue1303.engravedrecords.client.ClientHooks;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Musikbox: spielt eine gravierte Platte per Redstone oder dauerhaft in Schleife.
 *
 * <p>Der Server merkt sich nur, ob gespielt wird und ab welcher Spielzeit ({@link #startTime}).
 * Jeder Client berechnet daraus selbst, an welcher Stelle das Lied gerade ist. So hoeren auch
 * Spieler, die spaeter dazukommen, dieselbe Stelle.
 */
public class MusicBoxBlockEntity extends SyncedBlockEntity {
    private ItemStack record = ItemStack.EMPTY;
    private MusicBoxMode mode = MusicBoxMode.REDSTONE_ONCE;
    private boolean powered;
    private boolean playing;
    private long startTime;

    public MusicBoxBlockEntity(BlockPos pos, BlockState state) {
        this(ModContent.MUSIC_BOX_BE.get(), pos, state);
    }

    protected MusicBoxBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    // ------------------------------------------------------------------ Zustand
    public ItemStack getRecord() {
        return record;
    }

    @Nullable
    public TrackInfo getTrack() {
        return TrackInfo.of(record);
    }

    public MusicBoxMode getMode() {
        return mode;
    }

    public boolean isPlaying() {
        return playing;
    }

    public long getStartTime() {
        return startTime;
    }

    public int getComparatorOutput() {
        return playing ? 15 : record.isEmpty() ? 0 : 1;
    }

    // ------------------------------------------------------------------ Aktionen (Server)
    public void insert(ItemStack stack) {
        this.record = stack;
        if (mode == MusicBoxMode.ALWAYS || (mode.usesRedstone() && powered)) {
            start();
        }
        changed();
    }

    public ItemStack eject() {
        ItemStack out = record;
        record = ItemStack.EMPTY;
        playing = false;
        changed();
        return out;
    }

    public MusicBoxMode cycleMode() {
        mode = mode.next();
        if (mode == MusicBoxMode.ALWAYS) {
            if (!playing) {
                start();
            }
        } else if (!powered) {
            playing = false;
        }
        changed();
        return mode;
    }

    public void onRedstone(boolean nowPowered) {
        if (nowPowered == powered) {
            return;
        }
        powered = nowPowered;
        if (mode.usesRedstone()) {
            if (powered) {
                start();
            } else {
                playing = false;
            }
            changed();
        } else {
            setChanged();
        }
    }

    private void start() {
        if (getTrack() != null && level != null) {
            playing = true;
            startTime = level.getGameTime();
        }
    }

    protected void changed() {
        if (level != null && !level.isClientSide) {
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            BlockState state = getBlockState();
            if (state.getValue(MusicBoxBlock.HAS_RECORD) == record.isEmpty()) {
                level.setBlock(worldPosition, state.setValue(MusicBoxBlock.HAS_RECORD, !record.isEmpty()), 3);
            }
        }
        sync();
    }

    // ------------------------------------------------------------------ Ticks
    public static void serverTick(Level level, BlockPos pos, BlockState state, MusicBoxBlockEntity be) {
        if (!be.playing || be.mode.loops()) {
            return;
        }
        TrackInfo track = be.getTrack();
        if (track == null || level.getGameTime() - be.startTime >= track.durationTicks() + 10) {
            be.playing = false;
            be.changed();
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, MusicBoxBlockEntity be) {
        ClientHooks.tickMusicBox(be);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && level.isClientSide) {
            ClientHooks.musicBoxRemoved(this);
        }
    }

    // ------------------------------------------------------------------ Speichern
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!record.isEmpty()) {
            tag.put("Record", record.save(registries));
        }
        tag.putString("Mode", mode.getSerializedName());
        tag.putBoolean("Powered", powered);
        tag.putBoolean("Playing", playing);
        tag.putLong("StartTime", startTime);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        record = tag.contains("Record") ? ItemStack.parse(registries, tag.getCompound("Record")).orElse(ItemStack.EMPTY)
                : ItemStack.EMPTY;
        mode = MusicBoxMode.byName(tag.getString("Mode"));
        powered = tag.getBoolean("Powered");
        playing = tag.getBoolean("Playing");
        startTime = tag.getLong("StartTime");
    }
}
