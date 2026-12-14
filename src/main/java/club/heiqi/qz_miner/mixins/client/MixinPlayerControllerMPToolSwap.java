package club.heiqi.qz_miner.mixins.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import club.heiqi.qz_miner.ClientProxy;
import club.heiqi.qz_miner.client.toolswap.AutoToolSwapHooks;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.util.math.BlockPos;

/**
 * 捕获客户端原版真正完成方块破坏的最早返回信号。
 *
 * <p>1.12.2 与 1.7.10 的差异：{@code onPlayerDestroyBlock} 的签名由
 * {@code (IIII)Z} 改为 {@code (BlockPos)Z}，坐标从 {@link BlockPos} 取得。</p>
 */
@Mixin(value = PlayerControllerMP.class, remap = false)
public abstract class MixinPlayerControllerMPToolSwap {

    /** 仅 true 返回值代表本地成功破坏；左键/C07 不作为冻结信号。 */
    @Inject(method = "onPlayerDestroyBlock(Lnet/minecraft/util/math/BlockPos;)Z", at = @At("RETURN"))
    private void qzMiner$afterPlayerDestroyBlock(
            BlockPos pos, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ()) {
            if (ClientProxy.chainPreviewController != null) {
                ClientProxy.chainPreviewController.onLocalBlockDestroyed(pos.getX(), pos.getY(), pos.getZ());
            }
            AutoToolSwapHooks.onLocalBlockDestroyed();
        }
    }
}
