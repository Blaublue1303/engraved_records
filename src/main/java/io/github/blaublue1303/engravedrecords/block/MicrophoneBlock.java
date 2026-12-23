package io.github.blaublue1303.engravedrecords.block;

import com.mojang.serialization.MapCodec;
import io.github.blaublue1303.engravedrecords.server.RecordingManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Mikrofon: leere Platte reinlegen, mit leerer Hand rechtsklicken, per Voice-Chat sprechen oder
 * singen, nochmal rechtsklicken → die Aufnahme wird auf die Platte graviert.
 * Braucht Simple Voice Chat. Schleichen + Rechtsklick nimmt die Platte heraus.
 */
public class MicrophoneBlock extends RecordEngraverBlock {
    public static final MapCodec<MicrophoneBlock> CODEC = simpleCodec(MicrophoneBlock::new);
    public static final BooleanProperty RECORDING = BooleanProperty.create("recording");

    public MicrophoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HAS_RECORD, false)
                .setValue(RECORDING, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(RECORDING);
    }

    @Override
    protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level,
                                                                BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext ctx) {
        return net.minecraft.world.phys.shapes.Shapes.block();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MicrophoneBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof MicrophoneBlockEntity be) || be.isEmpty()) {
            player.displayClientMessage(Component.translatable("engravedrecords.mic.insert_blank"), true);
            return InteractionResult.CONSUME;
        }
        if (be.hasBlankRecord() && !player.isShiftKeyDown()) {
            if (player instanceof ServerPlayer sp) {
                RecordingManager.toggle(sp, be);
            }
            return InteractionResult.CONSUME;
        }
        if (be.isBusy()) {
            player.displayClientMessage(Component.translatable("engravedrecords.upload.error.engraver_busy"), true);
        } else {
            ItemStack out = be.takeRecord();
            if (!player.getInventory().add(out)) {
                player.drop(out, false);
            }
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof MicrophoneBlockEntity be ? be.getComparatorOutput() : 0;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof MicrophoneBlockEntity be && be.isBusy()) {
            // Aufnahme abbrechen, bevor die Platte herausfaellt
            RecordingManager.abort(be.getBusyBy());
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
