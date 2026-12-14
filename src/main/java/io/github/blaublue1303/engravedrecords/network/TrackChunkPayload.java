package io.github.blaublue1303.engravedrecords.network;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server → Client: ein Stueck eines Liedes. {@code total == 0} heisst: Lied gibt es nicht. */
public record TrackChunkPayload(String trackId, int index, int total, byte[] data) implements CustomPacketPayload {
    public static final Type<TrackChunkPayload> TYPE = new Type<>(EngravedRecords.id("track_chunk"));
    public static final StreamCodec<FriendlyByteBuf, TrackChunkPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), TrackChunkPayload::trackId,
            ByteBufCodecs.VAR_INT, TrackChunkPayload::index,
            ByteBufCodecs.VAR_INT, TrackChunkPayload::total,
            ByteBufCodecs.byteArray(32_768), TrackChunkPayload::data,
            TrackChunkPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
