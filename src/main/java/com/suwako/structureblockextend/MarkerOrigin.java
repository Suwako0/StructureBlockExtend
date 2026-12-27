package com.suwako.structureblockextend;

import net.minecraft.core.BlockPos;

/** 与当帧标记数组相对应的局部原点，空值表示沿用原版坐标。 */
public interface MarkerOrigin {
    BlockPos sbe$getOrigin();
    void sbe$setOrigin(BlockPos origin);
}
