package io.github.soycakes.biomepylons.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import io.github.soycakes.biomepylons.Packets;

/** Asks before a link replaces the one to another pylon of the same type. */
class LinkScreen extends PanelScreen {

    private final Component question;

    LinkScreen(Packets.AskLink packet) {
        super(Component.empty(), packet.pylon(), 206, 74);
        question = packet.question();
    }

    @Override
    protected void init() {
        super.init();
        int half = (panelWidth - 20) / 2;
        addRenderableWidget(Button.builder(Component.translatable("gui.biomepylons.link"), b -> {
            PacketDistributor.sendToServer(new Packets.Link(pylon));
            onClose();
        }).bounds(left + 8, top + 46, half, 20).build());
        addRenderableWidget(
                Button.builder(CommonComponents.GUI_CANCEL, b -> onClose()).bounds(left + 12 + half, top + 46, half, 20).build());
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        g.drawWordWrap(font, question, left + 8, top + 9, panelWidth - 16, INK);
    }

    @Override
    public Component getNarrationMessage() {
        return question;
    }
}
