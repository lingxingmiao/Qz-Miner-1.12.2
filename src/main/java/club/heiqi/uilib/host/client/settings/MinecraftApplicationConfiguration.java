package club.heiqi.uilib.host.client.settings;

import java.io.File;
import java.util.Objects;

import club.heiqi.uilib.ui.config.ConfigDocument;
import club.heiqi.uilib.ui.config.ConfigSchema;
import club.heiqi.uilib.ui.config.ConfigSession;
import club.heiqi.uilib.ui.reactive.Owner;
import club.heiqi.uilib.ui.reactive.ReactiveDomain;
import club.heiqi.uilib.ui.scene.control.ScrollConfiguration;
import club.heiqi.uilib.ui.scene.control.ThemeConfiguration;

/**
 * MC 应用配置装配（1.12.2 精简版）。
 *
 * <p>上游这个类装配「字体候选 + 原版字体替换 + 主题 + 滚动」整条链，依赖
 * {@code host.resource}、{@code host.font} 与文件事务。Miner 只需要 HUD 与设置页可用的
 * {@link ThemeConfiguration} 与 {@link ScrollConfiguration}。</p>
 *
 * <p>因此这里用一个只含主题/滚动两个键的内存 {@link ConfigSession} 提供它们，
 * 不读写磁盘、不替换原版字体。Miner 自己的外观（尺寸、位置、配色）由
 * {@code config/qz_miner.yaml} 的 {@code client.hud*} 键控制，与本会话无关。</p>
 */
public final class MinecraftApplicationConfiguration {

    /**
     * 内联 domain。
     *
     * <p>用 {@link ReactiveDomain#direct()} 而非自定义 executor：这样 {@code execute()}
     * 在当前线程同步运行，且会正确设置 {@link ReactiveDomain#current()}。
     * {@code ConfigSession}/{@code ThemeConfiguration} 的构造器会检查
     * {@code ReactiveDomain.current() == 所属 domain}，必须在 {@code execute()} 内创建，
     * 否则抛「不可跨域直接访问状态」。</p>
     */
    private static final ReactiveDomain DOMAIN = ReactiveDomain.direct();

    private static ConfigSession session;
    private static ThemeConfiguration themes;
    private static ScrollConfiguration scroll;

    private MinecraftApplicationConfiguration() {
    }

    /**
     * 安装主题与滚动配置。
     *
     * <p>必须在客户端主线程调用；重复安装抛异常，与上游契约一致。</p>
     *
     * @param ignoredLegacyFile 保留上游签名；精简版不需要旧配置文件
     */
    public static synchronized void load(File ignoredLegacyFile) {
        if (session != null) {
            throw new IllegalStateException("MC应用配置重复安装");
        }
        // ConfigSession / ThemeConfiguration / ScrollConfiguration 都会在构造时
        // 检查 ReactiveDomain.current()，因此必须在 DOMAIN.execute() 内创建。
        DOMAIN.execute(() -> {
            ConfigSchema schema = ConfigSchema.of(ThemeConfiguration.KEY, ScrollConfiguration.KEY);
            ConfigSession created = new ConfigSession(DOMAIN, schema);
            created.publish(ConfigDocument.defaults(schema));
            Owner owner = DOMAIN.owner();
            themes = new ThemeConfiguration(DOMAIN, created, owner);
            scroll = new ScrollConfiguration(DOMAIN, created, owner);
            session = created;
        });
    }

    public static ThemeConfiguration themes() {
        if (themes == null) {
            throw new IllegalStateException("MC应用配置尚未安装");
        }
        return themes;
    }

    public static ScrollConfiguration scroll() {
        if (scroll == null) {
            throw new IllegalStateException("MC应用配置尚未安装");
        }
        return scroll;
    }

    /** 客户端退出时释放；页面借用关系随各自会话释放。 */
    public static synchronized void close() {
        DOMAIN.execute(() -> {
            session = null;
            themes = null;
            scroll = null;
        });
    }

    /** 诊断：当前是否为已安装状态。 */
    public static synchronized boolean installed() {
        return Objects.nonNull(session);
    }
}
