package io.github.blaublue1303.engravedrecords.client;

import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.ModContent;
import net.minecraft.world.item.component.DyedItemColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Faerbt das Etikett gravierter Platten (Ebene 1 des Item-Modells). Ohne Farbstoff ist es golden. */
@EventBusSubscriber(modid = EngravedRecords.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RecordColors {
    public static final int DEFAULT_LABEL = 0xFFD6AA3C;

    private RecordColors() {
    }

    @SubscribeEvent
    public static void register(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> layer == 1 ? DyedItemColor.getOrDefault(stack, DEFAULT_LABEL) : -1,
                ModContent.ENGRAVED_RECORD.get());
    }
}
