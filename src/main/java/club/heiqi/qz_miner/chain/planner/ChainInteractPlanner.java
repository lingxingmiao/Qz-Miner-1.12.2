package club.heiqi.qz_miner.chain.planner;

import club.heiqi.qz_miner.compat.Qz112Compat;

import club.heiqi.qz_miner.MyMod;
import club.heiqi.qz_miner.chain.eventbus.ChainTickSource;
import club.heiqi.qz_miner.chain.eventbus.event.RightClickObserved;
import club.heiqi.qz_miner.chain.interaction.InteractionRayTrace;
import club.heiqi.qz_miner.chain.mode.ChainSubMode;
import club.heiqi.qz_miner.chain.mode.ChainSubModeRegistry;
import club.heiqi.qz_miner.chain.mode.ChainSubModeTrigger;
import club.heiqi.qz_miner.chain.state.ChainPlayerState;
import club.heiqi.qz_miner.compat.adapter.CompatAdapters;
import club.heiqi.qz_miner.compat.adapter.TileIdentityToken;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

/** 观察服务端 INTERACT 右键，冻结动作前种子与命中点并发布 RightClickObserved。 */
public class ChainInteractPlanner {

    public ChainInteractPlanner() {
        MinecraftForge.EVENT_BUS.register(this);
    }

