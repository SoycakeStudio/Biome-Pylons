package io.github.soycakes.biomepylons.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.soycakes.biomepylons.PylonItem;
import io.github.soycakes.biomepylons.PylonType;

/** Pylons as items: the stand of their type and the crystal. */
class PylonItemRenderer extends BlockEntityWithoutLevelRenderer {

    PylonItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light,
                             int overlay) {
        Minecraft mc = Minecraft.getInstance();
        PylonType type = mc.level == null ? null : mc.level.registryAccess().registryOrThrow(PylonType.REGISTRY).get(PylonItem.type(stack));
        if (type != null)
            mc.getItemRenderer().renderModelLists(ClientSetup.stand(type.model()), stack, light, overlay, pose,
                    buffers.getBuffer(Sheets.cutoutBlockSheet()));
        PylonRenderer.crystal(pose, buffers, light, overlay, 20, 0, 1);
    }
}
