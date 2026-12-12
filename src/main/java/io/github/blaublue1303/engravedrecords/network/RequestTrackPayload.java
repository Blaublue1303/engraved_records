package io.github.blaublue1303.engravedrecords.network;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → Server: bitte dieses Lied schicken. */
public record RequestTrackPayload(String trackId) implements CustomPacketPayload {
    public static final Type<RequestTrackPayload> TYPE = new Type<>(EngravedRecords.id("request_track"));
    public static final StreamCodec<FriendlyByteBuf, RequestTrackPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), RequestTrackPayload::trackId,
            RequestTrackPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
