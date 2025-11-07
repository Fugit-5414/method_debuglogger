package com.Ft.method_debuglogger.util;

import javax.annotation.concurrent.ThreadSafe;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 自动报告配置管理器
 */
@ThreadSafe
public class AutoReportConfig {

    // 采样总开关 - 新增：控制是否进行数据采样
    private static final AtomicBoolean SAMPLING_ENABLED = new AtomicBoolean(false);

    // 自动报告开关
    private static final AtomicBoolean AUTO_REPORT_ENABLED = new AtomicBoolean(false);
    private static final AtomicBoolean AUTO_BLOCK_REPORT = new AtomicBoolean(false);
    private static final AtomicBoolean AUTO_CHUNK_REPORT = new AtomicBoolean(false);

    //  修复：添加缺失的游戏内通知开关
    private static final AtomicBoolean ENABLE_CHAT_NOTIFICATIONS = new AtomicBoolean(true);

    // 报告间隔（秒）
    private static final AtomicInteger REPORT_INTERVAL = new AtomicInteger(30);

    // 上次报告时间
    private static volatile long lastBlockReportTime = 0;
    private static volatile long lastChunkReportTime = 0;

    public static void enableSampling() {
        SAMPLING_ENABLED.set(true);
    }

    /**
     * 禁用数据采样，并触发数据清理
     */
    public static void disableSampling() {
        if (SAMPLING_ENABLED.get()) {
            // 只有在从开启状态转为关闭状态时才执行dump和清理
            SAMPLING_ENABLED.set(false);
            // 通知ReportGenerator执行dump和清理
            ReportGenerator.onSamplingDisabled();
        }
    }


    /**
     * 切换采样状态
     * @return 新的采样状态
     */
    public static boolean toggleSampling() {
        boolean newState = !SAMPLING_ENABLED.get();
        if (newState) {
            enableSampling();
        } else {
            disableSampling();
        }
        return newState;
    }

    /**
     * 检查采样是否启用
     * @return 采样是否启用
     */
    public static boolean isSamplingEnabled() {
        return SAMPLING_ENABLED.get();
    }

    /**
     * 检查是否应该进行数据采样
     * 所有采样操作都应该先检查这个方法
     * @return 是否应该采样
     */
    public static boolean shouldSampleData() {
        return SAMPLING_ENABLED.get();
    }

    /**
     * 检查是否应该生成方块报告
     * @return 如果应该生成方块报告返回true，否则返回false
     */
    public static boolean shouldGenerateBlockReport() {
        if (!SAMPLING_ENABLED.get() || !AUTO_REPORT_ENABLED.get() || !AUTO_BLOCK_REPORT.get()) {
            return false;
        }

        long currentTime = System.currentTimeMillis();
        if (currentTime - lastBlockReportTime >= REPORT_INTERVAL.get() * 1000L) {
            lastBlockReportTime = currentTime;
            return true;
        }
        return false;
    }

    /**
     * 检查是否应该生成区块报告（晚于方块报告）
     * @return 如果应该生成区块报告返回true，否则返回false
     */
    public static boolean shouldGenerateChunkReport() {
        if (!SAMPLING_ENABLED.get() || !AUTO_REPORT_ENABLED.get() || !AUTO_CHUNK_REPORT.get()) {
            return false;
        }

        // 确保区块报告晚于方块报告（延迟5秒）
        long currentTime = System.currentTimeMillis();
        long minChunkReportTime = lastBlockReportTime + 5000; // 延迟5秒

        if (currentTime >= minChunkReportTime &&
                currentTime - lastChunkReportTime >= REPORT_INTERVAL.get() * 1000L) {
            lastChunkReportTime = currentTime;
            return true;
        }
        return false;
    }


    /**
     * 设置自动报告总开关
     * @param enabled 是否启用自动报告
     */
    public static void setAutoReportEnabled(boolean enabled) {
        AUTO_REPORT_ENABLED.set(enabled);
    }

    /**
     * 设置方块报告开关
     * @param enabled 是否启用方块报告
     */
    public static void setAutoBlockReport(boolean enabled) {
        AUTO_BLOCK_REPORT.set(enabled);
        if (enabled) {
            lastBlockReportTime = System.currentTimeMillis();
        }
    }

