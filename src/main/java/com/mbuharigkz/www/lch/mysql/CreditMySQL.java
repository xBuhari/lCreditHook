package com.mbuharigkz.www.lch.mysql;

import com.mbuharigkz.www.lch.api.StorePurchaseEntry;
import com.mbuharigkz.www.lch.placeholder.CreditCache;
import com.mbuharigkz.www.lch.util.SchedulerUtil;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

public class CreditMySQL {

    private static final int LOG_TYPE_ADD = 11;
    private static final int LOG_TYPE_REMOVE = 12;
    private static final int LOG_TYPE_SET = 13;
    private static final int ORDER_STATUS_COMPLETED = 1;
    private static final int ORDER_TYPE_PRODUCT = 1;
    private static final String PAYMENT_API_CREDIT = "credit";
    private static final long ERROR_LOG_INTERVAL = 10000L;
    private static final long RECONNECTION_DELAY_MS = 5000L;
    private static final String DATE_FORMAT = "yyyy-MM-dd HH:mm:ss";

    private static CreditMySQL instance;
    private HikariDataSource dataSource;
    private Plugin plugin;
    private FileConfiguration config;
    private volatile boolean connectionLost;
    private volatile boolean reconnecting;
    private final AtomicLong lastErrorLogTime;
    private ExecutorService executorService;

    private String accountsTable;
    private String accountsIdColumn;
    private String accountsUserColumn;
    private String accountsRealnameColumn;
    private String accountsCreditColumn;
    private String historyTable;
    private String historyAccountIdColumn;
    private String historyOtherAccountIdColumn;
    private String historyTypeColumn;
    private String historyPriceColumn;
    private String historyCreationDateColumn;
    private String ordersTable;
    private String orderProductsTable;
    private String productsTable;
    private String ordersId;
    private String ordersAccountId;
    private String ordersCoupon;
    private String ordersTotal;
    private String ordersDiscount;
    private String ordersSubtotal;
    private String ordersTax;
    private String ordersGatewayFee;
    private String ordersPaymentId;
    private String ordersPaymentApi;
    private String ordersStatus;
    private String ordersType;
    private String ordersCredit;
    private String ordersEarnings;
    private String ordersCashback;
    private String ordersCreationDate;
    private String orderProductsOrderId;
    private String orderProductsProductId;
    private String orderProductsQuantity;
    private String orderProductsUnitPrice;
    private String productsId;
    private String productsName;
    private String timezone;

    private CreditMySQL() {
        this.connectionLost = false;
        this.reconnecting = false;
        this.lastErrorLogTime = new AtomicLong(0);
        this.executorService = Executors.newFixedThreadPool(5, r -> {
            Thread t = new Thread(r, "CreditMySQL-Worker");
            t.setDaemon(true);
            return t;
        });
    }

    public static void init(Plugin plugin) {
        if (instance == null) {
            instance = new CreditMySQL();
        }
        instance.plugin = plugin;
        instance.config = plugin.getConfig();
        instance.loadSchemaConfig();
        if (instance.executorService == null || instance.executorService.isShutdown()) {
            instance.executorService = Executors.newFixedThreadPool(5, r -> {
                Thread t = new Thread(r, "CreditMySQL-Worker");
                t.setDaemon(true);
                return t;
            });
        }

        String host = instance.config.getString("credits-mysql.host", "127.0.0.1");
        int port = instance.config.getInt("credits-mysql.port", 3306);
        String db = instance.config.getString("credits-mysql.database", "credits_db");
        String user = instance.config.getString("credits-mysql.user", "root");
        String password = instance.config.getString("credits-mysql.password", "");

        ConfigurationSection poolConfig = instance.config.getConfigurationSection("credits-mysql.pool");
        int maxPoolSize = poolConfig != null ? poolConfig.getInt("maximum-pool-size", 10) : 10;
        int minIdle = poolConfig != null ? poolConfig.getInt("minimum-idle", 5) : 5;
        long connectionTimeout = poolConfig != null ? poolConfig.getLong("connection-timeout", 30000) : 30000;
        long idleTimeout = poolConfig != null ? poolConfig.getLong("idle-timeout", 600000) : 600000;
        long maxLifetime = poolConfig != null ? poolConfig.getLong("max-lifetime", 1800000) : 1800000;
        long leakThreshold = poolConfig != null ? poolConfig.getLong("leak-detection-threshold", 60000) : 60000;
        String poolName = poolConfig != null ? poolConfig.getString("pool-name", "CreditPool") : "CreditPool";

        boolean useSSL = instance.config.getBoolean("credits-mysql.use-ssl", false);
        String encoding = instance.config.getString("credits-mysql.character-encoding", "utf8");

        HikariConfig hikariConfig = new HikariConfig();
        String jdbcUrl = String.format(
                "jdbc:mysql://%s:%d/%s?useSSL=%s&characterEncoding=%s&serverTimezone=%s",
                host, port, db, useSSL, encoding, instance.timezone
        );
        hikariConfig.setJdbcUrl(jdbcUrl);
        hikariConfig.setUsername(user);
        hikariConfig.setPassword(password);
        hikariConfig.setMaximumPoolSize(maxPoolSize);
        hikariConfig.setMinimumIdle(minIdle);
        hikariConfig.setConnectionTimeout(connectionTimeout);
        hikariConfig.setIdleTimeout(idleTimeout);
        hikariConfig.setMaxLifetime(maxLifetime);
        hikariConfig.setLeakDetectionThreshold(leakThreshold);
        hikariConfig.setPoolName(poolName);
        hikariConfig.setAutoCommit(true);
        hikariConfig.addDataSourceProperty("cachePrepStmts", "true");
        hikariConfig.addDataSourceProperty("prepStmtCacheSize", "250");
        hikariConfig.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        hikariConfig.addDataSourceProperty("useServerPrepStmts", "true");
        hikariConfig.addDataSourceProperty("useLocalSessionState", "true");
        hikariConfig.addDataSourceProperty("rewriteBatchedStatements", "true");
        hikariConfig.addDataSourceProperty("cacheResultSetMetadata", "true");
        hikariConfig.addDataSourceProperty("cacheServerConfiguration", "true");
        hikariConfig.addDataSourceProperty("elideSetAutoCommits", "true");
        hikariConfig.addDataSourceProperty("maintainTimeStats", "false");

        instance.plugin.getLogger().info("MySQL connection pool initialized");
        instance.dataSource = new HikariDataSource(hikariConfig);
        instance.connectionLost = false;
    }

