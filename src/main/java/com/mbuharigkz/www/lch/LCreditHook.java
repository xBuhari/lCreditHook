package com.mbuharigkz.www.lch;

import com.mbuharigkz.www.lch.mysql.CreditMySQL;
import com.mbuharigkz.www.lch.placeholder.CreditPlaceholder;
import com.mbuharigkz.www.lch.plugin.BPlugin;

public class LCreditHook extends BPlugin {

    private static LCreditHook hook;
    private CreditMySQL creditMySQL;
    private CreditPlaceholder creditPlaceholder;

    @Override
    public void onEnable() {
        hook = this;
        load();
        getLogger().info("LCreditHook plugin enabled successfully!");
    }

    @Override
    public void onDisable() {
        unload();
        getLogger().info("LCreditHook plugin disabled!");
    }

    public CreditMySQL getCreditMySQL() {
        return creditMySQL;
    }

    public void setCreditMySQL(CreditMySQL creditMySQL) {
        this.creditMySQL = creditMySQL;
    }

    public CreditPlaceholder getCreditPlaceholder() {
        return creditPlaceholder;
    }

    public void setCreditPlaceholder(CreditPlaceholder creditPlaceholder) {
        this.creditPlaceholder = creditPlaceholder;
    }

    public static LCreditHook getHook() {
        return hook;
    }
}
