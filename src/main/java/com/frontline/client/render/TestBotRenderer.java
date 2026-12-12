package com.frontline.client.render;

import com.frontline.entity.TestBotEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class TestBotRenderer extends HumanoidMobRenderer<TestBotEntity, HumanoidModel<TestBotEntity>> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/player/wide/steve.png");

    public TestBotRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(TestBotEntity entity) {
        return TEXTURE;
    }
}
