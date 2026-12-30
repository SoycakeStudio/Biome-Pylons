package io.github.soycakes.biomepylons.client;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.navigation.CommonInputs;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import io.github.soycakes.biomepylons.Packets;
import org.lwjgl.glfw.GLFW;

class RenameScreen extends PanelScreen {

    private String name;
    private EditBox box;

    RenameScreen(Packets.AskName packet) {
        super(Component.translatable("gui.biomepylons.rename"), packet.pylon(), 206, 72);
        name = packet.name();
    }

    @Override
    protected void init() {
        super.init();
        box = new EditBox(font, left + 8, top + 20, panelWidth - 16, 18, title);
        box.setMaxLength(Packets.NAME_LENGTH);
        box.setValue(name);
        box.setResponder(value -> name = value); // survives a resized window
        addRenderableWidget(box);
        int half = (panelWidth - 20) / 2;
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> done()).bounds(left + 8, top + 44, half, 20).build());
        addRenderableWidget(
                Button.builder(CommonComponents.GUI_CANCEL, b -> onClose()).bounds(left + 12 + half, top + 44, half, 20).build());
    }

    @Override
    protected void setInitialFocus() {
        setInitialFocus(box);
    }

    private void done() {
        PacketDistributor.sendToServer(new Packets.Rename(pylon, name));
        onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (getFocused() == box && CommonInputs.selected(key) && key != GLFW.GLFW_KEY_SPACE) {
            done();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }
}
