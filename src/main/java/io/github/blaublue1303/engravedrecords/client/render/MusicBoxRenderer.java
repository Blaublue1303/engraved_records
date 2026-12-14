package io.github.blaublue1303.engravedrecords.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.blaublue1303.engravedrecords.block.MusicBoxBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Grammophon (Musikbox und Themen-Musikbox): Plattenteller mit Platte dreht sich beim Abspielen,
 * der Tonarm schwenkt auf die Platte und wandert waehrend des Lieds nach innen. Bei der
 * Themen-Musikbox dreht sich zusaetzlich der Globus.
 */
public class MusicBoxRenderer<T extends MusicBoxBlockEntity> implements BlockEntityRenderer<T> {
    // Werte aus tools/model/model.py (Pixel, Front nach Norden)
    private static final float PLATTER_X = 8.5F, PLATTER_Z = 7.5F, RECORD_Y = 9F;
    private static final float ARM_X = 14F, ARM_Z = 13.5F;
    private static final float GLOBE_X = 3.2F, GLOBE_Z = 12.8F;

    private final ModelResourceLocation platter;
    private final boolean globe;

    public MusicBoxRenderer(ModelResourceLocation platter, boolean globe) {
        this.platter = platter;
        this.globe = globe;
    }

    @Override
    public void render(T box, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = box.getBlockState();
        float spin = Mth.lerp(partialTick, box.prevSpin, box.spin);
        float arm = Mth.lerp(partialTick, box.prevArm, box.arm);

        pose.pushPose();
        Parts.applyFacing(pose, state);

        pose.pushPose();
        Parts.rotateY(pose, -spin, PLATTER_X, PLATTER_Z);   // im Uhrzeigersinn
        Parts.draw(pose, buffers, state, platter, light, overlay);
        ItemStack record = box.getRecord();
        if (!record.isEmpty()) {
            pose.translate((PLATTER_X - 8F) / 16F, RECORD_Y / 16F, (PLATTER_Z - 8F) / 16F);
            Parts.draw(pose, buffers, state, Parts.recordModel(record), light, overlay);
        }
        pose.popPose();

        pose.pushPose();
        Parts.rotateY(pose, arm, ARM_X, ARM_Z);
        Parts.draw(pose, buffers, state, Parts.TONEARM, light, overlay);
        pose.popPose();

        if (globe) {
            pose.pushPose();
            Parts.rotateY(pose, -spin * 0.3F, GLOBE_X, GLOBE_Z);
            Parts.draw(pose, buffers, state, Parts.GLOBE, light, overlay);
            pose.popPose();
        }
        pose.popPose();
    }
}
