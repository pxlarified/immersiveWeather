package com.immersiveweathers.util;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

public class WeatherUtil {
    
    public static boolean isExposedToSky(Player player, int checkDepth) {
        Location loc = player.getLocation();
        for (int y = 1; y <= checkDepth; y++) {
            Block block = loc.clone().add(0, y, 0).getBlock();
            if (block.getType().isSolid()) return false;
        }
        return true;
    }

    public static boolean isInSnowLayer(Player player) {
        Material below = player.getLocation().getBlock().getType();
        Material at = player.getLocation().add(0, 0.1, 0).getBlock().getType();
        return below == Material.SNOW || at == Material.SNOW || 
               below == Material.POWDER_SNOW || at == Material.POWDER_SNOW;
    }

    public static boolean hasLeatherArmor(Player player) {
        return countLeatherArmor(player) > 0;
    }

    public static int countLeatherArmor(Player player) {
        int count = 0;
        for (ItemStack item : player.getInventory().getArmorContents()) {
            if (item != null && item.getType().name().startsWith("LEATHER_")) count++;
        }
        return count;
    }

    public static boolean isNearLava(Location loc, int radius) {
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (loc.clone().add(x, y, z).getBlock().getType() == Material.LAVA) return true;
                }
            }
        }
        return false;
    }

    public static boolean isColdBiome(Biome biome, FileConfiguration config) {
        return matchesBiomeCategory(biome, config.getStringList("temperature.biome-categories.cold"));
    }

    public static boolean isWarmBiome(Biome biome, FileConfiguration config) {
        return matchesBiomeCategory(biome, config.getStringList("temperature.biome-categories.warm"));
    }

    public static boolean isHotBiome(Biome biome, FileConfiguration config) {
        return matchesBiomeCategory(biome, config.getStringList("temperature.biome-categories.hot"));
    }

    private static boolean matchesBiomeCategory(Biome biome, List<String> patterns) {
        String name = biome.getKey().getKey().toUpperCase();
        for (String pattern : patterns) {
            if (name.contains(pattern.toUpperCase())) return true;
        }
        return false;
    }

    private static final String SMALL_CAPS = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀѕᴛᴜᴠᴡxʏᴢ";

    public static String toSmallCaps(String text) {
        StringBuilder sb = new StringBuilder();
        for (char c : text.toUpperCase().toCharArray()) {
            sb.append(c >= 'A' && c <= 'Z' ? SMALL_CAPS.charAt(c - 'A') : c);
        }
        return sb.toString();
    }
}
