package com.mbuharigkz.www.lch.util;

import com.mbuharigkz.www.lch.LCreditHook;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class ConfigUtil {

    private static final Map<String, FileConfiguration> configs = new HashMap<>();
    private static final Map<String, File> configFiles = new HashMap<>();

    public static FileConfiguration getConfig(String name) {
        if (configs.containsKey(name)) {
            return configs.get(name);
        }

        LCreditHook plugin = LCreditHook.getHook();
        File file = new File(plugin.getDataFolder(), name);

        if (!file.exists()) {
            plugin.saveResource(name, false);
        }

        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        configs.put(name, config);
        configFiles.put(name, file);
        return config;
    }

    public static void reloadConfig(String name) {
        File file = configFiles.get(name);
        if (file == null) {
            file = new File(LCreditHook.getHook().getDataFolder(), name);
        }
        configs.put(name, YamlConfiguration.loadConfiguration(file));
    }

    public static void saveConfig(String name) {
        try {
            FileConfiguration config = configs.get(name);
            File file = configFiles.get(name);
            if (config != null && file != null) {
                config.save(file);
            }
        } catch (IOException e) {
            LCreditHook.getHook().getLogger().severe("Could not save config " + name + ": " + e.getMessage());
        }
    }

    public static void reloadAll() {
        configs.clear();
        configFiles.clear();
    }

}

