package com.suwako.structureblockextend.net;

import com.suwako.structureblockextend.StructureBlockConfig;
import com.suwako.structureblockextend.StructureClear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetStructureBlockPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 自定义载荷的注册与服务端处理。
 *
 * <p>服务端收到大尺寸提交后：先按 {@link StructureBlockConfig} 钳制到本服允许的范围，
 * 再把值原样塞回一个原版 {@link ServerboundSetStructureBlockPacket}（它的构造器不做任何钳制，
 * 钳制只发生在网络反序列化那一侧），最后交给原版
 * {@code ServerGamePacketListenerImpl#handleSetStructureBlock} 处理 ——
 * 保存 / 加载 / 探测 / 应用数据、成功失败提示、方块同步全部复用原版逻辑，行为零分歧。</p>
 */
public final class StructureBlockNetwork {
    /** 载荷版本号；与原版无模组服务端共存时用 optional 注册，避免把只装了客户端的玩家踢下线。 */
    private static final String PAYLOAD_VERSION = "1";

    private StructureBlockNetwork() {
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(PAYLOAD_VERSION)
                .optional()
                .playToServer(ClearStructurePayload.TYPE, ClearStructurePayload.STREAM_CODEC, (request, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        StructureClear.start(player, request);
                    }
                })
                .playToServer(StructureBlockPayload.TYPE, StructureBlockPayload.STREAM_CODEC, StructureBlockNetwork::handle);
    }

    private static void handle(StructureBlockPayload payload, IPayloadContext context) {
        // 注册时用的是默认的 MAIN 线程策略；enqueueWork 在主线程上会立即执行，这里只是双保险。
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            int maxSize = StructureBlockConfig.maxSizePerAxis();
            int maxOffset = StructureBlockConfig.maxOffsetPerAxis();

            BlockPos offset = payload.offset();
            Vec3i size = payload.size();
            BlockPos safeOffset = new BlockPos(
                    Mth.clamp(offset.getX(), -maxOffset, maxOffset),
                    Mth.clamp(offset.getY(), -maxOffset, maxOffset),
                    Mth.clamp(offset.getZ(), -maxOffset, maxOffset));
            Vec3i safeSize = new Vec3i(
                    Mth.clamp(size.getX(), 0, maxSize),
                    Mth.clamp(size.getY(), 0, maxSize),
                    Mth.clamp(size.getZ(), 0, maxSize));

            boolean clamped = safeOffset.getX() != offset.getX()
                    || safeOffset.getY() != offset.getY()
                    || safeOffset.getZ() != offset.getZ()
                    || safeSize.getX() != size.getX()
                    || safeSize.getY() != size.getY()
                    || safeSize.getZ() != size.getZ();

            ServerboundSetStructureBlockPacket vanilla = new ServerboundSetStructureBlockPacket(
                    payload.pos(),
                    payload.updateType(),
                    payload.mode(),
                    payload.name(),
                    safeOffset,
                    safeSize,
                    payload.mirror(),
                    payload.rotation(),
                    payload.data(),
                    payload.ignoreEntities(),
                    payload.strict(),
                    payload.showAir(),
                    payload.showBoundingBox(),
                    payload.integrity(),
                    payload.seed());

            // 原版 handler 自己会校验 canUseGameMasterBlocks()，权限判定不需要我们重复一遍。
            context.handle(vanilla);

            if (clamped) {
                player.sendSystemMessage(
                        Component.translatable("message.structureblockextend.clamped",
                                Component.literal(size.getX() + "x" + size.getY() + "x" + size.getZ()),
                                Component.literal(safeSize.getX() + "x" + safeSize.getY() + "x" + safeSize.getZ()),
                                maxSize, maxOffset),
                        false);
            }
        });
    }
}
