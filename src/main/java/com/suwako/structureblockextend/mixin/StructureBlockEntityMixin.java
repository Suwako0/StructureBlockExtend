package com.suwako.structureblockextend.mixin;

import com.suwako.structureblockextend.StructureBlockLimits;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 放开结构方块 NBT 读取时的 48 格钳制。
 *
 * <p>原版 {@code StructureBlockEntity#loadAdditional(ValueInput)} 里有六次 {@code Mth.clamp(III)I}：
 * 前三次是 posX/posY/posZ（-48..48），后三次是 sizeX/sizeY/sizeZ（0..48）。
 * 这六次钳制会让「玩家刚设好的 300 格尺寸」在区块重载或服务端 NBT 同步到客户端时被打回 48，
 * GUI 重新打开就只能看到 48，再点保存就把大结构存成 48 格。这里按出现顺序逐一重定向到
 * {@link StructureBlockLimits} 的宽松边界。</p>
 *
 * <p>方法体本身（其余字段的读取）保持原样，不做整体覆盖，升级风险最小。</p>
 */
@Mixin(StructureBlockEntity.class)
public final class StructureBlockEntityMixin {
    private static final String LOAD_ADDITIONAL =
            "loadAdditional(Lnet/minecraft/world/level/storage/ValueInput;)V";

    @Redirect(method = LOAD_ADDITIONAL,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(III)I", ordinal = 0))
    private static int sbe$clampPosX(int value, int min, int max) {
        return StructureBlockLimits.clampOffset(value);
    }

    @Redirect(method = LOAD_ADDITIONAL,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(III)I", ordinal = 1))
    private static int sbe$clampPosY(int value, int min, int max) {
        return StructureBlockLimits.clampOffset(value);
    }

    @Redirect(method = LOAD_ADDITIONAL,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(III)I", ordinal = 2))
    private static int sbe$clampPosZ(int value, int min, int max) {
        return StructureBlockLimits.clampOffset(value);
    }

    @Redirect(method = LOAD_ADDITIONAL,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(III)I", ordinal = 3))
    private static int sbe$clampSizeX(int value, int min, int max) {
        return StructureBlockLimits.clampSize(value);
    }

    @Redirect(method = LOAD_ADDITIONAL,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(III)I", ordinal = 4))
    private static int sbe$clampSizeY(int value, int min, int max) {
        return StructureBlockLimits.clampSize(value);
    }

    @Redirect(method = LOAD_ADDITIONAL,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(III)I", ordinal = 5))
    private static int sbe$clampSizeZ(int value, int min, int max) {
        return StructureBlockLimits.clampSize(value);
    }
}
