package com.kragnoth.hallmarked.client;

import com.kragnoth.hallmarked.Hallmarked;
import com.kragnoth.hallmarked.menu.AshenAltarMenu;
import com.kragnoth.hallmarked.tempering.Offering;
import com.kragnoth.hallmarked.tempering.TemperOutcome;
import com.kragnoth.hallmarked.tempering.Tempering;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Looking down on the altar: its cloth, the slots, the hammer, and what it accepts laid out along the front edge. */
public class AshenAltarScreen extends AbstractContainerScreen<AshenAltarMenu> {
    private static final Identifier BG = Hallmarked.id("textures/gui/ashen_altar.png");

    // Hammer button: sprites at (176,0) lit, (196,0) lit+hover, (216,0) dark.
    private static final int HAMMER_X = 78, HAMMER_Y = 19, HAMMER_SIZE = 20;
    /** The offerings lie along the front edge; a second layer lies behind it. */
    private static final int ROW_X = 22, ROW_Y = 73, ROW_W = 132, BACK_Y = 65;
    /** The slate under the table, two lines tall. */
    private static final int TEXT_X = 9, TEXT_Y = 110, TEXT_W = 158, LINE = 9;

    private static final int TEXT = 0xFFE4DCCB, SOFT = 0xFFB8B0A0, GOOD = 0xFF7BD67B, BAD = 0xFFFF7B7B, ODD = 0xFFD58CFF;

    private final long seed = System.nanoTime();

