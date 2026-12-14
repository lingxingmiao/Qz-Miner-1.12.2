package club.heiqi.qz_miner.testsupport;

import org.junit.runner.Description;
import org.junit.runner.notification.RunListener;

/**
 * JUnit 全局引导监听者。
 *
 * <p>1.12.2 的 {@code Blocks}/{@code Items}/{@code SoundEvents} 要求先
 * {@code Bootstrap.register()}，且引导必须早于测试类自身的静态初始化
 * （测试类常用 {@code static final Block X = new TestBlock(...)}）。</p>
 *
 * <p>{@code @BeforeClass} 晚于静态字段，因此改用 {@link RunListener}：在
 * {@code testRunStarted}（早于任何测试类的加载与静态初始化）完成引导。
 * 通过系统属性 {@code qz.test.bootstrap=...} 由构建注入，见 build.gradle.kts。</p>
 */
public final class MinecraftBootstrapRoot extends RunListener {

    @Override
    public void testRunStarted(Description description) {
        MinecraftTestBootstrap.ensureRegistered();
    }
}
