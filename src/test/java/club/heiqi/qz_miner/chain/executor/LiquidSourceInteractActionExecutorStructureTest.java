package club.heiqi.qz_miner.chain.executor;

import java.lang.reflect.Method;
import java.util.List;

import org.junit.Assert;
import org.junit.Test;
import club.heiqi.qz_miner.testsupport.MinecraftBootstrappedTest;

import club.heiqi.qz_miner.chain.mode.ChainMode;
import club.heiqi.qz_miner.chain.mode.ChainModeBootstrap;
import club.heiqi.qz_miner.chain.mode.ChainModeDefinition;
import club.heiqi.qz_miner.chain.mode.ChainModeRegistry;
import club.heiqi.qz_miner.chain.mode.ChainSubMode;
import club.heiqi.qz_miner.chain.mode.ChainSubModeBootstrap;
import club.heiqi.qz_miner.chain.planner.ChainTarget;
import club.heiqi.qz_miner.testsupport.CompiledClasses;
import club.heiqi.qz_miner.testsupport.JavaSourceSlices;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;

/** 验证液体右键执行器的模式归属、物品委派与标准库存后置；真实补源与物品行为另经实机确认。 */
public class LiquidSourceInteractActionExecutorStructureTest extends MinecraftBootstrappedTest {

    private static final String SOURCE =
            "src/main/java/club/heiqi/qz_miner/chain/executor/LiquidSourceInteractActionExecutor.java";

    /** canExecute 必须依次守通用权限、live source 与当前手持，并把模组异常吸收为拒绝。 */
    @Test
    public void canExecuteOrdersPermissionSourceAndCurrentItemGates() throws Exception {
        String code = JavaSourceSlices.maskedMainSource(SOURCE);
        String body = JavaSourceSlices.methodBodyWithoutSignature(code, "canExecute");

        int permission = JavaSourceSlices.wordIndexOf(body, "canExecute(");
        int sourceGate = JavaSourceSlices.wordIndexOf(body, "ChainLiquidRules.matchesSource");
        int handGate = JavaSourceSlices.wordIndexOf(body, "getHeldItemMainhand");
        Assert.assertTrue("第一道门必须复用通用交互执行器的权限判定", permission >= 0);
        Assert.assertTrue("live source 重验必须晚于权限门", sourceGate > permission);
        Assert.assertTrue("当前手持门必须晚于 live source 门", handGate > sourceGate);
        Assert.assertTrue("模组异常必须被吸收", JavaSourceSlices.mentions(body, "catch"));
        Assert.assertFalse("模组异常必须 fail-closed，catch 内不得 return true",
                JavaSourceSlices.blockAfter(body, "catch").contains("return true"));
    }

    /** 当前手持门：空引用与零数量一律不可用（反射调真实判定，而不是匹配表达式文本）。 */
    @Test
    public void currentHandGateRejectsNullAndEmptyStack() throws Exception {
        Method gate = LiquidSourceInteractActionExecutor.class
                .getDeclaredMethod("hasUsableCurrentStack", ItemStack.class);
        gate.setAccessible(true);
        ItemStack zeroStack = new ItemStack(Blocks.STONE);
        zeroStack.setCount(0);

        Assert.assertFalse("空引用手持不可用", usable(gate, null));
        Assert.assertFalse("零数量手持不可用（上一目标已耗尽）", usable(gate, zeroStack));
        Assert.assertTrue("非空手持可用", usable(gate, new ItemStack(Blocks.STONE)));
    }

    /** execute 必须按 复检权限 -> 重读当前槽 -> 姿态 -> 精确射线 -> AIR 事件 -> Item -> 恢复 -> 同步 推进。 */
    @Test
    public void executeUsesExactTargetRayAndRestoresBeforeInventorySync() throws Exception {
        String code = JavaSourceSlices.maskedMainSource(SOURCE);
        String body = JavaSourceSlices.methodBodyWithoutSignature(code, "execute");

        int permission = JavaSourceSlices.wordIndexOf(body, "canExecute(");
        // 1.12.2：getCurrentEquippedItem→getHeldItemMainhand、RIGHT_CLICK_AIR 动作枚举→RightClickItem 事件、
        // tryUseItem→processRightClick。语义链（权限→重读手→姿态→射线→事件→使用→恢复→同步）不变。
        int handReread = JavaSourceSlices.wordIndexOf(body, "getHeldItemMainhand");
        int capture = JavaSourceSlices.wordIndexOf(body, "capture(");
        int ray = JavaSourceSlices.wordIndexOf(body, "InteractionRayTrace");
        int exact = JavaSourceSlices.wordIndexOf(body, "isExactTargetHit");
        int airEvent = JavaSourceSlices.wordIndexOf(body, "RightClickItem");
        int deny = JavaSourceSlices.wordIndexOf(body, "DENY");
        int useItem = JavaSourceSlices.wordIndexOf(body, "processRightClick");
        int finallyBlock = JavaSourceSlices.wordIndexOf(body, "finally", useItem);
        int restore = JavaSourceSlices.wordIndexOf(body, "close()", finallyBlock);
        int sync = JavaSourceSlices.wordIndexOf(body, "normalizeAndSync", restore);

        Assert.assertTrue("必须在 canExecute 之后重新读取真实当前槽", permission >= 0 && handReread > permission);
        Assert.assertTrue("姿态事务必须在重读手持之后建立", capture > handReread);
        Assert.assertTrue("射线必须在虚拟姿态之后发射", ray > capture);
        Assert.assertTrue("精确命中判定必须紧跟射线", exact > ray);
        Assert.assertTrue("AIR 事件必须在确认精确命中之后", airEvent > exact);
        Assert.assertTrue("DENY 判定必须在事件之后、使用物品之前", deny > airEvent && useItem > deny);
        Assert.assertTrue("姿态恢复必须在 finally 内先于库存同步",
                finallyBlock > useItem && restore > finallyBlock && sync > restore);

        List<String> rayArguments = JavaSourceSlices.splitCallArguments(body, "InteractionRayTrace.trace");
        Assert.assertEquals("共享射线入口的实参个数固定", 3, rayArguments.size());
        Assert.assertTrue("触达距离必须取当前侧权威值: " + rayArguments.get(1),
                rayArguments.get(1).contains("getBlockReachDistance()"));
        Assert.assertEquals("必须按 liquid-inclusive 语义发射", "true", rayArguments.get(2));

        String finallyBody = JavaSourceSlices.blockAfter(body, "finally");
        Assert.assertTrue("姿态恢复必须单独守卫", JavaSourceSlices.wordIndexOf(finallyBody, "catch") > 0);
        Assert.assertFalse("姿态恢复失败必须 fail-closed，catch 内不得 return true",
                JavaSourceSlices.blockAfter(finallyBody, "catch").contains("return true"));
    }

