package com.mbuharigkz.www.lch.api;

public class StorePurchaseEntry {

    private final int orderId;
    private final String buyer;
    private final String productName;
    private final int quantity;
    private final double totalCredit;
    private final long timestamp;

    public StorePurchaseEntry(int orderId, String buyer, String productName, int quantity, double totalCredit, long timestamp) {
        this.orderId = orderId;
        this.buyer = buyer;
        this.productName = productName;
        this.quantity = quantity;
        this.totalCredit = totalCredit;
        this.timestamp = timestamp;
    }

    public int getOrderId() {
        return orderId;
    }

    public String getBuyer() {
        return buyer;
    }

    public String getProductName() {
        return productName;
    }

    public int getQuantity() {
        return quantity;
    }

    public double getTotalCredit() {
        return totalCredit;
    }

    public long getTimestamp() {
        return timestamp;
    }
}