    /**
     * 设置区块报告开关
     * @param enabled 是否启用区块报告
     */
    public static void setAutoChunkReport(boolean enabled) {
        AUTO_CHUNK_REPORT.set(enabled);
        if (enabled) {
            lastChunkReportTime = System.currentTimeMillis();
        }
    }

    /**
     * 设置游戏内通知开关
     * @param enabled 是否启用游戏内通知
     */
    public static void setChatNotificationsEnabled(boolean enabled) {
        ENABLE_CHAT_NOTIFICATIONS.set(enabled);
    }

    /**
     * 设置报告间隔（秒）
     * @param seconds 报告间隔秒数（10-3600）
     */
    public static void setReportInterval(int seconds) {
        REPORT_INTERVAL.set(Math.max(10, Math.min(3600, seconds))); // 限制在10-3600秒之间
    }

    // ===== 配置获取方法 =====

    /**
     * 获取自动报告总开关状态
     * @return 自动报告是否启用
     */
    public static boolean isAutoReportEnabled() {
        return AUTO_REPORT_ENABLED.get();
    }

    /**
     * 获取方块报告开关状态
     * @return 方块报告是否启用
     */
    public static boolean isAutoBlockReport() {
        return AUTO_BLOCK_REPORT.get();
    }

    /**
     * 获取区块报告开关状态
     * @return 区块报告是否启用
     */
    public static boolean isAutoChunkReport() {
        return AUTO_CHUNK_REPORT.get();
    }

    /**
     * 获取游戏内通知开关状态
     * @return 游戏内通知是否启用
     */
    public static boolean isChatNotificationsEnabled() {
        return ENABLE_CHAT_NOTIFICATIONS.get();
    }

    /**
     * 获取报告间隔（秒）
     * @return 报告间隔秒数
     */
    public static int getReportInterval() {
        return REPORT_INTERVAL.get();
    }

    /**
     * 检查是否应该发送游戏内通知
     * @return 是否应该发送游戏内通知
     */
    public static boolean shouldSendChatNotifications() {
        return ENABLE_CHAT_NOTIFICATIONS.get();
    }

    /**
     * 获取配置状态摘要
     * @return 配置状态字符串
     */
    public static String getConfigSummary() {
        return String.format(
                "采样总开关: %s | 自动报告: %s | 方块报告: %s | 区块报告: %s | 游戏内通知: %s | 间隔: %d秒",
                SAMPLING_ENABLED.get() ? "开启" : "关闭",
                AUTO_REPORT_ENABLED.get() ? "开启" : "关闭",
                AUTO_BLOCK_REPORT.get() ? "开启" : "关闭",
                AUTO_CHUNK_REPORT.get() ? "开启" : "关闭",
                ENABLE_CHAT_NOTIFICATIONS.get() ? "开启" : "关闭",
                REPORT_INTERVAL.get()
        );
    }

    /**
     * 重置所有报告时间
     */
    public static void resetReportTimers() {
        lastBlockReportTime = System.currentTimeMillis();
        lastChunkReportTime = System.currentTimeMillis();
    }

    /**
     * 获取配置详情（用于调试）
     * @return 详细的配置信息字符串
     */
    public static String getConfigDetails() {
        return String.format(
                "自动报告配置详情:\n" +
                        "  采样总开关: %s\n" +
                        "  总开关: %s\n" +
                        "  方块报告: %s (上次报告: %d秒前)\n" +
                        "  区块报告: %s (上次报告: %d秒前)\n" +
                        "  游戏内通知: %s\n" +
                        "  报告间隔: %d秒",
                SAMPLING_ENABLED.get() ? "开启" : "关闭",
                AUTO_REPORT_ENABLED.get() ? "开启" : "关闭",
                AUTO_BLOCK_REPORT.get() ? "开启" : "关闭",
                (System.currentTimeMillis() - lastBlockReportTime) / 1000,
                AUTO_CHUNK_REPORT.get() ? "开启" : "关闭",
                (System.currentTimeMillis() - lastChunkReportTime) / 1000,
                ENABLE_CHAT_NOTIFICATIONS.get() ? "开启" : "关闭",
                REPORT_INTERVAL.get()
        );
    }
}