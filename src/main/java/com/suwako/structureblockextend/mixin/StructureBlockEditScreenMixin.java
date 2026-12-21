package com.suwako.structureblockextend.mixin;

import com.suwako.structureblockextend.net.StructureBlockPayload;
import net.minecraft.client.gui.screens.inventory.StructureBlockEditScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundSetStructureBlockPacket;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 客户端结构方块界面的发包拦截。
 *
 * <p>原版 {@code StructureBlockEditScreen#sendToServer} 把界面里填的数字直接塞进
 * {@link ServerboundSetStructureBlockPacket} 再交给连接发送；而那个包在网络上用 byte 编码尺寸与偏移，
 * 服务端读回来后钳到 48 —— 玩家填 300 也只存 48。这里在发送前检查：只要 offset 或 size 超出原版
 * 可无损表达的范围，就改发 {@link StructureBlockPayload}（走 NeoForge 自定义载荷），
 * 服务端会把它还原成原版包再走原版逻辑。</p>
 *
 * <p>三种情况保持原版行为：</p>
 * <ul>
 *   <li>数值在原版范围内 —— 直接发原版包，与原版逐字节一致；</li>
 *   <li>服务端没装本模组（{@code hasChannel} 为 false）—— 退回原版包（此时本来也做不到大尺寸）；</li>
 *   <li>非结构方块包 —— 原样转发。</li>
 * </ul>
 */
@Mixin(StructureBlockEditScreen.class)
public final class StructureBlockEditScreenMixin {
    @Redirect(
            method = "sendToServer",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
    private void sbe$sendExtendedStructurePacket(ClientPacketListener connection, Packet<?> packet) {
        if (packet instanceof ServerboundSetStructureBlockPacket vanilla
                && StructureBlockPayload.needsExtendedPath(vanilla)
                && connection.hasChannel(StructureBlockPayload.TYPE)) {
            ClientPacketDistributor.sendToServer(StructureBlockPayload.from(vanilla));
            return;
        }
        connection.send(packet);
    }
}
