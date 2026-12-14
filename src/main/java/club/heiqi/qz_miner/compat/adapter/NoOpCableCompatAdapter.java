package club.heiqi.qz_miner.compat.adapter;

import java.util.Collections;
import java.util.List;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;

/**
 * 不可用线缆适配器。
 */
public final class NoOpCableCompatAdapter implements CableCompatAdapter {

    @Override
    public boolean isAvailable() {
        return false;
    }

    @Override
    public boolean isCable(TileEntity tileEntity) {
        return false;
    }

    @Override
    public int getCableMetaTileId(TileEntity tileEntity) {
        return -1;
    }

    @Override
    public List<EnumFacing> getConnectedSides(TileEntity tileEntity) {
        return Collections.emptyList();
    }

    @Override
    public boolean isCableStack(ItemStack stack) {
        return false;
    }

    @Override
    public List<EnumFacing> captureConnectedSides(TileEntity tileEntity) {
        return Collections.emptyList();
    }

    @Override
    public CableReplacementResult replaceCableWithoutConnections(EntityPlayerMP player, TileEntity tileEntity, ItemStack replacementStack, int replacementSlotIndex, int protectedMainHandSlot) {
        return CableReplacementResult.failure();
    }

    @Override
    public boolean reconnectCableSides(TileEntity tileEntity, List<EnumFacing> connectedSides) {
        return false;
    }
}
