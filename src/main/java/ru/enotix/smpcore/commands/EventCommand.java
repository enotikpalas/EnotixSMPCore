package ru.enotix.smpcore.commands;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import ru.enotix.smpcore.boss.BossManager;

public class EventCommand implements CommandExecutor {

    private final BossManager bossManager;

    public EventCommand(BossManager bossManager) {
        this.bossManager = bossManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("enotix.admin")) {
            sender.sendMessage(ChatColor.RED + "Нет прав.");
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "/event <start|despawn> <oxota>");
            return true;
        }

        String action = args[0].toLowerCase();
        String eventName = args[1].toLowerCase();

        if (!eventName.equals("oxota")) {
            sender.sendMessage(ChatColor.RED + "Неизвестный ивент.");
            return true;
        }

        if (action.equals("start")) {
            bossManager.startBossEvent();
            sender.sendMessage(ChatColor.GREEN + "Ивент запущен.");
        } else if (action.equals("despawn")) {
            bossManager.despawnBoss(false);
            sender.sendMessage(ChatColor.GREEN + "Босс деспавнен.");
        } else {
            sender.sendMessage(ChatColor.RED + "Действие: start или despawn");
        }

        return true;
    }
}