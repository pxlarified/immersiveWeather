package com.immersiveweathers;

import com.immersiveweathers.listeners.WeatherListener;
import com.immersiveweathers.managers.TemperatureManager;
import com.immersiveweathers.managers.WeatherEffectManager;
import com.immersiveweathers.util.WeatherUtil;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class ImmersiveWeather extends JavaPlugin implements TabCompleter {
    private WeatherEffectManager weatherEffectManager;
    private TemperatureManager temperatureManager;
    private final Set<UUID> bypassedPlayers = new HashSet<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        weatherEffectManager = new WeatherEffectManager(this);
        temperatureManager = new TemperatureManager(this);
        getServer().getPluginManager().registerEvents(new WeatherListener(this), this);
        weatherEffectManager.start();
        temperatureManager.start();
        getLogger().info("ImmersiveWeather enabled.");
    }

    @Override
    public void onDisable() {
        if (weatherEffectManager != null) weatherEffectManager.stop();
        if (temperatureManager != null) temperatureManager.stop();
        getLogger().info("ImmersiveWeather disabled.");
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage("§c§lᴇʀʀᴏʀ §8»§c ᴡʀᴏɴɢ ᴜѕᴀɢᴇ. ᴜѕᴇ /ɪᴍᴍᴇʀѕɪᴠᴇᴡᴇᴀᴛʜᴇʀ <ʀᴇʟᴏᴀᴅ|ʙʏᴘᴀѕѕ> [<ᴘʟᴀʏᴇʀ>].");
            return true;
        }
        if (args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            weatherEffectManager.reload();
            temperatureManager.reload();
            sender.sendMessage("§e§lɪᴍᴍᴇʀѕɪᴠᴇᴡᴇᴀᴛʜᴇʀ §8»§7 ѕᴜᴄᴄᴇѕꜰᴜʟʟʏ ʀᴇʟᴏᴀᴅᴇᴅ.");
        } else if (args[0].equalsIgnoreCase("bypass")) {
            if (!sender.hasPermission("ImmersiveWeather.bypass")) {
                sender.sendMessage("§c§lᴇʀʀᴏʀ §8»§c ʏᴏᴜ ᴀʀᴇ ɴᴏᴛ ᴘᴇʀᴍɪᴛᴛᴇᴅ ᴛᴏ ᴅᴏ ᴛʜɪѕ.");
                return true;
            }
            Player target;
            if (args.length > 1) {
                target = Bukkit.getPlayer(args[1]);
                if (target == null) {
                    sender.sendMessage("§c§lᴇʀʀᴏʀ §8»§c ᴜɴᴀʙʟᴇ ᴛᴏ ꜰɪɴᴅ ᴘʀᴏᴠɪᴅᴇᴅ ᴘʟᴀʏᴇʀ.");
                    return true;
                }
            } else if (sender instanceof Player p) {
                target = p;
            } else {
                sender.sendMessage("§c§lᴇʀʀᴏʀ §8»§c ᴡʀᴏɴɢ ᴜѕᴀɢᴇ. ɴᴏ ᴘʟᴀʏᴇʀ ᴘʀᴏᴠɪᴅᴇᴅ.");
                return true;
            }
            if (bypassedPlayers.remove(target.getUniqueId())) {
                sender.sendMessage("§e§lɪᴍᴍᴇʀѕɪᴠᴇᴡᴇᴀᴛʜᴇʀ §8»§7 ʙʏᴘᴀѕѕ §cᴅɪѕᴀʙʟᴇᴅ§7 ꜰᴏʀ §f" + WeatherUtil.toSmallCaps(target.getName()) + "§7.");
            } else {
                bypassedPlayers.add(target.getUniqueId());
                sender.sendMessage("§e§lɪᴍᴍᴇʀѕɪᴠᴇᴡᴇᴀᴛʜᴇʀ §8»§7 ʙʏᴘᴀѕѕ §2ᴇɴᴀʙʟᴇᴅ§7 ꜰᴏʀ §f" + WeatherUtil.toSmallCaps(target.getName()) + "§7.");
            }
        } else {
            sender.sendMessage("§c§lᴇʀʀᴏʀ §8»§c ᴡʀᴏɴɢ ᴜѕᴀɢᴇ. ᴜѕᴇ /ɪᴍᴍᴇʀѕɪᴠᴇᴡᴇᴀᴛʜᴇʀ <ʀᴇʟᴏᴀᴅ|ʙʏᴘᴀѕѕ> [<ᴘʟᴀʏᴇʀ>].");
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, String[] args) {
        if (args.length == 1) {
            return List.of("reload", "bypass").stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("bypass")) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase())).toList();
        }
        return List.of();
    }

    public boolean isBypassed(Player player) {
        return bypassedPlayers.contains(player.getUniqueId());
    }

    public void clearBypass(UUID uuid) {
        bypassedPlayers.remove(uuid);
    }

    public WeatherEffectManager getWeatherEffectManager() { return weatherEffectManager; }
    public TemperatureManager getTemperatureManager() { return temperatureManager; }
}
