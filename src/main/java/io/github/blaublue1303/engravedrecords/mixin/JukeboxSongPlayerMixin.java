package io.github.blaublue1303.engravedrecords.mixin;

import io.github.blaublue1303.engravedrecords.server.JukeboxHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.item.JukeboxSongPlayer;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Wenn eine gravierte Platte startet, schickt der Server den Clients, welches Lied es ist. */
@Mixin(JukeboxSongPlayer.class)
public abstract class JukeboxSongPlayerMixin {
    @Shadow
    @Final
    private BlockPos blockPos;

    @Inject(method = "play", at = @At("TAIL"))
    private void engravedrecords$afterPlay(LevelAccessor level, Holder<JukeboxSong> song, CallbackInfo ci) {
        JukeboxHooks.onPlay(level, blockPos, song);
    }
}