    public AshenAltarScreen(AshenAltarMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 214);
        titleLabelY = 4;
    }

    @Override
    protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        super.extractRenderState(g, mouseX, mouseY, partial); // includes the slot tooltips
        if (overHammer(mouseX, mouseY)) {
            g.setTooltipForNextFrame(font, font.split(hammerTip(), 180), mouseX, mouseY);
            return;
        }
        List<OfferingPile.Spot> pile = pile();
        for (int i = pile.size() - 1; i >= 0; i--) { // the one on top wins
            if (!isHovering(x(pile.get(i)), y(pile.get(i)), 16, 16, mouseX, mouseY) || hoveredSlot != null) continue;
            List<Component> tip = offeringTip(pile.get(i).offering());
            int hidden = Tempering.offerings().size() - pile.size();
            if (hidden > 0) tip.add(Component.translatable("gui.hallmarked.altar.more", hidden).withColor(SOFT & 0xFFFFFF));
            g.setComponentTooltipForNextFrame(font, tip, mouseX, mouseY);
            break;
        }
    }

    private Component hammerTip() {
        if (menu.ready()) return Component.translatable("gui.hallmarked.altar.strike");
        if (!menu.result().isEmpty()) return Component.translatable("gui.hallmarked.altar.take");
        String no = Tempering.refusal(menu.piece());
        if (no != null) return Component.translatable(no);
        Offering offering = Tempering.offeringFor(menu.offering());
        if (!menu.piece().isEmpty() && offering != null) return Component.translatable("gui.hallmarked.altar.needs", offering.label());
        return Component.translatable("gui.hallmarked.altar.empty");
    }

    /** The cheat hint: what it costs and its usual odds. */
    private static List<Component> offeringTip(Offering offering) {
        List<Component> tip = new ArrayList<>();
        tip.add(offering.label());
        for (var e : Tempering.chances(offering, 0).entrySet()) {
            if (e.getValue() > 0) tip.add(odds(e.getKey(), e.getValue()));
        }
        return tip;
    }

    private static MutableComponent odds(TemperOutcome.Effect effect, double chance) {
        return Component.literal(Tempering.percent(chance) + " ").append(Component.translatable("gui.hallmarked.altar." + effect.key()))
                .withColor(color(effect) & 0xFFFFFF);
    }

    /** What lies on the cloth. Chosen once per visit, so nothing moves under the mouse. */
    private List<OfferingPile.Spot> pile() {
        return OfferingPile.lay(OfferingPile.pick(Tempering.offerings(), seed));
    }

    private static int x(OfferingPile.Spot s) {
        return Math.round(ROW_X + s.x() * ROW_W) - 8;
    }

    private static int y(OfferingPile.Spot s) {
        return s.back() ? BACK_Y : ROW_Y;
    }

    /** An offering's item, at the count it costs; one that takes several items cycles through them. */
    static ItemStack icon(Offering offering) {
        List<ItemStack> stacks = offering.stacks();
        return stacks.isEmpty() ? ItemStack.EMPTY : stacks.get((int) (net.minecraft.util.Util.getMillis() / 1000 % stacks.size()));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
		super.extractBackground(g, mouseX, mouseY, partial); // 26.1: the dimmed world behind the GUI
        g.blit(RenderPipelines.GUI_TEXTURED, BG, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
        for (OfferingPile.Spot spot : pile()) {
            ItemStack icon = icon(spot.offering());
            int x = leftPos + x(spot), y = topPos + y(spot);
            g.fill(x + 2, y + 14, x + 15, y + 16, 0x40000000);
            g.pose().pushMatrix();
            g.pose().rotateAbout((float) Math.toRadians(spot.turn()), x + 8, y + 8);
            g.fakeItem(icon, x, y);
            g.pose().popMatrix();
            g.itemDecorations(font, icon, x, spot.back() ? y - 8 : y); // above what covers it
        }
        int u = !menu.ready() ? 216 : overHammer(mouseX, mouseY) ? 196 : 176;
        g.blit(RenderPipelines.GUI_TEXTURED, BG, leftPos + HAMMER_X, topPos + HAMMER_Y, u, 0, HAMMER_SIZE, HAMMER_SIZE, 256, 256);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, titleLabelX, titleLabelY, 0xFFD9C7A6, true);

        TemperOutcome outcome = menu.outcome();
        String no = Tempering.refusal(menu.piece());
        if (outcome != null) {
            write(g, Component.translatable(outcome.name()), color(outcome.effect()));
        } else if (no != null) {
            write(g, Component.translatable(no), BAD);
        } else if (menu.hasOdds()) {
            Offering offering = Tempering.offeringFor(menu.offering());
            if (!menu.ready() && menu.result().isEmpty() && offering != null) {
                write(g, Component.translatable("gui.hallmarked.altar.needs", offering.label()), BAD);
                return;
            }
            int i = 0;
            for (TemperOutcome.Effect e : TemperOutcome.Effect.values()) {
                double chance = menu.chance(e);
                if (chance <= 0) continue;
                // Two columns have no room for decimals; they only matter on small chances.
                g.text(font, odds(e, chance >= 10 ? Math.round(chance) : chance), TEXT_X + i % 2 * (TEXT_W / 2 + 2), TEXT_Y + i / 2 * LINE, -1, false);
                i++;
            }
        } else {
            boolean piece = !menu.piece().isEmpty();
            write(g, Component.translatable(piece ? "gui.hallmarked.altar.add" : "gui.hallmarked.altar.empty"), piece ? TEXT : SOFT);
        }
    }

    private void write(GuiGraphicsExtractor g, Component text, int color) {
        int y = TEXT_Y;
        for (var line : font.split(text, TEXT_W)) {
            g.text(font, line, TEXT_X, y, color, false);
            y += LINE;
        }
    }

    private static int color(TemperOutcome.Effect effect) {
        return switch (effect) {
            case ASCEND -> GOOD;
            case FORBIDDEN -> ODD;
            case FLAW -> BAD;
            case NOTHING -> SOFT;
        };
    }

    private boolean overHammer(double mx, double my) {
        return isHovering(HAMMER_X, HAMMER_Y, HAMMER_SIZE, HAMMER_SIZE, mx, my);
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && overHammer(event.x(), event.y()) && menu.ready() && minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, AshenAltarMenu.BUTTON_TEMPER);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }
}
