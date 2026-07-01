package ru.enotix.smpcore.boss;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Biome;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.ElderGuardian;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.stream.Collectors;

public class BossManager implements Listener {

    private final JavaPlugin plugin;
    private final Random random = new Random();
    private Economy economy = null;

    private static final int SPAWN_INTERVAL_SECONDS = 3 * 60 * 60;
    private static final int DESPAWN_TIME_SECONDS = 30 * 60;
    private static final int SPAWN_RADIUS = 10000;
    private static final long REWARD_FIRST = 50000;
    private static final long REWARD_SECOND = 25000;
    private static final long REWARD_THIRD = 12000;

    private ElderGuardian bossMob;
    private Location spawnLocation;
    private long despawnTimestamp;
    private long lastSpawnTimestamp = 0;
    private final Map<UUID, Double> damageMap = new HashMap<>();
    private BossBar bossBar;
    private BukkitTask autoSpawnTask;
    private BukkitTask barUpdateTask;
    private boolean isActive = false;

    public BossManager(JavaPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        setupEconomy();
    }

    private void setupEconomy() {
        if (plugin.getServer().getPluginManager().getPlugin("Vault") == null) {
            plugin.getLogger().warning("Vault не найден! Награды выдаваться не будут.");
            return;
        }
        RegisteredServiceProvider<Economy> rsp = plugin.getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp != null) {
            economy = rsp.getProvider();
            plugin.getLogger().info("Экономика подключена: " + economy.getName());
        }
    }

    public void startAutoSpawner() {
        autoSpawnTask = new BukkitRunnable() {
            @Override
            public void run() {
                startBossEvent();
            }
        }.runTaskTimer(plugin, 20L * SPAWN_INTERVAL_SECONDS, 20L * SPAWN_INTERVAL_SECONDS);
        plugin.getLogger().info("Авто-спавнер босса запущен (каждые 3 часа)");
    }

    public void startBossEvent() {
        if (isActive) {
            plugin.getLogger().warning("Босс уже активен!");
            return;
        }

        Location oceanLocation = findOceanLocation();
        if (oceanLocation == null) {
            plugin.getLogger().severe("Не удалось найти точку в океане!");
            return;
        }

        spawnLocation = oceanLocation;
        spawnLocation.setY(spawnLocation.getWorld().getHighestBlockYAt(spawnLocation) + 1);
        lastSpawnTimestamp = System.currentTimeMillis();

        bossMob = (ElderGuardian) spawnLocation.getWorld().spawnEntity(spawnLocation, EntityType.ELDER_GUARDIAN);
        bossMob.setRemoveWhenFarAway(false);
        bossMob.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(600.0);
        bossMob.setHealth(600.0);
        bossMob.setCustomNameVisible(true);
        bossMob.setCustomName(ChatColor.BLUE + "" + ChatColor.BOLD + "Хранитель");

        String coords = spawnLocation.getBlockX() + " " + spawnLocation.getBlockZ();
        bossBar = Bukkit.createBossBar(
            ChatColor.BLUE + "" + ChatColor.BOLD + "Охота на хранителя [" + coords + "] [30:00]",
            BarColor.BLUE,
            BarStyle.SOLID
        );
        bossBar.setVisible(true);

        despawnTimestamp = System.currentTimeMillis() + (DESPAWN_TIME_SECONDS * 1000L);
        isActive = true;
        damageMap.clear();

        // Анонс спавна
        Bukkit.broadcastMessage("");
        Bukkit.broadcastMessage(ChatColor.DARK_AQUA + "" + ChatColor.BOLD + "⚔ " + ChatColor.AQUA + ChatColor.BOLD + "ОХОТА НА ХРАНИТЕЛЯ" + ChatColor.DARK_AQUA + ChatColor.BOLD + " ⚔");
        Bukkit.broadcastMessage("");
        Bukkit.broadcastMessage(ChatColor.GRAY + "📍 " + ChatColor.YELLOW + "Древний Хранитель пробудился в океане!");
        Bukkit.broadcastMessage(ChatColor.GRAY + "📍 " + ChatColor.WHITE + "Координаты: " + ChatColor.GREEN + coords);
        Bukkit.broadcastMessage("");
        Bukkit.broadcastMessage(ChatColor.GRAY + "⏳ " + ChatColor.YELLOW + "Время на убийство: " + ChatColor.GOLD + "30 минут");
        Bukkit.broadcastMessage("");
        Bukkit.broadcastMessage(ChatColor.GRAY + "🏆 " + ChatColor.GOLD + "Награды за топ-3 по урону:");
        Bukkit.broadcastMessage(ChatColor.GRAY + "   " + ChatColor.YELLOW + "🥇 1 место — " + ChatColor.GOLD + "50 000 монет");
        Bukkit.broadcastMessage(ChatColor.GRAY + "   " + ChatColor.YELLOW + "🥈 2 место — " + ChatColor.GOLD + "25 000 монет");
        Bukkit.broadcastMessage(ChatColor.GRAY + "   " + ChatColor.YELLOW + "🥉 3 место — " + ChatColor.GOLD + "12 000 монет");
        Bukkit.broadcastMessage("");

        barUpdateTask = new BukkitRunnable() {
            @Override
            public void run() {
                updateBossBar();
            }
        }.runTaskTimer(plugin, 0L, 20L);

        new BukkitRunnable() {
            @Override
            public void run() {
                if (isActive && bossMob != null && !bossMob.isDead()) {
                    despawnBoss(false);
                }
            }
        }.runTaskLater(plugin, 20L * DESPAWN_TIME_SECONDS);
    }

    public void despawnBoss(boolean killed) {
        if (!isActive) return;
        if (bossMob != null && !bossMob.isDead()) {
            bossMob.remove();
        }
        if (!killed) {
            Bukkit.broadcastMessage(ChatColor.BLUE + "" + ChatColor.BOLD + "[Охота] " + ChatColor.RED +
                "Время вышло! Хранитель уплыл...");
        }
        cleanup();
    }

    private void cleanup() {
        if (bossBar != null) {
            bossBar.removeAll();
            bossBar = null;
        }
        if (barUpdateTask != null) {
            barUpdateTask.cancel();
            barUpdateTask = null;
        }
        isActive = false;
        bossMob = null;
        spawnLocation = null;
        damageMap.clear();
    }

    private void updateBossBar() {
        if (!isActive || bossBar == null || bossMob == null || bossMob.isDead()) return;

        long remainingMs = despawnTimestamp - System.currentTimeMillis();
        if (remainingMs <= 0) {
            despawnBoss(false);
            return;
        }

        long totalSec = remainingMs / 1000;
        long minutes = totalSec / 60;
        long seconds = totalSec % 60;
        String timeStr = String.format("%02d:%02d", minutes, seconds);

        String coords = spawnLocation.getBlockX() + " " + spawnLocation.getBlockZ();
        bossBar.setTitle(ChatColor.BLUE + "" + ChatColor.BOLD + "Охота на хранителя [" +
            coords + "] [" + timeStr + "]");

        double progress = bossMob.getHealth() / bossMob.getAttribute(Attribute.GENERIC_MAX_HEALTH).getValue();
        if (progress < 0) progress = 0;
        bossBar.setProgress(Math.max(0, Math.min(1, progress)));
    }

    public void distributeRewards() {
        if (damageMap.isEmpty()) {
            Bukkit.broadcastMessage("");
            Bukkit.broadcastMessage(ChatColor.DARK_AQUA + "" + ChatColor.BOLD + "⚔ " + ChatColor.AQUA + ChatColor.BOLD + "ОХОТА ЗАВЕРШЕНА" + ChatColor.DARK_AQUA + ChatColor.BOLD + " ⚔");
            Bukkit.broadcastMessage("");
            Bukkit.broadcastMessage(ChatColor.RED + "☠ Никто не нанёс урон Хранителю. Награды не выданы.");
            Bukkit.broadcastMessage("");
            return;
        }

        List<Map.Entry<UUID, Double>> sorted = damageMap.entrySet().stream()
            .sorted(Map.Entry.<UUID, Double>comparingByValue().reversed())
            .collect(Collectors.toList());

        long[] rewards = {REWARD_FIRST, REWARD_SECOND, REWARD_THIRD};
        String[] medals = {"🥇", "🥈", "🥉"};
        String[] colors = {ChatColor.GOLD.toString(), ChatColor.GRAY.toString(), ChatColor.RED.toString()};

        // Заголовок
        Bukkit.broadcastMessage("");
        Bukkit.broadcastMessage(ChatColor.DARK_AQUA + "" + ChatColor.BOLD + "⚔ " + ChatColor.AQUA + ChatColor.BOLD + "ОХОТА ЗАВЕРШЕНА" + ChatColor.DARK_AQUA + ChatColor.BOLD + " ⚔");
        Bukkit.broadcastMessage(ChatColor.GRAY + "☠ " + ChatColor.YELLOW + "Древний Хранитель повержен!");
        Bukkit.broadcastMessage("");
        Bukkit.broadcastMessage(ChatColor.GOLD + "" + ChatColor.BOLD + "🏆 ТОП-3 ПО УРОНУ:");
        Bukkit.broadcastMessage("");

        // Победители
        for (int i = 0; i < Math.min(3, sorted.size()); i++) {
            UUID uuid = sorted.get(i).getKey();
            double damage = sorted.get(i).getValue();
            OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(uuid);
            String name = offlinePlayer.getName();

            // Выдача награды через Vault
            if (economy != null) {
                economy.depositPlayer(offlinePlayer, rewards[i]);
            } else {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "eco give " + name + " " + rewards[i]);
            }

            plugin.getLogger().info("Награда " + rewards[i] + " выдана " + name + " (урон: " + String.format("%.0f", damage) + ")");

            Bukkit.broadcastMessage(colors[i] + "   " + medals[i] + " " + ChatColor.YELLOW + name +
                ChatColor.GRAY + " — " + ChatColor.RED + String.format("%.0f", damage) + " урона" +
                ChatColor.GRAY + " — награда " + ChatColor.GOLD + rewards[i] + " монет");

            if (offlinePlayer.isOnline()) {
                offlinePlayer.getPlayer().sendMessage(ChatColor.GREEN + "🎉 Вы получили " + ChatColor.GOLD + rewards[i] + " монет" +
                    ChatColor.GREEN + " за " + (i + 1) + " место в охоте!");
            }
        }

        if (sorted.size() > 3) {
            Bukkit.broadcastMessage("");
            Bukkit.broadcastMessage(ChatColor.GRAY + "Остальные участники не получают награды (топ-3).");
        }

        Bukkit.broadcastMessage("");
    }

    private Location findOceanLocation() {
        World world = Bukkit.getWorlds().get(0);
        for (int attempt = 0; attempt < 50; attempt++) {
            int x = random.nextInt(-SPAWN_RADIUS, SPAWN_RADIUS + 1);
            int z = random.nextInt(-SPAWN_RADIUS, SPAWN_RADIUS + 1);
            Location loc = new Location(world, x, 0, z);
            Biome biome = world.getBiome(loc);

            if (biome.name().contains("OCEAN")) {
                loc.setY(world.getHighestBlockYAt(x, z));
                if (loc.getBlock().getType() == Material.WATER) {
                    return loc;
                }
            }
        }
        return null;
    }

    @EventHandler
    public void onBossDamage(EntityDamageByEntityEvent event) {
        if (!isActive || bossMob == null) return;
        if (!event.getEntity().equals(bossMob)) return;
        if (!(event.getDamager() instanceof Player player)) return;

        damageMap.merge(player.getUniqueId(), event.getFinalDamage(), Double::sum);
    }

    @EventHandler
    public void onBossDeath(EntityDeathEvent event) {
        if (!isActive || bossMob == null) return;
        if (!event.getEntity().equals(bossMob)) return;

        distributeRewards();
        cleanup();
    }

    public boolean isActive() {
        return isActive;
    }

    public Location getSpawnLocation() {
        return spawnLocation;
    }

    public String getNextSpawnDelay() {
        if (lastSpawnTimestamp == 0) {
            long untilNext = SPAWN_INTERVAL_SECONDS;
            long minutes = untilNext / 60;
            long seconds = untilNext % 60;
            return String.format("%02d:%02d", minutes, seconds);
        }

        long elapsed = (System.currentTimeMillis() - lastSpawnTimestamp) / 1000;
        long remaining = SPAWN_INTERVAL_SECONDS - elapsed;

        if (remaining <= 0) {
            return "С минуты на минуту...";
        }

        long minutes = remaining / 60;
        long seconds = remaining % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }
}