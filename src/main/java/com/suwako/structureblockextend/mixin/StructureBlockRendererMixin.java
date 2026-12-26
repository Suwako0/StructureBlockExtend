package com.suwako.structureblockextend.mixin;

import com.google.common.collect.Iterables;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.StructureBlockRenderer;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(StructureBlockRenderer.class)
public abstract class StructureBlockRendererMixin {
    @Unique private static final int SBE_RADIUS = 12;

    // 先裁剪遍历范围，避免每帧扫描整个结构。保留原版的隐藏方块类型、颜色及边框。
    @Redirect(method = "renderInvisibleBlocks", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;betweenClosed(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)Ljava/lang/Iterable;"))
    private Iterable<BlockPos> sbe$nearbyBlocks(BlockPos min, BlockPos max) {
        return sbe$visibleBlocks(min, max, Minecraft.getInstance().player.blockPosition());
    }

    @Unique
    private static Iterable<BlockPos> sbe$visibleBlocks(BlockPos min, BlockPos max, BlockPos center) {
        long volume = (long) (max.getX() - min.getX() + 1)
                * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
        if (volume <= 48L * 48 * 48) {
            return BlockPos.betweenClosed(min, max);
        }

        int x = Math.max(min.getX(), center.getX() - SBE_RADIUS);
        int y = Math.max(min.getY(), center.getY() - SBE_RADIUS);
        int z = Math.max(min.getZ(), center.getZ() - SBE_RADIUS);
        int endX = Math.min(max.getX(), center.getX() + SBE_RADIUS);
        int endY = Math.min(max.getY(), center.getY() + SBE_RADIUS);
        int endZ = Math.min(max.getZ(), center.getZ() + SBE_RADIUS);
        if (x > endX || y > endY || z > endZ) {
            return List.of();
        }
        return Iterables.filter(BlockPos.betweenClosed(x, y, z, endX, endY, endZ),
                pos -> pos.distSqr(center) <= SBE_RADIUS * SBE_RADIUS);
    }
}
