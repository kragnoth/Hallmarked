package com.kragnoth.hallmarked.tempering;

import com.kragnoth.hallmarked.grade.Grade;
import com.kragnoth.hallmarked.grade.Grading;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Ashen Altar. Hold a graded piece in your main hand and an {@link Offering} in your off hand, then use the
 * altar. The offering is consumed and the piece is tempered: sometimes better, sometimes worse, always locked.
 * Better offerings buy better odds. Used any other way, the altar says what it wants.
 */
public class AshenAltarBlock extends Block {
    private static final VoxelShape SHAPE = Shapes.or(box(1, 0, 1, 15, 4, 15), box(3, 4, 3, 13, 11, 13), box(0, 11, 0, 16, 14, 16));

    public AshenAltarBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).sound(SoundType.POLISHED_DEEPSLATE)
                .strength(3.0F, 9.0F).requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 5));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        ItemStack paid = player.getOffhandItem();
        if (!Tempering.canTemper(stack)) {
            // Stay out of the way when the off hand holds something else, e.g. a torch to place.
            String why = Tempering.refusal(stack);
            if (why == null || (!paid.isEmpty() && Tempering.offeringFor(paid) == null)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (!level.isClientSide) say(player, Component.translatable(why));
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        Offering offering = Tempering.offeringFor(paid);
        if (offering == null || paid.getCount() < offering.count()) {
            if (!level.isClientSide) {
                say(player, offering == null ? Component.translatable("hallmarked.tempering.need_catalyst", offeringList())
                        : Component.translatable("hallmarked.tempering.need_more", offering.label(), paid.getCount()));
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;

        Grade before = Grading.gradeOf(stack);
        TemperOutcome outcome = Tempering.temper(stack, offering, level.getRandom());
        if (outcome == null) return ItemInteractionResult.FAIL;
        if (!player.getAbilities().instabuild) paid.shrink(offering.count());

        ServerLevel sl = (ServerLevel) level;
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 24, 0.25, 0.2, 0.25, 0.02);
        sl.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 12, 0.2, 0.3, 0.2, 0.01);
        level.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 1.0F, 0.7F);

        player.displayClientMessage(Component.translatable(outcome.name()).withStyle(ChatFormatting.DARK_RED), true);
        Grade after = Grading.gradeOf(stack);
        if (player instanceof ServerPlayer sp && after != null && after != before && after.announce() != null) {
            Grading.announce(sp, stack, after);
        }
        return ItemInteractionResult.CONSUME;
    }

    /** Empty-handed: say how it works. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide) say(player, Component.translatable("hallmarked.tempering.how"));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void say(Player player, Component text) {
        player.displayClientMessage(text.copy().withStyle(ChatFormatting.GRAY), true);
    }

    /** "8x Amethyst Shard, 4x Blaze Powder, ..." */
    private static Component offeringList() {
        MutableComponent out = Component.empty();
        List<Offering> all = Tempering.offerings();
        for (int i = 0; i < Math.min(5, all.size()); i++) {
            if (i > 0) out.append(", ");
            out.append(all.get(i).label());
        }
        if (all.size() > 5) out.append(", ...");
        return out;
    }
}
