package com.suwako.structureblockextend;

import com.suwako.structureblockextend.net.ClearStructurePayload;
import java.util.Collections;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StructureMode;
import net.minecraft.world.phys.Vec3;

/** 只在服务端主线程运行。按区块分批，不为整个结构分配坐标集合。 */
public final class StructureClear {
    private static final Map<ServerLevel, StructureClear> ACTIVE = new WeakHashMap<>();
    private final UUID owner;
    private final BlockPos min;
    private final BlockPos max;
    private int chunkX;
    private int chunkZ;
    private Iterator<BlockPos> blocks = Collections.emptyIterator();
    private long changed;

    private StructureClear(UUID owner, ClearStructurePayload area) {
        this.owner = owner;
        min = area.min();
        max = area.max();
        chunkX = min.getX() >> 4;
        chunkZ = min.getZ() >> 4;
    }

    public static void start(ServerPlayer player, ClearStructurePayload request) {
        ServerLevel level = player.level();
        BlockPos pos = request.pos();
        if (!player.canUseGameMasterBlocks() || player.distanceToSqr(Vec3.atCenterOf(pos)) > 64
                || !level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof StructureBlockEntity structure)
                || !allowed(structure)) {
            player.sendSystemMessage(Component.translatable("message.structureblockextend.invalid"), false);
            return;
        }

        ClearStructurePayload area = ClearStructurePayload.of(pos, StructureBlockBorder.boundingBox(structure), level);
        // UPDATE_DATA 可能被服务端钳制，绝不能清空与玩家确认不一致的区域。
        if (!area.equals(request) || !area.inWorld(level)) {
            player.sendSystemMessage(Component.translatable("message.structureblockextend.invalid"), false);
        } else if (ACTIVE.containsKey(level)) {
            player.sendSystemMessage(Component.translatable("message.structureblockextend.busy"), false);
        } else {
            ACTIVE.put(level, new StructureClear(player.getUUID(), area));
            player.sendSystemMessage(Component.translatable("message.structureblockextend.started"), false);
        }
    }

    private static boolean allowed(StructureBlockEntity structure) {
        StructureMode mode = structure.getMode();
        Vec3i size = structure.getStructureSize();
        BlockPos offset = structure.getStructurePos();
        int limit = StructureBlockConfig.maxSizePerAxis();
        int distance = StructureBlockConfig.maxOffsetPerAxis();
        return (mode == StructureMode.SAVE || mode == StructureMode.LOAD)
                && size.getX() > 0 && size.getX() <= limit && size.getY() > 0 && size.getY() <= limit
                && size.getZ() > 0 && size.getZ() <= limit
                && Math.abs((long) offset.getX()) <= distance && Math.abs((long) offset.getY()) <= distance
                && Math.abs((long) offset.getZ()) <= distance;
    }

    public static void tick(ServerLevel level) {
        StructureClear job = ACTIVE.get(level);
        if (job != null && job.step(level)) {
            ACTIVE.remove(level);
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(job.owner);
            if (player != null) {
                player.sendSystemMessage(Component.translatable("message.structureblockextend.cleared", job.changed), false);
            }
        }
    }

    private boolean step(ServerLevel level) {
        long start = System.nanoTime();
        for (int i = 0; i < 16384 && System.nanoTime() - start < 5_000_000L; i++) {
            if (!blocks.hasNext() && !nextChunk()) {
                return true;
            }
            BlockPos pos = blocks.next();
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.AIR)) {
                continue;
            }
            if (state.hasBlockEntity() && level.getBlockEntity(pos) instanceof Clearable contents) {
                contents.clearContent();
            }
            if (level.setBlock(pos, Blocks.AIR.defaultBlockState(),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS)) {
                changed++;
            }
        }
        return false;
    }

    // BlockPos.betweenClosed 内部索引是 int，按区块切分也能避免大体积溢出。
    private boolean nextChunk() {
        if (chunkZ > (max.getZ() >> 4)) {
            return false;
        }
        int x = chunkX << 4;
        int z = chunkZ << 4;
        blocks = BlockPos.betweenClosed(Math.max(x, min.getX()), min.getY(), Math.max(z, min.getZ()),
                Math.min(x + 15, max.getX()), max.getY(), Math.min(z + 15, max.getZ())).iterator();
        if (++chunkX > (max.getX() >> 4)) {
            chunkX = min.getX() >> 4;
            chunkZ++;
        }
        return true;
    }
}
