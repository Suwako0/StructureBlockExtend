package com.suwako.structureblockextend.net;

import com.suwako.structureblockextend.StructureBlockExtend;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ServerboundSetStructureBlockPacket;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.properties.StructureMode;

/**
 * 结构方块「大尺寸」提交包（客户端 → 服务端，Forge SimpleChannel）。
 *
 * <p>只有当 offset 或 size 超出原版 {@code ServerboundSetStructureBlockPacket} 能无损编码的范围
 * （offset ±{@link StructureBlockEntity#MAX_OFFSET_PER_AXIS}、size 0..{@link StructureBlockEntity#MAX_SIZE_PER_AXIS}）
 * 时才会被使用；范围内一律走原版包，保证与原版服务端的行为完全一致。</p>
 *
 * <p>字段与原版包一一对应，服务端收到后可以无损还原成原版包。</p>
 */
public final class StructureBlockMessage {
    private static final int FLAG_IGNORE_ENTITIES = 1;
    private static final int FLAG_SHOW_AIR = 2;
    private static final int FLAG_SHOW_BOUNDING_BOX = 4;

    private final BlockPos pos;
    private final StructureBlockEntity.UpdateType updateType;
    private final StructureMode mode;
    private final String name;
    private final BlockPos offset;
    private final Vec3i size;
    private final Mirror mirror;
    private final Rotation rotation;
    private final String data;
    private final boolean ignoreEntities;
    private final boolean showAir;
    private final boolean showBoundingBox;
    private final float integrity;
    private final long seed;

    private StructureBlockMessage(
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
            boolean showAir,
            boolean showBoundingBox,
            float integrity,
            long seed) {
        this.pos = pos;
        this.updateType = updateType;
        this.mode = mode;
        this.name = name;
        this.offset = offset;
        this.size = size;
        this.mirror = mirror;
        this.rotation = rotation;
        this.data = data;
        this.ignoreEntities = ignoreEntities;
        this.showAir = showAir;
        this.showBoundingBox = showBoundingBox;
        this.integrity = integrity;
        this.seed = seed;
    }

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
    public static StructureBlockMessage from(ServerboundSetStructureBlockPacket packet) {
        return new StructureBlockMessage(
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
                packet.isShowAir(),
                packet.isShowBoundingBox(),
                packet.getIntegrity(),
                packet.getSeed());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(this.pos);
        buf.writeEnum(this.updateType);
        buf.writeEnum(this.mode);
        buf.writeUtf(this.name);
        buf.writeBlockPos(this.offset);
        buf.writeVarInt(this.size.getX());
        buf.writeVarInt(this.size.getY());
        buf.writeVarInt(this.size.getZ());
        buf.writeEnum(this.mirror);
        buf.writeEnum(this.rotation);
        buf.writeUtf(this.data);
        int flags = 0;
        if (this.ignoreEntities) {
            flags |= FLAG_IGNORE_ENTITIES;
        }
        if (this.showAir) {
            flags |= FLAG_SHOW_AIR;
        }
        if (this.showBoundingBox) {
            flags |= FLAG_SHOW_BOUNDING_BOX;
        }
        buf.writeByte(flags);
        buf.writeFloat(this.integrity);
        buf.writeLong(this.seed);
    }

    public static StructureBlockMessage decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        StructureBlockEntity.UpdateType updateType = buf.readEnum(StructureBlockEntity.UpdateType.class);
        StructureMode mode = buf.readEnum(StructureMode.class);
        String name = buf.readUtf();
        BlockPos offset = buf.readBlockPos();
        Vec3i size = new Vec3i(buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        Mirror mirror = buf.readEnum(Mirror.class);
        Rotation rotation = buf.readEnum(Rotation.class);
        String data = buf.readUtf();
        int flags = buf.readByte();
        float integrity = buf.readFloat();
        long seed = buf.readLong();
        return new StructureBlockMessage(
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
                (flags & FLAG_SHOW_AIR) != 0,
                (flags & FLAG_SHOW_BOUNDING_BOX) != 0,
                integrity,
                seed);
    }

    public BlockPos pos() {
        return this.pos;
    }

    public StructureBlockEntity.UpdateType updateType() {
        return this.updateType;
    }

    public StructureMode mode() {
        return this.mode;
    }

    public String name() {
        return this.name;
    }

    public BlockPos offset() {
        return this.offset;
    }

    public Vec3i size() {
        return this.size;
    }

    public Mirror mirror() {
        return this.mirror;
    }

    public Rotation rotation() {
        return this.rotation;
    }

    public String data() {
        return this.data;
    }

    public boolean ignoreEntities() {
        return this.ignoreEntities;
    }

    public boolean showAir() {
        return this.showAir;
    }

    public boolean showBoundingBox() {
        return this.showBoundingBox;
    }

    public float integrity() {
        return this.integrity;
    }

    public long seed() {
        return this.seed;
    }

    /** 仅用于日志。 */
    @Override
    public String toString() {
        return StructureBlockExtend.MODID + ":StructureBlockMessage[" + this.pos + " " + this.updateType + " " + this.mode
                + " " + this.name + " offset=" + this.offset + " size=" + this.size + "]";
    }
}
