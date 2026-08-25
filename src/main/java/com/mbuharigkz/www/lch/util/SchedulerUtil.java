package com.mbuharigkz.www.lch.util;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public final class SchedulerUtil {

    private static final boolean FOLIA;

    static {
        boolean folia = false;
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            folia = true;
        } catch (ClassNotFoundException ignored) {
        }
        FOLIA = folia;
    }

    private SchedulerUtil() {
    }

    public static boolean isFolia() {
        return FOLIA;
    }

    public static boolean isTickThread() {
        if (Bukkit.isPrimaryThread()) {
            return true;
        }
        if (!FOLIA) {
            return false;
        }
        try {
            Class<?> clazz = Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            Object instance = clazz.getMethod("getInstance").invoke(null);
            Object result = clazz.getMethod("isTickThread").invoke(instance);
            return Boolean.TRUE.equals(result);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void runSync(Plugin plugin, Runnable task) {
        if (FOLIA) {
            try {
                Object scheduler = Bukkit.class.getMethod("getGlobalRegionScheduler").invoke(null);
                Method execute = scheduler.getClass().getMethod("execute", Plugin.class, Runnable.class);
                execute.invoke(scheduler, plugin, task);
                return;
            } catch (Throwable t) {
                plugin.getLogger().severe("Folia sync schedule failed: " + t.getMessage());
                return;
            }
        }
        Bukkit.getScheduler().runTask(plugin, task);
    }

    public static void runAsync(Plugin plugin, Runnable task) {
        if (FOLIA) {
            try {
                Object scheduler = Bukkit.class.getMethod("getAsyncScheduler").invoke(null);
                Method runNow = findConsumerMethod(scheduler.getClass(), "runNow");
                runNow.invoke(scheduler, plugin, (Consumer<Object>) scheduledTask -> task.run());
                return;
            } catch (Throwable t) {
                plugin.getLogger().severe("Folia async schedule failed: " + t.getMessage());
                return;
            }
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, task);
    }

    public static Object runAsyncTimer(Plugin plugin, Runnable task, long delayTicks, long periodTicks) {
        if (FOLIA) {
            try {
                Object scheduler = Bukkit.class.getMethod("getAsyncScheduler").invoke(null);
                Method runAtFixedRate = null;
                for (Method method : scheduler.getClass().getMethods()) {
                    if (method.getName().equals("runAtFixedRate") && method.getParameterCount() == 4) {
                        Class<?>[] types = method.getParameterTypes();
                        if (types[0] == Plugin.class && Consumer.class.isAssignableFrom(types[1])) {
                            runAtFixedRate = method;
                            break;
                        }
                    }
                }
                if (runAtFixedRate == null) {
                    throw new IllegalStateException("runAtFixedRate not found");
                }
                Class<?>[] types = runAtFixedRate.getParameterTypes();
                Consumer<Object> consumer = scheduledTask -> task.run();
                if (types[2] == Duration.class) {
                    return runAtFixedRate.invoke(scheduler, plugin, consumer,
                            Duration.ofMillis(Math.max(1L, delayTicks) * 50L),
                            Duration.ofMillis(Math.max(1L, periodTicks) * 50L));
                }
                return runAtFixedRate.invoke(scheduler, plugin, consumer,
                        Math.max(1L, delayTicks) * 50L,
                        Math.max(1L, periodTicks) * 50L,
                        TimeUnit.MILLISECONDS);
            } catch (Throwable t) {
                plugin.getLogger().severe("Folia async timer failed: " + t.getMessage());
                return null;
            }
        }
        return Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, task, delayTicks, periodTicks);
    }

    public static void cancel(Object task) {
        if (task == null) {
            return;
        }
        try {
            Method cancel = task.getClass().getMethod("cancel");
            cancel.invoke(task);
        } catch (Throwable ignored) {
            try {
                Method cancel = task.getClass().getMethod("cancel", boolean.class);
                cancel.invoke(task, false);
            } catch (Throwable ignored2) {
            }
        }
    }

    private static Method findConsumerMethod(Class<?> clazz, String name) throws NoSuchMethodException {
        for (Method method : clazz.getMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == 2) {
                Class<?>[] types = method.getParameterTypes();
                if (types[0] == Plugin.class && Consumer.class.isAssignableFrom(types[1])) {
                    return method;
                }
            }
        }
        throw new NoSuchMethodException(name);
    }
}
