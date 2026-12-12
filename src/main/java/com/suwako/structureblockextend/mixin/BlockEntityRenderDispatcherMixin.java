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
 * <p>原版剔除发生在 {@code BlockEntityRenderDispatcher#render} 里：
 * {@code renderer.shouldRender(blockEntity, camera.getPosition())}，
 * 而 {@code StructureBlockRenderer} 没有覆盖 {@code shouldRender}，用的仍是接口默认实现
 * 「相机到结构方块<strong>本体</strong>中心 &lt; getViewDistance()（96）」。结构一大，
 * 玩家站在结构另一头就离方块本体几百格，边框直接被剔除。</p>
 *
 * <p>这里只重定向这一个调用点：结构方块实体改由 {@link StructureBlockBorder} 判断
 * （原版 96 格规则保留，另加「相机到边框包围盒 &lt; 96」），其余方块实体原样走原版
 * {@code shouldRender}，不改变任何其他渲染剔除行为。</p>
 */
@Mixin(BlockEntityRenderDispatcher.class)
public final class BlockEntityRenderDispatcherMixin {
    @Redirect(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;shouldRender(Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/phys/Vec3;)Z"))
    private boolean sbe$useStructureBorderBounds(BlockEntityRenderer<BlockEntity> renderer, BlockEntity blockEntity, Vec3 cameraPos) {
        if (blockEntity instanceof StructureBlockEntity structure) {
            return StructureBlockBorder.shouldRender(structure, cameraPos, renderer.getViewDistance());
        }
        return renderer.shouldRender(blockEntity, cameraPos);
    }
}
