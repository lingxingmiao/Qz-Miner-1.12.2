package club.heiqi.uilib.host.client.font;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.util.ResourceLocation;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import club.heiqi.uilib.host.client.gl.GlApi;
import club.heiqi.uilib.host.client.gl.GlGlyphAtlas;
import club.heiqi.uilib.host.client.gl.Lwjgl2GlApi;
import club.heiqi.uilib.host.client.settings.MinecraftApplicationConfiguration;
import club.heiqi.uilib.host.font.IsolatedFontEngine;
import club.heiqi.uilib.ui.scene.text.font.FontResources;
import club.heiqi.uilib.ui.scene.text.font.FontSource;
import club.heiqi.uilib.ui.scene.text.font.FontTextService;

/**
 * MC 字体服务装配（1.12.2）。
 *
 * <p><b>与上游的对应关系</b>：本类按 1.7.10 原实现移植，保留「客户端 init 主动
 * {@link #installShared()} 一次性建立 {@link ClientFontServices}」这一核心时序。
 * 懒加载是错的：{@code MinecraftSceneHost} 在 HUD 首帧就会读 {@code shared()}，
 * 而字体资源准备需要 ResourceManager 与 GL 上下文都就绪，只能在 init 阶段完成。</p>
 *
 * <p><b>刻意省略</b>：原版字体替换（{@code MinecraftVanillaFont}）与字体候选配置
 * （{@code VanillaFontOptions} / {@code MinecraftVanillaFont} 一整套）。
 * 它们牵动 {@code host.resource}、{@code host.font} 与原版 {@code FontRenderer} 的 Mixin；
 * Miner 的 HUD/设置页只需要一个可用的排版服务。省掉后：
 * <ul>
 *   <li>UILib 页面内文字排版正常（走 {@code ClientFontServices}）；</li>
 *   <li>游戏原版界面的字体不会被替换（保持原版外观）；</li>
 *   <li>{@code configurationChanged}/{@code validateCandidates} 退化为无候选的空实现。</li>
 * </ul></p>
 */
public final class MinecraftFontServices {

    private static final Logger LOG = LogManager.getLogger("Qz-UILib");

    private static ClientFontServices shared;
    private static ResourceFonts loader;
    private static Thread thread;
    private static long revision;
    private static boolean installed;

    private MinecraftFontServices() {
    }

    /**
     * 安装客户端字体服务。
     *
     * <p>必须在客户端主线程、且 GL 上下文可用时调用（即 {@code FMLInitializationEvent}）。</p>
     */
    public static void installShared() {
        if (installed) {
            checkThread();
            if (shared == null) {
                throw new IllegalStateException("客户端字体 owner 已退出，不可重新注册 reload listener");
            }
            return;
        }
        thread = Thread.currentThread();
        IResourceManager resources = Minecraft.getMinecraft().getResourceManager();
        if (!(resources instanceof IReloadableResourceManager)) {
            throw new IllegalStateException("字体资源要求可重载的 MC ResourceManager");
        }
        ResourceFonts initial = new ResourceFonts(resources, thread);
        try {
            long generation = ++revision;
            List<FontSource> builtins = FontTextService.defaultSources(initial, generation);
            FontResources prepared = FontResources.prepare(initial, generation, builtins,
                    Collections.<FontSource>emptyList());
            GlApi gl = new Lwjgl2GlApi();
            shared = new ClientFontServices(
                    prepared,
                    fontSettings(gl),
                    // HUD/原版适配都是独立 consumer：自动单次范围（每帧 begin/end 配对重置上传预算）。
                    // 传 true 会要求宿主显式管理 presentation 边界，但本 port 无任何 endPresentation 调用，
                    // 导致预算帧1耗尽后永久归零、canSubmit 恒 false、字形永不上传（文字全灭、表盘幸存）。
                    false,
                    IsolatedFontEngine.shared(),
                    gl,
                    GlProgramProviderHolder.NONE);
            loader = initial;
        } catch (IOException failure) {
            throw new IllegalStateException("客户端字体服务安装失败", failure);
        }
        installed = true;
        LOG.info("[Qz-UILib] 字体服务已安装（版本代际 {}）", revision);
    }

