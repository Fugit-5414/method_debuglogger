package com.Ft.method_debuglogger.util;

import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * 自动报告调度器
 * 负责定时检查并触发自动报告生成
 */
@Mod.EventBusSubscriber(modid = "method_debuglogger")
public class AutoReportScheduler {

    private static final Logger LOGGER = LogManager.getLogger("AutoReportScheduler");
    private static int tickCounter = 0;
    private static final int TICKS_PER_SECOND = 20; // Minecraft 每秒20个tick

    // 调试计数器
    private static int debugCounter = 0;
    private static final int DEBUG_LOG_INTERVAL = 200; // 每10秒记录一次调试信息（200tick = 10秒）

    /**
     * 服务器tick事件监听器
     */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            tickCounter++;
            debugCounter++;

            // 每秒检查一次（每20tick）
            if (tickCounter >= TICKS_PER_SECOND) {
                tickCounter = 0;

                // 检查并生成自动报告
                checkAndGenerateReports();
            }

            // 定期记录调试信息
            if (debugCounter >= DEBUG_LOG_INTERVAL) {
                debugCounter = 0;
                logDebugInfo();
            }
        }
    }

    /**
     * 检查并生成自动报告
     */
    private static void checkAndGenerateReports() {
        try {
            // 检查自动报告是否启用
            if (!AutoReportConfig.isAutoReportEnabled()) {
                return;
            }

            // 检查是否有数据需要报告
            if (ReportGenerator.getPositionCount() == 0) {
                return;
            }

            // 记录调试信息（仅在调试模式下）
            if (isDebugMode()) {
                LOGGER.debug("检查自动报告条件 - 方块报告: {}, 区块报告: {}",
                        AutoReportConfig.isAutoBlockReport(),
                        AutoReportConfig.isAutoChunkReport());
            }

            // 生成方块报告（如果启用）
            if (AutoReportConfig.shouldGenerateBlockReport()) {
                generateBlockReport();
            }

            // 生成区块报告（如果启用且晚于方块报告）
            if (AutoReportConfig.shouldGenerateChunkReport()) {
                generateChunkReport();
            }

        } catch (Exception e) {
            LOGGER.error("自动报告生成过程中发生错误: {}", e.getMessage(), e);
        }
    }

    /**
     * 生成方块报告
     */
    private static void generateBlockReport() {
        try {
            LOGGER.info("🔄 生成自动方块报告...");

            // 使用公共方法生成报告
            ReportGenerator.generateAutoBlockReport();

            LOGGER.info("✅ 自动方块报告生成完成");

        } catch (Exception e) {
            LOGGER.error("❌ 生成方块报告失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 生成区块报告
     */
    private static void generateChunkReport() {
        try {
            LOGGER.info("🔄 生成自动区块报告...");

            // 使用公共方法生成报告
            ReportGenerator.generateAutoChunkReport();

            LOGGER.info("✅ 自动区块报告生成完成");

        } catch (Exception e) {
            LOGGER.error("❌ 生成区块报告失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 记录调试信息
     */
    private static void logDebugInfo() {
        if (!isDebugMode()) {
            return;
        }

        try {
            String debugInfo = String.format(
                    "自动报告调度器状态 - 总开关: %s, 方块报告: %s, 区块报告: %s, 间隔: %d秒, 监控位置: %d",
                    AutoReportConfig.isAutoReportEnabled(),
                    AutoReportConfig.isAutoBlockReport(),
                    AutoReportConfig.isAutoChunkReport(),
                    AutoReportConfig.getReportInterval(),
                    ReportGenerator.getPositionCount()
            );

            LOGGER.debug(debugInfo);

        } catch (Exception e) {
            LOGGER.warn("记录调试信息失败: {}", e.getMessage());
        }
    }

    /**
     * 检查是否启用调试模式
     */
    private static boolean isDebugMode() {
        // 可以根据系统属性或配置文件决定
        return System.getProperty("method_debuglogger.debug", "false").equals("true");
    }

    /**
     * 手动触发报告生成（用于测试）
     */
    public static void manuallyTriggerReports() {
        LOGGER.info("手动触发自动报告生成");
        checkAndGenerateReports();
    }

    /**
     * 获取调度器状态
     */
    public static String getSchedulerStatus() {
        return String.format(
                "自动报告调度器状态:\n" +
                        "  运行中: %s\n" +
                        "  上次检查: %d tick前\n" +
                        "  调试模式: %s\n" +
                        "  下次调试日志: %d tick后",
                true, // 总是运行中
                tickCounter,
                isDebugMode(),
                DEBUG_LOG_INTERVAL - debugCounter
        );
    }

    /**
     * 重置调度器状态
     */
    public static void resetScheduler() {
        tickCounter = 0;
        debugCounter = 0;
        LOGGER.info("自动报告调度器已重置");
    }
}