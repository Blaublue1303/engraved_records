package io.github.blaublue1303.engravedrecords.network;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server → Client: Menue der Themen-Musikbox oeffnen. Enthaelt die Kartenpixel (128 x 128) und wo die
 * Karte in der Welt liegt. {@code scale == -1}: keine Karte eingelegt.
 */
public record OpenThemeBoxPayload(BlockPos pos, int centerX, int centerZ, int scale, byte[] colors,
                                  java.util.List<io.github.blaublue1303.engravedrecords.block.SoundZone> zones)
        implements CustomPacketPayload {
    public static final Type<OpenThemeBoxPayload> TYPE = new Type<>(EngravedRecords.id("open_theme_box"));
    public static final StreamCodec<FriendlyByteBuf, OpenThemeBoxPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, OpenThemeBoxPayload::pos,
            ByteBufCodecs.VAR_INT, OpenThemeBoxPayload::centerX,
            ByteBufCodecs.VAR_INT, OpenThemeBoxPayload::centerZ,
            ByteBufCodecs.VAR_INT, OpenThemeBoxPayload::scale,
            ByteBufCodecs.byteArray(128 * 128), OpenThemeBoxPayload::colors,
            io.github.blaublue1303.engravedrecords.block.SoundZone.LIST_STREAM_CODEC, OpenThemeBoxPayload::zones,
            OpenThemeBoxPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
