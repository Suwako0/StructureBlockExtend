package com.suwako.structureblockextend.mixin;

import com.suwako.structureblockextend.StructureBlockBorder;
import com.suwako.structureblockextend.net.ClearStructurePayload;
import com.suwako.structureblockextend.net.StructureBlockPayload;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.StructureBlockEditScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundSetStructureBlockPacket;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.properties.StructureMode;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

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
public abstract class StructureBlockEditScreenMixin extends Screen {
    @Shadow @Final private StructureBlockEntity structure;
    @Shadow private EditBox posXEdit;
    @Shadow private EditBox posYEdit;
    @Shadow private EditBox posZEdit;
    @Shadow private EditBox sizeXEdit;
    @Shadow private EditBox sizeYEdit;
    @Shadow private EditBox sizeZEdit;
    @Unique private Button sbe$clearButton;

    protected StructureBlockEditScreenMixin(Component title) {
        super(title);
    }

    @Shadow
    private boolean sendToServer(StructureBlockEntity.UpdateType type) {
        throw new AssertionError();
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void sbe$addClearButton(CallbackInfo ci) {
        ClientPacketListener connection = minecraft.getConnection();
        if (connection != null && connection.hasChannel(ClearStructurePayload.TYPE)) {
            sbe$clearButton = addRenderableWidget(Button.builder(Component.translatable("button.structureblockextend.clear"),
                    button -> sbe$confirmClear()).bounds(width / 2 + 54, 4, 100, 20).build());
            sbe$setClearVisibility(structure.getMode());
        }
    }

    @Inject(method = "updateMode", at = @At("TAIL"))
    private void sbe$updateClearButton(StructureMode mode, CallbackInfo ci) {
        sbe$setClearVisibility(mode);
    }

    @Unique
    private void sbe$setClearVisibility(StructureMode mode) {
        if (sbe$clearButton != null) {
            sbe$clearButton.visible = mode == StructureMode.SAVE || mode == StructureMode.LOAD;
        }
    }

    @Unique
    private void sbe$confirmClear() {
        BlockPos offset;
        Vec3i size;
        try {
            // 非法文本不能像普通保存那样回退到 0，否则有可能清错位置。
            offset = new BlockPos(Integer.parseInt(posXEdit.getValue()), Integer.parseInt(posYEdit.getValue()),
                    Integer.parseInt(posZEdit.getValue()));
            size = new Vec3i(Integer.parseInt(sizeXEdit.getValue()), Integer.parseInt(sizeYEdit.getValue()),
                    Integer.parseInt(sizeZEdit.getValue()));
        } catch (NumberFormatException e) {
            minecraft.player.sendSystemMessage(Component.translatable("message.structureblockextend.invalid"));
            return;
        }
        BlockPos pos = structure.getBlockPos();
        StructureBlockEntity preview = new StructureBlockEntity(pos, structure.getBlockState());
        preview.setStructurePos(offset);
        preview.setStructureSize(size);
        preview.setMirror(structure.getMirror());
        preview.setRotation(structure.getRotation());
        AABB box = StructureBlockBorder.boundingBox(preview);
        ClearStructurePayload request = ClearStructurePayload.of(pos, box, minecraft.level);
        if (size.getX() <= 0 || size.getY() <= 0 || size.getZ() <= 0 || !request.inWorld(minecraft.level)) {
            minecraft.player.sendSystemMessage(Component.translatable("message.structureblockextend.invalid"));
            return;
        }

        // 叠加确认框，取消或按 Esc 后保留所有未提交的输入。
        ConfirmScreen confirm = new ConfirmScreen(accepted -> {
            minecraft.popGuiLayer();
            if (accepted && sendToServer(StructureBlockEntity.UpdateType.UPDATE_DATA)) {
                ClientPacketDistributor.sendToServer(request);
                minecraft.setScreen(null);
            }
        }, Component.translatable("button.structureblockextend.clear"),
                Component.translatable("message.structureblockextend.confirm", request.min().toShortString(), request.max().toShortString()),
                Component.translatable("button.structureblockextend.clear"), CommonComponents.GUI_CANCEL);
        minecraft.pushGuiLayer(confirm);
        confirm.setDelay(10);
    }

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
