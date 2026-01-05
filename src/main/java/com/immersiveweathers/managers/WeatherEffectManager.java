package com.immersiveweathers.managers;

import com.immersiveweathers.ImmersiveWeather;
import com.immersiveweathers.util.WeatherUtil;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

public class WeatherEffectManager {
    private final ImmersiveWeather plugin;
    private BukkitTask task;
    private final NamespacedKey RAIN_MODIFIER;
    private final NamespacedKey STORM_MODIFIER;
    private final NamespacedKey SNOW_MODIFIER;

    public WeatherEffectManager(ImmersiveWeather plugin) {
        this.plugin = plugin;
        this.RAIN_MODIFIER = new NamespacedKey(plugin, "rain");
        this.STORM_MODIFIER = new NamespacedKey(plugin, "storm");
        this.SNOW_MODIFIER = new NamespacedKey(plugin, "snow");
    }

    public void start() {
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void stop() {
        if (task != null) task.cancel();
        plugin.getServer().getOnlinePlayers().forEach(this::clearModifiers);
    }

    public void reload() {
        plugin.getServer().getOnlinePlayers().forEach(this::clearModifiers);
    }

    private void tick() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (plugin.isBypassed(player)) {
                clearModifiers(player);
                continue;
            }
            if (plugin.getConfig().getStringList("exempt-worlds").contains(player.getWorld().getName())) {
                clearModifiers(player);
                continue;
            }
            processPlayer(player);
        }
    }

    private void processPlayer(Player player) {
        World world = player.getWorld();
        int depth = plugin.getConfig().getInt("shelter-check-depth", 10);
        boolean exposed = WeatherUtil.isExposedToSky(player, depth);
        boolean inSnow = WeatherUtil.isInSnowLayer(player);

        // Rain effects
        if (plugin.getConfig().getBoolean("rain.enabled") && world.hasStorm() && exposed) {
            double reduction = plugin.getConfig().getDouble("rain.speed-reduction", 0.15);
            applyModifier(player, RAIN_MODIFIER, -reduction);
        } else {
            removeModifier(player, RAIN_MODIFIER);
        }

        // Thunderstorm effects
        if (plugin.getConfig().getBoolean("thunderstorm.enabled") && world.isThundering() && exposed) {
            double reduction = plugin.getConfig().getDouble("thunderstorm.extra-speed-reduction", 0.1);
            applyModifier(player, STORM_MODIFIER, -reduction);
            
            double strikeChance = plugin.getConfig().getDouble("thunderstorm.lightning-strike-chance", 0.0005);
            if (Math.random() < strikeChance) {
                int radius = plugin.getConfig().getInt("thunderstorm.lightning-strike-radius", 30);
                double offsetX = (Math.random() - 0.5) * 2 * radius;
                double offsetZ = (Math.random() - 0.5) * 2 * radius;
                world.strikeLightning(player.getLocation().add(offsetX, 0, offsetZ));
            }
        } else {
            removeModifier(player, STORM_MODIFIER);
        }

        // Snow/Cold effects
        if (plugin.getConfig().getBoolean("cold.enabled") && inSnow) {
            double reduction = plugin.getConfig().getDouble("cold.speed-reduction-in-snow", 0.2);
            applyModifier(player, SNOW_MODIFIER, -reduction);
        } else {
            removeModifier(player, SNOW_MODIFIER);
        }
    }

    private void applyModifier(Player player, NamespacedKey key, double amount) {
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

    private void clearModifiers(Player player) {
        removeModifier(player, RAIN_MODIFIER);
        removeModifier(player, STORM_MODIFIER);
        removeModifier(player, SNOW_MODIFIER);
    }
}

