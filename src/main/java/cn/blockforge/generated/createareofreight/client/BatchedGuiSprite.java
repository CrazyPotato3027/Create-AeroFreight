// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.gui.GuiSpriteScaling;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** Draws a tiled 1.21.1 nine-slice with one submission, using the active resource pack's sprite metadata. */
final class BatchedGuiSprite {
    private BatchedGuiSprite() {}

    static void blit(GuiGraphics graphics, ResourceLocation id, int x, int y, int width, int height) {
        var sprites = Minecraft.getInstance().getGuiSprites();
        var sprite = sprites.getSprite(id);
        // Resizing below the combined borders has special vanilla clipping rules. Keep that small case on its vanilla path.
        if (!(sprites.getSpriteScaling(sprite) instanceof GuiSpriteScaling.NineSlice slice)
                || width < 2 * Math.max(slice.border().left(), slice.border().right())
                || height < 2 * Math.max(slice.border().top(), slice.border().bottom())) {
            graphics.blitSprite(id, x, y, width, height);
            return;
        }

        int[] sourceX = cuts(slice.width(), slice.border().left(), slice.border().right(), width);
        int[] sourceY = cuts(slice.height(), slice.border().top(), slice.border().bottom(), height);
        int[] targetX = cuts(width, slice.border().left(), slice.border().right(), slice.width());
        int[] targetY = cuts(height, slice.border().top(), slice.border().bottom(), slice.height());
        var pose = graphics.pose().last().pose();
        RenderSystem.setShaderTexture(0, sprite.atlasLocation());
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        for (int column = 0; column < sourceX.length - 1; column++) {
            for (int row = 0; row < sourceY.length - 1; row++) {
                int tileWidth = sourceX[column + 1] - sourceX[column];
                int tileHeight = sourceY[row + 1] - sourceY[row];
                if (tileWidth == 0 || tileHeight == 0) continue;
                for (int tx = targetX[column]; tx < targetX[column + 1]; tx += tileWidth) {
                    for (int ty = targetY[row]; ty < targetY[row + 1]; ty += tileHeight) {
                        tile(buffer, pose, sprite, x + tx, y + ty, sourceX[column], sourceY[row],
                                Math.min(tileWidth, targetX[column + 1] - tx),
                                Math.min(tileHeight, targetY[row + 1] - ty), slice);
                    }
                }
            }
        }
        var mesh = buffer.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
    }

    private static int[] cuts(int size, int leading, int trailing, int otherSize) {
        return size == otherSize ? new int[]{0, size} : new int[]{0, leading, size - trailing, size};
    }

    private static void tile(BufferBuilder buffer, Matrix4f pose, TextureAtlasSprite sprite,
                             int x, int y, int u, int v, int width, int height, GuiSpriteScaling.NineSlice slice) {
        float u0 = sprite.getU((float) u / slice.width());
        float u1 = sprite.getU((float) (u + width) / slice.width());
        float v0 = sprite.getV((float) v / slice.height());
        float v1 = sprite.getV((float) (v + height) / slice.height());
        buffer.addVertex(pose, x, y, 0).setUv(u0, v0);
        buffer.addVertex(pose, x, y + height, 0).setUv(u0, v1);
        buffer.addVertex(pose, x + width, y + height, 0).setUv(u1, v1);
        buffer.addVertex(pose, x + width, y, 0).setUv(u1, v0);
    }
}
