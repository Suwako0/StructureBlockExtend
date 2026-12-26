package com.suwako.structureblockextend;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.properties.StructureMode;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 结构方块边框（那圈白色线框）的可见性判定。
 *
 * <p>原版 {@code StructureBlockRenderer#getViewDistance()} 写死 96，而
 * {@code BlockEntityRenderer#shouldRender} 的默认实现是「相机与<strong>结构方块本体中心</strong>的距离 &lt; 96」。
 * 结构一大，玩家站在结构另一端时离方块本体动辄几百格，于是明明边框就在眼前，却因为离方块太远被整块剔除——
 * 这正是「超过一定距离就看不到边框」的原因（与结构尺寸无关，只与方块位置有关）。</p>
 *
 * <p>本类把剔除依据换成<strong>边框实际覆盖的范围</strong>：先保留原版的「离方块本体 96 格内」规则（绝不减少原版可见范围），
 * 再额外放行「相机到结构包围盒的距离 &lt; 96」的情况。包围盒按
 * {@code StructureBlockRenderer#render} 里完全相同的 mirror / rotation 展开计算，保证判断的就是画出来的那个盒子。</p>
 *
 * <p>清空结构也复用同一包围盒，确保操作范围与预览一致。</p>
 */
public final class StructureBlockBorder {
    private StructureBlockBorder() {
    }

    /**
     * 是否应该渲染该结构方块的边框。
     *
     * @param structure   结构方块实体
     * @param cameraPos   相机（玩家眼睛）世界坐标
     * @param viewDistance 渲染器自身的可视距离（原版 {@code StructureBlockRenderer} 为 96）
     */
    public static boolean shouldRender(StructureBlockEntity structure, Vec3 cameraPos, int viewDistance) {
        double limit = (double) viewDistance * (double) viewDistance;

        // 原版规则：结构方块本体在可视距离内，保持原样（CORNER / DATA 模式只有这一条）。
        if (Vec3.atCenterOf(structure.getBlockPos()).distanceToSqr(cameraPos) < limit) {
            return true;
        }

        // 除了 SAVE，以及开了 SHOW BOUNDING BOX 的 LOAD，原版不画盒子，不必为此放行。
        if (!drawsBox(structure)) {
            return false;
        }

        // 修正：按边框实际包围盒到相机的距离判断。超大结构即使方块本体在几百格外，只要边框在可视距离内就渲染。
        AABB box = boundingBox(structure);
        return cameraPos.distanceToSqr(
                Mth.clamp(cameraPos.x, box.minX, box.maxX),
                Mth.clamp(cameraPos.y, box.minY, box.maxY),
                Mth.clamp(cameraPos.z, box.minZ, box.maxZ)) < limit;
    }

    /** 原版 {@code StructureBlockRenderer#render} 在本帧是否真的会画这个盒子。 */
    private static boolean drawsBox(StructureBlockEntity structure) {
        StructureMode mode = structure.getMode();
        if (mode != StructureMode.SAVE && mode != StructureMode.LOAD) {
            return false;
        }

        Vec3i size = structure.getStructureSize();
        if (size.getX() < 1 || size.getY() < 1 || size.getZ() < 1) {
            return false;
        }

        return mode == StructureMode.SAVE || structure.getShowBoundingBox();
    }

    /**
     * 与 {@code StructureBlockRenderer#render} 完全一致的边框包围盒（世界坐标）。
     *
     * <p>原版渲染时 PoseStack 已平移结构方块位置，方法内用的是相对坐标；这里先加上方块坐标得到世界坐标，
     * 再按相同的 mirror / rotation 分支展开，因此镜像与旋转下的盒子也判得准。</p>
     */
    public static AABB boundingBox(StructureBlockEntity structure) {
        return boundingBox(structure.getBlockPos().offset(structure.getStructurePos()),
                structure.getStructureSize(), structure.getMirror(), structure.getRotation());
    }

    public static AABB boundingBox(BlockPos origin, Vec3i size, Mirror mirror, Rotation rotation) {
        double x = origin.getX();
        double y = origin.getY();
        double z = origin.getZ();

        // 第一步：mirror 决定 X / Z 方向上的尺寸与符号。
        double dx;
        double dz;
        switch (mirror) {
            case LEFT_RIGHT:
                dx = size.getX();
                dz = -size.getZ();
                break;
            case FRONT_BACK:
                dx = -size.getX();
                dz = size.getZ();
                break;
            default:
                dx = size.getX();
                dz = size.getZ();
                break;
        }

        // 第二步：rotation 决定盒子的两个对角点（与原版 render 的 switch 一一对应）。
        double ax;
        double az;
        double bx;
        double bz;
        switch (rotation) {
            case CLOCKWISE_90:
                ax = dz < 0.0 ? x : x + 1.0;
                az = dx < 0.0 ? z + 1.0 : z;
                bx = ax - dz;
                bz = az + dx;
                break;
            case CLOCKWISE_180:
                ax = dx < 0.0 ? x : x + 1.0;
                az = dz < 0.0 ? z : z + 1.0;
                bx = ax - dx;
                bz = az - dz;
                break;
            case COUNTERCLOCKWISE_90:
                ax = dz < 0.0 ? x + 1.0 : x;
                az = dx < 0.0 ? z : z + 1.0;
                bx = ax + dz;
                bz = az - dx;
                break;
            default:
                ax = dx < 0.0 ? x + 1.0 : x;
                az = dz < 0.0 ? z + 1.0 : z;
                bx = ax + dx;
                bz = az + dz;
                break;
        }

        return new AABB(
                Math.min(ax, bx), y, Math.min(az, bz),
                Math.max(ax, bx), y + size.getY(), Math.max(az, bz));
    }
}
