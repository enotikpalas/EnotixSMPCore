package ru.enotix.smpcore.commands;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import ru.enotix.smpcore.boss.BossManager;

public class OxotaCommand implements CommandExecutor {

    private final BossManager bossManager;

    public OxotaCommand(BossManager bossManager) {
        this.bossManager = bossManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length < 1 || !args[0].equalsIgnoreCase("delay")) {
            sender.sendMessage(ChatColor.RED + "/oxota delay");
            return true;
        }

        sender.sendMessage(ChatColor.AQUA + "Время до следующей охоты: " + bossManager.getNextSpawnDelay());
        return true;
    }
}