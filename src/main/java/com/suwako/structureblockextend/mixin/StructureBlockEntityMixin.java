package com.suwako.structureblockextend.mixin;

import com.suwako.structureblockextend.StructureBlockLimits;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 放开结构方块 NBT 读取时的 48 格钳制。
 *
 * <p>原版 1.20.1 {@code StructureBlockEntity#load} 里有六次 {@code Mth.clamp(III)I}：
 * 三次 posX/posY/posZ（-48..48）、三次 sizeX/sizeY/sizeZ（0..48）。这六次钳制会让
 * 「玩家刚设好的 300 格尺寸」在区块重载或服务端 NBT 同步到客户端时被打回 48，
 * GUI 重新打开就只能看到 48，再点保存就把大结构存成 48 格。</p>
 *
 * <p>这里只用一个重定向、不带 ordinal，靠 clamp 的边界区分语义：min 为负的是位置（-48..48），
 * 非负的是尺寸（0..48）。这样即使原版调整了这几个 clamp 的书写顺序也不会失效，
 * 升级 MC 小版本时比按出现顺序钉 6 个 ordinal 稳得多。方法体其余部分保持原样，不做整体覆盖。</p>
 *
 * <p>注意：Forge 47 自带的 Mixin 0.8.5 要求注入处理器与目标方法同为实例方法（静态目标也一样），
 * 所以这里不能声明成 static —— 否则 APPLY 阶段会报
 * "'static' modifier of handler method does not match target"。</p>
 */
@Mixin(StructureBlockEntity.class)
public final class StructureBlockEntityMixin {
    @Redirect(method = "load",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(III)I"))
    private int sbe$widenClamp(int value, int min, int max) {
        return min < 0 ? StructureBlockLimits.clampOffset(value) : StructureBlockLimits.clampSize(value);
    }
}
