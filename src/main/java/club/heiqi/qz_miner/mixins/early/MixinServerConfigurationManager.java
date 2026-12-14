package club.heiqi.qz_miner.mixins.early;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import club.heiqi.qz_miner.core.PlayerManager;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.management.PlayerList;

/**
 * 将玩家实例生命周期绑定到 vanilla 重生和跨维度提交边界。
 *
 * <p>1.12.2 与 1.7.10 的差异：{@code ServerConfigurationManager} 改名为 {@link PlayerList}；
 * 重生方法 {@code respawnPlayer(EntityPlayerMP,int,boolean)} 改名为
 * {@code recreatePlayerEntity(EntityPlayerMP,int,boolean)}。方法名在 1.12.2 已有稳定
 * MCP 名，故不再保留 {@code func_} 备用名。</p>
 *
 * <p><b>登录注册不在此处</b>：1.12.2 的 {@code PlayerList.initializeConnectionToPlayer} 是
 * Forge 补丁方法（无 vanilla SRG 映射），Mixin refmap 无法定位（"Unable to locate obfuscation
 * mapping"），注入必然失效。登录注册改由 FML 总线事件
 * {@code net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent} 承担
 * （见 {@code PlayerLoginListener}）。</p>
 */
@Mixin(PlayerList.class)
public class MixinServerConfigurationManager {

    @Inject(
        method = "recreatePlayerEntity(Lnet/minecraft/entity/player/EntityPlayerMP;IZ)"
            + "Lnet/minecraft/entity/player/EntityPlayerMP;",
        at = @At("HEAD"),
        require = 1)
    private void beforeRespawn(EntityPlayerMP player, int dimension, boolean conqueredEnd,
            CallbackInfoReturnable<EntityPlayerMP> cir) {
        PlayerManager.beforeVanillaRespawn(player);
    }

    @Inject(
        method = "recreatePlayerEntity(Lnet/minecraft/entity/player/EntityPlayerMP;IZ)"
            + "Lnet/minecraft/entity/player/EntityPlayerMP;",
        at = @At("RETURN"),
        require = 1)
    private void onRespawnCommitted(EntityPlayerMP player, int dimension, boolean conqueredEnd,
            CallbackInfoReturnable<EntityPlayerMP> cir) {
        PlayerManager.onVanillaRespawnCommitted(player, cir.getReturnValue());
    }

    /**
     * 1.12.2 把 1.7.10 的 {@code transferPlayerToDimension(EntityPlayerMP,int,Teleporter)} 改为
     * {@code changePlayerDimension(EntityPlayerMP,int)}：Teleporter 参数被移除，维度切换的
     * 传送细节下沉到 {@code EntityPlayerMP.changeDimension}。基线语义（维度提交前后各一个边界钩子）
     * 由 HEAD/RETURN 两个注入点保持。
     */
    @Inject(
        method = "changePlayerDimension(Lnet/minecraft/entity/player/EntityPlayerMP;I)V",
        at = @At("HEAD"),
        require = 1)
    private void beforeDimensionChange(EntityPlayerMP player, int dimension, CallbackInfo ci) {
        PlayerManager.beforeVanillaDimensionChange(player);
    }

    @Inject(
        method = "changePlayerDimension(Lnet/minecraft/entity/player/EntityPlayerMP;I)V",
        at = @At("RETURN"),
        require = 1)
    private void onDimensionChangeCommitted(EntityPlayerMP player, int dimension, CallbackInfo ci) {
        PlayerManager.onVanillaDimensionChangeCommitted(player);
    }
}
