package com.suwako.structureblockextend;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.entity.BoundingBoxRenderable;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 结构方块边框（那圈白色线框）的可见性判定。
 *
 * <p>原版 {@code BlockEntityWithBoundingBoxRenderer#getViewDistance()} 写死 96，而
 * {@code BlockEntityRenderer#shouldRender} 的默认实现是「相机与<strong>结构方块本体中心</strong>的距离 &lt; 96」。
 * 结构一大，玩家站在结构另一端时离方块本体动辄几百格，于是明明边框就在眼前，却因为离方块太远被整块剔除——
 * 这正是「超过一定距离就看不到边框」的原因（与结构尺寸无关，只与方块位置有关）。</p>
 *
 * <p>本类把剔除依据换成<strong>边框实际覆盖的范围</strong>：先保留原版的「离方块本体 96 格内」规则（绝不减少原版可见范围），
 * 再额外放行「相机到结构包围盒的距离 &lt; 96」的情况。包围盒直接取自
 * {@code StructureBlockEntity#getRenderableBox()}（26.1 起原版把边框几何抽成了 {@link BoundingBoxRenderable}），
 * 保证判断的就是实际画出来的那个盒子。</p>
 *
 * <p>这个方法只在客户端渲染线程调用（由客户端 Mixin 调用），不会在服务端执行。</p>
 */
public final class StructureBlockBorder {
    private StructureBlockBorder() {
    }

    /**
     * 是否应该渲染该结构方块的边框。
     *
     * @param structure    结构方块实体
     * @param cameraPos    相机（玩家眼睛）世界坐标
     * @param viewDistance 渲染器自身的可视距离（原版 {@code BlockEntityWithBoundingBoxRenderer} 为 96）
     */
    public static boolean shouldRender(StructureBlockEntity structure, Vec3 cameraPos, int viewDistance) {
        double limit = (double) viewDistance * (double) viewDistance;

        // 原版规则：结构方块本体在可视距离内，保持原样（CORNER / DATA 模式只有这一条）。
        if (Vec3.atCenterOf(structure.getBlockPos()).distanceToSqr(cameraPos) < limit) {
            return true;
        }

        // 除了会画盒子的 SAVE / 带 SHOW BOUNDING BOX 的 LOAD，原版不画盒子，不必为此放行。
        if (!drawsBox(structure)) {
            return false;
        }

        // 修正：按边框实际包围盒到相机的距离判断。超大结构即使方块本体在几百格外，只要边框在可视距离内就渲染。
        return boundingBox(structure).distanceToSqr(cameraPos) < limit;
    }

    /** 原版 {@code BlockEntityWithBoundingBoxRenderer#submit} 在本帧是否真的会画这个盒子。 */
    private static boolean drawsBox(StructureBlockEntity structure) {
        if (structure.renderMode() == BoundingBoxRenderable.Mode.NONE) {
            return false;
        }

        Vec3i size = structure.getRenderableBox().size();
        return size.getX() >= 1 && size.getY() >= 1 && size.getZ() >= 1;
    }

    /**
     * 与 {@code BlockEntityWithBoundingBoxRenderer#submit} 完全一致的边框包围盒（世界坐标）。
     *
     * <p>原版渲染时把 {@code RenderableBox#localPos()} 平移结构方块坐标后再展开，这里照做，
     * 因此镜像与旋转下的盒子也判得准，且不再重复维护原版的旋转/镜像数学。</p>
     */
    static AABB boundingBox(StructureBlockEntity structure) {
        BoundingBoxRenderable.RenderableBox box = structure.getRenderableBox();
        BlockPos origin = structure.getBlockPos().offset(box.localPos());
        Vec3i size = box.size();

        double minX = origin.getX();
        double minY = origin.getY();
        double minZ = origin.getZ();
        return new AABB(
                minX, minY, minZ,
                minX + size.getX(), minY + size.getY(), minZ + size.getZ());
    }
}
