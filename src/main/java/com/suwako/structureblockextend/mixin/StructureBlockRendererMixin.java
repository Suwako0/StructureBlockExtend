package com.suwako.structureblockextend.mixin;

import com.google.common.collect.Iterables;
import com.suwako.structureblockextend.MarkerOrigin;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityWithBoundingBoxRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityWithBoundingBoxRenderState;
import net.minecraft.client.renderer.blockentity.state.BlockEntityWithBoundingBoxRenderState.InvisibleBlockType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BoundingBoxRenderable;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(BlockEntityWithBoundingBoxRenderer.class)
public abstract class StructureBlockRendererMixin {
    @Unique private static final int SBE_RADIUS = 12;
    @Unique private static final int SBE_SIDE = SBE_RADIUS * 2 + 1;
    // 26.1 在提取阶段按体积分配数组。保留完整边框，仅替换标记数组及绘制时的局部原点和尺寸。
    @Inject(method = "extract", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/level/block/entity/BlockEntity;getLevel()Lnet/minecraft/world/level/Level;"),
            cancellable = true)
    private static void sbe$extract(BlockEntity entity, BlockEntityWithBoundingBoxRenderState state, CallbackInfo ci) {
        ((MarkerOrigin) state).sbe$setOrigin(null);
        Vec3i size = state.box.size();
        if (!(entity instanceof StructureBlockEntity) || entity.getLevel() == null
                || state.mode != BoundingBoxRenderable.Mode.BOX_AND_INVISIBLE_BLOCKS
                || (long) size.getX() * size.getY() * size.getZ() <= 48L * 48 * 48) {
            return;
        }
        ci.cancel();
        state.structureVoids = null;
        state.invisibleBlocks = null;
        BlockPos min = state.blockPos.offset(state.box.localPos());
        BlockPos center = Minecraft.getInstance().player.blockPosition();
        BlockPos origin = center.offset(-SBE_RADIUS, -SBE_RADIUS, -SBE_RADIUS);
        for (BlockPos pos : sbe$visibleBlocks(min, min.offset(size).offset(-1, -1, -1), center)) {
            BlockState block = entity.getLevel().getBlockState(pos);
            InvisibleBlockType type;
            if (block.isAir()) type = InvisibleBlockType.AIR;
            else if (block.is(Blocks.STRUCTURE_VOID)) type = InvisibleBlockType.STRUCTURE_VOID;
            else if (block.is(Blocks.BARRIER)) type = InvisibleBlockType.BARRIER;
            else if (block.is(Blocks.LIGHT)) type = InvisibleBlockType.LIGHT;
            else continue;
            if (state.invisibleBlocks == null) {
                ((MarkerOrigin) state).sbe$setOrigin(origin.subtract(state.blockPos));
                state.invisibleBlocks = new InvisibleBlockType[SBE_SIDE * SBE_SIDE * SBE_SIDE];
            }
            int index = ((pos.getZ() - origin.getZ()) * SBE_SIDE + pos.getY() - origin.getY()) * SBE_SIDE
                    + pos.getX() - origin.getX();
            state.invisibleBlocks[index] = type;
        }
    }

    @ModifyArgs(method = "submit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityWithBoundingBoxRenderer;renderInvisibleBlocks(Lnet/minecraft/client/renderer/blockentity/state/BlockEntityWithBoundingBoxRenderState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Vec3i;)V"))
    private void sbe$renderLocalMarkers(Args args) {
        BlockEntityWithBoundingBoxRenderState state = args.get(0);
        BlockPos origin = ((MarkerOrigin) state).sbe$getOrigin();
        if (origin != null) {
            args.set(1, origin);
            args.set(2, new Vec3i(SBE_SIDE, SBE_SIDE, SBE_SIDE));
        }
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
