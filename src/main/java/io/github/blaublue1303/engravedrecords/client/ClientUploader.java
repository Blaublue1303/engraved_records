package io.github.blaublue1303.engravedrecords.client;

import io.github.blaublue1303.engravedrecords.audio.AudioSanitizer;
import io.github.blaublue1303.engravedrecords.network.UploadChunkPayload;
import io.github.blaublue1303.engravedrecords.network.UploadResponsePayload;
import io.github.blaublue1303.engravedrecords.network.UploadStartPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Schickt eine ausgewaehlte Datei stueckweise an den Server und merkt sich den Stand fuer den Bildschirm. */
public final class ClientUploader {
    /** Harte Grenze auf dem Client, damit nicht riesige Dateien eingelesen werden. Der Server hat sein eigenes Limit. */
    public static final long CLIENT_MAX_BYTES = 64L * 1024 * 1024;
    private static final int CHUNKS_PER_TICK = 6;

    public enum State { IDLE, WAITING, SENDING, VALIDATING, DONE, FAILED }

    private static State state = State.IDLE;
    private static byte[] data;
    private static int nextChunk;
    private static int totalChunks;
    private static Component message = Component.empty();

    private ClientUploader() {
    }

    public static State state() {
        return state;
    }

    /** Anteil der schon verschickten Stuecke (0..1). */
    public static float progress() {
        return totalChunks == 0 ? 0F : (float) nextChunk / totalChunks;
    }

    public static boolean isBusy() {
        return state == State.WAITING || state == State.SENDING || state == State.VALIDATING;
    }

    public static Component statusLine() {
        return switch (state) {
            case IDLE -> Component.empty();
            case WAITING -> Component.translatable("engravedrecords.screen.status.waiting");
            case SENDING -> Component.translatable("engravedrecords.screen.status.sending",
                    totalChunks == 0 ? 0 : nextChunk * 100 / totalChunks);
            case VALIDATING -> Component.translatable("engravedrecords.screen.status.validating");
            case DONE -> message.copy().withStyle(ChatFormatting.GREEN);
            case FAILED -> message.copy().withStyle(ChatFormatting.RED);
        };
    }

    public static void start(BlockPos pos, Path file, String title) {
        if (isBusy()) {
            return;
        }
        try {
            long size = Files.size(file);
            if (size <= 0 || size > CLIENT_MAX_BYTES) {
                fail(Component.translatable("engravedrecords.upload.error.too_big", CLIENT_MAX_BYTES / 1024 / 1024));
                return;
            }
            byte[] bytes = Files.readAllBytes(file);
            if (!AudioSanitizer.looksSupported(bytes)) {
                fail(Component.translatable("engravedrecords.upload.error.not_audio"));
                return;
            }
            data = bytes;
        } catch (IOException e) {
            fail(Component.translatable("engravedrecords.upload.error.read"));
            return;
        }
        nextChunk = 0;
        totalChunks = (data.length + UploadChunkPayload.MAX_CHUNK - 1) / UploadChunkPayload.MAX_CHUNK;
        state = State.WAITING;
        PacketDistributor.sendToServer(new UploadStartPayload(pos, title, data.length));
    }

    public static void onResponse(UploadResponsePayload msg) {
        switch (msg.status()) {
            case UploadResponsePayload.ACCEPTED -> {
                if (state == State.WAITING) {
                    state = State.SENDING;
                }
            }
            case UploadResponsePayload.VALIDATING -> state = State.VALIDATING;
            case UploadResponsePayload.DONE -> {
                state = State.DONE;
                message = msg.message();
                data = null;
                chat(message.copy().withStyle(ChatFormatting.GREEN));
            }
            default -> {
                fail(msg.message());
                chat(message.copy().withStyle(ChatFormatting.RED));
            }
        }
    }

    public static void tick() {
        if (state != State.SENDING || data == null) {
            return;
        }
        for (int i = 0; i < CHUNKS_PER_TICK && nextChunk < totalChunks; i++) {
            int from = nextChunk * UploadChunkPayload.MAX_CHUNK;
            int to = Math.min(data.length, from + UploadChunkPayload.MAX_CHUNK);
            PacketDistributor.sendToServer(new UploadChunkPayload(nextChunk, Arrays.copyOfRange(data, from, to)));
            nextChunk++;
        }
        if (nextChunk >= totalChunks) {
            data = null;
            state = State.VALIDATING;
        }
    }

    private static void fail(Component msg) {
        state = State.FAILED;
        message = msg;
        data = null;
    }

    private static void chat(Component msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && !(mc.screen instanceof EngraverScreen)) {
            mc.player.displayClientMessage(msg, false);
        }
    }

    /** Nach dem Lesen des Ergebnisses wieder auf Anfang. */
    public static void acknowledge() {
        if (state == State.DONE || state == State.FAILED) {
            state = State.IDLE;
        }
    }

    public static void reset() {
        state = State.IDLE;
        data = null;
    }
}
