package club.heiqi.uilib.host.forge112;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import club.heiqi.uilib.host.client.font.MinecraftFontServices;
import club.heiqi.uilib.host.client.image.MinecraftImageServices;
import club.heiqi.uilib.host.client.settings.MinecraftApplicationConfiguration;

/**
 * {@code qz_uilib} 的 Forge 1.12.2 模组声明（随 Qz-Miner 一起分发）。
 *
 * <p><b>为什么需要这个类</b>：Qz-Miner 声明了
 * {@code required-after:qz_uilib@[5.0.0-beta4,6.0.0)}。FML 的依赖判定看的是
 * 「有没有注册 modid 为 qz_uilib 的模组」，而 UILib 的 Core 制品
 * （{@code qz_uilib-core-java8.jar}）是纯 Java 库，既没有 {@code @Mod} 类也没有
 * {@code mcmod.info}，不会被 FML 当作模组。</p>
 *
 * <p><b>初始化时序</b>：与上游 1.7.10 的 {@code ClientProxy} 一致——
 * preInit 安装应用配置（主题/滚动），init 依次安装字体服务与图像服务。
 * 顺序不可交换：图像服务在安装时会用字体服务取 GL 句柄。</p>
 */
@Mod(
        modid = UILibForge112.MODID,
        name = "Qz UILib",
        version = UILibVersion.VALUE,
        clientSideOnly = true,
        acceptedMinecraftVersions = "[1.12.2]",
        acceptableRemoteVersions = "*")
public final class UILibForge112 {

    public static final String MODID = "qz_uilib";

    @SideOnly(Side.CLIENT)
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        MinecraftApplicationConfiguration.load(event.getSuggestedConfigurationFile());
    }

    @SideOnly(Side.CLIENT)
    @Mod.EventHandler
    public void initialize(FMLInitializationEvent event) {
        if (event.getSide() != Side.CLIENT) {
            return;
        }
        // 顺序固定：字体服务先于图像服务（后者安装时用前者取 GL 句柄）。
        MinecraftFontServices.installShared();
        MinecraftImageServices.installShared();
        Forge112ClientHost.install();
    }
}
