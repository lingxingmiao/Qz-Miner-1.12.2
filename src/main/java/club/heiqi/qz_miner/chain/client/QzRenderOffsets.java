package club.heiqi.qz_miner.chain.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;

/**
 * 世界渲染相机偏移（相机相对坐标的中心）。
 *
 * <p>1.7.10 把这些偏移放在 {@code RenderManager} 的公开静态字段 {@code renderPosX/Y/Z}；
 * 1.12.2 改为实例字段 {@code viewerPosX/Y/Z}（另有一次性的 {@code setRenderPosition}）。
 * 预览渲染与框选渲染都需要「世界坐标 → 相机相对坐标」，因此统一从这里取，
 * 避免每个调用点各自持有 {@link RenderManager} 引用，也避免静态缓存过期。</p>
 */
public final class QzRenderOffsets {

    private QzRenderOffsets() {
    }

    public static double x() {
        return manager().viewerPosX;
    }

    public static double y() {
        return manager().viewerPosY;
    }

    public static double z() {
        return manager().viewerPosZ;
    }

    private static RenderManager manager() {
        return Minecraft.getMinecraft().getRenderManager();
    }
}
