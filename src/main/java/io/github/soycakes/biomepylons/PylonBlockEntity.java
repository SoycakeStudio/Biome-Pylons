package io.github.soycakes.biomepylons;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Nameable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

import io.github.soycakes.biomepylons.PylonType.Status;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class PylonBlockEntity extends BlockEntity implements Nameable {

    /** The stand this pylon is drawn with. */
    public static final ModelProperty<ResourceLocation> STAND = new ModelProperty<>();

    private ResourceKey<PylonType> type = BiomePylons.FOREST;
    @Nullable
    private Component customName;
    private boolean works;
    private boolean checked;

    // Client only: how awake the crystal looks, 0 to 1, and how far it has turned.
    private float glow = -1, oldGlow, turn, oldTurn;

    PylonBlockEntity(BlockPos pos, BlockState state) {
        super(BiomePylons.BLOCK_ENTITY.get(), pos, state);
    }

    public ResourceKey<PylonType> type() {
        return type;
    }

    GlobalPos where() {
        return GlobalPos.of(level.dimension(), worldPosition.immutable());
    }

    @Override
    public Component getName() {
        return customName != null ? customName : BiomePylons.name(type);
    }

    @Nullable
    @Override
    public Component getCustomName() {
        return customName;
    }

    /** Blank or the type's own name takes the name off. */
    void rename(String name) {
        customName = name.isBlank() || name.equals(BiomePylons.name(type).getString()) ? null : Component.literal(name.strip());
        changed();
        refresh();
    }

    private void changed() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Checks the biome again and tells the network. Server only. */
    Status refresh() {
        ServerLevel server = (ServerLevel) level;
        PylonType def = server.registryAccess().registryOrThrow(PylonType.REGISTRY).get(type);
        Status status = def == null ? Status.BIOME : def.status(server, worldPosition); // null: a pack took the type out
        if (works != (status == Status.WORKS)) {
            works = !works;
            changed();
        }
        PylonNetwork.get(server.getServer()).put(where(), type, Optional.ofNullable(customName).map(Component::getString), status);
        return status;
    }

    /** Placing and using a pylon check it at once. This catches the rest: new data packs, changed biomes, pylons moved by machines. */
    static void serverTick(Level level, BlockPos pos, BlockState state, PylonBlockEntity pylon) {
        if (!pylon.checked || (level.getGameTime() + pos.hashCode()) % 200 == 0) {
            pylon.checked = true;
            pylon.refresh();
        }
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, PylonBlockEntity pylon) {
        float goal = pylon.works ? 1 : 0;
        if (pylon.glow < 0) pylon.glow = goal; // just loaded: no fading in
        pylon.oldGlow = pylon.glow;
        pylon.glow = Mth.approach(pylon.glow, goal, 0.04F);
        pylon.oldTurn = pylon.turn;
        pylon.turn += 2.5F * pylon.glow;
        if (pylon.turn >= 360) {
            pylon.turn -= 360;
            pylon.oldTurn -= 360;
        }
    }

    public float glow(float partialTick) {
        return Mth.clamp(Mth.lerp(partialTick, oldGlow, glow), 0, 1);
    }

    public float turn(float partialTick) {
        return Mth.lerp(partialTick, oldTurn, turn);
    }

    @Override
    public ModelData getModelData() {
        PylonType def = level == null ? null : level.registryAccess().registryOrThrow(PylonType.REGISTRY).get(type);
        return def == null ? ModelData.EMPTY : ModelData.of(STAND, def.model());
    }

    private void redraw() {
        if (level != null && level.isClientSide) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("type", type.location().toString());
        tag.putBoolean("works", works);
        if (customName != null) tag.putString("CustomName", Component.Serializer.toJson(customName, registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("type"));
        if (id != null && !id.getPath().isEmpty()) type = ResourceKey.create(PylonType.REGISTRY, id);
        works = tag.getBoolean("works");
        customName = tag.contains("CustomName", Tag.TAG_STRING) ? parseCustomNameSafe(tag.getString("CustomName"), registries) : null;
        redraw();
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        type = input.getOrDefault(BiomePylons.TYPE, BiomePylons.FOREST);
        customName = input.get(DataComponents.CUSTOM_NAME);
        redraw();
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(BiomePylons.TYPE, type);
        components.set(DataComponents.CUSTOM_NAME, customName);
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("type");
        tag.remove("works");
        tag.remove("CustomName");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
