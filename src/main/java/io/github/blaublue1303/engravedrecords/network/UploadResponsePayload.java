package io.github.blaublue1303.engravedrecords.network;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server → Client: Stand des Uploads. */
public record UploadResponsePayload(int status, Component message) implements CustomPacketPayload {
    public static final int ACCEPTED = 0;
    public static final int VALIDATING = 1;
    public static final int DONE = 2;
    public static final int FAILED = 3;

    public static final Type<UploadResponsePayload> TYPE = new Type<>(EngravedRecords.id("upload_response"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UploadResponsePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, UploadResponsePayload::status,
            ComponentSerialization.TRUSTED_STREAM_CODEC, UploadResponsePayload::message,
            UploadResponsePayload::new);

    public static UploadResponsePayload accepted() {
        return new UploadResponsePayload(ACCEPTED, Component.empty());
    }

    public static UploadResponsePayload validating() {
        return new UploadResponsePayload(VALIDATING, Component.empty());
    }

    public static UploadResponsePayload done(Component message) {
        return new UploadResponsePayload(DONE, message);
    }

    public static UploadResponsePayload failed(Component message) {
        return new UploadResponsePayload(FAILED, message);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
