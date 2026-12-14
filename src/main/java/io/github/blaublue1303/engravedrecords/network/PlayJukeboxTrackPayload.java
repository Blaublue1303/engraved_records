package io.github.blaublue1303.engravedrecords.network;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server → Client: im normalen Plattenspieler an {@code pos} laeuft jetzt dieses Lied. */
public record PlayJukeboxTrackPayload(BlockPos pos, TrackInfo track) implements CustomPacketPayload {
    public static final Type<PlayJukeboxTrackPayload> TYPE = new Type<>(EngravedRecords.id("play_jukebox"));
    public static final StreamCodec<FriendlyByteBuf, PlayJukeboxTrackPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, PlayJukeboxTrackPayload::pos,
            TrackInfo.STREAM_CODEC, PlayJukeboxTrackPayload::track,
            PlayJukeboxTrackPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
