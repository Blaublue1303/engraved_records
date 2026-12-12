package io.github.blaublue1303.engravedrecords.client;

import io.github.blaublue1303.engravedrecords.block.MusicBoxBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/** Einstiegspunkte aus gemeinsamem Code; werden nur auf dem Client aufgerufen. */
public final class ClientHooks {
    private ClientHooks() {
    }

    public static void openEngraver(BlockPos pos) {
        Minecraft.getInstance().setScreen(new EngraverScreen(pos));
    }

    public static void tickMusicBox(MusicBoxBlockEntity be) {
        ClientMusicBoxes.tick(be);
    }

    public static void musicBoxRemoved(MusicBoxBlockEntity be) {
        ClientMusicBoxes.stop(be.getBlockPos());
    }
}
