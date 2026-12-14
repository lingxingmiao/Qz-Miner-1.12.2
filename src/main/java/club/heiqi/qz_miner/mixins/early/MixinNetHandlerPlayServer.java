package club.heiqi.qz_miner.mixins.early;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import club.heiqi.qz_miner.core.PlayerManager;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.util.text.ITextComponent;

/**
 * 注入到 {@code NetHandlerPlayServer.onDisconnect}，在原版注回逻辑之前按 endpoint identity 销毁玩家实例。
 *
 * <p>1.12.2 与 1.7.10 的差异：{@code IChatComponent} 改名为 {@link ITextComponent}
 * （包 {@code net.minecraft.util.text}），因此描述符必须同步为
 * {@code (Lnet/minecraft/util/text/ITextComponent;)V}。</p>
 */
@Mixin(NetHandlerPlayServer.class)
public class MixinNetHandlerPlayServer {

    @Inject(
        method = "onDisconnect(Lnet/minecraft/util/text/ITextComponent;)V",
        at = @At("HEAD"),
        require = 1)
    private void onPlayerDisconnect(ITextComponent reason, CallbackInfo ci) {
        NetHandlerPlayServer self = (NetHandlerPlayServer) (Object) this;
        EntityPlayerMP player = self.player;
        if (player != null) {
            PlayerManager.onVanillaDisconnect(player, reason);
        }
    }
}
