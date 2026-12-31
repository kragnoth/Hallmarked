package com.kragnoth.hallmarked.menu;

import com.kragnoth.hallmarked.grade.Grade;
import com.kragnoth.hallmarked.grade.Grading;
import com.kragnoth.hallmarked.quality.Equipment;
import com.kragnoth.hallmarked.registry.HMRegistries;
import com.kragnoth.hallmarked.tempering.Offering;
import com.kragnoth.hallmarked.tempering.TemperOutcome;
import com.kragnoth.hallmarked.tempering.Tempering;
import java.util.Map;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** The Ashen Altar's screen: a piece, an offering, the odds, one strike, and the result. Like an anvil, it hands everything back on closing. */
public class AshenAltarMenu extends AbstractContainerMenu {
    public static final int SLOT_PIECE = 0, SLOT_OFFERING = 1, SLOT_RESULT = 2;
    public static final int PIECE_X = 46, PIECE_Y = 37, OFFERING_X = 46, OFFERING_Y = 56, RESULT_X = 111, RESULT_Y = 46;
    public static final int BUTTON_TEMPER = 0;

    private static final int READY = 0, ODDS = 1, OUTCOME = ODDS + TemperOutcome.Effect.values().length;

    private final ContainerLevelAccess access;
    private final Player player;
    private final Container items = new SimpleContainer(3) {
        @Override
        public void setChanged() {
            super.setChanged();
            slotsChanged(this);
        }
    };
    /** Decided by the server: [0] 1 if the hammer can fall, then each effect's chance in tenths of a percent, then the last outcome + 1. */
    private final ContainerData data = new SimpleContainerData(OUTCOME + 1);

    /** Client constructor. */
    public AshenAltarMenu(int id, Inventory inv) {
        this(id, inv, ContainerLevelAccess.NULL);
    }

    public AshenAltarMenu(int id, Inventory inv, ContainerLevelAccess access) {
        super(HMRegistries.ASHEN_ALTAR_MENU.get(), id);
        this.access = access;
        this.player = inv.player;

        // Any gear may go in, so the screen can say what's wrong with a piece the altar refuses.
        addSlot(new Slot(items, SLOT_PIECE, PIECE_X, PIECE_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return Equipment.categoryOf(stack) != null; }
            @Override public int getMaxStackSize() { return 1; }
        });
        addSlot(new Slot(items, SLOT_OFFERING, OFFERING_X, OFFERING_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return Tempering.offeringFor(stack) != null; }
        });
        addSlot(new Slot(items, SLOT_RESULT, RESULT_X, RESULT_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 132 + row * 18));
        for (int col = 0; col < 9; col++)
            addSlot(new Slot(inv, col, 8 + col * 18, 190));
        addDataSlots(data);
    }

    public ItemStack piece() {
        return items.getItem(SLOT_PIECE);
    }

    public ItemStack offering() {
        return items.getItem(SLOT_OFFERING);
    }

    public ItemStack result() {
        return items.getItem(SLOT_RESULT);
    }

    public boolean ready() {
        return data.get(READY) != 0;
    }

    /** Percent chance of an effect for what's on the altar; all 0 while there's nothing to show. */
    public double chance(TemperOutcome.Effect effect) {
        return data.get(ODDS + effect.ordinal()) / 10.0;
    }

    public boolean hasOdds() {
        for (TemperOutcome.Effect e : TemperOutcome.Effect.values()) if (data.get(ODDS + e.ordinal()) > 0) return true;
        return false;
    }

    /** What the altar just did, until something on it changes. */
    @Nullable
    public TemperOutcome outcome() {
        int i = data.get(OUTCOME) - 1;
        var all = Tempering.sortedOutcomes();
        return i >= 0 && i < all.size() ? all.get(i) : null;
    }

    @Override
    public void slotsChanged(Container container) {
        if (!player.level().isClientSide()) refresh(null);
        super.slotsChanged(container);
    }

    private void refresh(@Nullable TemperOutcome done) {
        ItemStack piece = piece();
        Offering offering = Tempering.canTemper(piece) ? Tempering.offeringFor(offering()) : null;
        Map<TemperOutcome.Effect, Double> odds = offering == null ? Map.of() : Tempering.chances(piece, offering);
        for (TemperOutcome.Effect e : TemperOutcome.Effect.values()) {
            data.set(ODDS + e.ordinal(), (int) Math.round(odds.getOrDefault(e, 0.0) * 10));
        }
        data.set(READY, offering != null && offering().getCount() >= offering.count() && result().isEmpty() ? 1 : 0);
        data.set(OUTCOME, done == null ? 0 : Tempering.sortedOutcomes().indexOf(done) + 1);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button != BUTTON_TEMPER) return false;
        if (player.level().isClientSide()) return ready();
        return temper(player);
    }

    /** Server side: takes the offering and the piece, and lays the tempered piece in the result slot. */
    private boolean temper(Player player) {
        if (!Tempering.canTemper(piece()) || !result().isEmpty()) return false;
        Offering offering = Tempering.offeringFor(offering());
        if (offering == null || offering().getCount() < offering.count()) return false;

        ItemStack piece = piece().copy();
        Grade before = Grading.gradeOf(piece);
        TemperOutcome outcome = Tempering.temper(piece, offering, player.getRandom());
        if (outcome == null) return false;
        if (!player.getAbilities().instabuild) items.removeItem(SLOT_OFFERING, offering.count());
        items.setItem(SLOT_PIECE, ItemStack.EMPTY);
        items.setItem(SLOT_RESULT, piece);
        refresh(outcome);

        access.execute((level, pos) -> {
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 24, 0.25, 0.2, 0.25, 0.02);
                sl.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 12, 0.2, 0.3, 0.2, 0.01);
            }
            level.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 1.0F, 0.7F);
        });
        Grade after = Grading.gradeOf(piece);
        if (player instanceof ServerPlayer sp && after != null && after != before && after.announce() != null) {
            Grading.announce(sp, piece, after);
        }
        broadcastChanges();
        return true;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        access.execute((level, pos) -> clearContainer(player, items));
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, HMRegistries.ASHEN_ALTAR.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int start = 3, hotbar = slots.size() - 9, end = slots.size();
        if (index < start) {
            if (!moveItemStackTo(stack, start, end, true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, 0, start, false)) { // each slot takes only what belongs there
            if (index < hotbar ? !moveItemStackTo(stack, hotbar, end, false) : !moveItemStackTo(stack, start, hotbar, false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return original;
    }
}