    /** 精确命中判定必须同时要求 BLOCK 类型与三坐标全等（反射调真实判定）。 */
    @Test
    public void exactTargetHitRequiresBlockTypeAndMatchingCoordinates() throws Exception {
        Method exact = LiquidSourceInteractActionExecutor.class.getDeclaredMethod(
                "isExactTargetHit", RayTraceResult.class, ChainTarget.class);
        exact.setAccessible(true);
        ChainTarget target = new ChainTarget(4, 5, 6);

        Assert.assertFalse("没有命中不可算精确命中", exactHit(exact, null, target));
        Assert.assertFalse("坐标不符不可算精确命中", exactHit(exact, blockHit(4, 5, 7), target));
        Assert.assertFalse("非 BLOCK 命中类型不可算精确命中", exactHit(exact, missHit(4, 5, 6), target));
        Assert.assertTrue("BLOCK 且三坐标全等才算精确命中", exactHit(exact, blockHit(4, 5, 6), target));
    }

    /** 核对 INTERACT 归属、独立物品委派及只读液体查询边界。 */
    @Test
    public void executorIsBoundToInteractModeAndAvoidsDirectLiquidWorldAccess() {
        LiquidSourceInteractActionExecutor executor = new LiquidSourceInteractActionExecutor();
        Assert.assertTrue(executor.supports(ChainMode.INTERACT));
        Assert.assertFalse(executor.supports(ChainMode.CHAIN));

        assertNoReference("activateBlockOrUseItem", "液体路径必须走事件化的空气右键，不得复用通用方块激活入口");
        assertNoReference("drain", "禁止直接排液改世界");
        assertNoReference("setBlockToAir", "禁止直接改液体世界");
        assertNoReference("IFluidBlock", "禁止依赖原版流体方块白名单");
        assertNoReference("FluidContainerRegistry", "禁止依赖原版流体容器注册表");
        assertNoReference("IFluidContainerItem", "禁止依赖原版流体容器物品接口");
        assertNoReference("LiquidContainerUsePolicy", "禁止引入物品白名单策略");
        assertNoReference("playerNetServerHandler", "禁止绕过正常同步路径直发网络包");
    }

    /** 液体执行器只覆盖液体源子模式，不替换其它三种范围交互执行器。 */
    @Test
    public void executorIsRegisteredOnlyForLiquidSourceSubMode() {
        ChainModeBootstrap.bootstrap();
        ChainSubModeBootstrap.bootstrap();
        ChainModeDefinition definition = ChainModeRegistry.getDefinition(ChainMode.INTERACT);

        Assert.assertTrue(definition.resolveActionExecutor(ChainSubMode.INTERACT_LIQUID_SOURCE)
                instanceof LiquidSourceInteractActionExecutor);
        Assert.assertFalse(definition.getActionExecutor() instanceof LiquidSourceInteractActionExecutor);
        Assert.assertFalse(definition.resolveActionExecutor(ChainSubMode.INTERACT_BASE)
                instanceof LiquidSourceInteractActionExecutor);
        Assert.assertFalse(definition.resolveActionExecutor(ChainSubMode.INTERACT_CROP)
                instanceof LiquidSourceInteractActionExecutor);
        Assert.assertFalse(definition.resolveActionExecutor(
                ChainSubMode.INTERACT_FERTILIZE_IMMATURE_CROP)
                instanceof LiquidSourceInteractActionExecutor);
    }

    /** 被禁调用/类型：扫已编译产物的常量池，源码排版与注释都不影响结论。 */
    private static void assertNoReference(String token, String reason) {
        Assert.assertFalse(reason + "（编译产物不得引用 " + token + "）",
                CompiledClasses.references(LiquidSourceInteractActionExecutor.class, token));
    }

    private static boolean usable(Method gate, ItemStack stack) throws Exception {
        return Boolean.TRUE.equals(gate.invoke(null, new Object[] {stack}));
    }

    private static boolean exactHit(Method exact, RayTraceResult hit, ChainTarget target)
            throws Exception {
        return Boolean.TRUE.equals(exact.invoke(null, new Object[] {hit, target}));
    }

    private static RayTraceResult blockHit(int x, int y, int z) {
        return new RayTraceResult(new Vec3d(x, y, z), EnumFacing.UP, new BlockPos(x, y, z));
    }

    private static RayTraceResult missHit(int x, int y, int z) {
        RayTraceResult hit = blockHit(x, y, z);
        hit.typeOfHit = RayTraceResult.Type.MISS;
        return hit;
    }
}
