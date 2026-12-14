package club.heiqi.qz_miner.testsupport;

import net.minecraft.init.Bootstrap;

/**
 * 纯 JVM 测试的 Minecraft 引导。
 *
 * <p>1.7.10 的 {@code Blocks}/{@code Items} 可以在静态初始化里直接读写注册表；
 * 1.12.2 改成「必须先 {@link Bootstrap#register()}，否则访问 Blocks/Items/Sounds
 * 直接抛 {@code RuntimeException: Accessed ... before Bootstrap!}」。
 * 而且 {@code Block} 的构造器会读取 {@code SoundType}，后者又读 {@code SoundEvents}，
 * 所以引导必须早于<b>任何</b> Block 子类的静态初始化（包括测试类自己的 {@code <clinit>}）。</p>
 *
 * <p>{@code @BeforeClass} 做不到这一点：测试类的静态字段先于它求值。因此本类提供
 * 一个可在测试类静态字段声明处内联调用的 {@link #ensureRegistered()}，
 * 并在 {@link MinecraftBootstrapRoot} 中通过 JUnit {@code RunListener} 兜底。</p>
 *
 * <p>引导是全局一次性的，重复调用安全。</p>
 */
public final class MinecraftTestBootstrap {

    private static boolean bootstrapped;

    private MinecraftTestBootstrap() {
    }

    /** 幂等引导；返回后 Blocks/Items/Sounds 常量可用。 */
    public static synchronized void ensureRegistered() {
        if (bootstrapped) {
            return;
        }
        Bootstrapping.force();
        bootstrapped = true;
    }

    /** 单独一层，避免 {@code Bootstrap.register()} 抛错时污染自身类的初始化状态。 */
    private static final class Bootstrapping {
        static void force() {
            Bootstrap.register();
        }
    }
}