    private static ClientFontServices.Settings fontSettings(GlApi gl) {
        // 沿用上游默认预算；这里只取 defaults()，不做 GlGlyphAtlas 的显式预算改写。
        return ClientFontServices.Settings.defaults();
    }

    private static void checkThread() {
        if (Thread.currentThread() != thread) {
            throw new IllegalStateException("MC字体资源仅限客户端主线程");
        }
    }

    /** 返回已发布的字体排版代际，供外部缓存响应资源重载与候选变化。 */
    public static long fontGeneration() {
        return shared().fonts().generation();
    }

    public static long resourceRevision() {
        checkThread();
        return revision;
    }

    public static ClientFontServices shared() {
        checkThread();
        if (shared == null) {
            throw new IllegalStateException("客户端字体服务尚未安装或已关闭");
        }
        return shared;
    }

    /** 字体候选是否可热更新；本移植不替换原版字体，恒为 false。 */
    public static boolean configurationUpdateAvailable() {
        return false;
    }

    /** 字体候选更新通知；无候选来源，保持空实现以维持契约。 */
    public static void configurationChanged(List<String> declarations) {
        // 不替换原版字体，无候选可应用。
    }

    /** 候选字体验证；无候选，原样返回。 */
    public static List<String> validateCandidates(List<String> declarations) {
        return declarations == null ? Collections.<String>emptyList() : declarations;
    }

    /** 批处理开关变化通知；本移植使用默认设置，保持空实现。 */
    public static void batchingChanged(boolean enabled) {
        // 不参与字体批处理策略切换。
    }

    /** 结束字体服务并释放 GL 资源；幂等。 */
    public static void closeShared() {
        if (shared == null) {
            return;
        }
        checkThread();
        ClientFontServices owner = shared;
        shared = null;
        try (ClientFontServices closing = owner;
                AutoCloseable configuration = MinecraftApplicationConfiguration::close) {
            // 先结束字体 owner，再释放应用配置，与上游顺序一致。
        } catch (RuntimeException | Error failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalStateException("MC字体资源退出失败", failure);
        } finally {
            if (loader != null) {
                loader.retire();
                loader = null;
            }
        }
    }

    /** 供诊断使用：已安装的共享实例，未安装时为 null。 */
    public static ClientFontServices installedOrNull() {
        return shared;
    }

    /** 延迟持有空 program provider，避免不必要的类初始化。 */
    private static final class GlProgramProviderHolder {
        static final club.heiqi.uilib.host.client.gl.GlProgramProvider NONE =
                club.heiqi.uilib.host.client.gl.GlProgramProvider.NONE;
    }

    /**
     * qz_uilib 资源从本代 ResourceManager 读取；读取失败携带资源身份报错。
     *
     * <p>与上游一致：字体资源只能在主线程 measure 阶段读取，退休代际拒绝再次读取。</p>
     */
    private static final class ResourceFonts extends ClassLoader {
        private final IResourceManager resources;
        private final Thread owner;
        private boolean retired;

        ResourceFonts(IResourceManager resources, Thread owner) {
            super(MinecraftFontServices.class.getClassLoader());
            this.resources = resources;
            this.owner = owner;
        }

        void retire() {
            retired = true;
        }

        @Override
        public InputStream getResourceAsStream(String name) {
            if (name == null || !name.startsWith("assets/qz_uilib/")) {
                return super.getResourceAsStream(name);
            }
            if (Thread.currentThread() != owner || retired) {
                throw new IllegalStateException("字体资源仅限主线程 measure 阶段加载: " + name);
            }
            try {
                return resources
                        .getResource(new ResourceLocation(
                                "qz_uilib", name.substring("assets/qz_uilib/".length())))
                        .getInputStream();
            } catch (IOException failure) {
                throw new UncheckedIOException("MC字体资源读取失败: " + name, failure);
            }
        }
    }
}
