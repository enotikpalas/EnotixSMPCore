package ru.enotix.smpcore;

import org.bukkit.plugin.java.JavaPlugin;
import ru.enotix.smpcore.boss.BossManager;
import ru.enotix.smpcore.commands.EventCommand;
import ru.enotix.smpcore.commands.OxotaCommand;

public class EnotixSMPCore extends JavaPlugin {

    private BossManager bossManager;

    @Override
    public void onEnable() {
        getLogger().info("EnotixSMPCore запускается...");

        bossManager = new BossManager(this);
        bossManager.startAutoSpawner();

        getCommand("event").setExecutor(new EventCommand(bossManager));
        getCommand("oxota").setExecutor(new OxotaCommand(bossManager));

        getLogger().info("EnotixSMPCore успешно запущен!");
    }

    @Override
    public void onDisable() {
        if (bossManager != null && bossManager.isActive()) {
            bossManager.despawnBoss(false);
        }
        getLogger().info("EnotixSMPCore выключен.");
    }
}