    private void loadSchemaConfig() {
        accountsTable = config.getString("credits-mysql.table", "Accounts");
        accountsIdColumn = config.getString("credits-mysql.id-column", "id");
        accountsUserColumn = config.getString("credits-mysql.user-column", "username");
        accountsRealnameColumn = config.getString("credits-mysql.realname-column", "realname");
        accountsCreditColumn = config.getString("credits-mysql.credit-column", "credit");
        timezone = config.getString("credits-mysql.timezone", "Europe/Istanbul");

        historyTable = config.getString("logging.history-table", "CreditHistory");
        ConfigurationSection historyCols = config.getConfigurationSection("logging.columns");
        historyAccountIdColumn = historyCols != null ? historyCols.getString("account-id", "accountID") : "accountID";
        historyOtherAccountIdColumn = historyCols != null ? historyCols.getString("other-account-id", "otherAccountID") : "otherAccountID";
        historyTypeColumn = historyCols != null ? historyCols.getString("type", "type") : "type";
        historyPriceColumn = historyCols != null ? historyCols.getString("price", "price") : "price";
        historyCreationDateColumn = historyCols != null ? historyCols.getString("creation-date", "creationDate") : "creationDate";

        ConfigurationSection store = config.getConfigurationSection("store");
        ordersTable = store != null ? store.getString("orders-table", "Orders") : "Orders";
        orderProductsTable = store != null ? store.getString("order-products-table", "OrderProducts") : "OrderProducts";
        productsTable = store != null ? store.getString("products-table", "Products") : "Products";

        ConfigurationSection orders = store != null ? store.getConfigurationSection("orders") : null;
        ordersId = orders != null ? orders.getString("id", "id") : "id";
        ordersAccountId = orders != null ? orders.getString("account-id", "accountID") : "accountID";
        ordersCoupon = orders != null ? orders.getString("coupon", "coupon") : "coupon";
        ordersTotal = orders != null ? orders.getString("total", "total") : "total";
        ordersDiscount = orders != null ? orders.getString("discount", "discount") : "discount";
        ordersSubtotal = orders != null ? orders.getString("subtotal", "subtotal") : "subtotal";
        ordersTax = orders != null ? orders.getString("tax", "tax") : "tax";
        ordersGatewayFee = orders != null ? orders.getString("gateway-fee", "gatewayFee") : "gatewayFee";
        ordersPaymentId = orders != null ? orders.getString("payment-id", "paymentID") : "paymentID";
        ordersPaymentApi = orders != null ? orders.getString("payment-api", "paymentAPI") : "paymentAPI";
        ordersStatus = orders != null ? orders.getString("status", "status") : "status";
        ordersType = orders != null ? orders.getString("type", "type") : "type";
        ordersCredit = orders != null ? orders.getString("credit", "credit") : "credit";
        ordersEarnings = orders != null ? orders.getString("earnings", "earnings") : "earnings";
        ordersCashback = orders != null ? orders.getString("cashback", "cashback") : "cashback";
        ordersCreationDate = orders != null ? orders.getString("creation-date", "creationDate") : "creationDate";

        ConfigurationSection orderProducts = store != null ? store.getConfigurationSection("order-products") : null;
        orderProductsOrderId = orderProducts != null ? orderProducts.getString("order-id", "orderID") : "orderID";
        orderProductsProductId = orderProducts != null ? orderProducts.getString("product-id", "productID") : "productID";
        orderProductsQuantity = orderProducts != null ? orderProducts.getString("quantity", "quantity") : "quantity";
        orderProductsUnitPrice = orderProducts != null ? orderProducts.getString("unit-price", "unitPrice") : "unitPrice";

        ConfigurationSection products = store != null ? store.getConfigurationSection("products") : null;
        productsId = products != null ? products.getString("id", "id") : "id";
        productsName = products != null ? products.getString("name", "name") : "name";
    }

    public static CreditMySQL getInstance() {
        return instance;
    }

    private boolean shouldLog(String type) {
        ConfigurationSection logging = config.getConfigurationSection("logging");
        if (logging == null) return true;
        return logging.getBoolean("log-" + type, true);
    }

    private void invalidateCache(String playerName) {
        CreditCache.remove(playerName);
    }

    private void updateCache(String playerName, long balance) {
        FileConfiguration cfg = config;
        if (cfg.getBoolean("cache.enabled", true)) {
            int expirationMinutes = cfg.getInt("cache.expiration-minutes", 5);
            CreditCache.put(playerName, balance, expirationMinutes * 60 * 1000L);
        } else {
            CreditCache.remove(playerName);
        }
    }

    private boolean rejectIfPrimaryThread(String method) {
        if (SchedulerUtil.isTickThread()) {
            plugin.getLogger().warning(method + " called on server tick thread; refused to block. Use async API.");
            return true;
        }
        return false;
    }

    private void logCreditOperation(String playerName, long amount, int type) {
        if (!config.getBoolean("logging.enabled", true)) return;

        String logType;
        if (type == LOG_TYPE_ADD) {
            logType = "add";
        } else if (type == LOG_TYPE_REMOVE) {
            logType = "remove";
        } else {
            logType = "set";
        }

        if (!shouldLog(logType)) return;

        executorService.submit(() -> {
            String sql = "INSERT INTO " + historyTable + " (" + historyAccountIdColumn + ", " + historyOtherAccountIdColumn
                    + ", " + historyTypeColumn + ", " + historyPriceColumn + ", " + historyCreationDateColumn
                    + ") VALUES ((SELECT " + accountsIdColumn + " FROM " + accountsTable + " WHERE " + accountsUserColumn
                    + "=? LIMIT 1), NULL, ?, ?, ?)";
            try (Connection c = getConnection(); PreparedStatement s = c.prepareStatement(sql)) {
                s.setString(1, playerName);
                s.setInt(2, type);
                s.setBigDecimal(3, BigDecimal.valueOf(amount));
                s.setString(4, LocalDateTime.now(ZoneId.of(timezone)).format(DateTimeFormatter.ofPattern(DATE_FORMAT)));
                s.executeUpdate();
            } catch (SQLException e) {
                handleConnectionError("Credit log error for " + playerName, e);
            }
        });
    }

