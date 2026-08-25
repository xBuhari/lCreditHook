package com.mbuharigkz.www.lch.placeholder;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class CreditCache {

    private static final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public static class CacheEntry {
        private final long value;
        private final long timestamp;
        private final long expirationTime;

        public CacheEntry(long value, long expirationTime) {
            this.value = value;
            this.timestamp = System.currentTimeMillis();
            this.expirationTime = expirationTime;
        }

        public long getValue() {
            return value;
        }

        public boolean isExpired() {
            return System.currentTimeMillis() - timestamp >= expirationTime;
        }

        public long getRemainingTime() {
            return expirationTime - (System.currentTimeMillis() - timestamp);
        }
    }

    public static void put(String key, long value, long expirationTime) {
        cache.put(key, new CacheEntry(value, expirationTime));
    }

    public static CacheEntry get(String key) {
        CacheEntry entry = cache.get(key);
        if (entry != null && entry.isExpired()) {
            cache.remove(key);
            return null;
        }
        return entry;
    }

    public static CacheEntry peek(String key) {
        return cache.get(key);
    }

    public static void remove(String key) {
        cache.remove(key);
    }

    public static void clear() {
        cache.clear();
    }

    public static void cleanup() {
        cache.entrySet().removeIf(entry -> entry.getValue().isExpired());
    }

    public static int size() {
        return cache.size();
    }

}
