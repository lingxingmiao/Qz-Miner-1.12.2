package club.heiqi.qz_miner.chain.executor;

import club.heiqi.qz_miner.compat.Qz112Compat;

import club.heiqi.qz_miner.MyMod;
import club.heiqi.qz_miner.chain.mode.ChainMode;
import club.heiqi.qz_miner.chain.planner.ChainTarget;
import club.heiqi.qz_miner.chain.state.ChainSession;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;

/**
 * 默认的方块右键交互执行策略。
 */
public class BlockInteractActionExecutor implements ChainActionExecutor {

    @Override
    public boolean supports(ChainMode mode) {
        return mode == ChainMode.INTERACT;
    }

    @Override
    public boolean canExecute(EntityPlayerMP player, ChainSession session, ChainTarget target) {
        if (player == null || session == null || session.getRequest() == null || target == null
                || player.world == null) {
            return false;
        }

        int x = target.getX();
        int y = target.getY();
        int z = target.getZ();
        int face = session.getRequest().getInteractFace();
        try {
            if (!player.world.isBlockLoaded(Qz112Compat.pos(x, y, z))
                    || !player.world.canMineBlockBody(player, Qz112Compat.pos(x, y, z))) {
                return false;
            }
            ItemStack currentStack = player.getHeldItemMainhand();
            return player.canPlayerEdit(Qz112Compat.pos(x, y, z), faceOf(face), currentStack);
        } catch (RuntimeException | LinkageError failure) {
            MyMod.LOG.error("[BlockInteractActionExecutor] Failed interaction permission check for player {} at ({}, {}, {})",
                    player.getUniqueID(), Integer.valueOf(x), Integer.valueOf(y), Integer.valueOf(z), failure);
            return false;
        }
    }

    /** 1.7.10 用 0..5 面编号，1.12.2 用 {@link EnumFacing#getIndex()} 同序的枚举。 */
    private static EnumFacing faceOf(int face) {
        return face < 0 || face >= EnumFacing.values().length ? EnumFacing.DOWN : EnumFacing.values()[face];
    }

    @Override
    public boolean execute(EntityPlayerMP player, ChainSession session, ChainTarget target) {
        if (player == null || session == null || session.getRequest() == null || target == null
                || player.world == null || player.interactionManager == null) {
            return false;
        }
        boolean interactionSucceeded = false;
        try {
            // 每个目标执行前重新读取当前主手；玩家中途换物或上一目标耗尽时不得复用旧引用。
            ItemStack currentStack = player.getHeldItemMainhand();
            interactionSucceeded = player.interactionManager.processRightClickBlock(
                player,
                player.world,
                currentStack,
                EnumHand.MAIN_HAND,
                Qz112Compat.pos(target.getX(), target.getY(), target.getZ()),
                faceOf(session.getRequest().getInteractFace()),
                (float) session.getRequest().getInteractHitX(),
                (float) session.getRequest().getInteractHitY(),
                (float) session.getRequest().getInteractHitZ()) == EnumActionResult.SUCCESS;
        } catch (RuntimeException | LinkageError failure) {
            MyMod.LOG.error("[BlockInteractActionExecutor] Failed to interact block for player {} at ({}, {}, {})",
                player.getUniqueID(), target.getX(), target.getY(), target.getZ(), failure);
        } finally {
            if (!InteractionInventorySupport.normalizeAndSync(player, target)) {
                interactionSucceeded = false;
            }
        }
        return interactionSucceeded;
    }
}
