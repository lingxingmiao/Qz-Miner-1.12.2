package club.heiqi.qz_miner.core;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * 1.12.2 玩家登录注册的 FML 事件补偿。
 *
 * <p>基线（1.7.10）通过 Mixin 注入 {@code ServerConfigurationManager.initializeConnectionToPlayer}
 * 在登录提交时登记玩家。1.12.2 中该类改名 {@code PlayerList}，且 {@code initializeConnectionToPlayer}
 * 是 Forge 补丁方法（无 vanilla SRG 映射），Mixin refmap 无法定位、注入静默失效，导致
 * {@link PlayerManager} 永远查不到玩家、连锁配置确认卡在"待确认"。</p>
 *
 * <p>正确的登录事件是 <b>FML 侧</b>的
 * {@code net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent}（注意不是
 * {@code net.minecraftforge.event.entity.player.PlayerEvent}——后者在 1.12.2 只有
 * StartTracking/StopTracking 等，没有登录事件）。该事件在 FML 总线上、玩家完全登录后于服务端触发，
 * 玩家字段为 {@code .player}。{@link PlayerManager#onVanillaLoginCommitted} 幂等，可安全调用。</p>
 */
public final class PlayerLoginListener {

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP) {
            PlayerManager.onVanillaLoginCommitted((EntityPlayerMP) event.player);
        }
    }
}