package com.suwako.structureblockextend.mixin;

import com.suwako.structureblockextend.StructureBlockBorder;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 让结构方块边框按「结构实际大小」决定是否渲染。
 *
 * <p>26.1 起原版移除了专用的 {@code StructureBlockRenderer}，结构方块边框改由通用的
 * {@code BlockEntityWithBoundingBoxRenderer} 绘制，但剔除仍发生在
 * {@code BlockEntityRenderDispatcher#tryExtractRenderState} 里：
 * {@code renderer.shouldRender(blockEntity, cameraPos)}，
 * 而 {@code BlockEntityWithBoundingBoxRenderer} 没有覆盖 {@code shouldRender}，用的仍是接口默认实现
 * 「相机到结构方块<strong>本体</strong>中心 &lt; getViewDistance()（96）」。结构一大，
 * 玩家站在结构另一头就离方块本体几百格，边框直接被剔除。</p>
 *
 * <p>这里只重定向这一个调用点：结构方块实体改由 {@link StructureBlockBorder} 判断
 * （原版 96 格规则保留，另加「相机到边框包围盒 &lt; 96」），其余方块实体原样走原版
 * {@code shouldRender}，不改变任何其他渲染剔除行为。</p>
 */
@Mixin(BlockEntityRenderDispatcher.class)
public final class BlockEntityRenderDispatcherMixin {
    private static final String TRY_EXTRACT_RENDER_STATE =
            "tryExtractRenderState(Lnet/minecraft/world/level/block/entity/BlockEntity;FLnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;Lnet/minecraft/client/renderer/culling/Frustum;)Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;";

    @Redirect(
            method = TRY_EXTRACT_RENDER_STATE,
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;shouldRender(Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/phys/Vec3;)Z"))
    private boolean sbe$useStructureBorderBounds(BlockEntityRenderer<?, ?> renderer, BlockEntity blockEntity, Vec3 cameraPos) {
        if (blockEntity instanceof StructureBlockEntity structure) {
            return StructureBlockBorder.shouldRender(structure, cameraPos, renderer.getViewDistance());
        }
        return sbe$shouldRender(renderer, blockEntity, cameraPos);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static boolean sbe$shouldRender(BlockEntityRenderer renderer, BlockEntity blockEntity, Vec3 cameraPos) {
        return renderer.shouldRender(blockEntity, cameraPos);
    }
}
