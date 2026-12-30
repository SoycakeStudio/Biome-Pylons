package io.github.soycakes.biomepylons;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringUtil;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.network.PacketDistributor;

import io.github.soycakes.biomepylons.PylonNetwork.Node;
import io.github.soycakes.biomepylons.PylonType.Status;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** What players do with pylons. Server thread only; everything a client asks for is checked here again. */
final class Travel {

    /** Longest name a pylon can have, as in an anvil it fits on one line. */
    static final int NAME_LENGTH = 32;
    /** Where to land around a pylon. */
    private static final List<BlockPos> LANDINGS = BlockPos.betweenClosedStream(-3, -2, -3, 3, 2, 3).map(BlockPos::immutable)
            .filter(p -> p.getX() != 0 || p.getZ() != 0).toList();

    /** Right-click: links the pylon if it must be, otherwise shows the network. */
    static void use(ServerPlayer player, PylonBlockEntity pylon) {
        Status status = pylon.refresh();
        if (status != Status.WORKS) {
            say(player, PylonNetwork.reason(pylon.type(), status));
            return;
        }
        PylonNetwork net = PylonNetwork.get(player.server);
        Node here = net.node(pylon.where());
        if (Config.mustLink() && !net.linked(player.getUUID(), here.pos())) {
            Node rival = net.rival(player.getUUID(), here);
            if (rival == null) link(player, pylon);
            else PacketDistributor.sendToPlayer(player, new Packets.AskLink(pylon.getBlockPos(), rival.name().isPresent() ?
                    BiomePylons.text("ask_link_named", BiomePylons.name(here.type()), rival.display()) :
                    BiomePylons.text("ask_link", BiomePylons.name(here.type()))));
            return;
        }
        PacketDistributor.sendToPlayer(player, new Packets.OpenNetwork(pylon.getBlockPos(), rows(player, net, here)));
    }

    /** The pylons to pick from: dormant ones last, then this dimension first, then the nearest first. */
    static List<Packets.Row> rows(ServerPlayer player, PylonNetwork net, Node here) {
        return net.all().stream()
                .filter(n -> !n.pos().equals(here.pos()) && (!Config.mustLink() || net.linked(player.getUUID(), n.pos())))
                .sorted(Comparator.<Node, Boolean>comparing(n -> n.status() != Status.WORKS)
                        .thenComparing(n -> n.pos().dimension() != here.pos().dimension())
                        .thenComparing(n -> n.pos().dimension().location()).thenComparing(n -> n.pos().pos().distSqr(here.pos().pos())))
                .map(n -> new Packets.Row(n.pos(), n.type(), n.name(), n.status() == Status.WORKS, blocked(here, n))).toList();
    }

    /** Why the network can't take anyone there, as far as it knows without loading the place. */
    private static Optional<Component> blocked(Node from, Node to) {
        if (to.status() != Status.WORKS) return Optional.of(PylonNetwork.reason(to.type(), to.status()));
        return Config.OTHER_DIMENSIONS.get() || from.pos().dimension() == to.pos().dimension() ? Optional.empty() :
                Optional.of(BiomePylons.text("no_dimensions"));
    }

    static void link(ServerPlayer player, PylonBlockEntity pylon) {
        if (!Config.mustLink() || pylon.refresh() != Status.WORKS) return;
        PylonNetwork net = PylonNetwork.get(player.server);
        Node node = net.node(pylon.where()), rival = net.rival(player.getUUID(), node);
        net.link(player.getUUID(), node);
        if (rival == null) say(player, BiomePylons.text("linked", node.display()));
        else if (rival.name().isEmpty()) say(player, BiomePylons.text("swapped", node.display(), BiomePylons.name(node.type())));
        else say(player, BiomePylons.text("swapped_named", node.display(), BiomePylons.name(node.type()), rival.display()));
    }

    static void askName(ServerPlayer player, PylonBlockEntity pylon) {
        if (player.mayBuild())
            PacketDistributor.sendToPlayer(player, new Packets.AskName(pylon.getBlockPos(), pylon.getName().getString()));
    }

    static void rename(ServerPlayer player, PylonBlockEntity pylon, String name) {
        String clean = StringUtil.filterText(name);
        if (player.mayBuild() && clean.length() <= NAME_LENGTH) pylon.rename(clean);
    }

    /** Returns whether the player went. */
    static boolean teleport(ServerPlayer player, PylonBlockEntity from, GlobalPos to) {
        PylonNetwork net = PylonNetwork.get(player.server);
        Status here = from.refresh();
        if (here != Status.WORKS) return say(player, PylonNetwork.reason(from.type(), here));
        Node known = net.node(to);
        if (known == null) return say(player, BiomePylons.text("gone_unknown"));
        if (to.equals(from.where()) ||
                Config.mustLink() && !(net.linked(player.getUUID(), from.where()) && net.linked(player.getUUID(), to)))
            return false;
        if (!Config.OTHER_DIMENSIONS.get() && to.dimension() != from.where().dimension())
            return say(player, BiomePylons.text("no_dimensions"));

        PylonBlockEntity target = net.pylonAt(player.server, to);
        if (target == null) return say(player, BiomePylons.text("gone", known.display()));
        if (target.refresh() != Status.WORKS) return say(player, BiomePylons.text("dormant", target.getName()));
        ServerLevel level = (ServerLevel) target.getLevel();
        Vec3 spot = landing(level, to.pos(), target.getBlockState().getValue(PylonBlock.FACING));
        if (spot == null) return say(player, BiomePylons.text("no_landing", target.getName()));

        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1, 1);
        if (!player.teleportTo(level, spot.x, spot.y, spot.z, Set.of(), player.getYRot(), player.getXRot())) return false;
        player.resetFallDistance();
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1, 1);
        return true;
    }

    /** The best safe spot that isn't behind a wall, or else the best one that is. */
    @Nullable
    static Vec3 landing(ServerLevel level, BlockPos pylon, Direction front) {
        Vec3 crystal = Vec3.atBottomCenterOf(pylon).add(0, 1.25, 0), hidden = null;
        for (BlockPos offset : LANDINGS.stream().sorted(Comparator.comparingDouble(p -> cost(p, front))).toList()) {
            Vec3 spot = DismountHelper.findSafeDismountLocation(EntityType.PLAYER, level, pylon.offset(offset), true);
            // That only looks at what the feet touch; this keeps the head out of lava and fire too.
            if (spot != null && level.getBlockStates(EntityType.PLAYER.getDimensions().makeBoundingBox(spot))
                    .noneMatch(EntityType.PLAYER::isBlockDangerous)) {
                Vec3 eyes = spot.add(0, EntityType.PLAYER.getDimensions().eyeHeight(), 0);
                if (level.clip(new ClipContext(crystal, eyes, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()))
                        .getType() == HitResult.Type.MISS)
                    return spot;
                if (hidden == null) hidden = spot;
            }
        }
        return hidden;
    }

    /** Lower is better: two blocks away, because some stands are wider than their block, at the same height and in front. */
    private static double cost(BlockPos offset, Direction front) {
        double away = Math.hypot(offset.getX(), offset.getZ());
        double ahead = (offset.getX() * front.getStepX() + offset.getZ() * front.getStepZ()) / away;
        return Math.abs(away - 2) + 1.5 * Math.abs(offset.getY()) - 0.5 * ahead;
    }

    private static boolean say(ServerPlayer player, Component message) {
        player.displayClientMessage(message, true);
        return false;
    }

    private Travel() {}
}
