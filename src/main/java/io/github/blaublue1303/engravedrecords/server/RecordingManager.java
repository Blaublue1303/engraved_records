package io.github.blaublue1303.engravedrecords.server;

import io.github.blaublue1303.engravedrecords.Config;
import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.audio.AudioSanitizer;
import io.github.blaublue1303.engravedrecords.audio.OggVorbisSanitizer;
import io.github.blaublue1303.engravedrecords.audio.WavSanitizer;
import io.github.blaublue1303.engravedrecords.block.MicrophoneBlockEntity;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import io.github.blaublue1303.engravedrecords.storage.TrackStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Mikrofon-Aufnahmen ueber Simple Voice Chat.
 *
 * <p>Ablauf: Spieler legt eine leere Platte ins Mikrofon und klickt mit leerer Hand → Aufnahme laeuft.
 * Alles, was er per Voice-Chat sagt, kommt ueber {@link #onVoice} hier an (48 kHz Mono). Erneuter
 * Klick (oder Zeitlimit, zu weit weg, Abmelden) beendet die Aufnahme. Die Aufnahme wird als WAV
 * (24 kHz Mono) gebaut, durch dieselbe Pruefung wie jeder Upload geschickt, gespeichert und auf die
 * Platte graviert.
 *
 * <p>Diese Klasse kennt Simple Voice Chat nicht. Die Anbindung steckt in
 * {@code compat.voicechat.EngravedRecordsVoicePlugin}, die nur geladen wird, wenn die Mod installiert ist.
 */
public final class RecordingManager {
    public static final int SOURCE_RATE = 48_000;
    /** Aufnahmen werden in voller Qualitaet (48 kHz, wie Simple Voice Chat) gespeichert. */
    public static final int OUTPUT_RATE = 48_000;
    private static final int FRAME = 960; // 20 ms bei 48 kHz
    private static final double MAX_DISTANCE_SQR = 8 * 8;
    private static final int SILENCE_LEVEL = 400;

    private static final Map<UUID, Recording> ACTIVE = new ConcurrentHashMap<>();
    private static volatile boolean voiceChatAvailable;
    private static volatile Predicate<UUID> voiceChatConnected = uuid -> false;

    private static final class Recording {
        final ResourceKey<Level> dimension;
        final BlockPos pos;
        final long startNanos = System.nanoTime();
        final int maxSamples;
        short[] samples = new short[SOURCE_RATE * 5];
        int length;
        int heardPackets;
        int lastShownSecond = -1;

        Recording(ResourceKey<Level> dimension, BlockPos pos, int maxSeconds) {
            this.dimension = dimension;
            this.pos = pos;
            this.maxSamples = maxSeconds * SOURCE_RATE;
        }

        synchronized void append(short[] pcm, boolean padGaps) {
            if (padGaps) {
                // Pausen (niemand spricht → keine Pakete) als Stille einfuegen, damit das Timing stimmt
                long expected = (System.nanoTime() - startNanos) * SOURCE_RATE / 1_000_000_000L;
                if (length + 3L * FRAME < expected) {
                    grow((int) Math.min(maxSamples, expected - FRAME) - length);
                }
            }
            int n = Math.min(pcm.length, maxSamples - length);
            if (n <= 0) {
                return;
            }
            int start = length;
            grow(n);
            System.arraycopy(pcm, 0, samples, start, n);
            heardPackets++;
        }

        private void grow(int n) {
            if (n <= 0) {
                return;
            }
            if (length + n > samples.length) {
                samples = Arrays.copyOf(samples, Math.min(maxSamples, Math.max(length + n, samples.length * 2)));
            }
            length += n; // neue Stellen sind schon 0 (Stille)
        }

        synchronized short[] snapshot() {
            return Arrays.copyOf(samples, length);
        }

        int seconds() {
            return (int) ((System.nanoTime() - startNanos) / 1_000_000_000L);
        }
    }

    private RecordingManager() {
    }

    // ------------------------------------------------------------------ Anbindung Voice-Chat

    /** Wird vom Voice-Chat-Plugin aufgerufen, sobald dessen Server laeuft. */
    public static void setVoiceChat(boolean available, Predicate<UUID> connected) {
        voiceChatAvailable = available;
        voiceChatConnected = connected;
    }

    public static boolean isVoiceChatAvailable() {
        return voiceChatAvailable;
    }

    public static boolean isRecording(UUID player) {
        return ACTIVE.containsKey(player);
    }

    /** Stimme eines Spielers (16-Bit-PCM, 48 kHz Mono). Wird aus dem Voice-Chat-Thread aufgerufen. */
    public static void onVoice(UUID player, short[] pcm) {
        Recording r = ACTIVE.get(player);
        if (r != null && pcm != null) {
            r.append(pcm, true);
        }
    }

    /** Nur fuer Tests: Ton direkt einspeisen, ohne Pausen aufzufuellen. */
    public static void feedForTest(UUID player, short[] pcm) {
        Recording r = ACTIVE.get(player);
        if (r != null) {
            r.append(pcm, false);
        }
    }

    // ------------------------------------------------------------------ Bedienung am Block

    /** Rechtsklick mit leerer Hand auf ein Mikrofon mit leerer Platte. */
    public static void toggle(ServerPlayer player, MicrophoneBlockEntity mic) {
        UUID uuid = player.getUUID();
        Recording current = ACTIVE.get(uuid);
        if (current != null) {
            if (current.pos.equals(mic.getBlockPos()) && current.dimension == player.level().dimension()) {
                stop(player.server, uuid, true);
            } else {
                player.displayClientMessage(Component.translatable("engravedrecords.mic.error.elsewhere"), true);
            }
            return;
        }
        if (mic.isBusy()) {
            player.displayClientMessage(Component.translatable("engravedrecords.upload.error.engraver_busy"), true);
            return;
        }
        start(player, mic, false);
    }

    /**
     * Startet eine Aufnahme.
     *
     * @param skipVoiceCheck nur fuer Tests (ohne installierten Voice-Chat)
     */
    public static boolean start(ServerPlayer player, MicrophoneBlockEntity mic, boolean skipVoiceCheck) {
        if (!skipVoiceCheck && !voiceChatAvailable) {
            player.displayClientMessage(Component.translatable("engravedrecords.mic.error.no_voicechat")
                    .withStyle(ChatFormatting.RED), false);
            return false;
        }
        if (!skipVoiceCheck && !voiceChatConnected.test(player.getUUID())) {
            player.displayClientMessage(Component.translatable("engravedrecords.mic.error.not_connected")
                    .withStyle(ChatFormatting.RED), false);
            return false;
        }
        if (Config.UPLOAD_REQUIRES_OP.get() && !player.hasPermissions(2)) {
            player.displayClientMessage(Component.translatable("engravedrecords.upload.error.no_permission"), true);
            return false;
        }
        if (!mic.hasBlankRecord()) {
            player.displayClientMessage(Component.translatable("engravedrecords.engraver.insert_blank"), true);
            return false;
        }
        int maxSeconds = Math.min(Config.MAX_RECORDING_SECONDS.get(), Config.MAX_SECONDS.get());
        ACTIVE.put(player.getUUID(), new Recording(player.level().dimension(), mic.getBlockPos().immutable(), maxSeconds));
        mic.setBusy(player.getUUID());
        mic.setRecording(true);
        player.level().playSound(null, mic.getBlockPos(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.8F, 1.6F);
        player.displayClientMessage(Component.translatable("engravedrecords.mic.started", maxSeconds)
                .withStyle(ChatFormatting.GREEN), false);
        return true;
    }

    /** Beendet eine Aufnahme; bei {@code keep} wird graviert (wenn genug drauf ist). */
    public static void stop(MinecraftServer server, UUID uuid, boolean keep) {
        Recording r = ACTIVE.remove(uuid);
        if (r == null) {
            return;
        }
        ServerPlayer player = server.getPlayerList().getPlayer(uuid);
        ServerLevel level = server.getLevel(r.dimension);
        MicrophoneBlockEntity mic = null;
        if (level != null && level.isLoaded(r.pos) && level.getBlockEntity(r.pos) instanceof MicrophoneBlockEntity be) {
            mic = be;
            be.setBusy(null);
            be.setRecording(false);
        }
        if (!keep) {
            return;
        }
        Component error = engrave(r, mic, player, level);
        if (player != null && error != null) {
            player.displayClientMessage(error.copy().withStyle(ChatFormatting.RED), false);
        }
    }

    @Nullable
    private static Component engrave(Recording r, @Nullable MicrophoneBlockEntity mic, @Nullable ServerPlayer player,
                                     @Nullable ServerLevel level) {
        if (mic == null || level == null || !mic.hasBlankRecord()) {
            return Component.translatable("engravedrecords.upload.error.no_blank");
        }
        short[] mono48 = trimSilence(r.snapshot());
        if (r.heardPackets == 0 || mono48.length < SOURCE_RATE / 2) {
            return Component.translatable("engravedrecords.mic.error.nothing");
        }
        short[] mono = normalize(mono48);
        byte[] wav = WavSanitizer.writeMono(mono, mono.length, OUTPUT_RATE);
        OggVorbisSanitizer.Result result;
        try {
            // Dieselbe Pruefung wie bei jedem Upload
            result = AudioSanitizer.sanitize(wav, Config.MAX_SECONDS.get());
        } catch (OggVorbisSanitizer.InvalidAudioException e) {
            return Component.translatable(e.translationKey(), e.args());
        }
        long storageLimit = Config.MAX_STORAGE_MB.get() * 1024L * 1024L;
        if (TrackStorage.wouldExceed(result.data().length, storageLimit)) {
            return Component.translatable("engravedrecords.upload.error.storage_full");
        }
        if (player != null && UploadManager.overPlayerLimit(player, result.data().length)) {
            return Component.translatable("engravedrecords.upload.error.player_storage_full", Config.MAX_STORAGE_MB_PER_PLAYER.get());
        }
        String name = player != null ? player.getGameProfile().getName() : "?";
        String title = TrackInfo.sanitizeTitle(String.format(recordingTitlePattern(player), name));
        String id;
        try {
            id = TrackStorage.store(result.data(), player != null ? player.getUUID() : null, name, title);
        } catch (IOException e) {
            EngravedRecords.LOGGER.error("Konnte Aufnahme nicht speichern", e);
            return Component.translatable("engravedrecords.upload.error.save");
        }
        TrackInfo track = new TrackInfo(id, title, name, result.durationTicks());
        mic.engrave(track);
        level.playSound(null, r.pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1.0F, 1.2F);
        EngravedRecords.LOGGER.info("{} hat eine Aufnahme graviert ({}, {} s)", name, id, (int) result.seconds());
        if (player != null) {
            player.displayClientMessage(Component.translatable("engravedrecords.upload.done", title,
                    track.formattedDuration()).withStyle(ChatFormatting.GREEN), false);
        }
        return null;
    }

    /**
     * Titelmuster fuer Aufnahmen: aus der Config, sonst in der Sprache des aufnehmenden Spielers.
     * Der Titel wird auf der Platte gespeichert, deshalb entscheidet die Sprache beim Aufnehmen.
     */
    static String recordingTitlePattern(@Nullable ServerPlayer player) {
        String configured = Config.RECORDING_TITLE.get();
        if (configured != null && !configured.isBlank() && configured.contains("%s")) {
            return configured;
        }
        String language = player != null ? player.clientInformation().language() : "en_us";
        return language != null && language.startsWith("de_") ? "Aufnahme von %s" : "Recording by %s";
    }

    /** Schneidet Stille am Anfang und Ende ab (laesst je 0,25 s stehen). */
    static short[] trimSilence(short[] s) {
        int first = 0;
        while (first < s.length && Math.abs(s[first]) < SILENCE_LEVEL) {
            first++;
        }
        if (first == s.length) {
            return new short[0];
        }
        int last = s.length - 1;
        while (last > first && Math.abs(s[last]) < SILENCE_LEVEL) {
            last--;
        }
        int pad = SOURCE_RATE / 4;
        int from = Math.max(0, first - pad);
        int to = Math.min(s.length, last + 1 + pad);
        return Arrays.copyOfRange(s, from, to);
    }

    /** Hebt die Aufnahme so weit an, dass die lauteste Stelle knapp unter Vollaussteuerung liegt (hoechstens 8-fach). */
    static short[] normalize(short[] s) {
        int peak = 1;
        for (short v : s) {
            peak = Math.max(peak, Math.abs((int) v));
        }
        double gain = Math.min(8.0, 0.89 * 32767 / peak);
        if (gain <= 1.0) {
            return s;
        }
        short[] out = new short[s.length];
        for (int i = 0; i < s.length; i++) {
            out[i] = (short) Math.max(-32768, Math.min(32767, Math.round(s[i] * gain)));
        }
        return out;
    }

    // ------------------------------------------------------------------ Tick

    public static void tick(MinecraftServer server) {
        if (ACTIVE.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, Recording> e : ACTIVE.entrySet()) {
            UUID uuid = e.getKey();
            Recording r = e.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null) {
                stop(server, uuid, true);
                continue;
            }
            boolean tooFar = player.level().dimension() != r.dimension
                    || player.distanceToSqr(r.pos.getCenter()) > MAX_DISTANCE_SQR;
            int seconds = r.seconds();
            if (tooFar || seconds * SOURCE_RATE >= r.maxSamples) {
                if (tooFar) {
                    player.displayClientMessage(Component.translatable("engravedrecords.mic.too_far"), false);
                }
                stop(server, uuid, true);
                continue;
            }
            if (seconds != r.lastShownSecond) {
                r.lastShownSecond = seconds;
                player.displayClientMessage(Component.translatable("engravedrecords.mic.recording",
                        String.format("%d:%02d", seconds / 60, seconds % 60),
                        String.format("%d:%02d", r.maxSamples / SOURCE_RATE / 60, r.maxSamples / SOURCE_RATE % 60))
                        .withStyle(ChatFormatting.RED), true);
            }
        }
    }

    /** Bricht ohne Gravieren ab, ohne den Block anzufassen (z. B. weil er gerade abgebaut wird). */
    public static void abort(@Nullable UUID uuid) {
        if (uuid != null) {
            ACTIVE.remove(uuid);
        }
    }

    public static void onLogout(ServerPlayer player) {
        stop(player.server, player.getUUID(), true);
    }

    public static void clear() {
        ACTIVE.clear();
    }
}
