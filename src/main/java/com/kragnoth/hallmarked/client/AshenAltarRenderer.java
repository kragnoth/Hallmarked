package com.kragnoth.hallmarked.client;

import com.kragnoth.hallmarked.tempering.AshenAltarBlock;
import com.kragnoth.hallmarked.tempering.AshenAltarBlockEntity;
import com.kragnoth.hallmarked.tempering.Tempering;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Lays what the altar accepts on its cloth, in a row along the front, as its screen does. */
public class AshenAltarRenderer implements BlockEntityRenderer<AshenAltarBlockEntity, AshenAltarRenderer.State> {
    private final ItemModelResolver items;

    public static class State extends BlockEntityRenderState {
        float yaw;
        List<OfferingPile.Spot> pile = List.of();
        final List<ItemStackRenderState> models = new ArrayList<>();
    }

    public AshenAltarRenderer(BlockEntityRendererProvider.Context ctx) {
        this.items = ctx.itemModelResolver();
    }

    @Override
    public int getViewDistance() {
        return 24;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(AshenAltarBlockEntity be, State state, float partial, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(be, state, partial, camera, breaking);
        // With too many to show, each altar changes its selection every half minute.
        long now = be.getLevel() == null ? 0 : be.getLevel().getGameTime() / 600;
        state.yaw = 180 - be.getBlockState().getValue(AshenAltarBlock.FACING).toYRot();
        state.pile = OfferingPile.lay(OfferingPile.pick(Tempering.offerings(), be.getBlockPos().asLong() * 31 + now));
        state.models.clear();
        for (int i = 0; i < state.pile.size(); i++) {
            ItemStackRenderState model = new ItemStackRenderState();
            items.updateForTopItem(model, AshenAltarScreen.icon(state.pile.get(i).offering()), ItemDisplayContext.FIXED, be.getLevel(), null, i);
            state.models.add(model);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        List<OfferingPile.Spot> pile = state.pile;
        if (pile.isEmpty()) return;
        float size = pile.size() <= 4 ? 0.21F : 0.19F;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(state.yaw));
        for (int i = 0; i < pile.size(); i++) {
            OfferingPile.Spot spot = pile.get(i);
            pose.pushPose();
            // Each one a hair higher than the last, so overlapping items don't flicker; the back layer leans on the front.
            pose.translate((0.5F - spot.x()) * 0.72F, 0.905 + i * 0.002 + (spot.back() ? 0.02 : 0), spot.back() ? -0.12 : -0.24);
            pose.mulPose(Axis.YP.rotationDegrees(spot.turn() == 0 ? (i % 2 == 0 ? 8 : -10) : spot.turn() * 1.5F));
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(size, size, size);
            state.models.get(i).submit(pose, out, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.popPose();
    }
}
