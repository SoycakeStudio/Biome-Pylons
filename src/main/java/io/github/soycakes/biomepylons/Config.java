package io.github.soycakes.biomepylons;

import net.neoforged.neoforge.common.ModConfigSpec;

final class Config {

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    static final ModConfigSpec.IntValue MAX_PER_TYPE = B.comment("How many pylons of one type a world can hold. 0 = no limit.")
            .defineInRange("maxPerType", 1, 0, Integer.MAX_VALUE);
    static final ModConfigSpec.BooleanValue MUST_LINK = B
            .comment("Players must right-click a pylon once before it shows up in their network.")
            .define("mustLink", false);
    static final ModConfigSpec.BooleanValue ONE_LINK_PER_TYPE = B
            .comment("Each player can have only one pylon of each type linked. Linking another swaps it, after asking. Turns mustLink on.")
            .define("oneLinkPerType", false);
    static final ModConfigSpec.BooleanValue OTHER_DIMENSIONS = B.comment("Pylons reach pylons in other dimensions.")
            .define("otherDimensions", true);
    static final ModConfigSpec.IntValue BIOME_RANGE = B
            .comment(
                    "A pylon also works if its biome is this many blocks away to the north, south, east or west. 0 = the pylon's own spot only.")
            .defineInRange("biomeRange", 8, 0, 64);

    static final ModConfigSpec SPEC = B.build();

    static boolean mustLink() {
        return MUST_LINK.get() || ONE_LINK_PER_TYPE.get();
    }

    private Config() {}
}