    public void logAdminAction(String adminName, String targetPlayerName, long amount, String action) {
        if (!config.getBoolean("logging.enabled", true)) return;
        if (!config.getBoolean("logging.log-admin-actions", true)) return;

        String timestamp = LocalDateTime.now(ZoneId.of(timezone)).format(DateTimeFormatter.ofPattern(DATE_FORMAT));
        String logMessage = String.format("[%s] Admin: %s | Action: %s | Target: %s | Amount: %d",
                timestamp, adminName, action.toUpperCase(), targetPlayerName, amount);

        plugin.getLogger().info(logMessage);

        SchedulerUtil.runAsync(plugin, () -> {
            File logFile = new File(plugin.getDataFolder(), "admin-logs.txt");
            try {
                if (!logFile.exists()) {
                    logFile.getParentFile().mkdirs();
                    logFile.createNewFile();
                }

                try (FileWriter fw = new FileWriter(logFile, true);
                     PrintWriter pw = new PrintWriter(fw)) {
                    pw.println(logMessage);
                }
            } catch (IOException e) {
                plugin.getLogger().severe("Failed to write admin log: " + e.getMessage());
            }
        });
    }

    private void handleConnectionError(String operation, SQLException e) {
        long currentTime = System.currentTimeMillis();
        long lastLogTime = lastErrorLogTime.get();

        if (currentTime - lastLogTime >= ERROR_LOG_INTERVAL) {
            if (lastErrorLogTime.compareAndSet(lastLogTime, currentTime)) {
                plugin.getLogger().severe("========================================");
                plugin.getLogger().severe("MySQL Connection Error!");
                plugin.getLogger().severe("Operation: " + operation);
                plugin.getLogger().severe("Error Message: " + e.getMessage());
                plugin.getLogger().severe("Error Code: " + e.getErrorCode());
                plugin.getLogger().severe("SQL State: " + e.getSQLState());
                plugin.getLogger().severe("Connection Lost: " + connectionLost);
                plugin.getLogger().severe("Attempting to reconnect in background...");
                plugin.getLogger().severe("========================================");
                connectionLost = true;
                attemptReconnection();
            }
        }
    }

    private void attemptReconnection() {
        if (reconnecting) return;

        reconnecting = true;
        CreditMySQL mysqlInstance = this;
        executorService.submit(() -> {
            try {
                if (mysqlInstance.dataSource != null && !mysqlInstance.dataSource.isClosed()) {
                    try (Connection testConnection = mysqlInstance.dataSource.getConnection()) {
                        if (testConnection.isValid(2)) {
                            mysqlInstance.connectionLost = false;
                            mysqlInstance.reconnecting = false;
                            mysqlInstance.plugin.getLogger().info("MySQL connection restored successfully!");
                            return;
                        }
                    }
                }

                shutdown();
                init(mysqlInstance.plugin);
                mysqlInstance.connectionLost = false;
                mysqlInstance.reconnecting = false;
                mysqlInstance.plugin.getLogger().info("MySQL reconnection attempt completed!");
            } catch (Exception e) {
                mysqlInstance.reconnecting = false;
                long currentTime = System.currentTimeMillis();
                long lastLogTime = mysqlInstance.lastErrorLogTime.get();
                if (currentTime - lastLogTime >= ERROR_LOG_INTERVAL) {
                    if (mysqlInstance.lastErrorLogTime.compareAndSet(lastLogTime, currentTime)) {
                        mysqlInstance.plugin.getLogger().severe("MySQL reconnection failed: " + e.getMessage());
                        e.printStackTrace();
                    }
                }

                try {
                    Thread.sleep(RECONNECTION_DELAY_MS);
                    mysqlInstance.attemptReconnection();
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            }
        });
    }

    public Connection getConnection() throws SQLException {
        if (dataSource == null) throw new IllegalStateException("CreditMySQL not initialized");

        try {
            Connection c = dataSource.getConnection();
            if (connectionLost) {
                connectionLost = false;
            }
            return c;
        } catch (SQLException e) {
            handleConnectionError("Failed to get connection", e);
            throw e;
        }
    }

    public long getCredit(OfflinePlayer player) {
        return getCredit(player.getName());
    }

    public long getCredit(Player player) {
        return getCredit(player.getName());
    }

    public long getCredit(String playerName) {
        return getCredit(playerName, 5, TimeUnit.SECONDS);
    }

    public long getCredit(String playerName, long timeout, TimeUnit unit) {
        if (rejectIfPrimaryThread("getCredit")) {
            return 0L;
        }
        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            return 0L;
        }

        try {
            Future<Long> future = executorService.submit(() -> doGetCredit(playerName));
            return future.get(timeout, unit);
        } catch (TimeoutException e) {
            return 0L;
        } catch (Exception e) {
            return 0L;
        }
    }

