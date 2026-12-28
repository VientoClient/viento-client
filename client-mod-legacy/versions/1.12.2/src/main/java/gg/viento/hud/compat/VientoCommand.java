package gg.viento.hud.compat;

import gg.viento.hud.Commands;
import java.util.List;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;

/** Minecraft 1.12.2: the /viento client command. */
final class VientoCommand extends CommandBase {
    @Override
    public String getName() {
        return "viento";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/viento";
    }

    @Override
    public boolean checkPermission(MinecraftServer server, ICommandSender sender) {
        return true;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) {
        Commands.run(args);
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, BlockPos pos) {
        return getListOfStringsMatchingLastWord(args, Commands.options(args));
    }
}
