package io.github.blaublue1303.engravedrecords.mixin.client;

import io.github.blaublue1303.engravedrecords.ModContent;
import io.github.blaublue1303.engravedrecords.client.JukeboxClient;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.item.JukeboxSong;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Bei gravierten Platten spielt der Plattenspieler nicht den Platzhalter-Sound, sondern das echte Lied.
 * Das kommt per eigenem Paket ({@code PlayJukeboxTrackPayload}) direkt danach.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Shadow
    protected abstract void stopJukeboxSong(BlockPos pos);

    @Inject(method = "playJukeboxSong", at = @At("HEAD"), cancellable = true)
    private void engravedrecords$playJukeboxSong(Holder<JukeboxSong> song, BlockPos pos, CallbackInfo ci) {
        if (song.is(ModContent.ENGRAVED_SONG)) {
            stopJukeboxSong(pos);
            ci.cancel();
        }
    }

    @Inject(method = "stopJukeboxSong", at = @At("HEAD"))
    private void engravedrecords$stopJukeboxSong(BlockPos pos, CallbackInfo ci) {
        JukeboxClient.cancelPending(pos);
    }
}
