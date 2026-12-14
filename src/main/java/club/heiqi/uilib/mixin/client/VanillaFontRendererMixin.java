package club.heiqi.uilib.mixin.client;

import net.minecraft.client.gui.FontRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Accessor;

import club.heiqi.uilib.host.client.font.FontRendererAccess;

/**
 * 把 {@link FontRendererAccess} 挂到原版 {@code FontRenderer} 上（1.12.2 精简版）。
 *
 * <p>上游这个 Mixin 还会把 drawString / getStringWidth / trimStringToWidth 等一整套
 * 文本方法重定向到 UILib 的字体替换实现。Miner 不需要替换原版字体，
 * 只需要从原版 FontRenderer 读取「字高、unicode、bidi、调色板」以及沿用它的
 * alpha/着色入口，因此这里只暴露这些访问器，不改任何绘制路径。</p>
 *
 * <p>这样做保留了 {@code MinecraftImageLoader} 生成物品 tooltip 时读取调色板的能力，
 * 同时避免与其它字体类 Mixin（如 Angelica / lwjgl3ify）争抢同一批方法。</p>
 */
@Mixin(value = FontRenderer.class, priority = 500)
public abstract class VanillaFontRendererMixin implements FontRendererAccess {

    @Shadow
    public int FONT_HEIGHT;

    @Shadow
    private boolean unicodeFlag;

    @Shadow
    private boolean bidiFlag;

    @Shadow
    private int[] colorCode;

    @Override
    public int qz$fontHeight() {
        return FONT_HEIGHT;
    }

    @Override
    public boolean qz$unicode() {
        return unicodeFlag;
    }

    @Override
    public boolean qz$bidi() {
        return bidiFlag;
    }

    @Override
    public int[] qz$palette() {
        return colorCode;
    }
}
