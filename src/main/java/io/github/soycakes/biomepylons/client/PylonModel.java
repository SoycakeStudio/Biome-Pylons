package io.github.soycakes.biomepylons.client;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;

import io.github.soycakes.biomepylons.PylonBlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/** The pylon block's model for one facing: the stand of whatever type the block is. */
class PylonModel extends BakedModelWrapper<BakedModel> {

    /** Every stand, turned to this facing. */
    private final Map<ResourceLocation, BakedModel> stands;

    PylonModel(BakedModel empty, Map<ResourceLocation, BakedModel> stands) {
        super(empty);
        this.stands = stands;
    }

    private BakedModel stand(ModelData data) {
        var stand = data.get(PylonBlockEntity.STAND);
        if (stand == null) return originalModel;
        BakedModel turned = stands.get(stand);
        return turned != null ? turned : ClientSetup.stand(stand); // the missing model
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data,
                                    @Nullable RenderType type) {
        return stand(data).getQuads(state, side, rand, data, type);
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        return stand(data).getRenderTypes(state, rand, data);
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        return stand(data).getParticleIcon(data);
    }
}
