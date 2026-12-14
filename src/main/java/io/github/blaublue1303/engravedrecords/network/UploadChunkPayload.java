package io.github.blaublue1303.engravedrecords.network;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → Server: ein Stueck der hochgeladenen Datei (max. 30 000 Bytes). */
public record UploadChunkPayload(int index, byte[] data) implements CustomPacketPayload {
    public static final int MAX_CHUNK = 30_000;
    public static final Type<UploadChunkPayload> TYPE = new Type<>(EngravedRecords.id("upload_chunk"));
    public static final StreamCodec<FriendlyByteBuf, UploadChunkPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, UploadChunkPayload::index,
            ByteBufCodecs.byteArray(MAX_CHUNK), UploadChunkPayload::data,
            UploadChunkPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
