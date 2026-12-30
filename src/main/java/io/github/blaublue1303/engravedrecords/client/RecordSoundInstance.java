package io.github.blaublue1303.engravedrecords.client;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import net.minecraft.Util;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.client.sounds.LoopingAudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.valueproviders.ConstantFloat;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * Spielt ein gravieres Lied aus dem Cache an einer Blockposition ab (wie eine Schallplatte:
 * Kategorie "Schallplatten", hoerbar bis ca. 64 Bloecke).
 */
public class RecordSoundInstance extends AbstractSoundInstance {
    private final Path file;
    private final boolean loop;
    private final long skipTicks;
    private final int range;

    public RecordSoundInstance(TrackInfo track, Path file, BlockPos pos, boolean loop, long skipTicks) {
        this(track, file, pos, loop, skipTicks, 64);
    }

    /** @param range Hoerweite in Bloecken (danach ist es still) */
    public RecordSoundInstance(TrackInfo track, Path file, BlockPos pos, boolean loop, long skipTicks, int range) {
        super(EngravedRecords.id("track/" + track.id()), SoundSource.RECORDS, SoundInstance.createUnseededRandom());
        this.file = file;
        this.loop = loop;
        this.skipTicks = Math.max(0, skipTicks);
        this.x = pos.getX() + 0.5;
        this.y = pos.getY() + 0.5;
        this.z = pos.getZ() + 0.5;
        this.range = Math.max(1, range);
        this.volume = 1.0F; // Lautstaerke voll, die Hoerweite steckt im Sound (attenuationDistance)
        this.pitch = 1.0F;
        this.looping = false; // Schleife macht der Stream selbst, ohne Luecke
        this.attenuation = Attenuation.LINEAR;
    }

    /** Wie lange das Probehoeren schon laeuft bzw. auf den Start wartet (Ticks). */
    int startedTicks;

    /** Probehoeren im Graveur: die Datei vom eigenen Rechner, ohne Position in der Welt. */
    static RecordSoundInstance preview(Path file) {
        RecordSoundInstance sound = new RecordSoundInstance(new TrackInfo("preview", "", "", 0), file, BlockPos.ZERO, false, 0);
        sound.x = 0;
        sound.y = 0;
        sound.z = 0;
        sound.relative = true;
        sound.attenuation = Attenuation.NONE;
        return sound;
    }

    /** Lautstaerke in Prozent als Faktor 0..1 (Basis ist 1.0, siehe Konstruktor). Wirkt auch waehrend des Abspielens. */
    public void setVolumeScale(float scale) {
        this.volume = Math.max(0F, Math.min(1F, scale));
    }

    @Override
    public WeighedSoundEvents resolve(SoundManager manager) {
        // Kein Eintrag in sounds.json: Sound direkt hier anlegen, als Stream.
        this.sound = new Sound(this.location, ConstantFloat.of(1.0F), ConstantFloat.of(1.0F), 1,
                Sound.Type.FILE, true, false, range);
        return new WeighedSoundEvents(this.location, null);
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public CompletableFuture<AudioStream> getStream(SoundBufferLibrary soundBuffers, Sound sound, boolean looping) {
        return openStream(file, loop, skipTicks);
    }

    /** Oeffnet ein Lied aus dem Cache (MP3, OGG oder WAV, am Inhalt erkannt), optional als Schleife und ab einer Stelle. */
    static CompletableFuture<AudioStream> openStream(Path file, boolean loop, long skipTicks) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                InputStream in = new BufferedInputStream(Files.newInputStream(file));
                LoopingAudioStream.AudioStreamProvider provider = switch (detect(file)) {
                    case 0 -> JOrbisAudioStream::new;
                    case 1 -> WavAudioStream::new;
                    default -> Mp3AudioStream::new;
                };
                AudioStream stream = loop ? new LoopingAudioStream(provider, in) : provider.create(in);
                long skipFrames = (long) (Math.max(0, skipTicks) / 20.0 * stream.getFormat().getSampleRate());
                return (AudioStream) new TrackAudioStream(stream, skipFrames);
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        }, Util.backgroundExecutor());
    }

    /** 0 = OGG, 1 = WAV, 2 = MP3 (am Inhalt erkannt). */
    private static int detect(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            byte[] head = in.readNBytes(12);
            if (head.length >= 4 && head[0] == 'O' && head[1] == 'g' && head[2] == 'g' && head[3] == 'S') {
                return 0;
            }
            if (head.length == 12 && head[0] == 'R' && head[1] == 'I' && head[2] == 'F' && head[3] == 'F'
                    && head[8] == 'W' && head[9] == 'A' && head[10] == 'V' && head[11] == 'E') {
                return 1;
            }
            return 2;
        }
    }
}
