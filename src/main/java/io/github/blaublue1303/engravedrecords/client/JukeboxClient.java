package io.github.blaublue1303.engravedrecords.client;

import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import io.github.blaublue1303.engravedrecords.mixin.client.LevelRendererAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** Gravierte Platten im normalen Plattenspieler. */
public final class JukeboxClient {
    /** Plattenspieler, deren Lied noch heruntergeladen wird. */
    private static final Map<BlockPos, Pending> PENDING = new HashMap<>();

    private record Pending(TrackInfo track, long startedAt) {
    }

    private JukeboxClient() {
    }

    public static void play(BlockPos pos, TrackInfo track) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !track.hasValidId()) {
            return;
        }
        stopAt(pos);
        PENDING.put(pos.immutable(), new Pending(track, mc.level.getGameTime()));
        ClientTracks.request(track.id());
        tryStart(pos);
    }

    public static void cancelPending(BlockPos pos) {
        PENDING.remove(pos);
    }

    private static void stopAt(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        Map<BlockPos, SoundInstance> playing = ((LevelRendererAccessor) mc.levelRenderer).engravedrecords$getPlayingJukeboxSongs();
        SoundInstance old = playing.remove(pos);
        if (old != null) {
            mc.getSoundManager().stop(old);
        }
        PENDING.remove(pos);
    }

    /** @return true, wenn das Lied gestartet wurde oder nicht mehr gewartet werden muss */
    private static boolean tryStart(BlockPos pos) {
        Pending p = PENDING.get(pos);
        Minecraft mc = Minecraft.getInstance();
        if (p == null || mc.level == null) {
            return true;
        }
        if (ClientTracks.isMissing(p.track.id())) {
            PENDING.remove(pos);
            return true;
        }
        Path file = ClientTracks.cachedFile(p.track.id());
        if (file == null) {
            return false;
        }
        long elapsed = mc.level.getGameTime() - p.startedAt;
        PENDING.remove(pos);
        if (elapsed >= p.track.durationTicks()) {
            return true;
        }
        RecordSoundInstance sound = new RecordSoundInstance(p.track, file, pos, false, elapsed);
        ((LevelRendererAccessor) mc.levelRenderer).engravedrecords$getPlayingJukeboxSongs().put(pos.immutable(), sound);
        mc.getSoundManager().play(sound);
        mc.gui.setNowPlaying(Component.literal(p.track.title()));
        return true;
    }

    public static void tick() {
        if (PENDING.isEmpty()) {
            return;
        }
        Iterator<BlockPos> it = new java.util.ArrayList<>(PENDING.keySet()).iterator();
        while (it.hasNext()) {
            BlockPos pos = it.next();
            Pending p = PENDING.get(pos);
            if (p != null) {
                ClientTracks.request(p.track.id());
                tryStart(pos);
            }
        }
    }

    public static void reset() {
        PENDING.clear();
    }
}
