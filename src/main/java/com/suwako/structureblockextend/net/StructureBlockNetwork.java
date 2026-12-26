package com.suwako.structureblockextend.net;

import com.suwako.structureblockextend.StructureBlockConfig;
import com.suwako.structureblockextend.StructureBlockExtend;
import com.suwako.structureblockextend.StructureClear;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetStructureBlockPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * 自定义包（Forge SimpleChannel）的注册与服务端处理。
 *
 * <p>服务端收到大尺寸提交后：先按 {@link StructureBlockConfig} 钳制到本服允许的范围，
 * 再把值原样塞回一个原版 {@link ServerboundSetStructureBlockPacket}（它的构造器不做任何钳制，
 * 钳制只发生在网络反序列化那一侧），最后交给原版
 * {@code ServerGamePacketListenerImpl#handleSetStructureBlock} 处理 ——
 * 保存 / 加载 / 探测 / 应用数据、成功失败提示、方块同步全部复用原版逻辑，行为零分歧。</p>
 */
public final class StructureBlockNetwork {
    /** 协议版本；两端版本不一致时 Forge 会拒绝该通道（避免旧客户端发出新字段顺序的包）。 */
    private static final String PROTOCOL_VERSION = "1";

    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(StructureBlockExtend.MODID, "structure_block"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals);

    // 单独协商清空功能，旧版对端仍可正常传输原有的结构方块设置。
    private static final SimpleChannel CLEAR = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(StructureBlockExtend.MODID, "clear_structure"),
            () -> PROTOCOL_VERSION,
            NetworkRegistry.acceptMissingOr(PROTOCOL_VERSION),
            NetworkRegistry.acceptMissingOr(PROTOCOL_VERSION));

    private StructureBlockNetwork() {
    }

    /** 在模组构造期调用：注册自定义包（服务端 → 只在主线程处理）。 */
    public static void init() {
        CLEAR.registerMessage(0, ClearStructurePayload.class, ClearStructurePayload::write,
                ClearStructurePayload::read, (request, supplier) -> {
                    NetworkEvent.Context context = supplier.get();
                    ServerPlayer player = context.getSender();
                    if (player != null) {
                        context.enqueueWork(() -> StructureClear.start(player, request));
                    }
                    context.setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(0,
                StructureBlockMessage.class,
                StructureBlockMessage::encode,
                StructureBlockMessage::decode,
                StructureBlockNetwork::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static boolean canClear(Connection connection) {
        return connection != null && CLEAR.isRemotePresent(connection);
    }

    public static void clear(ClearStructurePayload request) {
        CLEAR.sendToServer(request);
    }

    /** 客户端 → 服务端发送。 */
    public static void sendToServer(StructureBlockMessage message) {
        CHANNEL.sendToServer(message);
    }

    /**
     * 对端（服务端）是否装了本模组并协商出该通道。
     * 没装时客户端必须退回原版包，否则 Forge 会因未知通道直接抛异常。
     */
    public static boolean isRemoteChannelPresent(Connection connection) {
        return connection != null && CHANNEL.isRemotePresent(connection);
    }

    private static void handle(StructureBlockMessage message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> apply(message, context.getSender()));
        context.setPacketHandled(true);
    }

    private static void apply(StructureBlockMessage message, ServerPlayer player) {
        if (player == null) {
            return;
        }

        int maxSize = StructureBlockConfig.maxSizePerAxis();
        int maxOffset = StructureBlockConfig.maxOffsetPerAxis();

        BlockPos offset = message.offset();
        Vec3i size = message.size();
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
                message.pos(),
                message.updateType(),
                message.mode(),
                message.name(),
                safeOffset,
                safeSize,
                message.mirror(),
                message.rotation(),
                message.data(),
                message.ignoreEntities(),
                message.showAir(),
                message.showBoundingBox(),
                message.integrity(),
                message.seed());

        // 原版 handler 自己会校验 canUseGameMasterBlocks()，权限判定不需要我们重复一遍。
        player.connection.handleSetStructureBlock(vanilla);

        if (clamped) {
            player.displayClientMessage(
                    Component.translatable("message.structureblockextend.clamped",
                            size.getX() + "x" + size.getY() + "x" + size.getZ(),
                            safeSize.getX() + "x" + safeSize.getY() + "x" + safeSize.getZ(),
                            maxSize, maxOffset),
                    false);
        }
    }
}
