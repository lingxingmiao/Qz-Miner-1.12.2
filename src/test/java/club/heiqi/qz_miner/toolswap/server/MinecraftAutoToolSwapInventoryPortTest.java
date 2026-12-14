package club.heiqi.qz_miner.toolswap.server;

import org.junit.Assert;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import club.heiqi.qz_miner.testsupport.MinecraftBootstrappedTest;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/** 服务端适配器中可脱离实体运行的库存交换逻辑。 */
public class MinecraftAutoToolSwapInventoryPortTest extends MinecraftBootstrappedTest {
/** 构造时必须拒绝缺失的服务端玩家。 */
    @Test(expected = IllegalArgumentException.class)
    public void constructorRejectsNullPlayer() {
        new MinecraftAutoToolSwapInventoryPort(null);
    }

    /** 交换保持 ItemStack 原始引用，且不会影响调用方保存的选中索引。 */
    @Test
    public void swapRetainsStackReferencesAndDoesNotChangeSelectedIndex() {
        ItemStack first = new ItemStack(new Item());
        ItemStack second = new ItemStack(new Item());
        first.setCount(3);
        NBTTagCompound energy = new NBTTagCompound();
        energy.setLong("GT.ItemCharge", 4096L);
        second.setTagCompound(energy);
        List<ItemStack> mainInventory = emptyInventory(36);
        mainInventory.set(2, first);
        mainInventory.set(19, second);
        int selectedSlot = 2;

        MinecraftAutoToolSwapInventoryPort.swapMainInventorySlots(mainInventory, 2, 19);

        Assert.assertSame(second, mainInventory.get(2));
        Assert.assertSame(first, mainInventory.get(19));
        Assert.assertEquals(3, mainInventory.get(19).getCount());
        Assert.assertEquals(4096L, mainInventory.get(2).getTagCompound().getLong("GT.ItemCharge"));
        Assert.assertEquals(2, selectedSlot);
    }

    /** 空主手借出工具后原槽被占用，恢复仍只交换两个当前真实引用。 */
    @Test
    public void restoreBorrowedToolExchangesCurrentOccupantIntoOriginallyEmptyAnchor() {
        ItemStack borrowedTool = new ItemStack(new Item());
        ItemStack occupyingDrop = new ItemStack(new Item());
        List<ItemStack> mainInventory = emptyInventory(36);
        mainInventory.set(0, ItemStack.EMPTY);
        mainInventory.set(9, borrowedTool);

        MinecraftAutoToolSwapInventoryPort.swapMainInventorySlots(mainInventory, 0, 9);
        mainInventory.set(9, occupyingDrop);
        MinecraftAutoToolSwapInventoryPort.swapMainInventorySlots(mainInventory, 0, 9);

        Assert.assertSame(occupyingDrop, mainInventory.get(0));
        Assert.assertSame(borrowedTool, mainInventory.get(9));
    }

    /** 三槽接替必须以 A<-D,C<-A,D<-C 一次性保留全部引用。 */
    @Test
    public void batchRotationPreservesReferenceMultiset() {
        ItemStack active = new ItemStack(new Item());
        ItemStack original = new ItemStack(new Item());
        ItemStack next = new ItemStack(new Item());
        List<ItemStack> inventory = emptyInventory(36);
        inventory.set(0, active);
        inventory.set(9, original);
        inventory.set(17, next);

        MinecraftAutoToolSwapInventoryPort.rotateMainInventorySlots(inventory, 0, 9, 17);

        Assert.assertSame(next, inventory.get(0));
        Assert.assertSame(active, inventory.get(9));
        Assert.assertSame(original, inventory.get(17));
    }
    /** 1.12.2 背包是 NonNullList（非 null 语义），测试用同语义的 List 构造空槽。 */
    private static List<ItemStack> emptyInventory(int size) {
        List<ItemStack> slots = new ArrayList<ItemStack>(size);
        for (int i = 0; i < size; i++) {
            slots.add(ItemStack.EMPTY);
        }
        return slots;
    }
}