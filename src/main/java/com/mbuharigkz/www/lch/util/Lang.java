package com.mbuharigkz.www.lch.util;

import com.mbuharigkz.www.lch.LCreditHook;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;

public class Lang {

    private static FileConfiguration lang;

    public static void init(LCreditHook plugin) {
        lang = ConfigUtil.getConfig("lang.yml");
    }

    public static String get(String path) {
        String message = lang.getString(path);
        if (message == null) {
            return "&cMissing translation: " + path;
        }
        return colorize(message);
    }

    public static String get(String path, String... replacements) {
        String message = get(path);
        for (int i = 0; i < replacements.length; i += 2) {
            if (i + 1 < replacements.length) {
                message = message.replace("%" + replacements[i] + "%", replacements[i + 1]);
            }
        }
        return message;
    }

    public static List<String> getList(String path) {
        return lang.getStringList(path).stream()
                .map(Lang::colorize)
                .collect(java.util.stream.Collectors.toList());
    }

    public static String getPrefix() {
        return colorize(lang.getString("prefix", "&8[&6lCredit&8] &r"));
    }

    private static String colorize(String text) {
        return text.replace("&", "§");
    }

}
