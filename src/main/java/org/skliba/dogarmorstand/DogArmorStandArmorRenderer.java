package org.skliba.dogarmorstand;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.WolfArmorLayer;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;

public final class DogArmorStandArmorRenderer implements BlockEntityRenderer<DogArmorStandBlockEntity, DogArmorStandArmorRenderer.RenderState> {
    private final EntityRenderDispatcher entityRenderDispatcher;

    public DogArmorStandArmorRenderer(BlockEntityRendererProvider.Context context) {
        this.entityRenderDispatcher = context.entityRenderer();
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public void extractRenderState(DogArmorStandBlockEntity blockEntity, RenderState state, float tickDelta,
                                   Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderState.extractBase(blockEntity, state, crumblingOverlay);
        state.armor = blockEntity.getArmor().copy();
        state.facing = blockEntity.getBlockState().getValue(DogArmorStandBlock.FACING);
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void submit(RenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraState) {
        if (state.armor.isEmpty()) return;

        WolfRenderState wolfState = new WolfRenderState();
        wolfState.entityType = EntityTypes.WOLF;
        wolfState.bodyArmorItem = state.armor;
        var renderer = entityRenderDispatcher.getRenderer(wolfState);
        if (!(renderer instanceof LivingEntityRenderer livingRenderer)) return;
        // The vanilla armor layer uses the wolf model's prepared part transforms.
        // Normally LivingEntityRenderer sets these up before submitting layers.
        livingRenderer.getModel().setupAnim(wolfState);
        WolfArmorLayer armorLayer = null;
        for (Object layer : getLayers(livingRenderer)) {
            if (layer instanceof WolfArmorLayer wolfArmorLayer) {
                armorLayer = wolfArmorLayer;
                break;
            }
        }
        if (armorLayer == null) return;

        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        float facingRotation = state.facing.toYRot();
        if (state.facing.getAxis() == Direction.Axis.Z) {
            facingRotation += 180.0F;
        }
        poseStack.mulPose(new org.joml.Matrix4f().rotateY((float) Math.toRadians(facingRotation)));
        poseStack.translate(0.0F, 0.1875F, 0.0F);
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);
        armorLayer.submit(poseStack, collector, state.lightCoords, wolfState, 0.0F, 0.0F);
        poseStack.popPose();
    }

    private static java.util.List<?> getLayers(LivingEntityRenderer<?, ?, ?> renderer) {
        try {
            var field = LivingEntityRenderer.class.getDeclaredField("layers");
            field.setAccessible(true);
            return (java.util.List<?>) field.get(renderer);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not access vanilla wolf render layers", exception);
        }
    }

    public static final class RenderState extends BlockEntityRenderState {
        private ItemStack armor = ItemStack.EMPTY;
        private Direction facing = Direction.NORTH;
    }
}
