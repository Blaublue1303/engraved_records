package io.github.blaublue1303.engravedrecords.block;

import io.github.blaublue1303.engravedrecords.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Mikrofon: haelt eine Platte wie der Graveur; "busy" bedeutet hier "nimmt gerade auf". */
public class MicrophoneBlockEntity extends RecordEngraverBlockEntity {
    public MicrophoneBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.MICROPHONE_BE.get(), pos, state);
    }

    public void setRecording(boolean recording) {
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            if (state.hasProperty(MicrophoneBlock.RECORDING) && state.getValue(MicrophoneBlock.RECORDING) != recording) {
                level.setBlock(worldPosition, state.setValue(MicrophoneBlock.RECORDING, recording), 3);
            }
        }
    }

    /** Teller dreht sich, solange aufgenommen wird. */
    @Override
    protected boolean isRunning() {
        BlockState state = getBlockState();
        return state.hasProperty(MicrophoneBlock.RECORDING) && state.getValue(MicrophoneBlock.RECORDING);
    }
}