    private long doGetCredit(String playerName) {
        String sql = "SELECT " + accountsCreditColumn + " FROM " + accountsTable + " WHERE " + accountsUserColumn + "=? LIMIT 1";
        try (Connection c = getConnection(); PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, playerName);
            try (ResultSet r = s.executeQuery()) {
                long balance = r.next() ? r.getLong(1) : 0L;
                updateCache(playerName, balance);
                return balance;
            }
        } catch (SQLException e) {
            handleConnectionError("Credit getBalance error for " + playerName, e);
            return 0L;
        }
    }

    public void getCreditAsync(OfflinePlayer player, Consumer<Long> callback) {
        getCreditAsync(player.getName(), callback);
    }

    public void getCreditAsync(Player player, Consumer<Long> callback) {
        getCreditAsync(player.getName(), callback);
    }

    public void getCreditAsync(String playerName, Consumer<Long> callback) {
        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            completeCallback(() -> callback.accept(0L));
            return;
        }

        executorService.submit(() -> {
            long balance = doGetCredit(playerName);
            completeCallback(() -> callback.accept(balance));
        });
    }

    private boolean doRemoveCredit(String playerName, long amount) {
        try (Connection c = getConnection()) {
            c.setAutoCommit(false);
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);

            String qSql = "SELECT " + accountsCreditColumn + " FROM " + accountsTable + " WHERE " + accountsUserColumn + "=? LIMIT 1 FOR UPDATE";
            long currentBalance = 0L;
            try (PreparedStatement q = c.prepareStatement(qSql)) {
                q.setString(1, playerName);
                try (ResultSet r = q.executeQuery()) {
                    if (!r.next()) {
                        c.rollback();
                        return false;
                    }
                    currentBalance = r.getLong(1);
                    if (currentBalance < amount) {
                        c.rollback();
                        return false;
                    }
                }
            }

            String uSql = "UPDATE " + accountsTable + " SET " + accountsCreditColumn + "=" + accountsCreditColumn
                    + "-? WHERE " + accountsUserColumn + "=? AND " + accountsCreditColumn + ">=?";
            try (PreparedStatement u = c.prepareStatement(uSql)) {
                u.setLong(1, amount);
                u.setString(2, playerName);
                u.setLong(3, amount);
                if (u.executeUpdate() != 1) {
                    c.rollback();
                    return false;
                }
            }

            c.commit();
            updateCache(playerName, currentBalance - amount);
            logCreditOperation(playerName, amount, LOG_TYPE_REMOVE);
            return true;
        } catch (SQLException e) {
            handleConnectionError("Credit withdraw error for " + playerName, e);
            invalidateCache(playerName);
            return false;
        }
    }

    public boolean removeCredit(Player player, long amount) {
        return removeCredit(player.getName(), amount);
    }

    public boolean removeCredit(OfflinePlayer player, long amount) {
        return removeCredit(player.getName(), amount);
    }

    public boolean removeCredit(String playerName, long amount) {
        if (rejectIfPrimaryThread("removeCredit")) {
            return false;
        }
        if (amount <= 0) return false;
        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            return false;
        }

        try {
            Future<Boolean> future = executorService.submit(() -> doRemoveCredit(playerName, amount));
            return future.get(10, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            plugin.getLogger().warning("removeCredit timeout for player: " + playerName);
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    public void removeCreditAsync(OfflinePlayer player, long amount, Consumer<Boolean> callback) {
        removeCreditAsync(player.getName(), amount, callback);
    }

    public void removeCreditAsync(Player player, long amount, Consumer<Boolean> callback) {
        removeCreditAsync(player.getName(), amount, callback);
    }

    public void removeCreditAsync(String playerName, long amount, Consumer<Boolean> callback) {
        if (amount <= 0) {
            completeCallback(() -> callback.accept(false));
            return;
        }

        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            completeCallback(() -> callback.accept(false));
            return;
        }

        executorService.submit(() -> {
            boolean success = doRemoveCredit(playerName, amount);
            completeCallback(() -> callback.accept(success));
        });
    }

    private boolean doAddCredit(String playerName, long amount) {
        try (Connection c = getConnection()) {
            c.setAutoCommit(false);
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);

            String updateSql = "UPDATE " + accountsTable + " SET " + accountsCreditColumn + "=" + accountsCreditColumn
                    + "+? WHERE " + accountsUserColumn + "=?";

            try (PreparedStatement updateStmt = c.prepareStatement(updateSql)) {
                updateStmt.setLong(1, amount);
                updateStmt.setString(2, playerName);

                if (updateStmt.executeUpdate() == 0) {
                    String insertSql = "INSERT INTO " + accountsTable + "(" + accountsUserColumn + ", " + accountsCreditColumn + ") VALUES(?, ?)";
                    try (PreparedStatement insertStmt = c.prepareStatement(insertSql)) {
                        insertStmt.setString(1, playerName);
                        insertStmt.setLong(2, amount);
                        if (insertStmt.executeUpdate() != 1) {
                            c.rollback();
                            return false;
                        }
                    }
                    c.commit();
                    updateCache(playerName, amount);
                    logCreditOperation(playerName, amount, LOG_TYPE_ADD);
                    return true;
                }
            }

            String selectSql = "SELECT " + accountsCreditColumn + " FROM " + accountsTable + " WHERE " + accountsUserColumn + "=? LIMIT 1";
            long newBalance = 0L;
            try (PreparedStatement selectStmt = c.prepareStatement(selectSql)) {
                selectStmt.setString(1, playerName);
                try (ResultSet rs = selectStmt.executeQuery()) {
                    if (!rs.next()) {
                        c.rollback();
                        return false;
                    }
                    newBalance = rs.getLong(1);
                }
            }

            c.commit();
            updateCache(playerName, newBalance);
            logCreditOperation(playerName, amount, LOG_TYPE_ADD);
            return true;
        } catch (SQLException e) {
            handleConnectionError("Credit operation error for " + playerName, e);
            invalidateCache(playerName);
            return false;
        }
    }

    public boolean addCredit(Player player, long amount) {
        return addCredit(player.getName(), amount);
    }

    public boolean addCredit(OfflinePlayer player, long amount) {
        return addCredit(player.getName(), amount);
    }

    public boolean addCredit(String playerName, long amount) {
        if (rejectIfPrimaryThread("addCredit")) {
            return false;
        }
        if (amount <= 0) return false;
        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            return false;
        }

        try {
            Future<Boolean> future = executorService.submit(() -> doAddCredit(playerName, amount));
            return future.get(10, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            plugin.getLogger().warning("addCredit timeout for player: " + playerName);
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    public void addCreditAsync(OfflinePlayer player, long amount, Consumer<Boolean> callback) {
        addCreditAsync(player.getName(), amount, callback);
    }

    public void addCreditAsync(Player player, long amount, Consumer<Boolean> callback) {
        addCreditAsync(player.getName(), amount, callback);
    }

    public void addCreditAsync(String playerName, long amount, Consumer<Boolean> callback) {
        if (amount <= 0) {
            completeCallback(() -> callback.accept(false));
            return;
        }

        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            completeCallback(() -> callback.accept(false));
            return;
        }

        executorService.submit(() -> {
            boolean success = doAddCredit(playerName, amount);
            completeCallback(() -> callback.accept(success));
        });
    }

    private boolean doSetCredit(String playerName, long amount) {
        try (Connection c = getConnection()) {
            c.setAutoCommit(false);
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);

            String updateSql = "UPDATE " + accountsTable + " SET " + accountsCreditColumn + "=? WHERE " + accountsUserColumn + "=?";

            try (PreparedStatement updateStmt = c.prepareStatement(updateSql)) {
                updateStmt.setLong(1, amount);
                updateStmt.setString(2, playerName);

                if (updateStmt.executeUpdate() == 0) {
                    String insertSql = "INSERT INTO " + accountsTable + "(" + accountsUserColumn + ", " + accountsCreditColumn + ") VALUES(?, ?)";
                    try (PreparedStatement insertStmt = c.prepareStatement(insertSql)) {
                        insertStmt.setString(1, playerName);
                        insertStmt.setLong(2, amount);
                        if (insertStmt.executeUpdate() != 1) {
                            c.rollback();
                            return false;
                        }
                    }
                }
            }

            c.commit();
            updateCache(playerName, amount);
            logCreditOperation(playerName, amount, LOG_TYPE_SET);
            return true;
        } catch (SQLException e) {
            handleConnectionError("Credit operation error for " + playerName, e);
            invalidateCache(playerName);
            return false;
        }
    }

    public boolean setCredit(Player player, long amount) {
        return setCredit(player.getName(), amount);
    }

    public boolean setCredit(OfflinePlayer player, long amount) {
        return setCredit(player.getName(), amount);
    }

    public boolean setCredit(String playerName, long amount) {
        if (rejectIfPrimaryThread("setCredit")) {
            return false;
        }
        if (amount < 0) return false;
        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            return false;
        }

        try {
            Future<Boolean> future = executorService.submit(() -> doSetCredit(playerName, amount));
            return future.get(10, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            plugin.getLogger().warning("setCredit timeout for player: " + playerName);
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    public void setCreditAsync(OfflinePlayer player, long amount, Consumer<Boolean> callback) {
        setCreditAsync(player.getName(), amount, callback);
    }

    public void setCreditAsync(Player player, long amount, Consumer<Boolean> callback) {
        setCreditAsync(player.getName(), amount, callback);
    }

    public void setCreditAsync(String playerName, long amount, Consumer<Boolean> callback) {
        if (amount < 0) {
            completeCallback(() -> callback.accept(false));
            return;
        }

        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            completeCallback(() -> callback.accept(false));
            return;
        }

        executorService.submit(() -> {
            boolean success = doSetCredit(playerName, amount);
            completeCallback(() -> callback.accept(success));
        });
    }

    private void completeCallback(Runnable runnable) {
        SchedulerUtil.runSync(plugin, runnable);
    }

    public static void shutdown() {
        if (instance != null) {
            if (instance.executorService != null) {
                instance.executorService.shutdown();
                try {
                    if (!instance.executorService.awaitTermination(5, TimeUnit.SECONDS)) {
                        instance.executorService.shutdownNow();
                    }
                } catch (InterruptedException e) {
                    instance.executorService.shutdownNow();
                    Thread.currentThread().interrupt();
                }
                instance.executorService = null;
            }
            if (instance.dataSource != null && !instance.dataSource.isClosed()) {
                instance.dataSource.close();
                instance.dataSource = null;
            }
            instance.connectionLost = false;
            instance.reconnecting = false;
        }
    }

    public boolean isEnabled() {
        return dataSource != null && !dataSource.isClosed() && !connectionLost;
    }

    public boolean isConnectionLost() {
        return connectionLost;
    }

    public static boolean isConnectionLostStatic() {
        return instance != null && instance.connectionLost;
    }

    public boolean safeWithdraw(String playerName, long amount, Consumer<Boolean> callback) {
        if (amount <= 0) {
            completeCallback(() -> callback.accept(false));
            return false;
        }

        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            completeCallback(() -> callback.accept(false));
            return false;
        }

        executorService.submit(() -> {
            boolean success = doRemoveCredit(playerName, amount);
            completeCallback(() -> callback.accept(success));
        });

        return true;
    }

    public static class HistoryEntry {
        private final int type;
        private final long amount;
        private final String date;
        private final String otherPlayerName;

        public HistoryEntry(int type, long amount, String date, String otherPlayerName) {
            this.type = type;
            this.amount = amount;
            this.date = date;
            this.otherPlayerName = otherPlayerName;
        }

        public int getType() {
            return type;
        }

        public long getAmount() {
            return amount;
        }

        public String getDate() {
            return date;
        }

        public String getOtherPlayerName() {
            return otherPlayerName;
        }
    }

    public void getHistoryAsync(String playerName, int page, Consumer<List<HistoryEntry>> callback) {
        getHistoryAsync(playerName, page, 10, callback);
    }

    public void getHistoryAsync(String playerName, int page, int perPage, Consumer<List<HistoryEntry>> callback) {
        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            completeCallback(() -> callback.accept(new ArrayList<>()));
            return;
        }

        executorService.submit(() -> {
            List<HistoryEntry> history = new ArrayList<>();
            try (Connection c = getConnection()) {
                String accountIdSql = "SELECT " + accountsIdColumn + " FROM " + accountsTable + " WHERE " + accountsUserColumn + "=? LIMIT 1";
                int accountId;

                try (PreparedStatement accountStmt = c.prepareStatement(accountIdSql)) {
                    accountStmt.setString(1, playerName);
                    try (ResultSet accountRs = accountStmt.executeQuery()) {
                        if (!accountRs.next()) {
                            completeCallback(() -> callback.accept(history));
                            return;
                        }
                        accountId = accountRs.getInt(1);
                    }
                }

                int offset = (page - 1) * perPage;
                String historySql = "SELECT h." + historyTypeColumn + ", h." + historyPriceColumn + ", h." + historyCreationDateColumn
                        + ", h." + historyOtherAccountIdColumn + ", a." + accountsUserColumn + " "
                        + "FROM " + historyTable + " h "
                        + "LEFT JOIN " + accountsTable + " a ON h." + historyOtherAccountIdColumn + " = a." + accountsIdColumn + " "
                        + "WHERE h." + historyAccountIdColumn + "=? ORDER BY h." + historyCreationDateColumn + " DESC LIMIT ? OFFSET ?";

                try (PreparedStatement historyStmt = c.prepareStatement(historySql)) {
                    historyStmt.setInt(1, accountId);
                    historyStmt.setInt(2, perPage);
                    historyStmt.setInt(3, offset);

                    try (ResultSet historyRs = historyStmt.executeQuery()) {
                        while (historyRs.next()) {
                            int type = historyRs.getInt(1);
                            long amount = historyRs.getBigDecimal(2).longValue();
                            String date = historyRs.getString(3);
                            String otherPlayerName = historyRs.getString(5);
                            if (otherPlayerName == null) {
                                otherPlayerName = "";
                            }
                            history.add(new HistoryEntry(type, amount, date, otherPlayerName));
                        }
                    }
                }

                completeCallback(() -> callback.accept(history));
            } catch (SQLException e) {
                handleConnectionError("Credit history error for " + playerName, e);
                completeCallback(() -> callback.accept(new ArrayList<>()));
            }
        });
    }

    public void getHistoryCountAsync(String playerName, Consumer<Integer> callback) {
        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            completeCallback(() -> callback.accept(0));
            return;
        }

        executorService.submit(() -> {
            try (Connection c = getConnection()) {
                String accountIdSql = "SELECT " + accountsIdColumn + " FROM " + accountsTable + " WHERE " + accountsUserColumn + "=? LIMIT 1";
                int accountId;

                try (PreparedStatement accountStmt = c.prepareStatement(accountIdSql)) {
                    accountStmt.setString(1, playerName);
                    try (ResultSet accountRs = accountStmt.executeQuery()) {
                        if (!accountRs.next()) {
                            completeCallback(() -> callback.accept(0));
                            return;
                        }
                        accountId = accountRs.getInt(1);
                    }
                }

                String countSql = "SELECT COUNT(*) FROM " + historyTable + " WHERE " + historyAccountIdColumn + "=?";
                int count = 0;

                try (PreparedStatement countStmt = c.prepareStatement(countSql)) {
                    countStmt.setInt(1, accountId);
                    try (ResultSet countRs = countStmt.executeQuery()) {
                        if (countRs.next()) {
                            count = countRs.getInt(1);
                        }
                    }
                }

                final int finalCount = count;
                completeCallback(() -> callback.accept(finalCount));
            } catch (SQLException e) {
                handleConnectionError("Credit history count error for " + playerName, e);
                completeCallback(() -> callback.accept(0));
            }
        });
    }

    private Integer getAccountId(Connection connection, String playerName) throws SQLException {
        String sql = "SELECT " + accountsIdColumn + " FROM " + accountsTable + " WHERE " + accountsUserColumn + "=? LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, playerName);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }
                return resultSet.getInt(1);
            }
        }
    }

    public boolean createStoreOrder(String playerName, int productId, int quantity, double unitPrice) {
        if (rejectIfPrimaryThread("createStoreOrder")) {
            return false;
        }
        if (productId <= 0 || quantity <= 0 || unitPrice < 0) {
            return false;
        }
        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            return false;
        }

        try {
            Future<Boolean> future = executorService.submit(() -> executeCreateStoreOrder(playerName, productId, quantity, unitPrice));
            return future.get(10, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            plugin.getLogger().warning("createStoreOrder timeout for player: " + playerName);
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    public void createStoreOrderAsync(String playerName, int productId, int quantity, double unitPrice, Consumer<Boolean> callback) {
        if (productId <= 0 || quantity <= 0 || unitPrice < 0) {
            completeCallback(() -> callback.accept(false));
            return;
        }
        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            completeCallback(() -> callback.accept(false));
            return;
        }

        executorService.submit(() -> {
            boolean success = executeCreateStoreOrder(playerName, productId, quantity, unitPrice);
            completeCallback(() -> callback.accept(success));
        });
    }

    private boolean executeCreateStoreOrder(String playerName, int productId, int quantity, double unitPrice) {
        BigDecimal total = BigDecimal.valueOf(unitPrice).multiply(BigDecimal.valueOf(quantity));
        String creationDate = LocalDateTime.now(ZoneId.of(timezone)).format(DateTimeFormatter.ofPattern(DATE_FORMAT));

        try (Connection connection = getConnection()) {
            connection.setAutoCommit(false);
            connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);

            Integer accountId = getAccountId(connection, playerName);
            if (accountId == null) {
                connection.rollback();
                return false;
            }

            String orderSql = "INSERT INTO " + ordersTable + " (" + ordersAccountId + ", " + ordersCoupon + ", " + ordersTotal
                    + ", " + ordersDiscount + ", " + ordersSubtotal + ", " + ordersTax + ", " + ordersGatewayFee + ", "
                    + ordersPaymentId + ", " + ordersPaymentApi + ", " + ordersStatus + ", " + ordersType + ", "
                    + ordersCredit + ", " + ordersEarnings + ", " + ordersCashback + ", " + ordersCreationDate
                    + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            int orderId;
            try (PreparedStatement orderStatement = connection.prepareStatement(orderSql, PreparedStatement.RETURN_GENERATED_KEYS)) {
                orderStatement.setInt(1, accountId);
                orderStatement.setString(2, null);
                orderStatement.setBigDecimal(3, total);
                orderStatement.setBigDecimal(4, BigDecimal.ZERO);
                orderStatement.setBigDecimal(5, total);
                orderStatement.setBigDecimal(6, BigDecimal.ZERO);
                orderStatement.setBigDecimal(7, BigDecimal.ZERO);
                orderStatement.setString(8, "");
                orderStatement.setString(9, PAYMENT_API_CREDIT);
                orderStatement.setInt(10, ORDER_STATUS_COMPLETED);
                orderStatement.setInt(11, ORDER_TYPE_PRODUCT);
                orderStatement.setBigDecimal(12, total);
                orderStatement.setBigDecimal(13, BigDecimal.ZERO);
                orderStatement.setBigDecimal(14, BigDecimal.ZERO);
                orderStatement.setString(15, creationDate);

                if (orderStatement.executeUpdate() != 1) {
                    connection.rollback();
                    return false;
                }

                try (ResultSet generatedKeys = orderStatement.getGeneratedKeys()) {
                    if (!generatedKeys.next()) {
                        connection.rollback();
                        return false;
                    }
                    orderId = generatedKeys.getInt(1);
                }
            }

            String orderProductSql = "INSERT INTO " + orderProductsTable + " (" + orderProductsOrderId + ", "
                    + orderProductsProductId + ", " + orderProductsQuantity + ", " + orderProductsUnitPrice
                    + ") VALUES (?, ?, ?, ?)";
            try (PreparedStatement orderProductStatement = connection.prepareStatement(orderProductSql)) {
                orderProductStatement.setInt(1, orderId);
                orderProductStatement.setInt(2, productId);
                orderProductStatement.setInt(3, quantity);
                orderProductStatement.setBigDecimal(4, BigDecimal.valueOf(unitPrice));

                if (orderProductStatement.executeUpdate() != 1) {
                    connection.rollback();
                    return false;
                }
            }

            connection.commit();
            return true;
        } catch (SQLException e) {
            handleConnectionError("Store order creation error for " + playerName, e);
            return false;
        }
    }

    private String buildProductIdPlaceholders(List<Integer> productIds) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < productIds.size(); i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append('?');
        }
        return builder.toString();
    }

    private void bindProductIds(PreparedStatement statement, List<Integer> productIds, int startIndex) throws SQLException {
        for (int i = 0; i < productIds.size(); i++) {
            statement.setInt(startIndex + i, productIds.get(i));
        }
    }

    private long parseCreationDate(String creationDate) {
        try {
            return LocalDateTime.parse(creationDate, DateTimeFormatter.ofPattern(DATE_FORMAT))
                    .atZone(ZoneId.of(timezone))
                    .toInstant()
                    .toEpochMilli();
        } catch (Exception e) {
            return System.currentTimeMillis();
        }
    }

    private String formatTimestamp(long timestamp) {
        return LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(timestamp), ZoneId.of(timezone))
                .format(DateTimeFormatter.ofPattern(DATE_FORMAT));
    }

    public List<StorePurchaseEntry> getRecentStorePurchases(List<Integer> productIds, int limit, int offset) {
        if (rejectIfPrimaryThread("getRecentStorePurchases")) {
            return new ArrayList<>();
        }
        if (productIds == null || productIds.isEmpty() || limit <= 0) {
            return new ArrayList<>();
        }
        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            return new ArrayList<>();
        }

        try {
            Future<List<StorePurchaseEntry>> future = executorService.submit(() -> queryRecentStorePurchases(productIds, limit, offset));
            return future.get(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public void getRecentStorePurchasesAsync(List<Integer> productIds, int limit, int offset, Consumer<List<StorePurchaseEntry>> callback) {
        if (productIds == null || productIds.isEmpty() || limit <= 0) {
            completeCallback(() -> callback.accept(new ArrayList<>()));
            return;
        }
        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            completeCallback(() -> callback.accept(new ArrayList<>()));
            return;
        }

        executorService.submit(() -> {
            List<StorePurchaseEntry> purchases = queryRecentStorePurchases(productIds, limit, offset);
            completeCallback(() -> callback.accept(purchases));
        });
    }

    public int getRecentStorePurchasesCount(List<Integer> productIds) {
        if (rejectIfPrimaryThread("getRecentStorePurchasesCount")) {
            return 0;
        }
        if (productIds == null || productIds.isEmpty()) {
            return 0;
        }
        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            return 0;
        }

        try {
            Future<Integer> future = executorService.submit(() -> queryRecentStorePurchasesCount(productIds));
            return future.get(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            return 0;
        }
    }

    public void getRecentStorePurchasesCountAsync(List<Integer> productIds, Consumer<Integer> callback) {
        if (productIds == null || productIds.isEmpty()) {
            completeCallback(() -> callback.accept(0));
            return;
        }
        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            completeCallback(() -> callback.accept(0));
            return;
        }

        executorService.submit(() -> {
            int count = queryRecentStorePurchasesCount(productIds);
            completeCallback(() -> callback.accept(count));
        });
    }

    public double getStoreSalesSum(List<Integer> productIds, long startTimestamp, long endTimestamp) {
        if (rejectIfPrimaryThread("getStoreSalesSum")) {
            return 0.0;
        }
        if (productIds == null || productIds.isEmpty()) {
            return 0.0;
        }
        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            return 0.0;
        }

        try {
            Future<Double> future = executorService.submit(() -> queryStoreSalesSum(productIds, startTimestamp, endTimestamp));
            return future.get(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            return 0.0;
        }
    }

    public double getTotalStoreSalesSum(List<Integer> productIds) {
        if (rejectIfPrimaryThread("getTotalStoreSalesSum")) {
            return 0.0;
        }
        if (productIds == null || productIds.isEmpty()) {
            return 0.0;
        }
        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            return 0.0;
        }

        try {
            Future<Double> future = executorService.submit(() -> queryTotalStoreSalesSum(productIds));
            return future.get(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            return 0.0;
        }
    }

    public void getStoreSalesSumAsync(List<Integer> productIds, long startTimestamp, long endTimestamp, Consumer<Double> callback) {
        if (productIds == null || productIds.isEmpty()) {
            completeCallback(() -> callback.accept(0.0));
            return;
        }
        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            completeCallback(() -> callback.accept(0.0));
            return;
        }

        executorService.submit(() -> {
            double sum = queryStoreSalesSum(productIds, startTimestamp, endTimestamp);
            completeCallback(() -> callback.accept(sum));
        });
    }

    public void getTotalStoreSalesSumAsync(List<Integer> productIds, Consumer<Double> callback) {
        if (productIds == null || productIds.isEmpty()) {
            completeCallback(() -> callback.accept(0.0));
            return;
        }
        if (connectionLost || dataSource == null || dataSource.isClosed()) {
            completeCallback(() -> callback.accept(0.0));
            return;
        }

        executorService.submit(() -> {
            double sum = queryTotalStoreSalesSum(productIds);
            completeCallback(() -> callback.accept(sum));
        });
    }

    private List<StorePurchaseEntry> queryRecentStorePurchases(List<Integer> productIds, int limit, int offset) {
        List<StorePurchaseEntry> purchases = new ArrayList<>();
        String placeholders = buildProductIdPlaceholders(productIds);
        String sql = "SELECT O." + ordersId + ", COALESCE(NULLIF(A." + accountsRealnameColumn + ", ''), A." + accountsUserColumn
                + ") AS buyer, P." + productsName + ", OP." + orderProductsQuantity + ", OP." + orderProductsUnitPrice
                + ", O." + ordersCreationDate + " "
                + "FROM " + orderProductsTable + " OP "
                + "INNER JOIN " + ordersTable + " O ON OP." + orderProductsOrderId + " = O." + ordersId + " "
                + "INNER JOIN " + productsTable + " P ON OP." + orderProductsProductId + " = P." + productsId + " "
                + "INNER JOIN " + accountsTable + " A ON O." + ordersAccountId + " = A." + accountsIdColumn + " "
                + "WHERE O." + ordersStatus + " = ? AND OP." + orderProductsProductId + " IN (" + placeholders + ") "
                + "ORDER BY O." + ordersId + " DESC "
                + "LIMIT ? OFFSET ?";

        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            statement.setInt(index++, ORDER_STATUS_COMPLETED);
            bindProductIds(statement, productIds, index);
            index += productIds.size();
            statement.setInt(index++, limit);
            statement.setInt(index, offset);

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    int quantity = resultSet.getInt(4);
                    double unitPrice = resultSet.getBigDecimal(5).doubleValue();
                    purchases.add(new StorePurchaseEntry(
                            resultSet.getInt(1),
                            resultSet.getString(2),
                            resultSet.getString(3),
                            quantity,
                            unitPrice * quantity,
                            parseCreationDate(resultSet.getString(6))
                    ));
                }
            }
        } catch (SQLException e) {
            handleConnectionError("Recent store purchases query failed", e);
        }
        return purchases;
    }

    private int queryRecentStorePurchasesCount(List<Integer> productIds) {
        String placeholders = buildProductIdPlaceholders(productIds);
        String sql = "SELECT COUNT(*) "
                + "FROM " + orderProductsTable + " OP "
                + "INNER JOIN " + ordersTable + " O ON OP." + orderProductsOrderId + " = O." + ordersId + " "
                + "WHERE O." + ordersStatus + " = ? AND OP." + orderProductsProductId + " IN (" + placeholders + ")";

        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ORDER_STATUS_COMPLETED);
            bindProductIds(statement, productIds, 2);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getInt(1);
                }
            }
        } catch (SQLException e) {
            handleConnectionError("Recent store purchases count query failed", e);
        }
        return 0;
    }

    private double queryStoreSalesSum(List<Integer> productIds, long startTimestamp, long endTimestamp) {
        String placeholders = buildProductIdPlaceholders(productIds);
        String sql = "SELECT COALESCE(SUM(OP." + orderProductsUnitPrice + " * OP." + orderProductsQuantity + "), 0) "
                + "FROM " + orderProductsTable + " OP "
                + "INNER JOIN " + ordersTable + " O ON OP." + orderProductsOrderId + " = O." + ordersId + " "
                + "WHERE O." + ordersStatus + " = ? AND OP." + orderProductsProductId + " IN (" + placeholders + ") "
                + "AND O." + ordersCreationDate + " >= ? AND O." + ordersCreationDate + " <= ?";

        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            statement.setInt(index++, ORDER_STATUS_COMPLETED);
            bindProductIds(statement, productIds, index);
            index += productIds.size();
            statement.setString(index++, formatTimestamp(startTimestamp));
            statement.setString(index, formatTimestamp(endTimestamp));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getBigDecimal(1).doubleValue();
                }
            }
        } catch (SQLException e) {
            handleConnectionError("Store sales sum query failed", e);
        }
        return 0.0;
    }

    private double queryTotalStoreSalesSum(List<Integer> productIds) {
        String placeholders = buildProductIdPlaceholders(productIds);
        String sql = "SELECT COALESCE(SUM(OP." + orderProductsUnitPrice + " * OP." + orderProductsQuantity + "), 0) "
                + "FROM " + orderProductsTable + " OP "
                + "INNER JOIN " + ordersTable + " O ON OP." + orderProductsOrderId + " = O." + ordersId + " "
                + "WHERE O." + ordersStatus + " = ? AND OP." + orderProductsProductId + " IN (" + placeholders + ")";

        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ORDER_STATUS_COMPLETED);
            bindProductIds(statement, productIds, 2);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getBigDecimal(1).doubleValue();
                }
            }
        } catch (SQLException e) {
            handleConnectionError("Total store sales sum query failed", e);
        }
        return 0.0;
    }

}
