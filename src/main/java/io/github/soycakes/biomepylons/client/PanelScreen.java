package io.github.soycakes.biomepylons.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import io.github.soycakes.biomepylons.BiomePylons;
import io.github.soycakes.biomepylons.Packets;

/** A small window for one pylon. It closes when the player gets too far from it. */
abstract class PanelScreen extends Screen {

    private static final ResourceLocation PANEL = BiomePylons.id("panel");
    static final int INK = 0xFF404040;

    final BlockPos pylon;
    final int panelWidth, panelHeight;
    int left, top;

    PanelScreen(Component title, BlockPos pylon, int width, int height) {
        super(title);
        this.pylon = pylon;
        panelWidth = width;
        panelHeight = height;
    }

    @Override
    protected void init() {
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
    }

    @Override
    public void tick() {
        if (!minecraft.player.isAlive() || !minecraft.player.canInteractWithBlock(pylon, Packets.REACH)) onClose();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(g);
        g.blitSprite(PANEL, left, top, panelWidth, panelHeight);
        g.drawString(font, title, left + 8, top + 7, INK, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
