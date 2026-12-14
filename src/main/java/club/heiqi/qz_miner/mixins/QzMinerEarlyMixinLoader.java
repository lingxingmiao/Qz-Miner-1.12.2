package club.heiqi.qz_miner.mixins;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;

import zone.rong.mixinbooter.IEarlyMixinLoader;

/**
 * Early Mixin 加载器。
 *
 * <p>1.12.2 起始原版类（{@code NetHandlerPlayServer}、{@code ServerConfigurationManager}、
 * {@code FMLCommonHandler}）在模组加载前就已定义，因此对应 mixin 必须走 early 配置。
 * 1.7.10 基线的 {@code com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader} 在 1.12.2 由
 * MixinBooter 的 {@link IEarlyMixinLoader} 承担；语义仍是「提供配置名 + 显式 mixin 列表」。</p>
 */
@IFMLLoadingPlugin.MCVersion("1.12.2")
@IFMLLoadingPlugin.TransformerExclusions({ "club.heiqi.qz_miner.mixins." })
public class QzMinerEarlyMixinLoader implements IEarlyMixinLoader, IFMLLoadingPlugin {

    private static final String MIXIN_CONFIG = "mixins.qz_miner.early.json";

    @Override
    public List<String> getMixinConfigs() {
        return Collections.singletonList(MIXIN_CONFIG);
    }

    @Override
    public String[] getASMTransformerClass() {
        return null;
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
