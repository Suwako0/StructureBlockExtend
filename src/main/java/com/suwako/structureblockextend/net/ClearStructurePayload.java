package com.suwako.structureblockextend.net;

import com.suwako.structureblockextend.StructureBlockExtend;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** 两个端点均包含在内，仅用于核对确认范围。服务端用方块实体重新计算范围。 */
public record ClearStructurePayload(BlockPos pos, BlockPos min, BlockPos max) implements CustomPacketPayload {
    public static final Type<ClearStructurePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(StructureBlockExtend.MODID, "clear_structure"));
    public static final StreamCodec<FriendlyByteBuf, ClearStructurePayload> STREAM_CODEC = StreamCodec.of(
            ClearStructurePayload::write, ClearStructurePayload::read);

    public static ClearStructurePayload of(BlockPos pos, AABB box, Level level) {
        return new ClearStructurePayload(pos,
                new BlockPos((int) box.minX, Math.max(level.getMinBuildHeight(), (int) box.minY), (int) box.minZ),
                new BlockPos((int) box.maxX - 1, Math.min(level.getMaxBuildHeight(), (int) box.maxY) - 1, (int) box.maxZ - 1));
    }

    public boolean inWorld(Level level) {
        return min.getX() <= max.getX() && min.getY() <= max.getY() && min.getZ() <= max.getZ()
                && level.isInWorldBounds(min) && level.isInWorldBounds(max)
                && level.getWorldBorder().isWithinBounds(min) && level.getWorldBorder().isWithinBounds(max);
    }

    private static void write(FriendlyByteBuf buf, ClearStructurePayload request) {
        buf.writeBlockPos(request.pos);
        buf.writeBlockPos(request.min);
        buf.writeBlockPos(request.max);
    }

    private static ClearStructurePayload read(FriendlyByteBuf buf) {
        return new ClearStructurePayload(buf.readBlockPos(), buf.readBlockPos(), buf.readBlockPos());
    }

    @Override
    public Type<ClearStructurePayload> type() {
        return TYPE;
    }
}
