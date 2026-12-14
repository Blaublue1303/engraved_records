package io.github.blaublue1303.engravedrecords.network;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → Server: Upload an einem Graveur starten. */
public record UploadStartPayload(BlockPos pos, String title, int size) implements CustomPacketPayload {
    public static final Type<UploadStartPayload> TYPE = new Type<>(EngravedRecords.id("upload_start"));
    public static final StreamCodec<FriendlyByteBuf, UploadStartPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, UploadStartPayload::pos,
            ByteBufCodecs.stringUtf8(256), UploadStartPayload::title,
            ByteBufCodecs.VAR_INT, UploadStartPayload::size,
            UploadStartPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
