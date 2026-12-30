package io.github.soycakes.biomepylons;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** One pylon block that remembers its type. The types are JSON files, see {@link PylonType}. */
@Mod(BiomePylons.ID)
public class BiomePylons {

    public static final String ID = "biomepylons";
    /** What a pylon without a type is, such as one from a plain /give. */
    public static final ResourceKey<PylonType> FOREST = ResourceKey.create(PylonType.REGISTRY, id("forest"));

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE,
            ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceKey<PylonType>>> TYPE = COMPONENTS
            .registerComponentType("type",
                    b -> b.persistent(ResourceKey.codec(PylonType.REGISTRY))
                            .networkSynchronized(ResourceKey.streamCodec(PylonType.REGISTRY)));
    public static final DeferredBlock<PylonBlock> BLOCK = BLOCKS.registerBlock("pylon", PylonBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.EMERALD).strength(2, 6).sound(SoundType.STONE).noOcclusion()
                    .pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<PylonItem> ITEM = ITEMS.registerItem("pylon", PylonItem::new);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PylonBlockEntity>> BLOCK_ENTITY = BLOCK_ENTITIES.register(
            "pylon",
            () -> BlockEntityType.Builder.of(PylonBlockEntity::new, BLOCK.get()).build(null));

    static {
        TABS.register("pylons", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.biomepylons"))
                .icon(() -> PylonItem.of(FOREST))
                .displayItems((params, out) -> params.holders().lookupOrThrow(PylonType.REGISTRY).listElementIds()
                        .sorted((a, b) -> a.location().compareNamespaced(b.location())).forEach(type -> out.accept(PylonItem.of(type))))
                .build());
    }

    public BiomePylons(IEventBus bus, ModContainer container) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        COMPONENTS.register(bus);
        BLOCK_ENTITIES.register(bus);
        TABS.register(bus);
        bus.addListener(Packets::register);
        bus.addListener((DataPackRegistryEvent.NewRegistry e) -> e.dataPackRegistry(PylonType.REGISTRY, PylonType.CODEC, PylonType.CODEC));
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }

    /** "Forest Pylon" */
    public static Component name(ResourceKey<PylonType> type) {
        return Component.translatable(type.location().toLanguageKey("pylon"));
    }

    static Component text(String key, Object... args) {
        return Component.translatable("message.biomepylons." + key, args);
    }
}
