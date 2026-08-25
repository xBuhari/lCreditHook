package com.mbuharigkz.www.lch.command;

import com.mbuharigkz.www.lch.LCreditHook;
import com.mbuharigkz.www.lch.mysql.CreditMySQL;
import com.mbuharigkz.www.lch.util.Lang;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class CreditCommand implements CommandExecutor, TabCompleter {

    private final LCreditHook plugin;

    public CreditCommand(LCreditHook plugin) {
        this.plugin = plugin;
    }

    private CreditMySQL mysql() {
        return plugin.getCreditMySQL();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("credit.admin") && !sender.hasPermission("credit.view")) {
            sendMessage(sender, Lang.get("messages.no-permission"));
            return true;
        }

        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }

        String subCommand = args[0].toLowerCase();

        switch (subCommand) {
            case "add":
                if (!sender.hasPermission("credit.admin")) {
                    sendMessage(sender, Lang.get("messages.no-permission"));
                    return true;
                }
                return handleAdd(sender, args);
            case "remove":
            case "take":
                if (!sender.hasPermission("credit.admin")) {
                    sendMessage(sender, Lang.get("messages.no-permission"));
                    return true;
                }
                return handleRemove(sender, args);
            case "set":
                if (!sender.hasPermission("credit.admin")) {
                    sendMessage(sender, Lang.get("messages.no-permission"));
                    return true;
                }
                return handleSet(sender, args);
            case "view":
            case "check":
            case "bal":
                if (!sender.hasPermission("credit.admin") && !sender.hasPermission("credit.view")) {
                    sendMessage(sender, Lang.get("messages.no-permission"));
                    return true;
                }
                return handleView(sender, args);
            case "history":
                if (!sender.hasPermission("credit.admin")) {
                    sendMessage(sender, Lang.get("messages.no-permission"));
                    return true;
                }
                return handleHistory(sender, args);
            case "reload":
                if (!sender.hasPermission("credit.admin")) {
                    sendMessage(sender, Lang.get("messages.no-permission"));
                    return true;
                }
                return handleReload(sender);
            case "help":
                if (!sender.hasPermission("credit.admin") && !sender.hasPermission("credit.view")) {
                    sendMessage(sender, Lang.get("messages.no-permission"));
                    return true;
                }
                sendHelp(sender);
                return true;
            default:
                sendUsage(sender);
                return true;
        }
    }

    private boolean handleReload(CommandSender sender) {
        boolean success = plugin.reloadPlugin();
        if (success) {
            sendMessage(sender, Lang.get("messages.reload-success"));
        } else {
            sendMessage(sender, Lang.get("messages.reload-failed"));
        }
        return true;
    }

    private boolean handleAdd(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sendMessage(sender, Lang.get("messages.usage.add"));
            return true;
        }

        if (!checkConnection(sender)) {
            return true;
        }

        String playerName = args[1];
        long amount = parseAmount(sender, args[2]);
        if (amount <= 0) return true;

        mysql().addCreditAsync(playerName, amount, (success) -> {
            if (success) {
                mysql().logAdminAction(sender.getName(), playerName, amount, "add");
                sendMessage(sender, Lang.get("messages.credit-added", "player", playerName, "amount", String.valueOf(amount)));

                Player target = Bukkit.getPlayer(playerName);
                if (target != null) {
                    mysql().getCreditAsync(target, (newBalance) -> {
                        sendMessage(target, Lang.get("messages.player-notification-add",
                            "amount", String.valueOf(amount), "credit", String.valueOf(newBalance)));
                    });
                }
            } else {
                handleDatabaseError(sender, "messages.error-add");
            }
        });

        return true;
    }

    private boolean handleRemove(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sendMessage(sender, Lang.get("messages.usage.remove"));
            return true;
        }

        if (!checkConnection(sender)) {
            return true;
        }

        String playerName = args[1];
        long amount = parseAmount(sender, args[2]);
        if (amount <= 0) return true;

        mysql().getCreditAsync(playerName, (currentBalance) -> {
            if (currentBalance < amount) {
                sendMessage(sender, Lang.get("messages.insufficient-balance",
                    "player", playerName, "credit", String.valueOf(currentBalance)));
                return;
            }

            mysql().removeCreditAsync(playerName, amount, (success) -> {
                if (success) {
                    mysql().logAdminAction(sender.getName(), playerName, amount, "remove");
                    sendMessage(sender, Lang.get("messages.credit-removed",
                        "player", playerName, "amount", String.valueOf(amount)));

                    Player target = Bukkit.getPlayer(playerName);
                    if (target != null) {
                        mysql().getCreditAsync(target, (newBalance) -> {
                            sendMessage(target, Lang.get("messages.player-notification-remove",
                                "amount", String.valueOf(amount), "credit", String.valueOf(newBalance)));
                        });
                    }
                } else {
                    handleDatabaseError(sender);
                }
            });
        });

        return true;
    }

    private boolean handleSet(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sendMessage(sender, Lang.get("messages.usage.set"));
            return true;
        }

        if (!checkConnection(sender)) {
            return true;
        }

        String playerName = args[1];
        long amount = parseAmount(sender, args[2]);
        if (amount < 0) {
            sendMessage(sender, Lang.get("messages.amount-must-non-negative"));
            return true;
        }

        mysql().setCreditAsync(playerName, amount, (success) -> {
            if (success) {
                mysql().logAdminAction(sender.getName(), playerName, amount, "set");
                sendMessage(sender, Lang.get("messages.credit-set",
                    "player", playerName, "amount", String.valueOf(amount)));

                Player target = Bukkit.getPlayer(playerName);
                if (target != null) {
                    sendMessage(target, Lang.get("messages.player-notification-set", "amount", String.valueOf(amount)));
                }
            } else {
                handleDatabaseError(sender, "messages.error-set");
            }
        });

        return true;
    }

    private boolean handleView(CommandSender sender, String[] args) {
        if (!checkConnection(sender)) {
            return true;
        }

        String playerName;

        if (args.length >= 2) {
            playerName = args[1];
            if (!sender.hasPermission("credit.admin")) {
                sendMessage(sender, Lang.get("messages.no-permission"));
                return true;
            }
        } else if (sender instanceof Player) {
            playerName = sender.getName();
        } else {
            sendMessage(sender, Lang.get("messages.usage.view"));
            return true;
        }

        mysql().getCreditAsync(playerName, (balance) -> {
            if (sender.getName().equals(playerName)) {
                sendMessage(sender, Lang.get("messages.credit-view-own", "credit", String.valueOf(balance)));
            } else {
                sendMessage(sender, Lang.get("messages.credit-view-other",
                    "player", playerName, "credit", String.valueOf(balance)));
            }
        });

        return true;
    }

    private boolean handleHistory(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sendMessage(sender, Lang.get("messages.usage.history"));
            return true;
        }

        if (!checkConnection(sender)) {
            return true;
        }

        String playerName = args[1];
        final int[] pageArray = {1};

        if (args.length >= 3) {
            try {
                int parsedPage = Integer.parseInt(args[2]);
                if (parsedPage < 1) {
                    parsedPage = 1;
                }
                pageArray[0] = parsedPage;
            } catch (NumberFormatException e) {
                sendMessage(sender, Lang.get("messages.invalid-page"));
                return true;
            }
        }

        final int finalPage = pageArray[0];

        mysql().getHistoryCountAsync(playerName, (totalCount) -> {
            int perPage = 10;
            int totalPages = (int) Math.ceil((double) totalCount / perPage);

            if (finalPage > totalPages && totalPages > 0) {
                sendMessage(sender, Lang.get("messages.history-invalid-page", "pages", String.valueOf(totalPages)));
                return;
            }

            mysql().getHistoryAsync(playerName, finalPage, perPage, (history) -> {
                if (history.isEmpty() && finalPage == 1) {
                    sendMessage(sender, Lang.get("messages.history-empty", "player", playerName));
                    return;
                }

                if (history.isEmpty()) {
                    sendMessage(sender, Lang.get("messages.history-invalid-page", "pages", String.valueOf(totalPages)));
                    return;
                }

                sendMessage(sender, Lang.get("messages.history-header",
                    "player", playerName, "page", String.valueOf(finalPage), "totalPages", String.valueOf(totalPages)));

                for (CreditMySQL.HistoryEntry entry : history) {
                    String typeText;
                    String typeColor;
                    String otherPlayer = entry.getOtherPlayerName();

                    if (entry.getType() == 11) {
                        typeText = Lang.get("messages.history-type-add");
                        typeColor = "&a+";
                        if (otherPlayer.isEmpty()) {
                            otherPlayer = Lang.get("messages.history-other-system");
                        }
                    } else if (entry.getType() == 12) {
                        typeText = Lang.get("messages.history-type-remove");
                        typeColor = "&c-";
                        if (otherPlayer.isEmpty()) {
                            otherPlayer = Lang.get("messages.history-other-system");
                        }
                    } else {
                        typeText = Lang.get("messages.history-type-set");
                        typeColor = "&e=";
                        otherPlayer = "";
                    }

                    String messageTemplate;
                    if (otherPlayer.isEmpty()) {
                        messageTemplate = com.mbuharigkz.www.lch.util.ConfigUtil.getConfig("lang.yml")
                                .getString("messages.history-entry", "&8- &7%type%: %color%%amount% &7| &8%date%");
                    } else {
                        messageTemplate = com.mbuharigkz.www.lch.util.ConfigUtil.getConfig("lang.yml")
                                .getString("messages.history-entry-with-player", "&8- &7%type%: %color%%amount% &7(&7%otherPlayer%&7) | &8%date%");
                    }

                    String finalMessage = messageTemplate
                            .replace("%type%", typeText)
                            .replace("%color%", typeColor)
                            .replace("%amount%", String.valueOf(entry.getAmount()))
                            .replace("%date%", entry.getDate())
                            .replace("%otherPlayer%", otherPlayer)
                            .replace("&", "§");

                    sendMessage(sender, finalMessage);
                }

                if (finalPage < totalPages) {
                    sendMessage(sender, Lang.get("messages.history-next-page",
                        "nextPage", String.valueOf(finalPage + 1), "command", "/lcredit history " + playerName + " " + (finalPage + 1)));
                }
            });
        });

        return true;
    }

    private long parseAmount(CommandSender sender, String arg) {
        try {
            return Long.parseLong(arg);
        } catch (NumberFormatException e) {
            sendMessage(sender, Lang.get("messages.invalid-amount"));
            return -1;
        }
    }

    private void sendUsage(CommandSender sender) {
        sendMessage(sender, Lang.get("messages.usage.main"));
    }

    private void sendHelp(CommandSender sender) {
        sendMessage(sender, Lang.get("messages.help.header"));
        sendMessage(sender, Lang.get("messages.help.description"));
        sendUsage(sender);
    }

    private boolean checkConnection(CommandSender sender) {
        CreditMySQL creditMySQL = mysql();
        if (creditMySQL == null || creditMySQL.isConnectionLost()) {
            sendMessage(sender, Lang.get("messages.database-error"));
            return false;
        }
        return true;
    }

    private void handleDatabaseError(CommandSender sender, String errorMessage) {
        CreditMySQL creditMySQL = mysql();
        if (creditMySQL == null || creditMySQL.isConnectionLost()) {
            sendMessage(sender, Lang.get("messages.database-error"));
        } else {
            sendMessage(sender, Lang.get(errorMessage));
        }
    }

    private void handleDatabaseError(CommandSender sender) {
        sendMessage(sender, Lang.get("messages.database-error"));
    }

    private void sendMessage(CommandSender sender, String message) {
        if (message.contains("\n")) {
            String[] lines = message.split("\n");
            for (String line : lines) {
                sender.sendMessage(line);
            }
        } else {
            sender.sendMessage(message);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("credit.admin")) {
            return new ArrayList<>();
        }

        if (args.length == 1) {
            return Arrays.asList("add", "remove", "set", "view", "history", "reload", "help").stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }

        if (args.length == 2) {
            if (args[0].equalsIgnoreCase("reload") || args[0].equalsIgnoreCase("help")) {
                return new ArrayList<>();
            }

            if (args[0].equalsIgnoreCase("view") && sender instanceof Player) {
                return Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(name -> name.toLowerCase().startsWith(args[1].toLowerCase()))
                        .collect(Collectors.toList());
            }

            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }

        return new ArrayList<>();
    }

}
