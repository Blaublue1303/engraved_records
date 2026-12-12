package io.github.blaublue1303.engravedrecords.client;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.valueproviders.ConstantFloat;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.function.DoubleSupplier;

/**
 * Musik der Themen-Musikbox: nicht raeumlich (ueberall gleich laut), die Lautstaerke folgt jeden Tick
 * dem Bereich, in dem der Spieler gerade steht, und wird dabei weich angepasst.
 */
public class ZoneSoundInstance extends AbstractTickableSoundInstance {
    private final Path file;
    private final boolean loop;
    private final long skipTicks;
    private final DoubleSupplier targetVolume;

    public ZoneSoundInstance(TrackInfo track, Path file, boolean loop, long skipTicks, DoubleSupplier targetVolume) {
        super(net.minecraft.sounds.SoundEvent.createVariableRangeEvent(EngravedRecords.id("track/" + track.id())),
                SoundSource.RECORDS, SoundInstance.createUnseededRandom());
        this.file = file;
        this.loop = loop;
        this.skipTicks = skipTicks;
        this.targetVolume = targetVolume;
        this.relative = true;
        this.attenuation = Attenuation.NONE;
        this.x = 0;
        this.y = 0;
        this.z = 0;
        this.volume = (float) targetVolume.getAsDouble();
        this.pitch = 1.0F;
        this.looping = false;
    }

    @Override
    public void tick() {
        float target = (float) Math.max(0, Math.min(1, targetVolume.getAsDouble()));
        // weich ueberblenden (ca. eine halbe Sekunde)
        volume += (target - volume) * 0.15F;
        if (Math.abs(target - volume) < 0.005F) {
            volume = target;
        }
    }

    public void finish() {
        stop();
    }

    @Override
    public WeighedSoundEvents resolve(SoundManager manager) {
        this.sound = new Sound(this.location, ConstantFloat.of(1.0F), ConstantFloat.of(1.0F), 1,
                Sound.Type.FILE, true, false, 16);
        return new WeighedSoundEvents(this.location, null);
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public boolean canPlaySound() {
        return true;
    }

    @Override
    public CompletableFuture<AudioStream> getStream(SoundBufferLibrary soundBuffers, Sound sound, boolean looping) {
        return RecordSoundInstance.openStream(file, loop, skipTicks);
    }
}
