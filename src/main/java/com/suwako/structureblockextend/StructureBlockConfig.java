package com.suwako.structureblockextend;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * 服务端权威的可调上限（COMMON 配置，两端各自读取本地文件）。
 *
 * <p>注意：这里的值只用于「玩家动作入口」（{@code StructureBlockNetwork} 里的服务端处理器）做钳制，
 * 不参与 NBT 反序列化。NBT 的钳制范围固定在 {@link StructureBlockLimits}，
 * 否则客户端与服务端的配置不一致时，客户端会把服务端同步下来的大尺寸再次压小，
 * GUI 显示与实际保存尺寸就会对不上。</p>
 */
public final class StructureBlockConfig {
    public static final ForgeConfigSpec.IntValue MAX_SIZE_PER_AXIS;
    public static final ForgeConfigSpec.IntValue MAX_OFFSET_PER_AXIS;
    public static final ForgeConfigSpec SPEC;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        MAX_SIZE_PER_AXIS = builder
                .comment("单个轴（x/y/z）允许的最大结构尺寸。原版为 48。",
                        "保存/加载的耗时与结构体积成正比（三轴都放大时是立方级增长），默认 256 已经比原版宽 5 倍以上。",
                        "范围 48..4096。")
                .defineInRange("maxSizePerAxis", 256, 48, 4096);

        MAX_OFFSET_PER_AXIS = builder
                .comment("posX / posY / posZ（结构相对结构方块的偏移）允许的最大绝对值。原版为 48。",
                        "范围 48..30000000。")
                .defineInRange("maxOffsetPerAxis", 512, 48, 30_000_000);

        SPEC = builder.build();
    }

    private StructureBlockConfig() {
    }

    public static int maxSizePerAxis() {
        return MAX_SIZE_PER_AXIS.get();
    }

    public static int maxOffsetPerAxis() {
        return MAX_OFFSET_PER_AXIS.get();
    }
}
