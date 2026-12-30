package io.github.soycakes.biomepylons.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.soycakes.biomepylons.PylonBlockEntity;
import org.joml.Vector3f;

/** The crystal: an emerald block balanced on its corner. The stand is part of the chunk, see {@link PylonModel}. */
class PylonRenderer implements BlockEntityRenderer<PylonBlockEntity> {

    /** In pixels: how high its lowest corner hangs, and the length of its edges. models/README.md has the room stands must leave. */
    private static final float FOOT = 12, EDGE = 11;
    /** Its six faces, each with its corners from the top left around, as seen from outside. */
    private static final Vector3f[][] FACES = new Vector3f[6][];

    static {
        float third = EDGE / Mth.sqrt(3);
        for (int k = 0; k < 3; k++) {
            FACES[2 * k] = new Vector3f[] { new Vector3f(0, 3 * third, 0), ring(2 * k - 1, 2 * third), ring(2 * k, third),
                    ring(2 * k + 1, 2 * third) };
            FACES[2 * k + 1] = new Vector3f[] { ring(2 * k + 1, 2 * third), ring(2 * k, third), new Vector3f(), ring(2 * k + 2, third) };
        }
    }

    private static Vector3f ring(int sixth, float y) {
        float radius = EDGE * Mth.sqrt(2 / 3F), angle = sixth * Mth.PI / 3;
        return new Vector3f(radius * Mth.cos(angle), y, radius * Mth.sin(angle));
    }

    @Override
    public void render(PylonBlockEntity pylon, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float glow = pylon.glow(partialTick), turn = pylon.turn(partialTick);
        int block = (int) Mth.lerp(glow, LightTexture.block(light), 15);
        crystal(pose, buffers, LightTexture.pack(block, LightTexture.sky(light)), overlay, turn, Mth.sin(turn * Mth.DEG_TO_RAD) * glow,
                0.5F + 0.5F * glow);
    }

    static void crystal(PoseStack pose, MultiBufferSource buffers, int light, int overlay, float turn, float lift, float bright) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(ResourceLocation.withDefaultNamespace("block/emerald_block"));
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        pose.pushPose();
        pose.translate(0.5F, (FOOT + lift) / 16, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
        for (Vector3f[] face : FACES) {
            // From the middle of the crystal to the middle of the face.
            Vector3f normal = new Vector3f(face[0]).add(face[2]).mul(0.5F).sub(0, EDGE * Mth.sqrt(3) / 2, 0).normalize();
            for (int i = 3; i >= 0; i--) {
                float u = i == 1 || i == 2 ? sprite.getU1() : sprite.getU0(), v = i >= 2 ? sprite.getV1() : sprite.getV0();
                out.addVertex(pose.last(), face[i]).setColor(bright, bright, bright, 1).setUv(u, v).setOverlay(overlay).setLight(light)
                        .setNormal(pose.last(), normal.x, normal.y, normal.z);
            }
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(PylonBlockEntity pylon) {
        return new AABB(pylon.getBlockPos()).expandTowards(0, 1.1, 0);
    }
}
