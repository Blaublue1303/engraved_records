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

    public RecordSoundInstance(TrackInfo track, Path file, BlockPos pos, boolean loop, long skipTicks) {
        super(EngravedRecords.id("track/" + track.id()), SoundSource.RECORDS, SoundInstance.createUnseededRandom());
        this.file = file;
        this.loop = loop;
        this.skipTicks = Math.max(0, skipTicks);
        this.x = pos.getX() + 0.5;
        this.y = pos.getY() + 0.5;
        this.z = pos.getZ() + 0.5;
        this.volume = 4.0F; // wie Vanilla-Schallplatten: 4 x 16 = 64 Bloecke
        this.pitch = 1.0F;
        this.looping = false; // Schleife macht der Stream selbst, ohne Luecke
        this.attenuation = Attenuation.LINEAR;
    }

    @Override
    public WeighedSoundEvents resolve(SoundManager manager) {
        // Kein Eintrag in sounds.json: Sound direkt hier anlegen, als Stream.
        this.sound = new Sound(this.location, ConstantFloat.of(1.0F), ConstantFloat.of(1.0F), 1,
                Sound.Type.FILE, true, false, 16);
        return new WeighedSoundEvents(this.location, null);
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public CompletableFuture<AudioStream> getStream(SoundBufferLibrary soundBuffers, Sound sound, boolean looping) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                InputStream in = new BufferedInputStream(Files.newInputStream(file));
                AudioStream stream = loop ? new LoopingAudioStream(JOrbisAudioStream::new, in) : new JOrbisAudioStream(in);
                long skipFrames = (long) (skipTicks / 20.0 * stream.getFormat().getSampleRate());
                return new TrackAudioStream(stream, skipFrames);
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        }, Util.backgroundExecutor());
    }
}
