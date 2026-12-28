package gg.viento.hud.compat;

import gg.viento.hud.Commands;
import java.util.List;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.BlockPos;

/** Minecraft 1.8.9: the /viento client command. */
final class VientoCommand extends CommandBase {
    @Override
    public String getCommandName() {
        return "viento";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/viento";
    }

    @Override
    public boolean canCommandSenderUseCommand(ICommandSender sender) {
        return true;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        Commands.run(args);
    }

    @Override
    public List<String> addTabCompletionOptions(ICommandSender sender, String[] args, BlockPos pos) {
        return getListOfStringsMatchingLastWord(args, Commands.options(args));
    }
}
