package gg.fotia.crates.command.subcommand;

import gg.fotia.crates.FotiaCrates;
import gg.fotia.crates.crate.Crate;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

public class RemoveCommand extends AbstractSubCommand {

    public RemoveCommand(FotiaCrates plugin) {
        super(plugin, "fotiacrates.admin.remove", "/crate remove");
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.getLanguageManager().getMessage("must-be-player"));
            return;
        }

        var target = plugin.getCraftEngine().inSight(player);
        if (target == null) {
            plugin.getLanguageManager().send(player, "no-block");
            return;
        }

        Crate crate = plugin.getCrateManager().getCrateAtLocation(target.location());
        if (crate == null) {
            plugin.getLanguageManager().send(player, "not-crate-location");
            return;
        }

        plugin.getCrateManager().unbind(player, crate, target.location());
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}
