package com.mbuharigkz.www.lch.api;

import com.mbuharigkz.www.lch.LCreditHook;
import com.mbuharigkz.www.lch.mysql.CreditMySQL;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class HookAPI {

    private static LCreditHook plugin;

    public static void init(LCreditHook mainPlugin) {
        plugin = mainPlugin;
    }

    private static CreditMySQL getCreditMySQL() {
        return plugin != null ? plugin.getCreditMySQL() : null;
    }

    public static long getCredit(Player player) {
        CreditMySQL mysql = getCreditMySQL();
        return mysql != null ? mysql.getCredit(player) : 0L;
    }

    public static long getCredit(OfflinePlayer player) {
        CreditMySQL mysql = getCreditMySQL();
        return mysql != null ? mysql.getCredit(player) : 0L;
    }

    public static long getCredit(String playerName) {
        CreditMySQL mysql = getCreditMySQL();
        return mysql != null ? mysql.getCredit(playerName) : 0L;
    }

    public static void getCreditAsync(Player player, Consumer<Long> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null) {
            mysql.getCreditAsync(player, callback);
        } else {
            callback.accept(0L);
        }
    }

    public static void getCreditAsync(OfflinePlayer player, Consumer<Long> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null) {
            mysql.getCreditAsync(player, callback);
        } else {
            callback.accept(0L);
        }
    }

    public static void getCreditAsync(String playerName, Consumer<Long> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null) {
            mysql.getCreditAsync(playerName, callback);
        } else {
            callback.accept(0L);
        }
    }

    public static boolean addCredit(Player player, long amount) {
        CreditMySQL mysql = getCreditMySQL();
        return mysql != null && mysql.addCredit(player, amount);
    }

    public static boolean addCredit(OfflinePlayer player, long amount) {
        CreditMySQL mysql = getCreditMySQL();
        return mysql != null && mysql.addCredit(player, amount);
    }

    public static boolean addCredit(String playerName, long amount) {
        CreditMySQL mysql = getCreditMySQL();
        return mysql != null && mysql.addCredit(playerName, amount);
    }

    public static void addCreditAsync(Player player, long amount, Consumer<Boolean> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null) {
            mysql.addCreditAsync(player, amount, callback);
        } else {
            callback.accept(false);
        }
    }

    public static void addCreditAsync(OfflinePlayer player, long amount, Consumer<Boolean> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null) {
            mysql.addCreditAsync(player, amount, callback);
        } else {
            callback.accept(false);
        }
    }

    public static void addCreditAsync(String playerName, long amount, Consumer<Boolean> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null) {
            mysql.addCreditAsync(playerName, amount, callback);
        } else {
            callback.accept(false);
        }
    }

    public static boolean removeCredit(Player player, long amount) {
        CreditMySQL mysql = getCreditMySQL();
        return mysql != null && mysql.removeCredit(player, amount);
    }

    public static boolean removeCredit(OfflinePlayer player, long amount) {
        CreditMySQL mysql = getCreditMySQL();
        return mysql != null && mysql.removeCredit(player, amount);
    }

    public static boolean removeCredit(String playerName, long amount) {
        CreditMySQL mysql = getCreditMySQL();
        return mysql != null && mysql.removeCredit(playerName, amount);
    }

    public static void removeCreditAsync(Player player, long amount, Consumer<Boolean> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null) {
            mysql.removeCreditAsync(player, amount, callback);
        } else {
            callback.accept(false);
        }
    }

    public static void removeCreditAsync(OfflinePlayer player, long amount, Consumer<Boolean> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null) {
            mysql.removeCreditAsync(player, amount, callback);
        } else {
            callback.accept(false);
        }
    }

    public static void removeCreditAsync(String playerName, long amount, Consumer<Boolean> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null) {
            mysql.removeCreditAsync(playerName, amount, callback);
        } else {
            callback.accept(false);
        }
    }

    public static boolean setCredit(Player player, long amount) {
        CreditMySQL mysql = getCreditMySQL();
        return mysql != null && mysql.setCredit(player, amount);
    }

    public static boolean setCredit(OfflinePlayer player, long amount) {
        CreditMySQL mysql = getCreditMySQL();
        return mysql != null && mysql.setCredit(player, amount);
    }

    public static boolean setCredit(String playerName, long amount) {
        CreditMySQL mysql = getCreditMySQL();
        return mysql != null && mysql.setCredit(playerName, amount);
    }

    public static void setCreditAsync(Player player, long amount, Consumer<Boolean> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null) {
            mysql.setCreditAsync(player, amount, callback);
        } else {
            callback.accept(false);
        }
    }

    public static void setCreditAsync(OfflinePlayer player, long amount, Consumer<Boolean> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null) {
            mysql.setCreditAsync(player, amount, callback);
        } else {
            callback.accept(false);
        }
    }

    public static void setCreditAsync(String playerName, long amount, Consumer<Boolean> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null) {
            mysql.setCreditAsync(playerName, amount, callback);
        } else {
            callback.accept(false);
        }
    }

    public static boolean isEnabled() {
        CreditMySQL mysql = getCreditMySQL();
        return mysql != null && mysql.isEnabled();
    }

    public static void safeWithdraw(Player player, long amount, java.util.function.Consumer<Boolean> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null) {
            mysql.safeWithdraw(player.getName(), amount, callback);
        } else {
            callback.accept(false);
        }
    }

    public static void safeWithdraw(OfflinePlayer player, long amount, java.util.function.Consumer<Boolean> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null) {
            mysql.safeWithdraw(player.getName(), amount, callback);
        } else {
            callback.accept(false);
        }
    }

    public static void safeWithdraw(String playerName, long amount, java.util.function.Consumer<Boolean> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null) {
            mysql.safeWithdraw(playerName, amount, callback);
        } else {
            callback.accept(false);
        }
    }

    public static boolean recordStorePurchase(String playerName, int productId, int quantity, double unitPrice) {
        CreditMySQL mysql = getCreditMySQL();
        return mysql != null && mysql.createStoreOrder(playerName, productId, quantity, unitPrice);
    }

    public static void recordStorePurchaseAsync(String playerName, int productId, int quantity, double unitPrice, java.util.function.Consumer<Boolean> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null) {
            mysql.createStoreOrderAsync(playerName, productId, quantity, unitPrice, callback);
        } else {
            callback.accept(false);
        }
    }

    public static void getRecentStorePurchasesAsync(java.util.List<Integer> productIds, int limit, int offset, java.util.function.Consumer<java.util.List<StorePurchaseEntry>> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null && mysql.isEnabled()) {
            mysql.getRecentStorePurchasesAsync(productIds, limit, offset, callback);
        } else {
            callback.accept(new java.util.ArrayList<>());
        }
    }

    public static List<StorePurchaseEntry> getRecentStorePurchases(List<Integer> productIds, int limit, int offset) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null && mysql.isEnabled()) {
            return mysql.getRecentStorePurchases(productIds, limit, offset);
        }
        return new ArrayList<>();
    }

    public static void getRecentStorePurchasesCountAsync(java.util.List<Integer> productIds, java.util.function.Consumer<Integer> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null && mysql.isEnabled()) {
            mysql.getRecentStorePurchasesCountAsync(productIds, callback);
        } else {
            callback.accept(0);
        }
    }

    public static int getRecentStorePurchasesCount(List<Integer> productIds) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null && mysql.isEnabled()) {
            return mysql.getRecentStorePurchasesCount(productIds);
        }
        return 0;
    }

    public static double getStoreSalesSum(java.util.List<Integer> productIds, long startTimestamp, long endTimestamp) {
        CreditMySQL mysql = getCreditMySQL();
        return mysql != null && mysql.isEnabled() ? mysql.getStoreSalesSum(productIds, startTimestamp, endTimestamp) : 0.0;
    }

    public static void getStoreSalesSumAsync(List<Integer> productIds, long startTimestamp, long endTimestamp, Consumer<Double> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null && mysql.isEnabled()) {
            mysql.getStoreSalesSumAsync(productIds, startTimestamp, endTimestamp, callback);
        } else {
            callback.accept(0.0);
        }
    }

    public static double getTotalStoreSalesSum(java.util.List<Integer> productIds) {
        CreditMySQL mysql = getCreditMySQL();
        return mysql != null && mysql.isEnabled() ? mysql.getTotalStoreSalesSum(productIds) : 0.0;
    }

    public static void getTotalStoreSalesSumAsync(List<Integer> productIds, Consumer<Double> callback) {
        CreditMySQL mysql = getCreditMySQL();
        if (mysql != null && mysql.isEnabled()) {
            mysql.getTotalStoreSalesSumAsync(productIds, callback);
        } else {
            callback.accept(0.0);
        }
    }

}
