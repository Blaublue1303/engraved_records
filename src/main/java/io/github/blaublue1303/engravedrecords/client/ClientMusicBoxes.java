package io.github.blaublue1303.engravedrecords.client;

import io.github.blaublue1303.engravedrecords.block.MusicBoxBlockEntity;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Spielt Musikboxen auf dem Client ab. Aus der Startzeit, die der Server schickt, wird
 * berechnet, an welcher Stelle das Lied gerade ist.
 */
public final class ClientMusicBoxes {
    private static final Map<BlockPos, Active> ACTIVE = new HashMap<>();

    private record Active(RecordSoundInstance sound, String trackId, long startTime, long retryAfter) {
    }

    private ClientMusicBoxes() {
    }

    public static void tick(MusicBoxBlockEntity be) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        BlockPos pos = be.getBlockPos();
        TrackInfo track = be.getTrack();
        if (!be.isPlaying() || track == null || !track.hasValidId() || track.durationTicks() <= 0) {
            stop(pos);
            return;
        }
        long now = mc.level.getGameTime();
        boolean loop = be.getMode().loops();
        Active a = ACTIVE.get(pos);
        if (a != null && a.trackId.equals(track.id()) && a.startTime == be.getStartTime()) {
            if (mc.getSoundManager().isActive(a.sound) || now < a.retryAfter) {
                return;
            }
            if (!loop) {
                return; // einmal abgespielt, fertig
            }
        }
        long elapsed = now - be.getStartTime();
        if (!loop && elapsed >= track.durationTicks()) {
            return;
        }
        Path file = ClientTracks.cachedFile(track.id());
        if (file == null) {
            ClientTracks.request(track.id());
            return;
        }
        stop(pos);
        long skip = loop ? Math.floorMod(elapsed, (long) track.durationTicks()) : Math.max(0, elapsed);
        RecordSoundInstance sound = new RecordSoundInstance(track, file, pos, loop, skip);
        mc.getSoundManager().play(sound);
        ACTIVE.put(pos.immutable(), new Active(sound, track.id(), be.getStartTime(), now + 40));
    }

    public static void stop(BlockPos pos) {
        Active a = ACTIVE.remove(pos);
        if (a != null) {
            Minecraft.getInstance().getSoundManager().stop(a.sound);
        }
    }

    public static void reset() {
        Minecraft mc = Minecraft.getInstance();
        ACTIVE.values().forEach(a -> mc.getSoundManager().stop(a.sound));
        ACTIVE.clear();
    }
}
