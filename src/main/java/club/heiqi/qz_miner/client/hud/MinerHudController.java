package club.heiqi.qz_miner.client.hud;

import club.heiqi.qz_miner.MyMod;
import club.heiqi.qz_miner.chain.client.projection.ChainPreviewPresentationProjection;
import club.heiqi.qz_miner.client.ClientConfigChangeListener;
import club.heiqi.qz_miner.client.ClientConnectionLifecycle;
import club.heiqi.qz_miner.client.ClientI18n;
import club.heiqi.qz_miner.client.settings.ClientServerConfigFacts;
import club.heiqi.qz_miner.client.settings.MinerSettingsScreens;
import club.heiqi.qz_miner.config.ConfigBootstrap;
import club.heiqi.qz_miner.config.QzMinerConfigSchema;
import club.heiqi.uilib.ui.config.ConfigDocument;
import club.heiqi.uilib.ui.host.minecraft.MinecraftSceneHud;
import club.heiqi.uilib.ui.reactive.ReactiveDomain;
import club.heiqi.uilib.ui.reactive.Signal;
import club.heiqi.uilib.ui.scene.hud.SceneHud;
import club.heiqi.uilib.ui.scene.hud.SceneHudPlacement;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;

/** 每个世界持有一个只读 HUD 宿主；普通 HUD 完全不接管输入。 */
public final class MinerHudController {
    private MinecraftSceneHud hud;
    private ChainPreviewPresentationProjection.Subscription subscription;
    private ReactiveDomain domain;
    private MinerHudModel model;
    private Signal<SceneHudPlacement> placement;
    private ConfigDocument document;
    private ClientConnectionLifecycle.Token lifecycle;

    // [SyncRetry] 1.12.2 单人 Netty Local 通道连接建立时序补偿：连接初始化发出的配置请求可能被丢弃，
    // 未确认时带退避重发（有上限），直到服务端就绪收到并回发同步。
    private static final long SYNC_RETRY_INITIAL_DELAY_NANOS = 1_000_000_000L;
    private static final long SYNC_RETRY_INTERVAL_NANOS = 2_000_000_000L;
    private static final int SYNC_RETRY_MAX = 15;
    private long syncRetryJoinNanos;
    private long syncRetryLastNanos;
    private int syncRetryCount;

    public void register() { FMLCommonHandler.instance().bus().register(this); }

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        ClientConnectionLifecycle.Token token = ClientConnectionLifecycle.capture();
        if (mc.world == null || mc.player == null || !token.isWorldActive()) { clear(); return; }
        if (lifecycle != token) { clear(); install(token); }
        maybeRetryChainConfigRequest();
        ReactiveDomain currentDomain = domain;
        currentDomain.execute(() -> {
            if (lifecycle != token) return;
            ConfigDocument next = ConfigBootstrap.document();
            if (document != next) { document = next; placement.set(MinerHudPlacement.read(next)); }
            model.context(MyMod.chainStateService == null ? null : MyMod.chainStateService.getClientState(),
                    ClientServerConfigFacts.confirmed(), mc.gameSettings.language, club.heiqi.uilib.host.client.font.MinecraftFontServices.resourceRevision());
        });
    }

    private void install(ClientConnectionLifecycle.Token token) {
        lifecycle = token; domain = new ReactiveDomain(MinerSettingsScreens.CLIENT);
        syncRetryJoinNanos = System.nanoTime();
        syncRetryLastNanos = 0;
        syncRetryCount = 0;
        ReactiveDomain currentDomain = domain;
        currentDomain.execute(() -> {
        if (lifecycle != token) return;
        model = new MinerHudModel(domain, ClientI18n::tr);
        placement = domain.signal(MinerHudPlacement.read(ConfigBootstrap.document()));
        hud = new MinecraftSceneHud(domain, context -> context.mountOwned(
                SceneHud.create(context, model.content(context), placement, SceneHud.Fit.CONTAIN)), () -> {
                    Minecraft mc = Minecraft.getMinecraft();
                    return mc.world != null && mc.player != null && mc.currentScreen == null
                            && ConfigBootstrap.document().get(QzMinerConfigSchema.HUD_ENABLED);
                }).register();
        ChainPreviewPresentationProjection projection = ChainPreviewPresentationProjection.installed();
        if (projection != null) {
            subscription = projection.subscribe(header -> currentDomain.execute(() -> {
                if (lifecycle == token) model.header(header);
            }));
            model.header(projection.currentHeader());
        }
        });
    }

    public void clear() {
        ChainPreviewPresentationProjection.Subscription oldSubscription = subscription;
        MinecraftSceneHud oldHud = hud;
        subscription = null; hud = null;
        lifecycle = null; document = null; model = null; domain = null;
        try { if (oldSubscription != null) oldSubscription.unsubscribe(); }
        finally { if (oldHud != null) oldHud.close(); }
    }

    /**
     * [SyncRetry] 单人连接初始化时序补偿：未确认则带退避重发连锁配置请求。
     *
     * <p>1.12.2 单人改用 Netty Local 通道，连接建立窗口期发出的 C2S 配置请求可能被丢弃，
     * 导致客户端永远"待确认"。服务端就绪后（约 1 秒内）重发即可送达并触发回发同步。
     * 一旦确认立即停止；最多重试 {@link #SYNC_RETRY_MAX} 次。</p>
     */
    private void maybeRetryChainConfigRequest() {
        if (ClientServerConfigFacts.confirmed()) {
            syncRetryCount = 0;
            return;
        }
        if (syncRetryCount >= SYNC_RETRY_MAX) return;
        long now = System.nanoTime();
        if (now - syncRetryJoinNanos < SYNC_RETRY_INITIAL_DELAY_NANOS) return;
        if (syncRetryLastNanos != 0 && now - syncRetryLastNanos < SYNC_RETRY_INTERVAL_NANOS) return;
        syncRetryLastNanos = now;
        syncRetryCount++;
        ClientConfigChangeListener.syncClientRequestedChainConfig();
    }
}
