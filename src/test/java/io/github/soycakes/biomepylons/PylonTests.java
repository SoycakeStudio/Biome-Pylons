package io.github.soycakes.biomepylons;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/**
 * gradlew runGameTestServer. The test world is all one biome (plains), so universal and plains pylons work in it and the others don't.
 * Pylons are limited per world and the config is shared, so each test runs in a batch of its own.
 */
@GameTestHolder(BiomePylons.ID)
@PrefixGameTestTemplate(false)
public class PylonTests {

    private static final BlockPos A = new BlockPos(2, 2, 2), B = new BlockPos(6, 2, 6);

    private static ResourceKey<PylonType> type(String name) {
        return ResourceKey.create(PylonType.REGISTRY, BiomePylons.id(name));
    }

    private static void floor(GameTestHelper t) {
        for (BlockPos p : BlockPos.betweenClosed(0, 1, 0, 8, 1, 8)) t.setBlock(p, Blocks.STONE);
    }

    private static ServerPlayer player(GameTestHelper t) {
        ServerPlayer player = t.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.moveTo(t.absoluteVec(new Vec3(4.5, 2, 4.5)));
        return player;
    }

    /** As a player would, from the hand onto the floor. Null if it was refused. */
    private static PylonBlockEntity place(GameTestHelper t, ServerPlayer player, BlockPos at, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos under = t.absolutePos(at.below());
        player.gameMode.useItemOn(player, t.getLevel(), stack, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(under), Direction.UP, under, false));
        return t.getLevel().getBlockEntity(t.absolutePos(at)) instanceof PylonBlockEntity pylon ? pylon : null;
    }

    private static <T> void set(ModConfigSpec.ConfigValue<T> value, T to) {
        value.set(to);
    }

    private static void end(GameTestHelper t, ServerPlayer player) {
        set(Config.MAX_PER_TYPE, 1);
        set(Config.MUST_LINK, false);
        set(Config.ONE_LINK_PER_TYPE, false);
        set(Config.OTHER_DIMENSIONS, true);
        PylonNetwork net = PylonNetwork.get(t.getLevel().getServer());
        for (PylonNetwork.Node n : List.copyOf(net.all())) {
            ServerLevel level = t.getLevel().getServer().getLevel(n.pos().dimension());
            level.setBlockAndUpdate(n.pos().pos(), Blocks.AIR.defaultBlockState());
        }
        t.assertTrue(net.all().isEmpty(), "breaking a pylon must take it out of the network");
        player.server.getPlayerList().remove(player);
        t.succeed();
    }

    private static boolean near(ServerPlayer player, PylonBlockEntity pylon) {
        return player.level() == pylon.getLevel() && player.position().distanceTo(Vec3.atCenterOf(pylon.getBlockPos())) < 5;
    }

    @GameTest(template = "empty", batch = "types")
    public static void everyTypeLoads(GameTestHelper t) {
        var types = t.getLevel().registryAccess().registryOrThrow(PylonType.REGISTRY);
        t.assertValueEqual(types.size(), 14, "types");
        var results = t.getLevel().getServer().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                .map(r -> r.value().getResultItem(t.getLevel().registryAccess())).filter(s -> s.is(BiomePylons.ITEM.get())).map(PylonItem::type).toList();
        types.registryKeySet().forEach(key -> t.assertTrue(results.contains(key), "no recipe for " + key.location()));
        t.succeed();
    }

    @GameTest(template = "empty", batch = "travel")
    public static void travelAndLimit(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t);
        ItemStack two = PylonItem.of(type("universal")).copyWithCount(2);
        PylonBlockEntity universal = place(t, player, A, two);
        t.assertTrue(universal != null && universal.refresh() == PylonType.Status.WORKS, "universal works");
        t.assertTrue(place(t, player, B, two) == null, "a second one of the same type is refused");
        t.assertValueEqual(two.getCount(), 1, "refused pylon stays in the hand");
        PylonBlockEntity plains = place(t, player, B, PylonItem.of(type("plains")));
        t.assertTrue(plains.refresh() == PylonType.Status.WORKS, "plains works in plains");
        t.assertTrue(Travel.teleport(player, universal, plains.where()), "teleports");
        t.assertTrue(player.position().distanceTo(Vec3.atCenterOf(plains.getBlockPos())) < player.position().distanceTo(Vec3.atCenterOf(universal.getBlockPos())), "lands at the other one");
        t.assertTrue(player.level().noCollision(player), "lands with room to stand");
        plains.rename("Home");
        t.assertValueEqual(PylonNetwork.get(player.server).node(plains.where()).name().orElse(""), "Home", "name in the network");
        plains.rename("Plains Pylon");
        t.assertTrue(plains.getCustomName() == null, "the type's own name is no name");
        end(t, player);
    }

    @GameTest(template = "empty", batch = "dormant")
    public static void wrongPlaces(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t);
        PylonBlockEntity desert = place(t, player, A, PylonItem.of(type("desert")));
        PylonBlockEntity universal = place(t, player, B, PylonItem.of(type("universal")));
        t.assertTrue(desert.refresh() == PylonType.Status.BIOME, "desert is dormant in plains");
        t.assertTrue(!Travel.teleport(player, desert, universal.where()) && !Travel.teleport(player, universal, desert.where()), "dormant at either end: no trip");
        PylonBlockEntity dark = place(t, player, new BlockPos(2, 2, 6), PylonItem.of(type("deep_dark")));
        BlockPos at = dark.getBlockPos();
        t.assertTrue(dark.refresh() == PylonType.Status.BIOME, "deep dark is dormant in plains");
        player.server.getCommands().performPrefixedCommand(player.server.createCommandSourceStack(),
                "fillbiome %d %d %d %d %d %d minecraft:deep_dark".formatted(at.getX() - 6, at.getY(), at.getZ() - 6, at.getX() + 6, at.getY() + 6,
                        at.getZ() + 6)); // wide, because the game blurs the edges of biomes
        t.assertTrue(dark.refresh() == PylonType.Status.WORKS, "and wakes up when the biome changes");
        var types = t.getLevel().registryAccess().registryOrThrow(PylonType.REGISTRY);
        t.assertTrue(types.get(type("nether")).status(t.getLevel(), desert.getBlockPos()) == PylonType.Status.DIMENSION, "nether pylon in the overworld");
        t.assertTrue(types.get(type("cavern")).status(t.getLevel(), new BlockPos(0, 32, 0)) == PylonType.Status.WORKS, "cavern at 32");
        t.assertTrue(types.get(type("cavern")).status(t.getLevel(), new BlockPos(0, 33, 0)) == PylonType.Status.DEPTH, "cavern at 33");
        for (BlockPos p : BlockPos.betweenClosed(0, 1, 0, 8, 1, 8)) t.setBlock(p, Blocks.LAVA);
        t.setBlock(A, Blocks.AIR); // their tops are fine to stand on
        t.setBlock(B, Blocks.AIR);
        t.setBlock(new BlockPos(2, 2, 6), Blocks.AIR);
        Vec3 spot = Travel.landing(t.getLevel(), t.absolutePos(new BlockPos(4, 2, 4)), Direction.NORTH);
        t.assertTrue(spot == null, "never lands in lava, but " + (spot == null ? "" : t.relativeVec(spot)));
        end(t, player);
    }

    @GameTest(template = "empty", batch = "facing")
    public static void facingLandingAndOrder(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t);
        player.moveTo(t.absoluteVec(new Vec3(7.5, 2, 4.5)), 90, 0); // looks west
        BlockPos middle = new BlockPos(4, 2, 4);
        PylonBlockEntity universal = place(t, player, middle, PylonItem.of(type("universal")));
        Direction front = universal.getBlockState().getValue(PylonBlock.FACING);
        t.assertValueEqual(front, Direction.EAST, "front looks at the player");
        BlockPos at = universal.getBlockPos();
        t.assertValueEqual(BlockPos.containing(Travel.landing(t.getLevel(), at, front)), at.east(2), "lands in front");
        for (BlockPos p : BlockPos.betweenClosed(5, 2, 0, 5, 5, 8)) t.setBlock(p, Blocks.STONE);
        t.assertTrue(Travel.landing(t.getLevel(), at, front).x < at.getX() + 1, "not behind a wall");
        place(t, player, new BlockPos(3, 2, 4), PylonItem.of(type("desert")));
        place(t, player, new BlockPos(0, 2, 0), PylonItem.of(type("plains")));
        PylonNetwork net = PylonNetwork.get(player.server);
        t.assertValueEqual(Travel.rows(player, net, net.node(universal.where())).stream().map(Packets.Row::type).toList(),
                List.of(type("plains"), type("desert")), "dormant last, even if nearer");
        end(t, player);
    }

    @GameTest(template = "empty", batch = "links")
    public static void links(GameTestHelper t) {
        floor(t);
        set(Config.MAX_PER_TYPE, 0);
        set(Config.ONE_LINK_PER_TYPE, true);
        ServerPlayer player = player(t);
        UUID id = player.getUUID();
        PylonNetwork net = PylonNetwork.get(player.server);
        PylonBlockEntity one = place(t, player, A, PylonItem.of(type("plains"))), two = place(t, player, B, PylonItem.of(type("plains")));
        PylonBlockEntity universal = place(t, player, new BlockPos(2, 2, 6), PylonItem.of(type("universal")));
        Travel.use(player, one);
        t.assertTrue(net.linked(id, one.where()), "the first click links");
        t.assertTrue(!Travel.teleport(player, one, universal.where()), "not to a pylon that isn't linked");
        Travel.use(player, universal);
        t.assertTrue(Travel.teleport(player, one, universal.where()), "both linked");
        // Not Travel.use: the mock player can't receive the question it sends.
        t.assertTrue(net.rival(id, net.node(two.where())).pos().equals(one.where()), "asks before it swaps");
        Travel.link(player, two);
        t.assertTrue(net.linked(id, two.where()) && !net.linked(id, one.where()) && net.linked(id, universal.where()), "yes swaps that type only");
        PylonNetwork copy = PylonNetwork.load(net.save(new net.minecraft.nbt.CompoundTag(), t.getLevel().registryAccess()), t.getLevel().registryAccess());
        t.assertTrue(List.copyOf(copy.all()).equals(List.copyOf(net.all())) && copy.linked(id, two.where()), "saves and loads the same");
        end(t, player);
    }

    @GameTest(template = "empty", batch = "nether")
    public static void toTheNetherAndLostPylons(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t);
        PylonBlockEntity universal = place(t, player, A, PylonItem.of(type("universal")));
        ServerLevel nether = player.server.getLevel(Level.NETHER);
        BlockPos far = new BlockPos(1000, 100, 1000);
        BlockPos.betweenClosed(far.offset(-3, -1, -3), far.offset(3, 3, 3))
                .forEach(p -> nether.setBlockAndUpdate(p, (p.getY() < far.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState()));
        nether.setBlockAndUpdate(far, BiomePylons.BLOCK.get().defaultBlockState());
        PylonBlockEntity there = (PylonBlockEntity) nether.getBlockEntity(far);
        there.applyComponentsFromItemStack(PylonItem.of(type("nether")));
        t.assertTrue(there.refresh() == PylonType.Status.WORKS, "nether pylon in the nether");
        set(Config.OTHER_DIMENSIONS, false);
        t.assertTrue(!Travel.teleport(player, universal, there.where()), "config keeps dimensions apart");
        set(Config.OTHER_DIMENSIONS, true);
        t.assertTrue(Travel.teleport(player, universal, there.where()) && near(player, there), "to the nether");
        t.assertTrue(Travel.teleport(player, there, universal.where()) && near(player, universal), "and back");
        PylonNetwork net = PylonNetwork.get(player.server);
        GlobalPos lost = GlobalPos.of(Level.OVERWORLD, new BlockPos(50000, 100, 50000));
        net.put(lost, type("plains"), java.util.Optional.empty(), PylonType.Status.WORKS);
        t.assertTrue(place(t, player, B, PylonItem.of(type("plains"))) != null && net.node(lost) == null, "a lost pylon doesn't use up its type");
        end(t, player);
    }

    @GameTest(template = "empty", batch = "drops")
    public static void dropsItself(GameTestHelper t) {
        floor(t);
        ServerPlayer player = player(t);
        ItemStack named = PylonItem.of(type("snow"));
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Peak"));
        PylonBlockEntity pylon = place(t, player, A, named);
        List<ItemStack> drops = Block.getDrops(pylon.getBlockState(), t.getLevel(), pylon.getBlockPos(), pylon);
        t.assertTrue(drops.size() == 1 && PylonItem.type(drops.getFirst()).equals(type("snow")), "drops its own type");
        t.assertValueEqual(drops.getFirst().getHoverName().getString(), "Peak", "keeps its name");
        end(t, player);
    }
}
