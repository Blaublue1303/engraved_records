package io.github.blaublue1303.engravedrecords.server;

import io.github.blaublue1303.engravedrecords.Config;
import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.audio.AudioSanitizer;
import io.github.blaublue1303.engravedrecords.audio.OggVorbisSanitizer;
import io.github.blaublue1303.engravedrecords.block.MicrophoneBlockEntity;
import io.github.blaublue1303.engravedrecords.block.RecordEngraverBlockEntity;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import io.github.blaublue1303.engravedrecords.network.UploadChunkPayload;
import io.github.blaublue1303.engravedrecords.network.UploadResponsePayload;
import io.github.blaublue1303.engravedrecords.network.UploadStartPayload;
import io.github.blaublue1303.engravedrecords.storage.TrackStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Nimmt hochgeladene Lieder entgegen.
 *
 * <p>Ablauf: Start-Paket (Graveur, Titel, Groesse) → Server prueft Abstand, leere Platte,
 * Groesse, Wartezeit → Client schickt Stuecke → Server prueft die komplette Datei in einem
 * eigenen Thread ({@link OggVorbisSanitizer}) → gepruefte Datei wird gespeichert und die Platte
 * im Graveur graviert.
 */
public final class UploadManager {
    private static final long TIMEOUT_MS = 30_000;
    private static final double MAX_DISTANCE_SQR = 8 * 8;

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final Map<UUID, Long> LAST_UPLOAD = new HashMap<>();
    private static final ExecutorService VALIDATOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "EngravedRecords-Validator");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    private static final class Session {
        final ResourceKey<Level> dimension;
        final BlockPos pos;
        final String title;
        final byte[] buffer;
        int received;
        int nextIndex;
        long lastActivity = System.currentTimeMillis();
        boolean validating;

        Session(ResourceKey<Level> dimension, BlockPos pos, String title, int size) {
            this.dimension = dimension;
            this.pos = pos;
            this.title = title;
            this.buffer = new byte[size];
        }
    }

    private UploadManager() {
    }

    // ------------------------------------------------------------------ Pakete

    public static void onStart(ServerPlayer player, UploadStartPayload msg) {
        UUID uuid = player.getUUID();
        if (SESSIONS.containsKey(uuid)) {
            fail(player, Component.translatable("engravedrecords.upload.error.busy"));
            return;
        }
        if (Config.UPLOAD_REQUIRES_OP.get() && !player.hasPermissions(2)) {
            fail(player, Component.translatable("engravedrecords.upload.error.no_permission"));
            return;
        }
        long cooldownMs = Config.UPLOAD_COOLDOWN_SECONDS.get() * 1000L;
        Long last = LAST_UPLOAD.get(uuid);
        if (last != null && System.currentTimeMillis() - last < cooldownMs) {
            long wait = (cooldownMs - (System.currentTimeMillis() - last) + 999) / 1000;
            fail(player, Component.translatable("engravedrecords.upload.error.cooldown", wait));
            return;
        }
        int maxBytes = Config.MAX_UPLOAD_KB.get() * 1024;
        if (msg.size() <= 0 || msg.size() > maxBytes) {
            fail(player, Component.translatable("engravedrecords.upload.error.too_big", maxBytes / 1024 / 1024.0));
            return;
        }
        long storageLimit = Config.MAX_STORAGE_MB.get() * 1024L * 1024L;
        if (TrackStorage.wouldExceed(msg.size(), storageLimit)) {
            fail(player, Component.translatable("engravedrecords.upload.error.storage_full"));
            return;
        }
        if (overPlayerLimit(player, msg.size())) {
            fail(player, Component.translatable("engravedrecords.upload.error.player_storage_full", Config.MAX_STORAGE_MB_PER_PLAYER.get()));
            return;
        }
        if (SESSIONS.size() >= Config.MAX_CONCURRENT_UPLOADS.get()) {
            fail(player, Component.translatable("engravedrecords.upload.error.server_busy"));
            return;
        }
        String title = TrackInfo.sanitizeTitle(msg.title());
        if (title.isEmpty()) {
            title = Component.translatable("engravedrecords.untitled").getString();
        }
        RecordEngraverBlockEntity engraver = engraverFor(player, player.level().dimension(), msg.pos());
        if (engraver == null || !engraver.hasBlankRecord()) {
            fail(player, Component.translatable("engravedrecords.upload.error.no_blank"));
            return;
        }
        if (engraver.isBusy()) {
            fail(player, Component.translatable("engravedrecords.upload.error.engraver_busy"));
            return;
        }
        engraver.setBusy(uuid);
        SESSIONS.put(uuid, new Session(player.level().dimension(), msg.pos().immutable(), title, msg.size()));
        PacketDistributor.sendToPlayer(player, UploadResponsePayload.accepted());
    }

    public static void onChunk(ServerPlayer player, UploadChunkPayload msg) {
        Session s = SESSIONS.get(player.getUUID());
        if (s == null || s.validating) {
            return;
        }
        byte[] data = msg.data();
        if (msg.index() != s.nextIndex || s.received + data.length > s.buffer.length) {
            cancel(player, true);
            return;
        }
        System.arraycopy(data, 0, s.buffer, s.received, data.length);
        s.received += data.length;
        s.nextIndex++;
        s.lastActivity = System.currentTimeMillis();
        if (s.received == s.buffer.length) {
            startValidation(player, s);
        }
    }

    private static void startValidation(ServerPlayer player, Session s) {
        s.validating = true;
        MinecraftServer server = player.server;
        UUID uuid = player.getUUID();
        int maxSeconds = Config.MAX_SECONDS.get();
        byte[] upload = s.buffer;
        PacketDistributor.sendToPlayer(player, UploadResponsePayload.validating());
        VALIDATOR.execute(() -> {
            OggVorbisSanitizer.Result result = null;
            Component error = null;
            try {
                result = AudioSanitizer.sanitize(upload, maxSeconds);
            } catch (OggVorbisSanitizer.InvalidAudioException e) {
                error = Component.translatable(e.translationKey(), e.args());
            } catch (Throwable t) {
                EngravedRecords.LOGGER.warn("Fehler beim Pruefen eines Uploads", t);
                error = Component.translatable("engravedrecords.upload.error.corrupt");
            }
            OggVorbisSanitizer.Result finalResult = result;
            Component finalError = error;
            server.execute(() -> finish(server, uuid, s, finalResult, finalError));
        });
    }

    private static void finish(MinecraftServer server, UUID uuid, Session s,
                               @Nullable OggVorbisSanitizer.Result result, @Nullable Component error) {
        if (SESSIONS.get(uuid) != s) {
            return; // abgebrochen (z. B. Spieler hat den Server verlassen)
        }
        SESSIONS.remove(uuid);
        ServerPlayer player = server.getPlayerList().getPlayer(uuid);
        ServerLevel level = server.getLevel(s.dimension);
        RecordEngraverBlockEntity engraver = null;
        if (level != null && level.isLoaded(s.pos) && level.getBlockEntity(s.pos) instanceof RecordEngraverBlockEntity be) {
            engraver = be;
            be.setBusy(null);
        }
        if (player == null) {
            return;
        }
        LAST_UPLOAD.put(uuid, System.currentTimeMillis());
        if (error != null || result == null) {
            fail(player, error != null ? error : Component.translatable("engravedrecords.upload.error.corrupt"));
            return;
        }
        if (engraver == null || !engraver.hasBlankRecord()) {
            fail(player, Component.translatable("engravedrecords.upload.error.no_blank"));
            return;
        }
        long storageLimit = Config.MAX_STORAGE_MB.get() * 1024L * 1024L;
        if (TrackStorage.wouldExceed(result.data().length, storageLimit)) {
            fail(player, Component.translatable("engravedrecords.upload.error.storage_full"));
            return;
        }
        String id;
        try {
            id = TrackStorage.store(result.data(), player.getUUID(), player.getGameProfile().getName(), s.title);
        } catch (IOException e) {
            EngravedRecords.LOGGER.error("Konnte Lied nicht speichern", e);
            fail(player, Component.translatable("engravedrecords.upload.error.save"));
            return;
        }
        TrackInfo track = new TrackInfo(id, s.title, player.getGameProfile().getName(), result.durationTicks());
        engraver.engrave(track);
        level.playSound(null, s.pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1.0F, 1.2F);
        EngravedRecords.LOGGER.info("{} hat \"{}\" graviert ({}, {} Bytes)", player.getGameProfile().getName(),
                s.title, id, result.data().length);
        PacketDistributor.sendToPlayer(player, UploadResponsePayload.done(
                Component.translatable("engravedrecords.upload.done", s.title, track.formattedDuration())));
    }

    /** Wuerde das Lied das Speicherlimit dieses Spielers ueberschreiten? Admins (Level 2) haben keins. */
    public static boolean overPlayerLimit(ServerPlayer player, long size) {
        long perPlayer = Config.MAX_STORAGE_MB_PER_PLAYER.get() * 1024L * 1024L;
        return perPlayer > 0 && !player.hasPermissions(2) && TrackStorage.usedBytesBy(player.getUUID()) + size > perPlayer;
    }

    private static void fail(ServerPlayer player, Component message) {
        PacketDistributor.sendToPlayer(player, UploadResponsePayload.failed(message));
    }

    @Nullable
    private static RecordEngraverBlockEntity engraverFor(ServerPlayer player, ResourceKey<Level> dim, BlockPos pos) {
        if (player.level().dimension() != dim || !player.level().isLoaded(pos)) {
            return null;
        }
        if (player.distanceToSqr(pos.getCenter()) > MAX_DISTANCE_SQR) {
            return null;
        }
        // Nur echte Graveure, nicht das Mikrofon (erbt nur die Plattenhalterung)
        return player.level().getBlockEntity(pos) instanceof RecordEngraverBlockEntity be
                && !(be instanceof MicrophoneBlockEntity) ? be : null;
    }

    /** Bricht die Sitzung eines Spielers ab (Abmelden, Protokollfehler, Zeitueberschreitung). */
    public static void cancel(ServerPlayer player, boolean notify) {
        Session s = SESSIONS.remove(player.getUUID());
        if (s == null) {
            return;
        }
        unlock(player.server, s);
        if (notify) {
            fail(player, Component.translatable("engravedrecords.upload.error.aborted"));
        }
    }

    private static void unlock(MinecraftServer server, Session s) {
        ServerLevel level = server.getLevel(s.dimension);
        if (level != null && level.isLoaded(s.pos) && level.getBlockEntity(s.pos) instanceof RecordEngraverBlockEntity be) {
            be.setBusy(null);
        }
    }

    public static void tick(MinecraftServer server) {
        if (SESSIONS.isEmpty() || server.getTickCount() % 20 != 0) {
            return;
        }
        long now = System.currentTimeMillis();
        SESSIONS.entrySet().removeIf(e -> {
            Session s = e.getValue();
            if (s.validating || now - s.lastActivity < TIMEOUT_MS) {
                return false;
            }
            unlock(server, s);
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p != null) {
                fail(p, Component.translatable("engravedrecords.upload.error.aborted"));
            }
            return true;
        });
    }

    public static void clear() {
        SESSIONS.clear();
        LAST_UPLOAD.clear();
    }
}
