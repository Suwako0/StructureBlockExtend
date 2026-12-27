package com.suwako.structureblockextend.mixin;

import com.suwako.structureblockextend.MarkerOrigin;
import net.minecraft.client.renderer.blockentity.state.BlockEntityWithBoundingBoxRenderState;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BlockEntityWithBoundingBoxRenderState.class)
public abstract class MarkerOriginMixin implements MarkerOrigin {
    @Unique private BlockPos sbe$origin;

    @Override
    public BlockPos sbe$getOrigin() {
        return sbe$origin;
    }

    @Override
    public void sbe$setOrigin(BlockPos origin) {
        sbe$origin = origin;
    }
}
