package io.github.blaublue1303.engravedrecords.client;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.ModContent;
import io.github.blaublue1303.engravedrecords.client.render.EngraverRenderer;
import io.github.blaublue1303.engravedrecords.client.render.MicrophoneRenderer;
import io.github.blaublue1303.engravedrecords.client.render.MusicBoxRenderer;
import io.github.blaublue1303.engravedrecords.client.render.Parts;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Nur auf dem Client: bewegliche Modellteile laden und die Renderer fuer die Animationen anmelden. */
@EventBusSubscriber(modid = EngravedRecords.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ModelSetup {
    private ModelSetup() {
    }

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        for (ModelResourceLocation part : Parts.ALL) {
            event.register(part);
        }
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModContent.MUSIC_BOX_BE.get(), ctx -> new MusicBoxRenderer<>(Parts.MUSIC_BOX_PLATTER, false));
        event.registerBlockEntityRenderer(ModContent.THEME_MUSIC_BOX_BE.get(), ctx -> new MusicBoxRenderer<>(Parts.THEME_PLATTER, true));
        event.registerBlockEntityRenderer(ModContent.RECORD_ENGRAVER_BE.get(), ctx -> new EngraverRenderer());
        event.registerBlockEntityRenderer(ModContent.MICROPHONE_BE.get(), ctx -> new MicrophoneRenderer());
    }
}
