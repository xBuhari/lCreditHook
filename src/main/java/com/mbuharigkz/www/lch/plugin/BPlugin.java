package com.mbuharigkz.www.lch.plugin;

import com.mbuharigkz.www.lch.LCreditHook;
import com.mbuharigkz.www.lch.api.HookAPI;
import com.mbuharigkz.www.lch.command.CreditCommand;
import com.mbuharigkz.www.lch.mysql.CreditMySQL;
import com.mbuharigkz.www.lch.placeholder.CreditPlaceholder;
import com.mbuharigkz.www.lch.util.ConfigUpdater;
import com.mbuharigkz.www.lch.util.ConfigUtil;
import com.mbuharigkz.www.lch.util.Lang;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

public class BPlugin extends JavaPlugin {

    protected void load() {
        ConfigUpdater.updateConfig(this, "config.yml");
        LCreditHook hook = getHookInstance();
        ConfigUpdater.updateConfig(this, "lang.yml");
        Lang.init(hook);
        initializeMySQL();
        initializeAPI();
        initializeCommands();
        initializePlaceholders();
    }

    protected void unload() {
        shutdownPlaceholders();
        shutdownMySQL();
    }

    public boolean reloadPlugin() {
        try {
            shutdownPlaceholders();
            shutdownMySQL();
            ConfigUtil.reloadAll();
            reloadConfig();
            ConfigUpdater.updateConfig(this, "config.yml");
            ConfigUpdater.updateConfig(this, "lang.yml");
            ConfigUtil.reloadAll();
            reloadConfig();
            Lang.init(getHookInstance());
            initializeMySQL();
            initializeAPI();
            initializePlaceholders();
            return getHookInstance().getCreditMySQL() != null && getHookInstance().getCreditMySQL().isEnabled();
        } catch (Exception e) {
            getLogger().severe("Reload failed: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    protected LCreditHook getHookInstance() {
        return (LCreditHook) this;
    }

    private void initializeMySQL() {
        try {
            CreditMySQL.init(this);
            getHookInstance().setCreditMySQL(CreditMySQL.getInstance());
            getLogger().info("MySQL currency support initialized successfully");
        } catch (Exception e) {
            getLogger().severe("Failed to initialize MySQL: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void shutdownMySQL() {
        CreditMySQL.shutdown();
        getLogger().info("MySQL connection pool closed");
    }

    private void initializeAPI() {
        HookAPI.init(getHookInstance());
        getLogger().info("HookAPI initialized");
    }

    private void initializeCommands() {
        LCreditHook hook = getHookInstance();
        CreditCommand creditCommand = new CreditCommand(hook);
        getCommand("lcredit").setExecutor(creditCommand);
        getCommand("lcredit").setTabCompleter(creditCommand);
        getLogger().info("Commands registered");
    }

    private void initializePlaceholders() {
        Plugin placeholderAPI = Bukkit.getPluginManager().getPlugin("PlaceholderAPI");
        if (placeholderAPI != null && placeholderAPI.isEnabled()) {
            LCreditHook hook = getHookInstance();
            CreditPlaceholder placeholder = new CreditPlaceholder(hook);
            placeholder.register();
            hook.setCreditPlaceholder(placeholder);
            getLogger().info("PlaceholderAPI integration enabled");
        } else {
            getLogger().info("PlaceholderAPI not found, skipping integration");
        }
    }

    private void shutdownPlaceholders() {
        LCreditHook hook = getHookInstance();
        if (hook.getCreditPlaceholder() != null) {
            hook.getCreditPlaceholder().shutdown();
            hook.setCreditPlaceholder(null);
        }
    }

}
