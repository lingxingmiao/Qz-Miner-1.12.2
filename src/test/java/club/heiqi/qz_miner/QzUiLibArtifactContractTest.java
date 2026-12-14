package club.heiqi.qz_miner;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.jar.JarFile;

import org.junit.Assert;
import org.junit.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import club.heiqi.uilib.ui.config.ConfigDocument;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.versioning.DefaultArtifactVersion;
import net.minecraftforge.fml.common.versioning.VersionRange;

/** 检查实际加载的 Core 与宿主，防止文件名或构建声明正确而交付字节版本错误。 */
public class QzUiLibArtifactContractTest {

    /** 宿主 @Mod 入口类名；1.12.2 的 development 制品与 1.7.10 同名同位置。 */
    private static final String HOST_MOD_CLASS = "club.heiqi.uilib.UILib";

    /**
     * 检查实际加载的 UILib 组件。
     *
     * <p><b>本移植的形态与上游不同</b>：上游把 Minecraft 宿主作为独立制品（qz_uilib_forge112）安装，
     * 而 1.12.2 的上游发布包缺少 {@code ui.host.minecraft}，Maven 上的
     * {@code minecraft-host:development-java8} 又实际是 1.7.10 的（引用 {@code cpw.mods.fml}）。
     * 因此本移植把宿主源码内置进模组（{@code club.heiqi.uilib.*}），运行时只需外部 Core。</p>
     *
     * <p>据此，本测试校验两点：
     * <ol>
     *   <li>外部 Core 确实是同版本的 Java 8 Maven 制品；</li>
     *   <li>内置宿主的关键类型全部可加载（缺一个就说明内置不完整，运行期会 NoClassDefFoundError）。</li>
     * </ol></p>
     */
    @Test
    public void resolvedArtifactsMatchVersionAndRuntimeContract() throws Exception {
        String expected = System.getProperty("qz.uilib.version");
        Assert.assertNotNull("Gradle 必须传入已解析的 UILib 版本", expected);
        File core = artifactOf(ConfigDocument.class);
        Assert.assertTrue("Core 必须消费同版 Java8 Maven 产物: " + core,
                core.getName().equals("core-" + expected + "-java8.jar"));
        try (InputStream input = ConfigDocument.class.getResourceAsStream("ConfigDocument.class")) {
            Assert.assertNotNull(input);
            byte[] header = new byte[8];
            for (int i = 0; i < header.length; i++) {
                int value = input.read();
                Assert.assertTrue("必须是完整的 class 文件", value >= 0);
                header[i] = (byte) value;
            }
            Assert.assertEquals("Core 必须能在 Java8 加载", 52,
                    ((header[6] & 255) << 8) | (header[7] & 255));
        }

        // 内置宿主的必备类型：UI 页面与会话、输入、GL 渲染、字体与图像服务。
        // 任何一个缺失都意味着内置不完整，运行期会以 NoClassDefFoundError 形式崩溃。
        String[] requiredHostTypes = {
                "club.heiqi.uilib.ui.host.minecraft.MinecraftSceneScreen",
                "club.heiqi.uilib.ui.host.minecraft.MinecraftSceneHud",
                "club.heiqi.uilib.ui.host.minecraft.MinecraftSceneHost",
                "club.heiqi.uilib.ui.host.minecraft.MinecraftHudEditorScreen",
                "club.heiqi.uilib.ui.host.minecraft.SceneNativeTextInput",
                "club.heiqi.uilib.host.embedded.EmbeddedSceneHost",
                "club.heiqi.uilib.host.embedded.EmbeddedSceneInputs",
                "club.heiqi.uilib.host.embedded.NativeInputPolicy",
                "club.heiqi.uilib.host.embedded.ScrollAccumulator",
                "club.heiqi.uilib.host.client.font.ClientFontServices",
                "club.heiqi.uilib.host.client.font.FramebufferSceneRenderer",
                "club.heiqi.uilib.host.client.font.MinecraftFontServices",
                "club.heiqi.uilib.host.client.gl.Lwjgl2GlApi",
                "club.heiqi.uilib.host.client.image.ClientImageServices",
                "club.heiqi.uilib.host.client.settings.MinecraftApplicationConfiguration",
                "club.heiqi.uilib.host.lwjgl2.Lwjgl2InputQueue",
        };
        for (String name : requiredHostTypes) {
            Class<?> type;
            try {
                type = Class.forName(name, false, getClass().getClassLoader());
            } catch (ClassNotFoundException missing) {
                throw new AssertionError("内置 UILib 宿主缺少类型: " + name, missing);
            }
            Assert.assertNotNull(type);
        }

        // 内置宿主引用的必须是 1.12.2 的 Forge 包，不能再是 1.7.10 的 cpw.mods.fml。
        byte[] hostBytes = readClassBytes("club/heiqi/uilib/host/embedded/EmbeddedSceneHost.class");
        String constantPool = new String(hostBytes, StandardCharsets.ISO_8859_1);
        Assert.assertFalse("内置宿主不得引用 1.7.10 的 cpw.mods.fml",
                constantPool.contains("cpw/mods/fml"));

        // Miner 仍要求外部 UILib（modid qz_uilib）在场：Core 提供的配置/Scene 框架属于 UILib。
        Assert.assertTrue("Miner 必须声明 UILib 运行依赖",
                minerDependencyRange().contains("5.0.0"));
    }

    private static byte[] readClassBytes(String resource) throws Exception {
        try (InputStream input = QzUiLibArtifactContractTest.class.getClassLoader()
                .getResourceAsStream(resource)) {
            Assert.assertNotNull("缺少编译产物: " + resource, input);
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            for (int count; (count = input.read(chunk)) != -1; ) out.write(chunk, 0, count);
            return out.toByteArray();
        }
    }

    private static File artifactOf(Class<?> type) throws Exception {
        File file = new File(type.getProtectionDomain().getCodeSource().getLocation().toURI());
        Assert.assertTrue("必须加载已发布 Jar: " + file, file.isFile());
        return file;
    }

    private static String minerDependencyRange() {
        String dependencies = MyMod.class.getAnnotation(Mod.class).dependencies();
        String prefix = "required-after:qz_uilib@";
        for (String dependency : dependencies.split(";")) {
            if (dependency.startsWith(prefix)) return dependency.substring(prefix.length());
        }
        throw new AssertionError("Miner 必须声明 UILib 运行依赖");
    }

    private static boolean accepts(String version, String range) throws Exception {
        return VersionRange.createFromVersionSpec(range)
                .containsVersion(new DefaultArtifactVersion("qz_uilib", version));
    }
}
