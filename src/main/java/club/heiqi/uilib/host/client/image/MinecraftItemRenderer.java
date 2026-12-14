package club.heiqi.uilib.host.client.image;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.RenderItem;
import org.lwjgl.opengl.GL11;
import club.heiqi.uilib.host.client.font.ClientFontServices;
import club.heiqi.uilib.host.client.gl.GlImageResources;
import club.heiqi.uilib.ui.scene.image.ImageContent;
import club.heiqi.uilib.ui.scene.image.ImagePlacement;
import club.heiqi.uilib.ui.scene.layout.LayoutBox;

/** 每次 replay 委托 RenderItem 保留 Forge inventory hook 与动态 glint，覆盖层由 UILib 绘制。 */
public final class MinecraftItemRenderer implements GlImageResources.HostItems {
    private final ClientFontServices fonts;
    // 1.12.2：RenderItem 不再是可直接 new 的静态工具类，必须取游戏实例（含 ModelManager/ItemColors）。
    private RenderItem renderer() { return Minecraft.getMinecraft().getRenderItem(); }

    public MinecraftItemRenderer(ClientFontServices fonts) {
        this.fonts = java.util.Objects.requireNonNull(fonts, "fonts");
    }

    @Override
    public boolean supports(ImageContent content) {
        return content instanceof MinecraftItemContent;
    }

    @Override
    public void render(ImagePlacement image, LayoutBox clip, int width, int height) {
        if (!supports(image.content)) throw new UnsupportedOperationException("不是 Minecraft 物品快照");
        fonts.withDelegatedConsumer(
                () -> {
                    float z = renderer().zLevel;
                    // 1.12.2：RenderItem 移除了 renderWithColor 字段，只有 zLevel 需要保存/恢复。
                    try (ItemStateScope scope = new ItemStateScope(fonts.gl())) {
                        scope.place(image, clip, width, height);
                        // 光源方向在 eye space 定义，避免图标的非等比尺寸变换改变 GUI 光照。
                        GL11.glPushMatrix();
                        try {
                            GL11.glLoadIdentity();
                            RenderHelper.enableGUIStandardItemLighting();
                        } finally {
                            GL11.glPopMatrix();
                        }
                        // 1.12.2：(stack, x, y) 三参重载；fontRenderer/textureManager 由游戏实例内部持有。
                        renderer().renderItemAndEffectIntoGUI(
                                ((MinecraftItemContent) image.content).copy(),
                                0,
                                0);
                    } finally {
                        renderer().zLevel = z;

                    }
                });
    }
}
