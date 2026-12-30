package io.github.soycakes.biomepylons.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.FoliageColor;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

import io.github.soycakes.biomepylons.BiomePylons;
import io.github.soycakes.biomepylons.PylonBlock;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Mod(value = BiomePylons.ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = BiomePylons.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public class ClientSetup {

    /** Types come from data packs, which aren't there yet when models load. So every model in this folder is loaded. */
    private static final FileToIdConverter STANDS = new FileToIdConverter("models/block/pylon", ".json");
    private static final int SPRUCE = 0x619961, LILY_PAD = 0x208030;

    public ClientSetup(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    static BakedModel stand(ResourceLocation model) {
        return Minecraft.getInstance().getModelManager().getModel(ModelResourceLocation.standalone(model));
    }

    @SubscribeEvent
    static void models(ModelEvent.RegisterAdditional event) {
        stands().forEach(id -> event.register(ModelResourceLocation.standalone(id)));
    }

    private static List<ResourceLocation> stands() {
        return STANDS.listMatchingResources(Minecraft.getInstance().getResourceManager()).keySet().stream()
                .map(file -> STANDS.fileToId(file).withPrefix("block/pylon/")).toList();
    }

    @SubscribeEvent
    static void baked(ModelEvent.ModifyBakingResult event) {
        List<ResourceLocation> stands = stands();
        for (BlockState state : BiomePylons.BLOCK.get().getStateDefinition().getPossibleStates()) {
            var turn = BlockModelRotation.by(0, ((int) state.getValue(PylonBlock.FACING).toYRot() + 180) % 360);
            Map<ResourceLocation, BakedModel> turned = new HashMap<>();
            for (ResourceLocation stand : stands)
                turned.put(stand, event.getModelBakery().new ModelBakerImpl((id, material) -> event.getTextureGetter().apply(material),
                        ModelResourceLocation.standalone(stand)).bake(stand, turn));
            event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state), (id, model) -> new PylonModel(model, turned));
        }
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(BiomePylons.BLOCK_ENTITY.get(), context -> new PylonRenderer());
    }

    @SubscribeEvent
    static void itemRenderer(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {

            private BlockEntityWithoutLevelRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new PylonItemRenderer();
                return renderer;
            }
        }, BiomePylons.ITEM.get());
    }

    @SubscribeEvent
    static void blockColors(RegisterColorHandlersEvent.Block event) {
        event.register(
                (state, level, pos, index) -> index == 0 && level != null && pos != null ? BiomeColors.getAverageFoliageColor(level, pos) :
                        color(index),
                BiomePylons.BLOCK.get());
    }

    @SubscribeEvent
    static void itemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, index) -> 0xFF000000 | color(index), BiomePylons.ITEM.get());
    }

    /** The tint indexes a stand's model can use: 0 the biome's leaves, 1 spruce leaves, 2 lily pads. */
    private static int color(int index) {
        return switch (index) {
            case 0 -> FoliageColor.getDefaultColor();
            case 1 -> SPRUCE;
            case 2 -> LILY_PAD;
            default -> 0xFFFFFF;
        };
    }
}
