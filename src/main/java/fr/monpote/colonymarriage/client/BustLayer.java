package fr.monpote.colonymarriage.client;

import com.minecolonies.api.client.render.modeltype.CitizenModel;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.monpote.colonymarriage.Appearance;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;

/** Poitrine de la femme du joueur : deux volumes sur le torse, texturés avec la peau du colon. */
public class BustLayer extends RenderLayer<AbstractEntityCitizen, CitizenModel<AbstractEntityCitizen>>
{
    private final ModelPart bust;

    public BustLayer(final RenderLayerParent<AbstractEntityCitizen, CitizenModel<AbstractEntityCitizen>> parent)
    {
        super(parent);

        final MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("left",
          CubeListBuilder.create().texOffs(19, 19).addBox(-3.5f, -1.5f, -2.0f, 3.0f, 3.0f, 2.0f), PartPose.ZERO);
        mesh.getRoot().addOrReplaceChild("right",
          CubeListBuilder.create().texOffs(22, 19).addBox(0.5f, -1.5f, -2.0f, 3.0f, 3.0f, 2.0f), PartPose.ZERO);
        bust = LayerDefinition.create(mesh, 64, 64).bakeRoot();
        bust.setPos(0.0f, 3.0f, -2.0f);
    }

    @Override
    public void render(final PoseStack poseStack, final MultiBufferSource buffer, final int packedLight,
      final AbstractEntityCitizen citizen, final float limbSwing, final float limbSwingAmount, final float partialTick,
      final float ageInTicks, final float netHeadYaw, final float headPitch)
    {
        final Appearance appearance = ClientInit.appearanceOf(citizen);
        // Pas de poitrine sur un enfant, un colon invisible, ni sous une armure de torse (elle passerait à travers).
        if (appearance == null || appearance.bust() < 0.02f || citizen.isBaby() || citizen.isInvisible()
              || !citizen.getItemBySlot(EquipmentSlot.CHEST).isEmpty())
        {
            return;
        }

        final float size = appearance.bust();
        bust.xScale = 0.9f + 0.25f * size;
        bust.yScale = 0.9f + 0.25f * size;
        bust.zScale = 1.5f * size;

        poseStack.pushPose();
        getParentModel().body.translateAndRotate(poseStack);
        bust.render(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(citizen))),
          packedLight, LivingEntityRenderer.getOverlayCoords(citizen, 0.0f));
        poseStack.popPose();
    }
}
