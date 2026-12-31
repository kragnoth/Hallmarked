package com.kragnoth.hallmarked.client;

import net.minecraft.client.renderer.RenderPipelines;
import com.kragnoth.hallmarked.Hallmarked;
import com.kragnoth.hallmarked.menu.AssayAnvilMenu;
import com.kragnoth.hallmarked.network.ReforgePayload;
import com.kragnoth.hallmarked.quality.SettingRight;
import com.kragnoth.hallmarked.registry.HMRegistries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

public class AssayAnvilScreen extends AbstractContainerScreen<AssayAnvilMenu> {
    private static final Identifier BG = Hallmarked.id("textures/gui/assay_anvil.png");

    // Hammer button: lives in the panel, sprites at (176,0) lit, (196,0) lit+hover, (216,0) dark.
    private static final int HAMMER_X = 104, HAMMER_Y = 34, HAMMER_SIZE = 20;

    public AssayAnvilScreen(AssayAnvilMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, 176, 166); // 26.1.2: image size is final, set through the constructor
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        super.extractRenderState(g, mouseX, mouseY, partial); // 26.1.2: includes the slot tooltips
        if (overHammer(mouseX, mouseY)) {
            Component tip = switch (menu.action()) {
                case AssayAnvilMenu.ACTION_APPRAISE -> Component.translatable("gui.hallmarked.appraise");
                case AssayAnvilMenu.ACTION_REFORGE -> Component.translatable("gui.hallmarked.reforge");
                case AssayAnvilMenu.ACTION_SET_RIGHT -> Component.translatable("gui.hallmarked.set_right");
                default -> Component.translatable(unavailable());
            };
            g.setTooltipForNextFrame(font, tip, mouseX, mouseY);
        }
    }

    /** Why the hammer is dark, when there's something more useful to say than "put things in". */
    private String unavailable() {
        var piece = menu.equipment();
        if (!piece.isEmpty()) {
            if (piece.getOrDefault(HMRegistries.TEMPERED.get(), false)) return "gui.hallmarked.tempered";
            if (menu.material().is(SettingRight.MATERIALS)) return "gui.hallmarked.set_right.sound";
            if (menu.material().isEmpty() && SettingRight.needed(piece)) return "gui.hallmarked.set_right.needs";
        }
        return "gui.hallmarked.reforge.unavailable";
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        super.extractBackground(g, mouseX, mouseY, partial); // 26.1.2: the dimmed world behind the GUI
        g.blit(RenderPipelines.GUI_TEXTURED, BG, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
        int u = !menu.canReforge() ? 216 : overHammer(mouseX, mouseY) ? 196 : 176;
        g.blit(RenderPipelines.GUI_TEXTURED, BG, leftPos + HAMMER_X, topPos + HAMMER_Y, u, 0, HAMMER_SIZE, HAMMER_SIZE, 256, 256);
    }

    /** Light parchment text: the dark wood panel swallows vanilla's 0x404040. */
    private static final int LABEL_COLOR = 0xFFD9C7A6;

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, titleLabelX, titleLabelY, LABEL_COLOR, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, LABEL_COLOR, false);
    }

    private boolean overHammer(double mx, double my) {
        return mx >= leftPos + HAMMER_X && mx < leftPos + HAMMER_X + HAMMER_SIZE
                && my >= topPos + HAMMER_Y && my < topPos + HAMMER_Y + HAMMER_SIZE;
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && overHammer(event.x(), event.y()) && menu.canReforge()) {
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new ReforgePayload(menu.containerId));
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }
}
