package gg.fotia.crates.command.subcommand;

import gg.fotia.crates.FotiaCrates;
import org.bukkit.command.CommandSender;

import java.util.List;

public class ReloadCommand extends AbstractSubCommand {

    public ReloadCommand(FotiaCrates plugin) {
        super(plugin, "fotiacrates.admin.reload", "/crate reload");
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        plugin.reload(sender);
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}
