package io.github.blaublue1303.engravedrecords.network;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → Server: Knopf im Menue der Themen-Musikbox. */
public record ThemeBoxActionPayload(BlockPos pos, int action) implements CustomPacketPayload {
    public static final int CYCLE_MODE = 0;
    public static final int EJECT_RECORD = 1;
    public static final int EJECT_MAP = 2;

    public static final Type<ThemeBoxActionPayload> TYPE = new Type<>(EngravedRecords.id("theme_box_action"));
    public static final StreamCodec<FriendlyByteBuf, ThemeBoxActionPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ThemeBoxActionPayload::pos,
            ByteBufCodecs.VAR_INT, ThemeBoxActionPayload::action,
            ThemeBoxActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
