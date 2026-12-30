package io.github.soycakes.biomepylons;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import io.github.soycakes.biomepylons.client.Screens;

import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;

public final class Packets {

    /** @param blocked why it can't be picked, if so */
    public record Row(GlobalPos pos, ResourceKey<PylonType> type, Optional<String> name, boolean works, Optional<Component> blocked) {

        static final StreamCodec<RegistryFriendlyByteBuf, Row> CODEC = StreamCodec.composite(GlobalPos.STREAM_CODEC, Row::pos,
                ResourceKey.streamCodec(PylonType.REGISTRY), Row::type, ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), Row::name,
                ByteBufCodecs.BOOL, Row::works, ByteBufCodecs.optional(ComponentSerialization.STREAM_CODEC), Row::blocked, Row::new);
    }

    // To the client: open a screen.

    public record OpenNetwork(BlockPos pylon, List<Row> rows) implements CustomPacketPayload {

        static final Type<OpenNetwork> TYPE = new Type<>(BiomePylons.id("open_network"));
        static final StreamCodec<RegistryFriendlyByteBuf, OpenNetwork> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC,
                OpenNetwork::pylon,
                Row.CODEC.apply(ByteBufCodecs.list()), OpenNetwork::rows, OpenNetwork::new);

        @Override
        public Type<OpenNetwork> type() {
            return TYPE;
        }
    }

    public record AskName(BlockPos pylon, String name) implements CustomPacketPayload {

        static final Type<AskName> TYPE = new Type<>(BiomePylons.id("ask_name"));
        static final StreamCodec<RegistryFriendlyByteBuf, AskName> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, AskName::pylon,
                ByteBufCodecs.STRING_UTF8, AskName::name, AskName::new);

        @Override
        public Type<AskName> type() {
            return TYPE;
        }
    }

    public record AskLink(BlockPos pylon, Component question) implements CustomPacketPayload {

        static final Type<AskLink> TYPE = new Type<>(BiomePylons.id("ask_link"));
        static final StreamCodec<RegistryFriendlyByteBuf, AskLink> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, AskLink::pylon,
                ComponentSerialization.STREAM_CODEC, AskLink::question, AskLink::new);

        @Override
        public Type<AskLink> type() {
            return TYPE;
        }
    }

    // To the server: what was picked there. pylon is always the one the player stands at.

    public record Go(BlockPos pylon, GlobalPos to) implements CustomPacketPayload {

        static final Type<Go> TYPE = new Type<>(BiomePylons.id("go"));
        static final StreamCodec<RegistryFriendlyByteBuf, Go> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Go::pylon,
                GlobalPos.STREAM_CODEC, Go::to, Go::new);

        @Override
        public Type<Go> type() {
            return TYPE;
        }
    }

    public record Rename(BlockPos pylon, String name) implements CustomPacketPayload {

        static final Type<Rename> TYPE = new Type<>(BiomePylons.id("rename"));
        static final StreamCodec<RegistryFriendlyByteBuf, Rename> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Rename::pylon,
                ByteBufCodecs.stringUtf8(NAME_LENGTH), Rename::name, Rename::new);

        @Override
        public Type<Rename> type() {
            return TYPE;
        }
    }

    public record Link(BlockPos pylon) implements CustomPacketPayload {

        static final Type<Link> TYPE = new Type<>(BiomePylons.id("link"));
        static final StreamCodec<RegistryFriendlyByteBuf, Link> CODEC = BlockPos.STREAM_CODEC.map(Link::new, Link::pylon).cast();

        @Override
        public Type<Link> type() {
            return TYPE;
        }
    }

    public static final int NAME_LENGTH = Travel.NAME_LENGTH;

    static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToClient(OpenNetwork.TYPE, OpenNetwork.CODEC, (p, c) -> Screens.open(p));
        r.playToClient(AskName.TYPE, AskName.CODEC, (p, c) -> Screens.open(p));
        r.playToClient(AskLink.TYPE, AskLink.CODEC, (p, c) -> Screens.open(p));
        r.playToServer(Go.TYPE, Go.CODEC, (p, c) -> at(c, p.pylon, (player, pylon) -> Travel.teleport(player, pylon, p.to)));
        r.playToServer(Rename.TYPE, Rename.CODEC, (p, c) -> at(c, p.pylon, (player, pylon) -> Travel.rename(player, pylon, p.name)));
        r.playToServer(Link.TYPE, Link.CODEC, (p, c) -> at(c, p.pylon, Travel::link));
    }

    /** Runs the action if the player really is at that pylon. */
    private static void at(IPayloadContext context, BlockPos pos, BiConsumer<ServerPlayer, PylonBlockEntity> action) {
        if (context.player() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator() &&
                player.canInteractWithBlock(pos, REACH) &&
                player.level().getBlockEntity(pos) instanceof PylonBlockEntity pylon)
            action.accept(player, pylon);
    }

    /** How much further than their arm players may be, as for vanilla's containers. The screens close at the same distance. */
    public static final double REACH = 4;

    private Packets() {}
}
