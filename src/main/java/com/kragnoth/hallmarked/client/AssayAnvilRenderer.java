package com.kragnoth.hallmarked.client;

import com.kragnoth.hallmarked.block.AssayAnvilBlock;
import com.kragnoth.hallmarked.block.AssayAnvilBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.level.Level;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.phys.Vec3;

/** Lays the equipment and the material flat on the anvil's working face. */
public class AssayAnvilRenderer implements BlockEntityRenderer<AssayAnvilBlockEntity, AssayAnvilRenderer.State> {
	private final ItemModelResolver itemModelResolver;

	/** Render state. modkit port draft: the block entity is kept so the converted body runs as before; move what
	 * submit reads into fields filled in extractRenderState to finish the 26.1.2 split. */
	public static class State extends BlockEntityRenderState {
		public @Nullable AssayAnvilBlockEntity be;
		public float partialTicks;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(AssayAnvilBlockEntity be, State renderState, float partialTicks, Vec3 cameraPosition,
		ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
		BlockEntityRenderer.super.extractRenderState(be, renderState, partialTicks, cameraPosition, breakProgress);
		State state = renderState;
		state.be = be;
		state.partialTicks = partialTicks;
	}

    public AssayAnvilRenderer(BlockEntityRendererProvider.Context ctx) {
		this.itemModelResolver = ctx.itemModelResolver();
    }

    @Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector buffers, CameraRenderState camera) {
		AssayAnvilBlockEntity be = state.be;
		if (be == null)
			return;
		float partial = state.partialTicks;
		int light = state.lightCoords;
		int overlay = OverlayTexture.NO_OVERLAY;

        float yaw = -be.getBlockState().getValue(AssayAnvilBlock.FACING).toYRot();

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));

        draw(be, be.items().getStackInSlot(AssayAnvilBlockEntity.SLOT_EQUIPMENT), -0.12, 0.05, 200F, pose, buffers, light, overlay);
        draw(be, be.items().getStackInSlot(AssayAnvilBlockEntity.SLOT_MATERIAL), 0.26, -0.2, 35F, pose, buffers, light, overlay);

        pose.popPose();
    }

    private void draw(AssayAnvilBlockEntity be, ItemStack stack, double x, double z, float spin,
                      PoseStack pose, SubmitNodeCollector buffers, int light, int overlay) {
        if (stack.isEmpty()) return;
        pose.pushPose();
        pose.translate(x, 1.01, z);
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.scale(0.45F, 0.45F, 0.45F);
        submitItem(stack, ItemDisplayContext.FIXED, light, overlay, pose, buffers, be.getLevel(), (int) be.getBlockPos().asLong());
        pose.popPose();
    }

	private ItemStackRenderState resolveItem(ItemStack stack, ItemDisplayContext context, @Nullable Level level) {
		ItemStackRenderState item = new ItemStackRenderState();
		itemModelResolver.updateForTopItem(item, stack, context, level, null, 0);
		return item;
	}

	private void submitItem(ItemStack stack, ItemDisplayContext context, int light, int overlay, PoseStack ms,
		SubmitNodeCollector collector, @Nullable Level level, int seed) {
		ItemStackRenderState item = new ItemStackRenderState();
		itemModelResolver.updateForTopItem(item, stack, context, level, null, seed);
		item.submit(ms, collector, light, overlay, 0);
	}

}
