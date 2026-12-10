package com.xxsx.earth.physics.client;

import net.minecraft.world.phys.AABB;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.xxsx.earth.physics.PhysicalBlockEntities.PhysicalMachineBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Live 3D BlockEntityRenderer for all Earth: Physical Sciences machines.
 */
public final class PhysicsMachineBlockEntityRenderer
        implements BlockEntityRenderer<PhysicalMachineBlockEntity, PhysicsMachineBlockEntityRenderer.PhysRenderState> {

    private static final int FULLBRIGHT = 0x00F000F0;
    private final ItemModelResolver itemModelResolver;

    public PhysicsMachineBlockEntityRenderer(BlockEntityRendererProvider.Context ctx) {
        this.itemModelResolver = ctx.itemModelResolver();
    }


    @Override
    public AABB getRenderBoundingBox(PhysicalMachineBlockEntity blockEntity) {
        return new AABB(blockEntity.getBlockPos()).inflate(0.5D, 1.25D, 0.5D);
    }

    @Override
    public PhysRenderState createRenderState() {
        return new PhysRenderState();
    }

    @Override
    public void extractRenderState(PhysicalMachineBlockEntity be, PhysRenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        state.animTime = gameTime + partialTick;
        state.kind = be.getMachineKind();
        state.active = be.getProgressValue() > 0 || be.getEnergyStored() > 0;
        state.item.clear();

        ItemStack disp = be.getDisplayItem();
        if (disp.isEmpty()) {
            if ("cyclotron".equals(state.kind)) disp = new ItemStack(Items.NETHER_STAR);
            else if ("cryocooler".equals(state.kind)) disp = new ItemStack(Items.BLUE_ICE);
            else if ("electromagnet".equals(state.kind)) disp = new ItemStack(Items.COPPER_INGOT);
        }
        if (!disp.isEmpty()) {
            itemModelResolver.updateForTopItem(state.item, disp, ItemDisplayContext.FIXED, be.getLevel(), null, 0);
        }
    }

    @Override
    public void submit(PhysRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.item.isEmpty() || "photovoltaic_panel".equals(state.kind)) return;
        poseStack.pushPose();
        float bob = Mth.sin(state.animTime * 0.12F) * 0.035F;
        poseStack.translate(0.5F, 1.02F + bob, 0.5F);
        float speed = "cyclotron".equals(state.kind) ? 16.0F : (state.active ? 6.0F : 2.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees((state.animTime * speed) % 360.0F));
        poseStack.scale(0.35F, 0.35F, 0.35F);
        state.item.submit(poseStack, collector, state.active ? FULLBRIGHT : state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }

    public static final class PhysRenderState extends BlockEntityRenderState {
        public float animTime;
        public String kind = "";
        public boolean active;
        public final ItemStackRenderState item = new ItemStackRenderState();
    }
}
