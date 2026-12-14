package club.heiqi.qz_miner.compat;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * 1.7.10 → 1.12.2 方块访问语义桥。
 *
 * <p>1.7.10 用三元 int 坐标直接读写 {@code Block}/{@code meta}/{@code TileEntity}；
 * 1.12.2 统一为 {@link BlockPos} + {@link IBlockState}。业务代码只需要「坐标处的方块/元数据/
 * TileEntity」这一组只读语义，因此把这些查询收敛到这里，而不是在每个调用点展开成
 * {@code getBlockState(pos).getBlock()} 并重复构造 {@link BlockPos}。</p>
 *
 * <p>元数据语义保持 1.7.10 的「方块元数据」：取 {@code getMetaFromState}，与基线的
 * {@code Block.getDamageValue} 同一路径，不引入 1.12.2 的 state 比较。</p>
 */
public final class Qz112Compat {

    private Qz112Compat() {
    }

    /** 坐标处的方块；空世界或越界返回 {@link Blocks#AIR}，与基线「air 即无方块」一致。 */
    public static Block blockAt(IBlockAccess world, int x, int y, int z) {
        if (world == null) {
            return Blocks.AIR;
        }
        IBlockState state = world.getBlockState(new BlockPos(x, y, z));
        return state == null ? Blocks.AIR : state.getBlock();
    }

    /** 坐标处的方块元数据；方块为 null 时返回 0。 */
    public static int metaAt(IBlockAccess world, int x, int y, int z) {
        if (world == null) {
            return 0;
        }
        IBlockState state = world.getBlockState(new BlockPos(x, y, z));
        if (state == null) {
            return 0;
        }
        Block block = state.getBlock();
        return block == null ? 0 : block.getMetaFromState(state);
    }

    /** 坐标处的 IBlockState；world 为 null 时返回 air 状态。 */
    public static IBlockState stateAt(IBlockAccess world, int x, int y, int z) {
        if (world == null) {
            return Blocks.AIR.getDefaultState();
        }
        IBlockState state = world.getBlockState(new BlockPos(x, y, z));
        return state == null ? Blocks.AIR.getDefaultState() : state;
    }

    /** 坐标处的 TileEntity；非 World 或无 TileEntity 时返回 null。 */
    public static TileEntity tileAt(IBlockAccess world, int x, int y, int z) {
        if (!(world instanceof World)) {
            return null;
        }
        return ((World) world).getTileEntity(new BlockPos(x, y, z));
    }

    /** 构造 BlockPos，供需要显式坐标的注入点复用。 */
    public static BlockPos pos(int x, int y, int z) {
        return new BlockPos(x, y, z);
    }

    /**
     * 物品栈是否为空（1.7.10 语义的 {@code stack == null}）。
     *
     * <p>1.12.2 的背包是 {@code NonNullList}，空槽放 {@link ItemStack#EMPTY} 而不是 null，
     * 且 {@code getItem()} 永不返回 null（空栈返回 {@link Items#AIR}），
     * {@code getCount()} 对空栈返回 0。基线里所有「空手 / 空槽」判断都必须走这里，
     * 否则空手会被当成持有一只 air 物品。</p>
     */
    public static boolean isEmptyStack(ItemStack stack) {
        return stack == null || stack.getCount() <= 0 || stack.getItem() == Items.AIR;
    }

    /** 物品栈是否可用（非空栈且有物品）。 */
    public static boolean isUsableStack(ItemStack stack) {
        return !isEmptyStack(stack);
    }
}
