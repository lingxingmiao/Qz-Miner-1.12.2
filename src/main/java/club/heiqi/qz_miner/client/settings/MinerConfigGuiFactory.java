package club.heiqi.qz_miner.client.settings;

import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.client.IModGuiFactory;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * FML 只在客户端按字符串加载此入口，菜单与游戏中使用同一个 Scene 页面。
 *
 * <p>1.12.2 的 {@link IModGuiFactory} 与 1.7.10 不同：不再有
 * {@code mainConfigGuiClass()} / {@code getHandlerFor(RuntimeOptionCategoryElement)}，
 * 改为 {@link #hasConfigGui()} 与 {@link #createConfigGui(GuiScreen)} 工厂方法。</p>
 */
@SideOnly(Side.CLIENT)
public final class MinerConfigGuiFactory implements IModGuiFactory {

    @Override
    public void initialize(Minecraft minecraft) {
    }

    @Override
    public boolean hasConfigGui() {
        return true;
    }

    @Override
    public GuiScreen createConfigGui(GuiScreen parentScreen) {
        MinerSettingsScreens.open(parentScreen);
        return null;
    }

    @Override
    public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() {
        return null;
    }
}
