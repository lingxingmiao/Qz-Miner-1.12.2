package club.heiqi.qz_miner.chain.planner;

import club.heiqi.qz_miner.compat.Qz112Compat;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;

/**
 * 作物交互匹配器。
 */
public class CropBlockMatcher implements ChainBlockMatcher {

    @Override
    public boolean matches(EntityPlayer player, ChainTarget target) {
        if (player == null || target == null) {
            return false;
        }

        Block block = Qz112Compat.blockAt(player.world, target.getX(), target.getY(), target.getZ());
        if (block == null || block == Blocks.AIR || block.getDefaultState().getMaterial().isLiquid()) {
            return false;
        }

        TileEntity tileEntity = Qz112Compat.tileAt(player.world, target.getX(), target.getY(), target.getZ());
        return ChainCropRules.isCropBlock(block, tileEntity);
    }
}
