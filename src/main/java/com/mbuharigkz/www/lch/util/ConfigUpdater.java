package com.mbuharigkz.www.lch.util;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;

public class ConfigUpdater {

    public static void updateConfig(JavaPlugin plugin, String configName) {
        try {
            File configFile = new File(plugin.getDataFolder(), configName);
            
            if (!configFile.exists()) {
                plugin.saveResource(configName, false);
                plugin.getLogger().info("Created new " + configName);
                return;
            }

            InputStream defaultStream = plugin.getResource(configName);
            if (defaultStream == null) {
                plugin.getLogger().warning("Default " + configName + " not found in JAR");
                return;
            }

            FileConfiguration defaultConfig = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(defaultStream, StandardCharsets.UTF_8));
            FileConfiguration currentConfig = YamlConfiguration.loadConfiguration(configFile);

            boolean updated = updateConfigSection(defaultConfig, currentConfig, "");

            if (updated) {
                currentConfig.save(configFile);
                plugin.getLogger().info("Updated " + configName + " with new keys");
            }
        } catch (Exception e) {
            plugin.getLogger().severe("Failed to update " + configName + ": " + e.getMessage());
            e.printStackTrace();
        }
    }

    private static boolean updateConfigSection(ConfigurationSection defaultSection, 
                                               ConfigurationSection currentSection, 
                                               String path) {
        boolean updated = false;
        Set<String> keys = defaultSection.getKeys(false);

        for (String key : keys) {
            String fullPath = path.isEmpty() ? key : path + "." + key;
            Object defaultValue = defaultSection.get(key);

            if (!currentSection.contains(key)) {
                currentSection.set(key, defaultValue);
                updated = true;
            } else if (defaultValue instanceof ConfigurationSection) {
                ConfigurationSection defaultSubSection = (ConfigurationSection) defaultValue;
                ConfigurationSection currentSubSection = currentSection.getConfigurationSection(key);
                
                if (currentSubSection == null) {
                    currentSection.set(key, defaultValue);
                    updated = true;
                } else {
                    boolean subUpdated = updateConfigSection(defaultSubSection, currentSubSection, fullPath);
                    if (subUpdated) {
                        updated = true;
                    }
                }
            }
        }

        return updated;
    }

}

