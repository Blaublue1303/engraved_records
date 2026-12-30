package io.github.blaublue1303.engravedrecords.block;

import io.github.blaublue1303.engravedrecords.ModContent;
import io.github.blaublue1303.engravedrecords.client.ClientHooks;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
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
    /** Lied im Modus "Redstone, einmal" zu Ende gespielt: ab dann darf ein Trichter die Platte holen. */
    private boolean finished;
    private int volume = MusicBoxVolume.DEFAULT;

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

    /** Lautstaerke in Prozent (10 bis 100). */
    public int getVolume() {
        return volume;
    }

    /** Eine Stufe lauter bzw. (nach 100) wieder bei 10 anfangen. Gibt den neuen Wert zurueck. */
    public int cycleVolume() {
        volume = MusicBoxVolume.next(volume);
        changed();
        return volume;
    }

    public boolean isFinished() {
        return finished && !playing;
    }

    public int getComparatorOutput() {
        return playing ? 15 : record.isEmpty() ? 0 : 1;
    }

    // ------------------------------------------------------------------ Aktionen (Server)
    public void insert(ItemStack stack) {
        this.record = stack;
        finished = false;
        if (mode == MusicBoxMode.ALWAYS || (mode.usesRedstone() && powered)) {
            start();
        }
        changed();
    }

    public ItemStack eject() {
        ItemStack out = record;
        record = ItemStack.EMPTY;
        playing = false;
        finished = false;
        changed();
        return out;
    }

    public void setVolume(int percent) {
        volume = MusicBoxVolume.clamp(percent);
        changed();
    }

    public MusicBoxMode cycleMode() {
        setMode(mode.next());
        return mode;
    }

    public void setMode(MusicBoxMode next) {
        if (next == mode) {
            return;
        }
        mode = next;
        finished = false;
        if (mode == MusicBoxMode.ALWAYS) {
            if (!playing) {
                start();
            }
        } else if (!powered) {
            playing = false;
        }
        changed();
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
        finished = false;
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
            be.finished = track != null;
            be.changed();
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, MusicBoxBlockEntity be) {
        be.animate(level, pos, state);
        ClientHooks.tickMusicBox(be);
    }

    // ------------------------------------------------------------------ Animation (nur Client)
    /** Tonarm in Ruhestellung (Grad); beim Abspielen wandert er von {@link #ARM_START} nach {@link #ARM_END}. */
    public static final float ARM_REST = -6F, ARM_START = 15F, ARM_END = 23F;
    /** Drehwinkel des Plattentellers in Grad (waechst immer weiter, wird bei 360 zurueckgesetzt). */
    public float spin, prevSpin;
    private float spinSpeed;
    public float arm = ARM_REST, prevArm = ARM_REST;

    private void animate(Level level, BlockPos pos, BlockState state) {
        prevSpin = spin;
        prevArm = arm;
        // etwa 33 Umdrehungen pro Minute; beim Starten/Stoppen sanft anlaufen und auslaufen
        spinSpeed += ((playing ? 10F : 0F) - spinSpeed) * 0.07F;
        if (!playing && spinSpeed < 0.02F) {
            spinSpeed = 0F;
        }
        spin += spinSpeed;
        if (spin >= 360F) {
            spin -= 360F;
            prevSpin -= 360F;
        }
        float target = ARM_REST;
        if (playing) {
            TrackInfo track = getTrack();
            float progress = track == null || track.durationTicks() <= 0 ? 0F
                    : (float) ((level.getGameTime() - startTime) % Math.max(1, track.durationTicks())) / track.durationTicks();
            target = Mth.lerp(Mth.clamp(progress, 0F, 1F), ARM_START, ARM_END);
        }
        arm += (target - arm) * 0.12F;
        if (playing && level.random.nextInt(12) == 0) {
            Vec3 local = noteOrigin();
            Vec3 p = rotateLocal(local, state);
            level.addParticle(ParticleTypes.NOTE, pos.getX() + p.x, pos.getY() + p.y, pos.getZ() + p.z,
                    level.random.nextInt(25) / 24.0, 0.0, 0.0);
        }
    }

    /** Wo die Noten aufsteigen (Pixel im Modell, Blickrichtung Norden): an der Trichteroeffnung. */
    protected Vec3 noteOrigin() {
        return new Vec3(4 + (Math.random() - 0.5) * 4, 22, 8 + (Math.random() - 0.5) * 3);
    }

    /** Rechnet Modell-Pixel (Front nach Norden) in Blockkoordinaten um, passend zur Blickrichtung des Blocks. */
    protected static Vec3 rotateLocal(Vec3 px, BlockState state) {
        double dx = px.x / 16 - 0.5, dz = px.z / 16 - 0.5;
        net.minecraft.core.Direction facing = state.hasProperty(MusicBoxBlock.FACING)
                ? state.getValue(MusicBoxBlock.FACING) : net.minecraft.core.Direction.NORTH;
        double rx, rz;
        switch (facing) {
            case EAST -> { rx = -dz; rz = dx; }
            case SOUTH -> { rx = -dx; rz = -dz; }
            case WEST -> { rx = dz; rz = -dx; }
            default -> { rx = dx; rz = dz; }
        }
        return new Vec3(rx + 0.5, px.y / 16, rz + 0.5);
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
        tag.putBoolean("Finished", finished);
        tag.putInt("Volume", volume);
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
        finished = tag.getBoolean("Finished");
        volume = tag.contains("Volume") ? MusicBoxVolume.clamp(tag.getInt("Volume")) : MusicBoxVolume.DEFAULT;
    }
}
