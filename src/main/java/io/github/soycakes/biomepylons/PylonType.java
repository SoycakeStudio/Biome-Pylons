package io.github.soycakes.biomepylons;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.ExtraCodecs.TagOrElementLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * data/(namespace)/biomepylons/pylon/(name).json. Biomes and dimensions of missing mods never match, so they are safe to list.
 *
 * @param model      a block model in models/block/pylon/ of any namespace
 * @param dimensions if any are given, the biomes are ignored
 */
public record PylonType(ResourceLocation model, List<ResourceKey<Level>> dimensions, List<TagOrElementLocation> biomes,
                        List<TagOrElementLocation> notBiomes, Optional<Integer> maxY) {

    public static final ResourceKey<Registry<PylonType>> REGISTRY = ResourceKey.createRegistryKey(BiomePylons.id("pylon"));
    public static final Codec<PylonType> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("model").forGetter(PylonType::model),
            Level.RESOURCE_KEY_CODEC.listOf().optionalFieldOf("dimensions", List.of()).forGetter(PylonType::dimensions),
            ExtraCodecs.TAG_OR_ELEMENT_ID.listOf().optionalFieldOf("biomes", List.of()).forGetter(PylonType::biomes),
            ExtraCodecs.TAG_OR_ELEMENT_ID.listOf().optionalFieldOf("not_biomes", List.of()).forGetter(PylonType::notBiomes),
            Codec.INT.optionalFieldOf("max_y").forGetter(PylonType::maxY)).apply(i, PylonType::new));

    /** Whether a pylon works, and if not, why. */
    public enum Status {
        WORKS,
        BIOME,
        DEPTH,
        DIMENSION
    }

    public Status status(ServerLevel level, BlockPos pos) {
        if (!dimensions.isEmpty()) {
            if (!dimensions.contains(level.dimension())) return Status.DIMENSION;
        } else {
            int range = Config.BIOME_RANGE.get();
            if (Stream.of(pos, pos.north(range), pos.south(range), pos.west(range), pos.east(range)).map(level::getBiome)
                    .noneMatch(this::accepts))
                return Status.BIOME;
        }
        return maxY.isPresent() && pos.getY() > maxY.get() ? Status.DEPTH : Status.WORKS;
    }

    private boolean accepts(Holder<Biome> biome) {
        return (biomes.isEmpty() || biomes.stream().anyMatch(b -> matches(biome, b))) &&
                notBiomes.stream().noneMatch(b -> matches(biome, b));
    }

    private static boolean matches(Holder<Biome> biome, TagOrElementLocation b) {
        return b.tag() ? biome.is(TagKey.create(Registries.BIOME, b.id())) : biome.is(b.id());
    }
}
