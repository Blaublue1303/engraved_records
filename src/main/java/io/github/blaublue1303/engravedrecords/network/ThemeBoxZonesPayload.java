package io.github.blaublue1303.engravedrecords.network;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.block.SoundZone;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** Client → Server: neue Liste der Bereiche einer Themen-Musikbox. */
public record ThemeBoxZonesPayload(BlockPos pos, List<SoundZone> zones) implements CustomPacketPayload {
    public static final Type<ThemeBoxZonesPayload> TYPE = new Type<>(EngravedRecords.id("theme_box_zones"));
    public static final StreamCodec<FriendlyByteBuf, ThemeBoxZonesPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ThemeBoxZonesPayload::pos,
            SoundZone.LIST_STREAM_CODEC, ThemeBoxZonesPayload::zones,
            ThemeBoxZonesPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
