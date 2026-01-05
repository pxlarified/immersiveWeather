package com.immersiveweathers.listeners;

import com.immersiveweathers.ImmersiveWeather;
import com.immersiveweathers.util.WeatherUtil;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class WeatherListener implements Listener {
    private final ImmersiveWeather plugin;

    public WeatherListener(ImmersiveWeather plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onCropGrow(BlockGrowEvent event) {
        if (!plugin.getConfig().getBoolean("rain.enabled")) return;
        World world = event.getBlock().getWorld();
        if (!world.hasStorm()) return;

        double multiplier = plugin.getConfig().getDouble("rain.crop-growth-multiplier", 1.5);
        // Simulate faster growth by allowing extra growth events
        if (Math.random() < (multiplier - 1.0)) {
            Block block = event.getBlock();
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (block.getBlockData() instanceof org.bukkit.block.data.Ageable ageable) {
                    if (ageable.getAge() < ageable.getMaximumAge()) {
                        ageable.setAge(ageable.getAge() + 1);
                        block.setBlockData(ageable);
                    }
                }
            }, 1L);
        }
    }

    @EventHandler
    public void onFireSpread(BlockSpreadEvent event) {
        if (!plugin.getConfig().getBoolean("rain.enabled")) return;
        if (event.getSource().getType() != org.bukkit.Material.FIRE) return;
        
        World world = event.getBlock().getWorld();
        if (world.hasStorm()) {
            double chance = plugin.getConfig().getDouble("rain.fire-extinguish-chance", 0.3);
            if (Math.random() < chance) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (!plugin.getConfig().getBoolean("thunderstorm.enabled")) return;
        if (event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL) return;
        if (!event.getEntity().getWorld().isThundering()) return;

        if (event.getEntity() instanceof org.bukkit.entity.Monster) {
            double multiplier = plugin.getConfig().getDouble("thunderstorm.mob-spawn-multiplier", 1.5);
            // Allow extra spawns by duplicating some spawn events
            if (Math.random() < (multiplier - 1.0)) {
                event.getEntity().getWorld().spawnEntity(event.getLocation(), event.getEntityType());
            }
        }
    }

    @EventHandler
    public void onHungerChange(FoodLevelChangeEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (event.getFoodLevel() >= player.getFoodLevel()) return; // Only on hunger loss

        // Cold biome hunger drain
        if (plugin.getConfig().getBoolean("cold.enabled")) {
            boolean coldBiome = WeatherUtil.isColdBiome(player.getLocation().getBlock().getBiome(), plugin.getConfig());
            if (coldBiome && player.getWorld().hasStorm()) {
                double mult = plugin.getConfig().getDouble("cold.hunger-drain-multiplier", 1.5);
                if (Math.random() < (mult - 1.0)) {
                    event.setFoodLevel(event.getFoodLevel() - 1);
                }
            }
        }

        // Hot temperature hunger drain
        if (plugin.getConfig().getBoolean("temperature.enabled")) {
            if (plugin.getTemperatureManager().isHot(player)) {
                double mult = plugin.getConfig().getDouble("temperature.effects.hot-hunger-multiplier", 1.3);
                if (Math.random() < (mult - 1.0)) {
                    event.setFoodLevel(event.getFoodLevel() - 1);
                }
            }
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        plugin.getTemperatureManager().cleanupPlayer(event.getPlayer().getUniqueId());
        plugin.clearBypass(event.getPlayer().getUniqueId());
    }
}
