package io.github.blaublue1303.engravedrecords.mixin;

import io.github.blaublue1303.engravedrecords.server.JukeboxHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Stoppt den Plattenspieler nach der echten Laenge des gravierten Liedes. */
@Mixin(JukeboxBlockEntity.class)
public abstract class JukeboxBlockEntityMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private static void engravedrecords$tick(Level level, BlockPos pos, BlockState state, JukeboxBlockEntity jukebox,
                                             CallbackInfo ci) {
        JukeboxHooks.tick(level, state, jukebox);
    }
}
