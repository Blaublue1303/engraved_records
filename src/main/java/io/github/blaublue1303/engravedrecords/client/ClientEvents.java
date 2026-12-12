package io.github.blaublue1303.engravedrecords.client;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = EngravedRecords.MOD_ID, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        ClientUploader.tick();
        JukeboxClient.tick();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientUploader.reset();
        ClientTracks.reset();
        JukeboxClient.reset();
        ClientMusicBoxes.reset();
    }
}
