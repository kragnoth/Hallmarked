package com.kragnoth.hallmarked.client;

import com.kragnoth.hallmarked.tempering.AshenAltarBlock;
import com.kragnoth.hallmarked.tempering.AshenAltarBlockEntity;
import com.kragnoth.hallmarked.tempering.Tempering;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Lays what the altar accepts on its cloth, in a row along the front, as its screen does. */
public class AshenAltarRenderer implements BlockEntityRenderer<AshenAltarBlockEntity> {
    private final ItemRenderer items;

    public AshenAltarRenderer(BlockEntityRendererProvider.Context ctx) {
        this.items = ctx.getItemRenderer();
    }

    @Override
    public int getViewDistance() {
        return 24;
    }

    @Override
    public void render(AshenAltarBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        // With too many to show, each altar changes its selection every half minute.
        long now = be.getLevel() == null ? 0 : be.getLevel().getGameTime() / 600;
        List<OfferingPile.Spot> pile = OfferingPile.lay(OfferingPile.pick(Tempering.offerings(), be.getBlockPos().asLong() * 31 + now));
        if (pile.isEmpty()) return;
        float size = pile.size() <= 4 ? 0.21F : 0.19F;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - be.getBlockState().getValue(AshenAltarBlock.FACING).toYRot()));
        for (int i = 0; i < pile.size(); i++) {
            OfferingPile.Spot spot = pile.get(i);
            ItemStack stack = AshenAltarScreen.icon(spot.offering());
            if (stack.isEmpty()) continue;
            pose.pushPose();
            // Each one a hair higher than the last, so overlapping items don't flicker; the back layer leans on the front.
            pose.translate((0.5F - spot.x()) * 0.72F, 0.905 + i * 0.002 + (spot.back() ? 0.02 : 0), spot.back() ? -0.12 : -0.24);
            pose.mulPose(Axis.YP.rotationDegrees(spot.turn() == 0 ? (i % 2 == 0 ? 8 : -10) : spot.turn() * 1.5F));
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(size, size, size);
            items.renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, pose, buffers, be.getLevel(), i);
            pose.popPose();
        }
        pose.popPose();
    }
}
