package io.github.soycakes.biomepylons.client;

import net.minecraft.client.Minecraft;

import io.github.soycakes.biomepylons.Packets;

/** Opens what the server asks for. */
public final class Screens {

    public static void open(Packets.OpenNetwork packet) {
        Minecraft.getInstance().setScreen(new NetworkScreen(packet));
    }

    public static void open(Packets.AskName packet) {
        Minecraft.getInstance().setScreen(new RenameScreen(packet));
    }

    public static void open(Packets.AskLink packet) {
        Minecraft.getInstance().setScreen(new LinkScreen(packet));
    }

    private Screens() {}
}
