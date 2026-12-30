package io.github.soycakes.biomepylons;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class PylonItem extends BlockItem {

    PylonItem(Item.Properties properties) {
        super(BiomePylons.BLOCK.get(), properties.component(BiomePylons.TYPE, BiomePylons.FOREST));
    }

    public static ItemStack of(ResourceKey<PylonType> type) {
        ItemStack stack = new ItemStack(BiomePylons.ITEM.get());
        stack.set(BiomePylons.TYPE, type);
        return stack;
    }

    public static ResourceKey<PylonType> type(ItemStack stack) {
        return stack.getOrDefault(BiomePylons.TYPE, BiomePylons.FOREST);
    }

    @Override
    public Component getName(ItemStack stack) {
        return BiomePylons.name(type(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        // A type without this line simply has none.
        Component where = Component.translatableWithFallback(type(stack).location().toLanguageKey("pylon", "where"), "")
                .withStyle(ChatFormatting.GRAY);
        if (!where.getString().isEmpty()) tooltip.add(where);
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        int max = Config.MAX_PER_TYPE.get();
        var type = type(context.getItemInHand());
        var server = context.getLevel().getServer();
        if (server != null && max > 0 && PylonNetwork.get(server).count(server, type, max) >= max) {
            if (context.getPlayer() instanceof ServerPlayer player) {
                player.displayClientMessage(BiomePylons.text(max == 1 ? "limit_one" : "limit", BiomePylons.name(type)), true);
                player.containerMenu.sendAllDataToRemote(); // the client already took one from the stack
            }
            return false;
        }
        return super.placeBlock(context, state);
    }
}
