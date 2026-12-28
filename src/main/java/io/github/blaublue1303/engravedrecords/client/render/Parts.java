package io.github.blaublue1303.engravedrecords.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.blaublue1303.engravedrecords.EngravedRecords;
import io.github.blaublue1303.engravedrecords.ModContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Bewegliche Modellteile (Plattenteller, Platten, Tonarm, Globus, Schneidkopf) und Hilfen zum Zeichnen.
 * Die Teile sind normale Blockmodelle unter models/block/, erzeugt von tools/model/model.py.
 */
public final class Parts {
    private Parts() {
    }

    public static final ModelResourceLocation MUSIC_BOX_PLATTER = part("music_box_platter");
    public static final ModelResourceLocation THEME_PLATTER = part("theme_music_box_platter");
    public static final ModelResourceLocation TONEARM = part("tonearm");
    public static final ModelResourceLocation GLOBE = part("globe");
    public static final ModelResourceLocation RECORD = part("record_disc");
    public static final ModelResourceLocation RECORD_DYED = part("record_disc_dyed");
    public static final ModelResourceLocation RECORD_BLANK = part("record_disc_blank");
    public static final ModelResourceLocation ENGRAVER_PLATTER = part("record_engraver_platter");
    public static final ModelResourceLocation ENGRAVER_CARRIAGE = part("record_engraver_carriage");
    public static final ModelResourceLocation MIC_PLATTER = part("microphone_platter");

    public static final List<ModelResourceLocation> ALL = List.of(MUSIC_BOX_PLATTER, THEME_PLATTER, TONEARM, GLOBE,
            RECORD, RECORD_DYED, RECORD_BLANK, ENGRAVER_PLATTER, ENGRAVER_CARRIAGE, MIC_PLATTER);

    private static ModelResourceLocation part(String name) {
        return ModelResourceLocation.standalone(EngravedRecords.id("block/" + name));
    }

    /** Dreht wie der Blockstate (Front nach Norden = 0 Grad, Osten = 90 Grad, ...). */
    public static void applyFacing(PoseStack pose, BlockState state) {
        if (!state.hasProperty(HorizontalDirectionalBlock.FACING)) {
            return;
        }
        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-(facing.toYRot() + 180F)));
        pose.translate(-0.5, -0.5, -0.5);
    }

    /** Dreht um eine senkrechte Achse durch (x, z), angegeben in Modell-Pixeln. */
    public static void rotateY(PoseStack pose, float degrees, float px, float pz) {
        pose.translate(px / 16F, 0, pz / 16F);
        pose.mulPose(Axis.YP.rotationDegrees(degrees));
        pose.translate(-px / 16F, 0, -pz / 16F);
    }

    public static void draw(PoseStack pose, MultiBufferSource buffers, BlockState state, ModelResourceLocation id,
                            int light, int overlay) {
        draw(pose, buffers, state, id, light, overlay, 0xFFFFFF);
    }

    /** Zeichnet die Platte: leer = grau, graviert = schwarz mit goldenem oder gefaerbtem Etikett. */
    public static void drawRecord(PoseStack pose, MultiBufferSource buffers, BlockState state, ItemStack record,
                                  int light, int overlay) {
        DyedItemColor dye = record.get(DataComponents.DYED_COLOR);
        ModelResourceLocation id = record.is(ModContent.BLANK_RECORD.get()) ? RECORD_BLANK
                : dye != null ? RECORD_DYED : RECORD;
        draw(pose, buffers, state, id, light, overlay, dye != null ? dye.rgb() : 0xFFFFFF);
    }

    /** {@code tint} faerbt nur Flaechen mit tintindex (das Etikett). */
    private static void draw(PoseStack pose, MultiBufferSource buffers, BlockState state, ModelResourceLocation id,
                             int light, int overlay, int tint) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(id);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffers.getBuffer(RenderType.cutout()), state, model,
                (tint >> 16 & 255) / 255F, (tint >> 8 & 255) / 255F, (tint & 255) / 255F, light, overlay);
    }
}
