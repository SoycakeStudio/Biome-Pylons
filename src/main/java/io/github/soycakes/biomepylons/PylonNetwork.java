package io.github.soycakes.biomepylons;

import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.soycakes.biomepylons.PylonType.Status;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Every pylon of the world and who linked which, saved with the overworld. It knows pylons in unloaded chunks as they last were. */
class PylonNetwork extends SavedData {

    /** @param placer unused so far; here so that private pylons can be added later without losing whose they are */
    record Node(GlobalPos pos, ResourceKey<PylonType> type, Optional<String> name, Status status, Optional<UUID> placer) {

        static final Codec<Node> CODEC = RecordCodecBuilder.create(i -> i.group(
                GlobalPos.CODEC.fieldOf("pos").forGetter(Node::pos),
                ResourceKey.codec(PylonType.REGISTRY).fieldOf("type").forGetter(Node::type),
                Codec.STRING.optionalFieldOf("name").forGetter(Node::name),
                Codec.STRING.xmap(Status::valueOf, Status::name).fieldOf("status").forGetter(Node::status),
                UUIDUtil.CODEC.optionalFieldOf("placer").forGetter(Node::placer)).apply(i, Node::new));

        Component display() {
            return name.<Component>map(Component::literal).orElseGet(() -> BiomePylons.name(type));
        }
    }

    private static final Codec<Map<UUID, List<GlobalPos>>> LINKS = Codec.unboundedMap(UUIDUtil.STRING_CODEC, GlobalPos.CODEC.listOf());

    private final Map<GlobalPos, Node> nodes = new LinkedHashMap<>();
    private final Map<UUID, Set<GlobalPos>> links = new HashMap<>();

    static PylonNetwork get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(PylonNetwork::new, PylonNetwork::load), BiomePylons.ID);
    }

    /** "Forest Pylon can't be used in this biome!" */
    static Component reason(ResourceKey<PylonType> type, Status status) {
        return BiomePylons.text(switch (status) {
            case DEPTH -> "wrong_depth";
            case DIMENSION -> "wrong_dimension";
            default -> "wrong_biome";
        }, BiomePylons.name(type));
    }

    Collection<Node> all() {
        return nodes.values();
    }

    @Nullable
    Node node(GlobalPos pos) {
        return nodes.get(pos);
    }

    void put(GlobalPos pos, ResourceKey<PylonType> type, Optional<String> name, Status status) {
        Node old = nodes.get(pos), node = new Node(pos, type, name, status, old == null ? Optional.empty() : old.placer);
        if (!node.equals(old)) {
            nodes.put(pos, node);
            setDirty();
        }
    }

    void setPlacer(GlobalPos pos, UUID player) {
        nodes.computeIfPresent(pos, (p, n) -> new Node(p, n.type, n.name, n.status, Optional.of(player)));
        setDirty();
    }

    void remove(GlobalPos pos) {
        nodes.remove(pos);
        links.values().forEach(set -> set.remove(pos));
        setDirty();
    }

    /** How many pylons of a type there are. At the limit it looks at each one, so that a lost one can't block its type for good. */
    int count(MinecraftServer server, ResourceKey<PylonType> type, int limit) {
        List<Node> found = new ArrayList<>(nodes.values().stream().filter(n -> n.type.equals(type)).toList());
        if (found.size() >= limit) found.removeIf(n -> pylonAt(server, n.pos) == null);
        return found.size();
    }

    /** Loads the chunk if it must. A pylon that is no longer there is forgotten. */
    @Nullable
    PylonBlockEntity pylonAt(MinecraftServer server, GlobalPos pos) {
        ServerLevel level = server.getLevel(pos.dimension());
        if (level != null && level.getBlockEntity(pos.pos()) instanceof PylonBlockEntity pylon) return pylon;
        remove(pos);
        return null;
    }

    boolean linked(UUID player, GlobalPos pos) {
        return links.getOrDefault(player, Set.of()).contains(pos);
    }

    /** The pylon of the same type this player would lose by linking this one, if the config allows only one. */
    @Nullable
    Node rival(UUID player, Node node) {
        if (!Config.ONE_LINK_PER_TYPE.get()) return null;
        return links.getOrDefault(player, Set.of()).stream().map(nodes::get)
                .filter(n -> n != null && n.type.equals(node.type) && !n.pos.equals(node.pos)).findFirst().orElse(null);
    }

    void link(UUID player, Node node) {
        Set<GlobalPos> mine = links.computeIfAbsent(player, p -> new HashSet<>());
        if (Config.ONE_LINK_PER_TYPE.get()) mine.removeIf(p -> nodes.get(p) == null || nodes.get(p).type.equals(node.type));
        mine.add(node.pos);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("pylons", Node.CODEC.listOf().encodeStart(NbtOps.INSTANCE, List.copyOf(nodes.values())).getOrThrow());
        Map<UUID, List<GlobalPos>> lists = new HashMap<>();
        links.forEach((player, set) -> lists.put(player, List.copyOf(set)));
        tag.put("links", LINKS.encodeStart(NbtOps.INSTANCE, lists).getOrThrow());
        return tag;
    }

    static PylonNetwork load(CompoundTag tag, HolderLookup.Provider registries) {
        PylonNetwork net = new PylonNetwork();
        Node.CODEC.listOf().parse(NbtOps.INSTANCE, tag.get("pylons")).resultOrPartial(LogUtils.getLogger()::error)
                .ifPresent(list -> list.forEach(n -> net.nodes.put(n.pos, n)));
        LINKS.parse(NbtOps.INSTANCE, tag.get("links")).resultOrPartial(LogUtils.getLogger()::error)
                .ifPresent(map -> map.forEach((player, list) -> net.links.put(player, new HashSet<>(list))));
        return net;
    }
}
