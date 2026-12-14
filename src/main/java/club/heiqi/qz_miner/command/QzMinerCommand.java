package club.heiqi.qz_miner.command;

import club.heiqi.qz_miner.MyMod;
import club.heiqi.qz_miner.config.ServerConfigHotApplyService;
import club.heiqi.qz_miner.config.ServerConfigMutationService;
import club.heiqi.qz_miner.config.ServerConfigMutationService.Result;
import net.minecraft.command.CommandBase;
import net.minecraft.server.MinecraftServer;
import net.minecraft.command.CommandException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.text.TextComponentString;

/** 服务端运维入口：配置提交与明确指定玩家的停止资产恢复。 */
public final class QzMinerCommand extends CommandBase {

    private final ServerConfigMutationService mutationService;
    private final ServerConfigHotApplyService hotApplyService;

    /** @param mutationService Authority 修改服务 @param hotApplyService 运行态发布服务 */
    public QzMinerCommand(
            ServerConfigMutationService mutationService,
            ServerConfigHotApplyService hotApplyService) {
        if (mutationService == null || hotApplyService == null) {
            throw new IllegalArgumentException("mutationService/hotApplyService must not be null");
        }
        this.mutationService = mutationService;
        this.hotApplyService = hotApplyService;
    }

    @Override
    public String getName() {
        return "qzminer";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/qzminer config list [prefix]|get <path>|set <path> <value...>|reload; /qzminer drops recover <player>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 4;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args != null && args.length > 0 && "drops".equals(args[0])) {
            recoverDrops(server, sender, args);
            return;
        }
        Result result = route(args);
        if (result.isSuccess() && result.committed() != null) {
            try {
                hotApplyService.apply(result.committed());
            } catch (RuntimeException error) {
                sender.sendMessage(new TextComponentString(
                        "config committed but hot apply failed; retry reload: " + message(error)));
                return;
            }
        }
        for (String line : result.lines()) {
            sender.sendMessage(new TextComponentString(line));
        }
    }

    private void recoverDrops(MinecraftServer server, ICommandSender sender, String[] args) {
        if (args.length != 3 || !"recover".equals(args[1])) {
            sender.sendMessage(new TextComponentString("Usage: /qzminer drops recover <player>"));
            return;
        }
        if (MyMod.chainStateService == null) {
            sender.sendMessage(new TextComponentString("Drop recovery unavailable: server state not initialized"));
            return;
        }
        try {
            EntityPlayerMP player = getPlayer(server, sender, args[2]);
            int pending = MyMod.chainStateService.releaseSuspendedPlayerDrops(player);
            sender.sendMessage(new TextComponentString(
                    "Drop recovery for " + player.getName() + ": " + pending + " stack(s) pending"));
        } catch (CommandException unavailable) {
            sender.sendMessage(new TextComponentString("Drop recovery requires an online player: " + args[2]));
        }
    }

    private Result route(String[] args) {
        if (args == null || args.length < 2 || !"config".equals(args[0])) {
            return usageFailure();
        }
        String operation = args[1];
        if ("list".equals(operation) && args.length <= 3) {
            return mutationService.list(args.length == 3 ? args[2] : "");
        }
        if ("get".equals(operation) && args.length == 3) {
            return mutationService.get(args[2]);
        }
        if ("set".equals(operation) && args.length >= 4) {
            return mutationService.set(args[2], join(args, 3));
        }
        if ("reload".equals(operation) && args.length == 2) {
            return mutationService.reload();
        }
        return usageFailure();
    }

    private Result usageFailure() {
        return ServerConfigMutationService.Result.commandFailure(
                "Usage: " + getUsage(null));
    }

    private static String join(String[] values, int start) {
        StringBuilder joined = new StringBuilder();
        for (int i = start; i < values.length; i++) {
            if (joined.length() > 0) {
                joined.append(' ');
            }
            joined.append(values[i]);
        }
        return joined.toString();
    }

    private static String message(Throwable error) {
        String value = error.getMessage();
        return value == null || value.isEmpty() ? error.getClass().getSimpleName() : value;
    }
}