    /**
     * 在服务端观察宽泛右键时触发 INTERACT 连锁规划。
     *
     * <p>1.12.2 移除了 1.7.10 的 {@code PlayerInteractEvent.Action} 枚举，改为按动作拆分的子类：
     * {@link PlayerInteractEvent.RightClickBlock} 对应原 {@code RIGHT_CLICK_BLOCK}，
     * {@link PlayerInteractEvent.RightClickItem} 与 {@link PlayerInteractEvent.RightClickEmpty}
     * 共同覆盖原 {@code RIGHT_CLICK_AIR}（前者对着空气右键物品、后者空手右键空气）。
     * 空手右键空气没有目标坐标，仍按「共享射线」路径解析，语义与基线一致。</p>
     *
     * @param event 玩家交互事件
     */
    @SubscribeEvent
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getEntityPlayer() == null || !(event.getEntityPlayer() instanceof EntityPlayerMP)) {
            return;
        }
        boolean rightClickAir = isRightClickAir(event);
        if (!(event instanceof PlayerInteractEvent.RightClickBlock) && !rightClickAir) {
            return;
        }

        EntityPlayerMP player = (EntityPlayerMP) event.getEntityPlayer();
        if (player instanceof FakePlayer || MyMod.chainStateService == null) {
            return;
        }

        ChainPlayerState playerState = MyMod.chainStateService.getOrCreatePlayerState(player.getUniqueID());
        if (!playerState.isChainKeyPressed() || playerState.isExecuting()) {
            return;
        }
        ChainSubMode selectedSubMode = playerState.getSelectedSubMode();
        if (ChainSubModeRegistry.getTrigger(selectedSubMode) != ChainSubModeTrigger.RIGHT_CLICK) {
            return;
        }

        ResolvedInteractTarget resolvedTarget = resolveInteractTarget(player, event, selectedSubMode);
        if (resolvedTarget == null) {
            return;
        }

        // 在原右键窗口冻结 block/meta/TE token，保留交互前种子供后续规划使用。
        FrozenInteractSeed frozenSeed = freezeInteractSeed(player, resolvedTarget);
        HitOffset hitOffset = resolveHitOffset(resolvedTarget);
        // 主线程发布右键观测，携带冻结命中偏移；输入代际由状态机按当前阶段处理。
        if (MyMod.chainEventBus != null) {
            long serverRoundId = MyMod.autoToolSwapRoundService == null ? 0L
                    : MyMod.autoToolSwapRoundService.currentRoundId(player.getUniqueID(), player);
            MyMod.chainEventBus.publish(new RightClickObserved(
                    player.getUniqueID(), serverRoundId, 0,
                    ChainTickSource.currentServerTick(), ChainTickSource.nowNanos(),
                    resolvedTarget.x, resolvedTarget.y, resolvedTarget.z, player.dimension,
                    resolvedTarget.face,
                    hitOffset.hitX, hitOffset.hitY, hitOffset.hitZ,
                    frozenSeed.block, frozenSeed.metadata, frozenSeed.tileIdentity));
        }
    }

    /**
     * 在原服务端右键窗口冻结规划种子，读取异常时保留 UNRESOLVED。
     */
    private FrozenInteractSeed freezeInteractSeed(EntityPlayerMP player, ResolvedInteractTarget target) {
        Block seedBlock = Blocks.AIR;
        int seedMeta = 0;
        TileIdentityToken seedTileIdentity = TileIdentityToken.unresolved();
        try {
            Block observedBlock = Qz112Compat.blockAt(player.world, target.x, target.y, target.z);
            int observedMeta = Qz112Compat.metaAt(player.world, target.x, target.y, target.z);
            TileEntity observedTileEntity = Qz112Compat.tileAt(player.world, target.x, target.y, target.z);
            TileIdentityToken observedTileIdentity = CompatAdapters.captureTileIdentity(observedTileEntity);

            seedBlock = observedBlock == null ? Blocks.AIR : observedBlock;
            seedMeta = Math.max(0, observedMeta);
            seedTileIdentity = observedBlock == null || observedBlock == Blocks.AIR || observedMeta < 0
                    ? TileIdentityToken.unresolved() : observedTileIdentity;
        } catch (RuntimeException | LinkageError failure) {
            seedTileIdentity = TileIdentityToken.unresolved();
        }
        return new FrozenInteractSeed(seedBlock, seedMeta, seedTileIdentity);
    }

    /** 1.12.2 把 1.7.10 的 RIGHT_CLICK_AIR 拆成 RightClickItem 与 RightClickEmpty。 */
    private static boolean isRightClickAir(PlayerInteractEvent event) {
        return event instanceof PlayerInteractEvent.RightClickItem
                || event instanceof PlayerInteractEvent.RightClickEmpty;
    }    /** 按子模式把 Forge 动作解析为当前语义目标。 */
    private ResolvedInteractTarget resolveInteractTarget(
            EntityPlayerMP player, PlayerInteractEvent event, ChainSubMode selectedSubMode) {
        boolean includeLiquids = selectedSubMode == ChainSubMode.INTERACT_LIQUID_SOURCE;
        if (resolvesBySharedRay(selectedSubMode, event)) {
            return resolveRayTarget(player, includeLiquids);
        }
        return resolveBlockEventTarget(player, event);
    }

    /** 液体子模式与右键空气使用共享射线，其余 BLOCK 动作保留 Forge 事件坐标。 */
    static boolean resolvesBySharedRay(ChainSubMode subMode, PlayerInteractEvent event) {
        return subMode == ChainSubMode.INTERACT_LIQUID_SOURCE || isRightClickAir(event);
    }

    /**
     * 路由判定的事件无关形式。
     *
     * <p>1.12.2 的事件构造器强制要求非空 {@code EntityPlayer}，纯结构测试无法伪造玩家，
     * 因此把判定本体暴露成「子模式 + 是否右键空气」的纯函数，供真值表测试直接驱动；
     * 事件重载仍按同一实现委派，不产生第二处语义。</p>
     */
    static boolean resolvesBySharedRay(ChainSubMode subMode, boolean rightClickAir) {
        return subMode == ChainSubMode.INTERACT_LIQUID_SOURCE || rightClickAir;
    }

    /** AIR 没有目标坐标；只从当前共享射线取得完整 BLOCK 命中。 */
    private ResolvedInteractTarget resolveRayTarget(EntityPlayerMP player, boolean includeLiquids) {
        RayTraceResult hit = tracePlayerTarget(player, includeLiquids);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) {
            return null;
        }
        return new ResolvedInteractTarget(
                hit.getBlockPos().getX(), hit.getBlockPos().getY(), hit.getBlockPos().getZ(), normalizeFace(hit.sideHit == null ? -1 : hit.sideHit.getIndex()), hit.hitVec);
    }

    /** 非液体 BLOCK 保留 Forge event 坐标；共享射线只补同目标的命中偏移。 */
    private ResolvedInteractTarget resolveBlockEventTarget(EntityPlayerMP player, PlayerInteractEvent event) {
        RayTraceResult hit = tracePlayerTarget(player, false);
        BlockPos pos = event.getPos();
        Vec3d hitVec = isSameTarget(hit, pos.getX(), pos.getY(), pos.getZ()) ? hit.hitVec : null;
        return new ResolvedInteractTarget(
                pos.getX(), pos.getY(), pos.getZ(), normalizeFace(event.getFace() == null ? -1 : event.getFace().getIndex()), hitVec);
    }

    /** 使用服务端当前 reach 调共享射线，异常时返回空结果，原 Forge 动作继续。 */
    private RayTraceResult tracePlayerTarget(EntityPlayerMP player, boolean includeLiquids) {
        if (player == null || player.interactionManager == null) {
            return null;
        }
        try {
            double reach = player.interactionManager.getBlockReachDistance();
            return InteractionRayTrace.trace(player, reach, includeLiquids);
        } catch (RuntimeException | LinkageError failure) {
            return null;
        }
    }

    private boolean isSameTarget(RayTraceResult hit, int x, int y, int z) {
        return hit != null
                && hit.typeOfHit == RayTraceResult.Type.BLOCK
                && hit.getBlockPos().getX() == x
                && hit.getBlockPos().getY() == y
                && hit.getBlockPos().getZ() == z;
    }

    /**
     * 将异常点击面回退为上表面。
     *
     * @param face 原始点击面
     * @return 合法点击面
     */
    private int normalizeFace(int face) {
        return face < 0 || face > 5 ? 1 : face;
    }

    /**
     * 将世界坐标命中点换算为方块内偏移，并约束到合法范围。
     *
     * @param blockCoord 方块坐标
     * @param hitCoord 世界命中坐标
     * @return 0 到 1 之间的命中偏移
     */
    private float normalizeHit(int blockCoord, double hitCoord) {
        float localCoord = (float) (hitCoord - blockCoord);
        if (localCoord < 0.0F) {
            return 0.0F;
        }
        if (localCoord > 1.0F) {
            return 1.0F;
        }
        return localCoord;
    }

    /**
     * 从已解析的语义目标恢复方块内命中点。
     *
     * @param target 已解析目标
     * @return 命中点偏移
     */
    private HitOffset resolveHitOffset(ResolvedInteractTarget target) {
        if (target.hitVec == null) {
            return createFaceFallback(target.face);
        }
        Vec3d hitVec = target.hitVec;
        return new HitOffset(
            normalizeHit(target.x, hitVec.x),
            normalizeHit(target.y, hitVec.y),
            normalizeHit(target.z, hitVec.z));
    }

    /** 从 Forge event 或共享射线解析出的纯值语义目标。 */
    private static final class ResolvedInteractTarget {

        private final int x;
        private final int y;
        private final int z;
        private final int face;
        private final Vec3d hitVec;

        private ResolvedInteractTarget(int x, int y, int z, int face, Vec3d hitVec) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.face = face;
            this.hitVec = hitVec;
        }
    }

    /**
     * 在射线结果不可用时，回退到点击面的中心点。
     *
     * @param face 点击面
     * @return 对应面的中心偏移
     */
    private HitOffset createFaceFallback(int face) {
        switch (face) {
            case 0:
                return new HitOffset(0.5F, 0.0F, 0.5F);
            case 1:
                return new HitOffset(0.5F, 1.0F, 0.5F);
            case 2:
                return new HitOffset(0.5F, 0.5F, 0.0F);
            case 3:
                return new HitOffset(0.5F, 0.5F, 1.0F);
            case 4:
                return new HitOffset(0.0F, 0.5F, 0.5F);
            case 5:
                return new HitOffset(1.0F, 0.5F, 0.5F);
            default:
                return HitOffset.ZERO;
        }
    }

    /**
     * 交互命中点偏移快照。
     */
    private static final class HitOffset {

        private static final HitOffset ZERO = new HitOffset(0.0F, 0.0F, 0.0F);

        private final float hitX;
        private final float hitY;
        private final float hitZ;

        private HitOffset(float hitX, float hitY, float hitZ) {
            this.hitX = hitX;
            this.hitY = hitY;
            this.hitZ = hitZ;
        }
    }

    /** 原右键事件窗口冻结的纯值规划种子。 */
    private static final class FrozenInteractSeed {

        private final Block block;
        private final int metadata;
        private final TileIdentityToken tileIdentity;

        private FrozenInteractSeed(Block block, int metadata, TileIdentityToken tileIdentity) {
            this.block = block;
            this.metadata = metadata;
            this.tileIdentity = tileIdentity == null ? TileIdentityToken.unresolved() : tileIdentity;
        }
    }
}
