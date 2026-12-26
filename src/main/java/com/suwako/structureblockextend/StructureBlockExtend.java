package com.suwako.structureblockextend;

import com.mojang.logging.LogUtils;
import com.suwako.structureblockextend.net.StructureBlockNetwork;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.minecraft.server.level.ServerLevel;
import org.slf4j.Logger;

/**
 * Structure Block Extend —— 解除原版结构方块 48 格的尺寸上限。
 *
 * <p>原版 1.21.1 的 48 上限来自三处，本模组逐个拆掉：</p>
 * <ol>
 *   <li>{@code ServerboundSetStructureBlockPacket} 在网络层用 {@code writeByte} 编码 size/offset，
 *       读回来时 {@code Mth.clamp(..., 0, 48)} —— 这是真正的硬闸口，客户端填多少都会被压回 48。
 *       由于那是原版包的线上格式，不能直接改；本模组在尺寸超出原版可编码范围时改走自定义载荷
 *       {@link com.suwako.structureblockextend.net.StructureBlockPayload}，服务端收到后重新
 *       构造原版包并交给原版 handler 处理（保存 / 加载 / 探测 / 应用数据全部复用原版逻辑）。</li>
 *   <li>{@code StructureBlockEntity#loadAdditional} 从 NBT 读 size 时钳到 0..48、offset 钳到 -48..48，
 *       由 {@link com.suwako.structureblockextend.mixin.StructureBlockEntityMixin} 放宽。</li>
 *   <li>客户端 GUI 的发包路径：{@code StructureBlockEditScreen#sendToServer} 由
 *       {@link com.suwako.structureblockextend.mixin.StructureBlockEditScreenMixin} 拦截。</li>
 * </ol>
 *
 * <p>结构本身（{@code StructureTemplate#fillFromWorld} / {@code placeInWorld}）没有任何尺寸上限，
 * 所以拆掉上面三处后，保存与加载都按玩家填写的尺寸工作。</p>
 */
@Mod(StructureBlockExtend.MODID)
public final class StructureBlockExtend {
    public static final String MODID = "structureblockextend";
    private static final Logger LOGGER = LogUtils.getLogger();

    public StructureBlockExtend(IEventBus modEventBus, ModContainer modContainer) {
        // 服务端权威的尺寸上限：COMMON 配置文件 config/structureblockextend-common.toml。
        modContainer.registerConfig(ModConfig.Type.COMMON, StructureBlockConfig.SPEC);
        // 自定义载荷注册（mod bus）。显式注册而不是 @EventBusSubscriber(bus = MOD)：
        // 1.21.1 的 FML 已把该注解的 bus 字段标记为待删除。
        modEventBus.addListener(StructureBlockNetwork::registerPayloads);
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post event) -> {
            if (event.getLevel() instanceof ServerLevel level) {
                StructureClear.tick(level);
            }
        });
        // 注意：构造期配置还没加载，这里不能读 ConfigValue（会抛 "Cannot get config value before config is loaded"）。
        LOGGER.info("{} loaded: vanilla 48-block structure size limit is lifted (config: config/structureblockextend-common.toml)", MODID);
    }
}
