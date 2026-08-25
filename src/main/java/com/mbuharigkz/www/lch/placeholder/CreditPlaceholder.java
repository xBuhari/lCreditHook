package com.mbuharigkz.www.lch.placeholder;

import com.mbuharigkz.www.lch.LCreditHook;
import com.mbuharigkz.www.lch.mysql.CreditMySQL;
import com.mbuharigkz.www.lch.util.SchedulerUtil;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class CreditPlaceholder extends PlaceholderExpansion {

    private final LCreditHook plugin;
    private final CreditMySQL creditMySQL;
    private final boolean cacheEnabled;
    private final long cacheExpirationTime;
    private Object cleanupTask;
    private final Set<String> refreshing = ConcurrentHashMap.newKeySet();

    public CreditPlaceholder(LCreditHook plugin) {
        this.plugin = plugin;
        this.creditMySQL = plugin.getCreditMySQL();

        FileConfiguration config = plugin.getConfig();
        this.cacheEnabled = config.getBoolean("cache.enabled", true);
        int expirationMinutes = config.getInt("cache.expiration-minutes", 5);
        this.cacheExpirationTime = expirationMinutes * 60 * 1000L;

        if (cacheEnabled) {
            startCleanupTask(config.getInt("cache.cleanup-interval-seconds", 60));
        }
    }

    private void startCleanupTask(int intervalSeconds) {
        cleanupTask = SchedulerUtil.runAsyncTimer(plugin, CreditCache::cleanup, intervalSeconds * 20L, intervalSeconds * 20L);
    }

    @Override
    public String getIdentifier() {
        return "lcredit";
    }

    @Override
    public String getAuthor() {
        return "BuhariDev";
    }

    @Override
    public String getVersion() {
        return "1.0-SNAPSHOT";
    }

    @Override
    public boolean persist() {
        return false;
    }

    @Override
    public String onRequest(OfflinePlayer player, String identifier) {
        if (player == null) {
            return "";
        }

        String playerName = player.getName();
        if (playerName == null) {
            return "";
        }

        if (identifier.equals("balance") || identifier.equals("bal")) {
            return String.valueOf(getCreditBalanceCached(playerName, true));
        }

        if (identifier.equals("balance_formatted") || identifier.equals("bal_formatted")) {
            return formatCredit(getCreditBalanceCached(playerName, true));
        }

        if (identifier.equals("balance_cache") || identifier.equals("bal_cache")) {
            return String.valueOf(getCreditBalanceCached(playerName, false));
        }

        if (identifier.equals("balance_cache_formatted") || identifier.equals("bal_cache_formatted")) {
            return formatCredit(getCreditBalanceCached(playerName, false));
        }

        return null;
    }

    private long getCreditBalanceCached(String playerName, boolean scheduleRefresh) {
        CreditCache.CacheEntry cached = CreditCache.peek(playerName);

        if (cached != null && !cached.isExpired()) {
            return cached.getValue();
        }

        long staleValue = cached != null ? cached.getValue() : 0L;

        if (scheduleRefresh) {
            scheduleAsyncRefresh(playerName);
        }

        return staleValue;
    }

    private void scheduleAsyncRefresh(String playerName) {
        if (creditMySQL == null || creditMySQL.isConnectionLost()) {
            return;
        }
        if (!refreshing.add(playerName)) {
            return;
        }

        creditMySQL.getCreditAsync(playerName, balance -> {
            if (cacheEnabled) {
                CreditCache.put(playerName, balance, cacheExpirationTime);
            }
            refreshing.remove(playerName);
        });
    }

    private String formatCredit(long credit) {
        if (credit >= 1000000000) {
            return String.format("%.2fB", credit / 1000000000.0);
        } else if (credit >= 1000000) {
            return String.format("%.2fM", credit / 1000000.0);
        } else if (credit >= 1000) {
            return String.format("%.2fK", credit / 1000.0);
        } else {
            return String.valueOf(credit);
        }
    }

    public void shutdown() {
        SchedulerUtil.cancel(cleanupTask);
        cleanupTask = null;
        CreditCache.clear();
        refreshing.clear();
    }

}
