package io.github.blaublue1303.engravedrecords.block;

import com.mojang.serialization.MapCodec;
import io.github.blaublue1303.engravedrecords.ModContent;
import io.github.blaublue1303.engravedrecords.network.OpenThemeBoxPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Themen-Musikbox. Rechtsklick mit Platte oder ausgefuellter Karte: einlegen.
 * Rechtsklick mit leerer Hand: Menue mit der Karte, dort Bereiche einzeichnen.
 * Schleichen + Rechtsklick: Platte heraus.
 */
public class ThemeMusicBoxBlock extends MusicBoxBlock {
    public static final MapCodec<ThemeMusicBoxBlock> CODEC = simpleCodec(ThemeMusicBoxBlock::new);

    public ThemeMusicBoxBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThemeMusicBoxBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModContent.THEME_MUSIC_BOX_BE.get(),
                level.isClientSide ? MusicBoxBlockEntity::clientTick : MusicBoxBlockEntity::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(Items.FILLED_MAP) && level.getBlockEntity(pos) instanceof ThemeMusicBoxBlockEntity be
                && be.getMap().isEmpty()) {
            if (!level.isClientSide) {
                be.setMap(stack.consumeAndReturn(1, player));
                level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ThemeMusicBoxBlockEntity be)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown()) {
            if (!be.getRecord().isEmpty()) {
                give(player, be.eject());
            }
            return InteractionResult.CONSUME;
        }
        if (player instanceof ServerPlayer sp) {
            openScreen(sp, be);
        }
        return InteractionResult.CONSUME;
    }

    /** Schickt die Kartenpixel und Lage der Karte an den Spieler und oeffnet so das Menue. */
    public static void openScreen(ServerPlayer player, ThemeMusicBoxBlockEntity be) {
        int centerX = 0;
        int centerZ = 0;
        int scale = -1;
        byte[] colors = new byte[0];
        if (!be.getMap().isEmpty()) {
            MapItemSavedData data = MapItem.getSavedData(be.getMap(), player.level());
            if (data != null && data.dimension == player.level().dimension()) {
                centerX = data.centerX;
                centerZ = data.centerZ;
                scale = data.scale;
                colors = data.colors.clone();
            } else if (data != null) {
                player.displayClientMessage(Component.translatable("engravedrecords.theme_box.wrong_dimension"), true);
            }
        }
        PacketDistributor.sendToPlayer(player, new OpenThemeBoxPayload(be.getBlockPos(), centerX, centerZ, scale, colors,
                java.util.List.copyOf(be.getZones())));
    }

    static void give(Player player, ItemStack stack) {
        if (!stack.isEmpty() && !player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ThemeMusicBoxBlockEntity be) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), be.getMap());
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
