package com.suwako.structureblockextend;

import com.mojang.logging.LogUtils;
import com.suwako.structureblockextend.net.StructureBlockNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import org.slf4j.Logger;

/**
 * Structure Block Extend —— 解除原版结构方块 48 格的尺寸上限（Minecraft 1.20.1 / Forge 47）。
 *
 * <p>原版 1.20.1 的 48 上限来自三处，本模组逐个拆掉：</p>
 * <ol>
 *   <li>{@code ServerboundSetStructureBlockPacket} 在网络层用 {@code writeByte} 编码 size/offset，
 *       读回来时 {@code Mth.clamp(..., 0, 48)} / {@code ±48} —— 这是真正的硬闸口，客户端填多少都会被压回 48。
 *       那是原版包的线上格式，不能直接改；本模组在数值超出原版可编码范围时改走自定义包
 *       {@link com.suwako.structureblockextend.net.StructureBlockMessage}，服务端收到后重新构造
 *       一个原版包并交给原版 {@code handleSetStructureBlock} 处理（保存 / 加载 / 探测 / 应用数据全部复用原版逻辑）。</li>
 *   <li>{@code StructureBlockEntity#load} 从 NBT 读 size 时钳到 0..48、offset 钳到 -48..48，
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

    public StructureBlockExtend() {
        // 服务端权威的尺寸上限：COMMON 配置文件 config/structureblockextend-common.toml。
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, StructureBlockConfig.SPEC);
        StructureBlockNetwork.init();
        MinecraftForge.EVENT_BUS.addListener((TickEvent.LevelTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) {
                StructureClear.tick(level);
            }
        });
        // 注意：构造期配置还没加载，这里不能读 ConfigValue（会抛 "Cannot get config value before config is loaded"）。
        LOGGER.info("{} loaded: vanilla 48-block structure size limit is lifted (config: config/structureblockextend-common.toml)", MODID);
    }
}
