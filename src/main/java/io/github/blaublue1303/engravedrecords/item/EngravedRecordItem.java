package io.github.blaublue1303.engravedrecords.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Gravierte Schallplatte. Laeuft in normalen Plattenspielern und in der Musikbox. */
public class EngravedRecordItem extends Item {
    public EngravedRecordItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        TrackInfo track = TrackInfo.of(stack);
        if (track == null) {
            tooltip.add(Component.translatable("item.engravedrecords.engraved_record.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltip.add(Component.literal(track.title()).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("item.engravedrecords.engraved_record.info",
                track.author(), track.formattedDuration()).withStyle(ChatFormatting.GRAY));
        if (flag.isAdvanced()) {
            tooltip.add(Component.literal(track.id().substring(0, Math.min(16, track.id().length())))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
