package club.heiqi.qz_miner.testsupport;

/**
 * 需要真实 Minecraft 常量的测试基类。
 *
 * <p>1.12.2 的 {@code Blocks}/{@code Items}/{@code SoundEvents} 要求先
 * {@code Bootstrap.register()}，且 {@code Block} 构造器会级联读取
 * {@code SoundType → SoundEvents}。测试类常把 Block 放在
 * {@code static final} 字段里，而 {@code @BeforeClass} 晚于静态字段求值，
 * 因此只能靠「父类静态块先于子类静态块执行」这一 JVM 保证来提前引导。</p>
 *
 * <p>任何直接或间接构造 Block/Item、或读取 {@code Blocks.*}/{@code Items.*}
 * 的测试类都应继承本类。</p>
 */
public abstract class MinecraftBootstrappedTest {

    static {
        MinecraftTestBootstrap.ensureRegistered();
    }
}
