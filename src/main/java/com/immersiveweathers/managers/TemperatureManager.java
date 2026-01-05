package com.immersiveweathers.managers;

import com.immersiveweathers.ImmersiveWeather;
import com.immersiveweathers.util.WeatherUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

public class TemperatureManager {
    private final ImmersiveWeather plugin;
    private BukkitTask task;
    private BukkitTask freezeTask;
    private final Map<UUID, Double> playerTemperatures = new HashMap<>();
    private final Map<UUID, Integer> freezeTicks = new HashMap<>();
    private final Map<UUID, Integer> burnTicks = new HashMap<>();
    private final Set<UUID> freezingPlayers = new HashSet<>();
    
    private final NamespacedKey COLD_MODIFIER;

    public TemperatureManager(ImmersiveWeather plugin) {
        this.plugin = plugin;
        this.COLD_MODIFIER = new NamespacedKey(plugin, "cold_temp");
    }

    public void start() {
        int interval = plugin.getConfig().getInt("temperature.update-interval", 20);
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, interval, interval);
        freezeTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::freezeTick, 1L, 1L);
    }

    public void stop() {
        if (task != null) task.cancel();
        if (freezeTask != null) freezeTask.cancel();
        playerTemperatures.clear();
        freezeTicks.clear();
        burnTicks.clear();
        freezingPlayers.clear();
        plugin.getServer().getOnlinePlayers().forEach(p -> removeModifier(p, COLD_MODIFIER));
    }

    private void freezeTick() {
        for (UUID uuid : freezingPlayers) {
            Player player = plugin.getServer().getPlayer(uuid);
            if (player != null && player.isOnline()) {
                player.setFreezeTicks(player.getMaxFreezeTicks());
            }
        }
    }

    public void reload() {
        stop();
        start();
    }

    public double getTemperature(Player player) {
        return playerTemperatures.getOrDefault(player.getUniqueId(), 20.0);
    }

    private void tick() {
        if (!plugin.getConfig().getBoolean("temperature.enabled", true)) return;

        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (plugin.isBypassed(player)) continue;
            if (plugin.getConfig().getStringList("exempt-worlds").contains(player.getWorld().getName())) continue;
            
            double temp = calculateTemperature(player);
            playerTemperatures.put(player.getUniqueId(), temp);
            applyTemperatureEffects(player, temp);
            
            if (plugin.getConfig().getBoolean("debug", false)) {
                sendDebugInfo(player, temp);
            }
        }
    }

    private final Map<UUID, Double> lastLoggedTemp = new HashMap<>();

    private void sendDebugInfo(Player player, double temp) {
        World world = player.getWorld();
        var biome = player.getLocation().getBlock().getBiome();
        int depth = plugin.getConfig().getInt("shelter-check-depth", 10);
        boolean exposed = WeatherUtil.isExposedToSky(player, depth);
        boolean inSnow = WeatherUtil.isInSnowLayer(player);
        
        String biomeName = biome.getKey().getKey();
        String status = String.format("§e%.1f°C §7| %s §7| %s%s%s",
            temp,
            biomeName,
            exposed ? "§bExposed" : "§aSheltered",
            world.hasStorm() ? (world.isThundering() ? " §cThunder" : " §9Rain") : "",
            inSnow ? " §fSnow" : ""
        );
        player.sendActionBar(Component.text(status));
        
        // Only log to console when temperature changes significantly
        UUID uuid = player.getUniqueId();
        Double lastTemp = lastLoggedTemp.get(uuid);
        if (lastTemp == null || Math.abs(temp - lastTemp) >= 1.0) {
            plugin.getLogger().info("[Debug] " + player.getName() + ": " + String.format("%.1f", temp) + "°C, " + biomeName);
            lastLoggedTemp.put(uuid, temp);
        }
    }

    private double calculateTemperature(Player player) {
        double temp = plugin.getConfig().getDouble("temperature.base-temperature", 20.0);
        World world = player.getWorld();
        Location loc = player.getLocation();
        var biome = loc.getBlock().getBiome();
        int depth = plugin.getConfig().getInt("shelter-check-depth", 10);
        boolean exposed = WeatherUtil.isExposedToSky(player, depth);

        // Biome modifier
        if (WeatherUtil.isColdBiome(biome, plugin.getConfig())) {
            temp += plugin.getConfig().getDouble("temperature.modifiers.biome-cold", -15.0);
        } else if (WeatherUtil.isHotBiome(biome, plugin.getConfig())) {
            temp += plugin.getConfig().getDouble("temperature.modifiers.biome-hot", 25.0);
        } else if (WeatherUtil.isWarmBiome(biome, plugin.getConfig())) {
            temp += plugin.getConfig().getDouble("temperature.modifiers.biome-warm", 15.0);
        }

        // Weather modifier
        if (exposed && world.hasStorm()) {
            if (world.isThundering()) {
                temp += plugin.getConfig().getDouble("temperature.modifiers.weather-thunderstorm", -8.0);
            } else if (WeatherUtil.isColdBiome(biome, plugin.getConfig())) {
                temp += plugin.getConfig().getDouble("temperature.modifiers.weather-snow", -12.0);
            } else {
                temp += plugin.getConfig().getDouble("temperature.modifiers.weather-rain", -5.0);
            }
        }

        // Time modifier
        long time = world.getTime();
        if (time > 12500 && time < 23500) {
            temp += plugin.getConfig().getDouble("temperature.modifiers.time-night", -5.0);
        } else {
            temp += plugin.getConfig().getDouble("temperature.modifiers.time-day", 3.0);
        }

        // Sunlight modifier (daytime, exposed, high sky light)
        if (exposed && time <= 12500 && loc.getBlock().getLightFromSky() == 15) {
            temp += plugin.getConfig().getDouble("temperature.modifiers.sunlight", 5.0);
        }

        // Near lava modifier
        if (WeatherUtil.isNearLava(loc, 3)) {
            temp += plugin.getConfig().getDouble("temperature.modifiers.near-lava", 10.0);
        }

        // In water modifier
        if (player.isInWater()) {
            temp += plugin.getConfig().getDouble("temperature.modifiers.in-water", -8.0);
        }

        // Underground modifier
        if (loc.getY() < 50 && !exposed) {
            temp += plugin.getConfig().getDouble("temperature.modifiers.underground", -3.0);
        }

        // On fire modifier
        if (player.getFireTicks() > 0) {
            temp += plugin.getConfig().getDouble("temperature.modifiers.on-fire", 30.0);
        }

        // Leather armor modifier (per piece)
        int leatherPieces = WeatherUtil.countLeatherArmor(player);
        temp += leatherPieces * plugin.getConfig().getDouble("temperature.modifiers.leather-armor", 5.0);

        return temp;
    }

    private void applyTemperatureEffects(Player player, double temp) {
        UUID uuid = player.getUniqueId();
        double freezing = plugin.getConfig().getDouble("temperature.thresholds.freezing", 0.0);
        double cold = plugin.getConfig().getDouble("temperature.thresholds.cold", 10.0);
        double hot = plugin.getConfig().getDouble("temperature.thresholds.hot", 35.0);
        double burning = plugin.getConfig().getDouble("temperature.thresholds.burning", 45.0);

        // Cold speed reduction
        if (temp < cold) {
            double reduction = plugin.getConfig().getDouble("temperature.effects.cold-speed-reduction", 0.1);
            applySpeedModifier(player, COLD_MODIFIER, -reduction);
        } else {
            removeModifier(player, COLD_MODIFIER);
        }

        // Freezing damage
        if (temp < freezing) {
            freezingPlayers.add(uuid);
            
            int ticks = freezeTicks.getOrDefault(uuid, 0) + plugin.getConfig().getInt("temperature.update-interval", 20);
            int interval = plugin.getConfig().getInt("temperature.effects.freezing-interval", 80);
            if (ticks >= interval) {
                double damage = plugin.getConfig().getDouble("temperature.effects.freezing-damage", 1.0);
                player.damage(damage);
                ticks = 0;
            }
            freezeTicks.put(uuid, ticks);
        } else {
            freezingPlayers.remove(uuid);
            freezeTicks.remove(uuid);
        }

        // Burning damage
        if (temp > burning) {
            int ticks = burnTicks.getOrDefault(uuid, 0) + plugin.getConfig().getInt("temperature.update-interval", 20);
            int interval = plugin.getConfig().getInt("temperature.effects.burning-interval", 60);
            if (ticks >= interval) {
                double damage = plugin.getConfig().getDouble("temperature.effects.burning-damage", 1.0);
                player.damage(damage);
                ticks = 0;
            }
            burnTicks.put(uuid, ticks);
        } else {
            burnTicks.remove(uuid);
        }

        // Hot hunger drain handled via FoodLevelChangeEvent
    }

    public boolean isHot(Player player) {
        double temp = getTemperature(player);
        return temp > plugin.getConfig().getDouble("temperature.thresholds.hot", 35.0);
    }

    public void cleanupPlayer(UUID uuid) {
        playerTemperatures.remove(uuid);
        freezeTicks.remove(uuid);
        burnTicks.remove(uuid);
        freezingPlayers.remove(uuid);
        lastLoggedTemp.remove(uuid);
    }

    private void applySpeedModifier(Player player, NamespacedKey key, double amount) {
        AttributeInstance attr = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (attr == null) return;
        attr.removeModifier(key);
        attr.addTransientModifier(new AttributeModifier(key, amount, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
    }

    private void removeModifier(Player player, NamespacedKey key) {
        AttributeInstance attr = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (attr == null) return;
        attr.removeModifier(key);
    }
}
