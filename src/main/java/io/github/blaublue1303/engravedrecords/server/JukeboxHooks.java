package io.github.blaublue1303.engravedrecords.server;

import io.github.blaublue1303.engravedrecords.ModContent;
import io.github.blaublue1303.engravedrecords.item.TrackInfo;
import io.github.blaublue1303.engravedrecords.network.PlayJukeboxTrackPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.item.JukeboxSongPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

/** Anbindung gravierter Platten an den normalen Plattenspieler (aufgerufen aus den Mixins). */
public final class JukeboxHooks {
    /** Gleiche Reichweite wie das Vanilla-Ereignis "Plattenspieler startet". */
    private static final double RANGE = 64.0;

    private JukeboxHooks() {
    }

    /** Ein Plattenspieler hat gerade angefangen zu spielen. */
    public static void onPlay(LevelAccessor level, BlockPos pos, Holder<JukeboxSong> song) {
        if (!(level instanceof ServerLevel serverLevel) || !song.is(ModContent.ENGRAVED_SONG)) {
            return;
        }
        if (!(serverLevel.getBlockEntity(pos) instanceof JukeboxBlockEntity jukebox)) {
            return;
        }
        TrackInfo track = TrackInfo.of(jukebox.getTheItem());
        if (track == null || !track.hasValidId()) {
            return;
        }
        PacketDistributor.sendToPlayersNear(serverLevel, null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                RANGE, new PlayJukeboxTrackPayload(pos.immutable(), track));
    }

    /** Stoppt den Plattenspieler, sobald das gravierte Lied zu Ende ist (das Vanilla-Lied ist 1 Stunde lang). */
    public static void tick(Level level, BlockState state, JukeboxBlockEntity jukebox) {
        if (level.isClientSide) {
            return;
        }
        JukeboxSongPlayer player = jukebox.getSongPlayer();
        if (!player.isPlaying()) {
            return;
        }
        TrackInfo track = TrackInfo.of(jukebox.getTheItem());
        if (track != null && player.getTicksSinceSongStarted() >= track.durationTicks() + 20L) {
            player.stop(level, state);
        }
    }
}
