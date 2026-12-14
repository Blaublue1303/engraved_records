package io.github.blaublue1303.engravedrecords.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.blaublue1303.engravedrecords.block.RecordEngraverBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Plattengraveur (Schneidmaschine): beim Gravieren dreht sich der Teller schnell und der
 * Schneidkopf faehrt auf seiner Schiene immer wieder von aussen nach innen ueber die Platte.
 */
public class EngraverRenderer implements BlockEntityRenderer<RecordEngraverBlockEntity> {
    private static final float PLATTER_X = 6.5F, PLATTER_Z = 7.5F, RECORD_Y = 7F;

    @Override
    public void render(RecordEngraverBlockEntity engraver, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        BlockState state = engraver.getBlockState();
        float spin = Mth.lerp(partialTick, engraver.prevSpin, engraver.spin);
        float carriage = Mth.lerp(partialTick, engraver.prevCarriage, engraver.carriage);

        pose.pushPose();
        Parts.applyFacing(pose, state);

        pose.pushPose();
        Parts.rotateY(pose, -spin, PLATTER_X, PLATTER_Z);
        Parts.draw(pose, buffers, state, Parts.ENGRAVER_PLATTER, light, overlay);
        ItemStack record = engraver.getRecord();
        if (!record.isEmpty()) {
            pose.translate((PLATTER_X - 8F) / 16F, RECORD_Y / 16F, (PLATTER_Z - 8F) / 16F);
            Parts.draw(pose, buffers, state, Parts.recordModel(record), light, overlay);
        }
        pose.popPose();

        pose.pushPose();
        pose.translate((carriage - 8F) / 16F, 0, 0);   // Modell steht bei x = 8
        Parts.draw(pose, buffers, state, Parts.ENGRAVER_CARRIAGE, light, overlay);
        pose.popPose();

        pose.popPose();
    }
}
