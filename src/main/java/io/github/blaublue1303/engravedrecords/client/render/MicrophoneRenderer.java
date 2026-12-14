package io.github.blaublue1303.engravedrecords.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.blaublue1303.engravedrecords.block.MicrophoneBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Mikrofon-Pult: der kleine Plattenteller dreht sich, solange aufgenommen wird. */
public class MicrophoneRenderer implements BlockEntityRenderer<MicrophoneBlockEntity> {
    private static final float PLATTER_X = 5F, PLATTER_Z = 6.5F, RECORD_Y = 4.8F;
    /** Die Platte ist fuer den grossen Teller (Radius 5) gebaut, hier ist der Teller kleiner. */
    private static final float RECORD_SCALE = 3.5F / 5F;

    @Override
    public void render(MicrophoneBlockEntity mic, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        BlockState state = mic.getBlockState();
        float spin = Mth.lerp(partialTick, mic.prevSpin, mic.spin);

        pose.pushPose();
        Parts.applyFacing(pose, state);
        Parts.rotateY(pose, -spin, PLATTER_X, PLATTER_Z);
        Parts.draw(pose, buffers, state, Parts.MIC_PLATTER, light, overlay);
        ItemStack record = mic.getRecord();
        if (!record.isEmpty()) {
            pose.translate(PLATTER_X / 16F, RECORD_Y / 16F, PLATTER_Z / 16F);
            pose.scale(RECORD_SCALE, 1F, RECORD_SCALE);
            pose.translate(-0.5F, 0, -0.5F);
            Parts.draw(pose, buffers, state, Parts.recordModel(record), light, overlay);
        }
        pose.popPose();
    }
}
