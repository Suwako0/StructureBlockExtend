package com.suwako.structureblockextend.net;

import com.suwako.structureblockextend.StructureBlockExtend;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ServerboundSetStructureBlockPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.properties.StructureMode;

/**
 * 结构方块「大尺寸」提交载荷（客户端 → 服务端）。
 *
 * <p>只有当 offset 或 size 超出原版 {@code ServerboundSetStructureBlockPacket} 能无损编码的范围
 * （offset ±{@link StructureBlockEntity#MAX_OFFSET_PER_AXIS}、size 0..{@link StructureBlockEntity#MAX_SIZE_PER_AXIS}）
 * 时才会被使用；范围内一律走原版包，保证与原版 / 无模组服务端的行为完全一致。</p>
 *
 * <p>字段与原版包一一对应，服务端收到后可以无损还原成原版包。</p>
 */
public record StructureBlockPayload(
        BlockPos pos,
        StructureBlockEntity.UpdateType updateType,
        StructureMode mode,
        String name,
        BlockPos offset,
        Vec3i size,
        Mirror mirror,
        Rotation rotation,
        String data,
        boolean ignoreEntities,
        boolean strict,
        boolean showAir,
        boolean showBoundingBox,
        float integrity,
        long seed) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<StructureBlockPayload> TYPE = new CustomPacketPayload.Type<>(
            Identifier.fromNamespaceAndPath(StructureBlockExtend.MODID, "set_structure_block"));

    public static final StreamCodec<FriendlyByteBuf, StructureBlockPayload> STREAM_CODEC = StreamCodec.of(
            StructureBlockPayload::write, StructureBlockPayload::read);

    private static final int FLAG_IGNORE_ENTITIES = 1;
    private static final int FLAG_SHOW_AIR = 2;
    private static final int FLAG_SHOW_BOUNDING_BOX = 4;
    private static final int FLAG_STRICT = 8;

    /**
     * 该原版包是否已经无法无损表达玩家填写的值（超出 ±48 / 0..48）。
     */
    public static boolean needsExtendedPath(ServerboundSetStructureBlockPacket packet) {
        BlockPos offset = packet.getOffset();
        Vec3i size = packet.getSize();
        return Math.abs(offset.getX()) > StructureBlockEntity.MAX_OFFSET_PER_AXIS
                || Math.abs(offset.getY()) > StructureBlockEntity.MAX_OFFSET_PER_AXIS
                || Math.abs(offset.getZ()) > StructureBlockEntity.MAX_OFFSET_PER_AXIS
                || size.getX() < 0
                || size.getY() < 0
                || size.getZ() < 0
                || size.getX() > StructureBlockEntity.MAX_SIZE_PER_AXIS
                || size.getY() > StructureBlockEntity.MAX_SIZE_PER_AXIS
                || size.getZ() > StructureBlockEntity.MAX_SIZE_PER_AXIS;
    }

    /**
     * 从客户端刚构造出来的原版包取值（此时字段还是玩家输入的原始整数，尚未被网络层钳制）。
     */
    public static StructureBlockPayload from(ServerboundSetStructureBlockPacket packet) {
        return new StructureBlockPayload(
                packet.getPos(),
                packet.getUpdateType(),
                packet.getMode(),
                packet.getName(),
                packet.getOffset(),
                packet.getSize(),
                packet.getMirror(),
                packet.getRotation(),
                packet.getData(),
                packet.isIgnoreEntities(),
                packet.isStrict(),
                packet.isShowAir(),
                packet.isShowBoundingBox(),
                packet.getIntegrity(),
                packet.getSeed());
    }

    private static void write(FriendlyByteBuf buf, StructureBlockPayload payload) {
        buf.writeBlockPos(payload.pos());
        buf.writeEnum(payload.updateType());
        buf.writeEnum(payload.mode());
        buf.writeUtf(payload.name());
        buf.writeBlockPos(payload.offset());
        buf.writeVarInt(payload.size().getX());
        buf.writeVarInt(payload.size().getY());
        buf.writeVarInt(payload.size().getZ());
        buf.writeEnum(payload.mirror());
        buf.writeEnum(payload.rotation());
        buf.writeUtf(payload.data());
        int flags = 0;
        if (payload.ignoreEntities()) {
            flags |= FLAG_IGNORE_ENTITIES;
        }
        if (payload.showAir()) {
            flags |= FLAG_SHOW_AIR;
        }
        if (payload.showBoundingBox()) {
            flags |= FLAG_SHOW_BOUNDING_BOX;
        }
        if (payload.strict()) {
            flags |= FLAG_STRICT;
        }
        buf.writeByte(flags);
        buf.writeFloat(payload.integrity());
        buf.writeVarLong(payload.seed());
    }

    private static StructureBlockPayload read(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        StructureBlockEntity.UpdateType updateType = buf.readEnum(StructureBlockEntity.UpdateType.class);
        StructureMode mode = buf.readEnum(StructureMode.class);
        String name = buf.readUtf();
        BlockPos offset = buf.readBlockPos();
        Vec3i size = new Vec3i(buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        Mirror mirror = buf.readEnum(Mirror.class);
        Rotation rotation = buf.readEnum(Rotation.class);
        String data = buf.readUtf(128);
        int flags = buf.readByte();
        float integrity = buf.readFloat();
        long seed = buf.readVarLong();
        return new StructureBlockPayload(
                pos,
                updateType,
                mode,
                name,
                offset,
                size,
                mirror,
                rotation,
                data,
                (flags & FLAG_IGNORE_ENTITIES) != 0,
                (flags & FLAG_STRICT) != 0,
                (flags & FLAG_SHOW_AIR) != 0,
                (flags & FLAG_SHOW_BOUNDING_BOX) != 0,
                integrity,
                seed);
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
