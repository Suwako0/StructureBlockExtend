package com.suwako.structureblockextend;

import net.minecraft.util.Mth;

/**
 * NBT 反序列化时的钳制边界。
 *
 * <p>这两组值是「合理值域」而不是功能上限：功能上限由玩家在 GUI 里填写、再由
 * {@link StructureBlockConfig} 在动作入口钳制。这里保持足够宽（且两端一致），
 * 保证服务端同步给客户端的尺寸原样保留，同时挡住损坏 NBT 里的荒谬数值。</p>
 */
public final class StructureBlockLimits {
    /** sizeX / sizeY / sizeZ 在 NBT 里允许的最大值（远高于配置上限，不会截断合法数据）。 */
    public static final int NBT_MAX_SIZE = 65_536;
    /** posX / posY / posZ 在 NBT 里允许的最大绝对值（对齐世界边界 ±30,000,000）。 */
    public static final int NBT_MAX_OFFSET = 30_000_000;

    private StructureBlockLimits() {
    }

    public static int clampSize(int value) {
        return Mth.clamp(value, 0, NBT_MAX_SIZE);
    }

    public static int clampOffset(int value) {
        return Mth.clamp(value, -NBT_MAX_OFFSET, NBT_MAX_OFFSET);
    }
}
