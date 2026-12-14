package club.heiqi.qz_miner.toolswap;

import club.heiqi.qz_miner.compat.Qz112Compat;

import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.oredict.OreDictionary;

/** 自动工具候选与保留的冻结能力内部类型共用的采掘资格规则。 */
public final class ToolHarvestEligibility {

    private ToolHarvestEligibility() {}

    /** @return 真实工具是否同时满足收获与耐久储备门；效率只作为候选事实。 */
    public static boolean isEligible(ItemStack stack, Block target, int metadata) {
        return canHarvest(stack, target, metadata)
                && AutoToolUsabilityPolicy.hasDurabilityReserve(remainingDurability(stack));
    }

    /** @return 空手是否按 Forge 通用无工具语义可收获目标。 */
    public static boolean canHarvestWithEmptyHand(Block target, int metadata) {
        return target != null && target.getDefaultState().getMaterial().isToolNotRequired();
    }

    /** 采样高于徒手基线的效率事实，供候选排序；收获资格单独判定。 */
    public static boolean isEffective(ItemStack stack, Block target, int metadata) {
        if (Qz112Compat.isEmptyStack(stack) || target == null) {
            return false;
        }
        try {
            return stack.getItem().getDestroySpeed(stack, target.getStateFromMeta(metadata)) > 1.0F;
        } catch (RuntimeException failure) {
            return false;
        } catch (LinkageError failure) {
            return false;
        }
    }

    /** 使用显式 Forge 工具等级或稳定 Item API 判断真实栈能否收获目标。 */
    public static boolean canHarvest(ItemStack stack, Block target, int metadata) {
        if (Qz112Compat.isEmptyStack(stack) || target == null) {
            return false;
        }
        IBlockState state = target.getStateFromMeta(metadata);
        String harvestTool = target.getHarvestTool(state);
        if (harvestTool != null) {
            // 1.12.2 的工具判定作用在 state 上；ForgeHooks 版本需要世界与坐标，
            // 这里没有位置上下文，按 Block/Item 的声明等级比较。
            //
            // 注意语义差异：1.7.10 的 getHarvestLevel 默认是 0，1.12.2 默认是 -1
            // （Item 未声明 toolClass 时返回 -1，Block 未设 harvestLevel 时也是 -1）。
            // 直接比较 -1 >= -1 会把「未声明等级的工具」误判为可采集，
            // 因此要求工具必须显式声明该 toolClass（等级 >= 0）才能通过。
            int toolLevel = stack.getItem().getHarvestLevel(stack, harvestTool, null, state);
            if (toolLevel < 0) {
                return false;
            }
            return toolLevel >= target.getHarvestLevel(state);
        }
        if (target.getDefaultState().getMaterial().isToolNotRequired()) {
            return true;
        }
        // 未声明 harvestTool 的工具沿稳定 Item API 判定收获能力。
        try {
            return stack.getItem().canHarvestBlock(state, stack);
        } catch (RuntimeException failure) {
            return false;
        } catch (LinkageError failure) {
            return false;
        }
    }

    /** @return 剩余耐久；空栈与不可损耗物映射为无限。 */
    public static int remainingDurability(ItemStack stack) {
        return stack == null || !stack.isItemStackDamageable() ? Integer.MAX_VALUE
                : Math.max(0, stack.getMaxDamage() - stack.getItemDamage());
    }

    /** 普通可损耗物品不把 durability damage 当作 subtype。 */
    public static int stableSubtype(ItemStack stack) {
        return Qz112Compat.isUsableStack(stack) && stack.getItem().getHasSubtypes()
                ? stack.getItemDamage() : 0;
    }

    /** 捕获客户端 selector 与规划排序共用的纯候选事实。 */
    public static ToolCandidate snapshotCandidate(int slot, ItemStack stack, Block target, int metadata) {
        if (Qz112Compat.isEmptyStack(stack)) return null;
        Item item = stack.getItem();
        return new ToolCandidate(slot, registryId(item), stableSubtype(stack), oreNames(stack),
                isEffective(stack, target, metadata), canHarvest(stack, target, metadata),
                remainingDurability(stack));
    }

    /** 捕获只用于 selector 排序的候选身份，不提前求值目标能力。 */
    public static ToolCandidate snapshotIdentity(int slot, ItemStack stack) {
        if (Qz112Compat.isEmptyStack(stack)) return null;
        Item item = stack.getItem();
        return new ToolCandidate(slot, registryId(item), stableSubtype(stack), oreNames(stack),
                true, true, Integer.MAX_VALUE);
    }

    private static String registryId(Item item) {
        Object name = ForgeRegistries.ITEMS.getKey(item);
        return name == null ? "minecraft:unknown" : String.valueOf(name);
    }

    private static List<String> oreNames(ItemStack stack) {
        int[] ids = OreDictionary.getOreIDs(stack);
        if (ids == null || ids.length == 0) return Collections.emptyList();
        List<String> names = new ArrayList<String>(ids.length);
        for (int id : ids) {
            String name = OreDictionary.getOreName(id);
            if (name != null && name.length() > 0) names.add(name);
        }
        return Collections.unmodifiableList(names);
    }
}
