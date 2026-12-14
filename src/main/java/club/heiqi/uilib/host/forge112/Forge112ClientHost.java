package club.heiqi.uilib.host.forge112;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import club.heiqi.uilib.host.client.font.MinecraftFontServices;
import club.heiqi.uilib.host.client.image.MinecraftImageServices;

/**
 * UILib 客户端宿主的外围接线（1.12.2）。
 *
 * <p>服务本体由 {@link UILibForge112} 在 init 阶段安装（字体 → 图像）；
 * 本类只负责持续维护：每个客户端 tick 推进资源泵与图像资源准备。</p>
 */
@SideOnly(Side.CLIENT)
public final class Forge112ClientHost {

    private static boolean installed;

    private Forge112ClientHost() {
    }

    /** 幂等注册 tick 监听；由 {@link UILibForge112#initialize} 在服务安装后调用。 */
    public static void install() {
        if (installed) {
            return;
        }
        installed = true;
        MinecraftForge.EVENT_BUS.register(new Forge112ClientHost());
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        // 图像资源准备与字体批处理都只在服务已安装时推进。
        if (MinecraftFontServices.installedOrNull() != null) {
            MinecraftImageServices.prepareResources();
        }
    }
}
