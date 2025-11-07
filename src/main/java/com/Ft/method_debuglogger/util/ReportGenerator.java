package com.Ft.method_debuglogger.util;

import com.Ft.method_debuglogger.data.BlockTypeInfo;
import com.Ft.method_debuglogger.data.ChunkLoadState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

public class ReportGenerator {

    private static final Logger LOGGER = LogManager.getLogger("ReportGenerator");
    private static final SimpleDateFormat TIME_FORMAT = new SimpleDateFormat("HH:mm:ss");
    private static final SimpleDateFormat FILE_TIME_FORMAT = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss");
    private static final boolean DEBUG_LOGGING = false; // 本地调试标志

    // 数据存储
    private static final ConcurrentHashMap<BlockPos, PositionStats> POSITION_STATS = new ConcurrentHashMap<>();
    private static final AtomicLong TOTAL_CALLS = new AtomicLong(0);
    private static final long START_TIME = System.currentTimeMillis();

    // 配置常量
    private static final boolean ENABLE_AUTO_CHAT_OUTPUT = true;
    private static final String DUMP_DIRECTORY = "./getpos_dumps/";
    private static class PositionStats {
        private long callCount = 0;
        private long lastCallTime = 0;
        private BlockTypeInfo blockTypeInfo;
        private ChunkLoadState chunkState;
        private long lastTypeUpdateTime = 0;

        /**
         * 记录调用（实例方法）
         */
        void recordCall() {
            callCount++;
            lastCallTime = System.currentTimeMillis();
        }

        void updateTypeAndState(BlockPos pos, BlockTypeInfo typeInfo, ChunkLoadState state) {
            this.blockTypeInfo = typeInfo;
            this.chunkState = state;
            this.lastTypeUpdateTime = System.currentTimeMillis();
        }

        // Getters
        public long getCallCount() { return callCount; }
        public long getLastCallTime() { return lastCallTime; }
        public BlockTypeInfo getBlockTypeInfo() { return blockTypeInfo; }
        public ChunkLoadState getChunkState() { return chunkState; }
        public long getLastTypeUpdateTime() { return lastTypeUpdateTime; }

        /**
         * 只更新区块状态（新增方法）
         */
        void updateChunkStateOnly(ChunkLoadState newState) {
            this.chunkState = newState;
            this.lastTypeUpdateTime = System.currentTimeMillis();

            if (DEBUG_LOGGING) {
                System.out.printf("[PositionStats] 更新区块状态为: %s%n", newState);
            }
        }

        /**
         * 获取区块位置
         */
        public ChunkPos getChunkPos(BlockPos blockPos) {
            return new ChunkPos(blockPos);
        }

        /**
         * 是否需要更新类型信息（30秒冷却）
         */
        public boolean needsTypeUpdate() {
            return System.currentTimeMillis() - lastTypeUpdateTime > 30000;
        }
    }

    /**
     * 区块统计内部类
     */
    private static class ChunkStats {
        long totalCalls = 0;
        Map<ChunkLoadState, Long> callsByState = new HashMap<>();
        Set<BlockPos> positions = new HashSet<>();

        void addCall(long calls, ChunkLoadState state, BlockPos pos) {
            totalCalls += calls;
            callsByState.merge(state, calls, Long::sum);
            positions.add(pos);
        }

        ChunkLoadState getHighestState() {
            return callsByState.entrySet().stream()
                    .max((a, b) -> {
                        // 先按状态优先级，再按调用次数
                        int priorityCompare = Integer.compare(
                                a.getKey().getPriority(),
                                b.getKey().getPriority()
                        );
                        if (priorityCompare != 0) return priorityCompare;
                        return Long.compare(a.getValue(), b.getValue());
                    })
                    .map(Map.Entry::getKey)
                    .orElse(ChunkLoadState.UNKNOWN);
        }

        int getPositionCount() {
            return positions.size();
        }
    }

    /**
     * 类型统计内部类
     */
    private static class TypeStats {
        long totalCalls = 0;
        int positionCount = 0;

        void addCall(long calls) {
            totalCalls += calls;
            positionCount++;
        }
    }

    // ===== 公共方法 =====

    /**
     * 记录一次getPos调用
     */
    public static void recordCall(BlockPos pos) {
        if (pos == null) return;

        PositionStats stats = POSITION_STATS.computeIfAbsent(pos, k -> new PositionStats());
        stats.recordCall(); // 调用实例方法
        TOTAL_CALLS.incrementAndGet();

        // 标记区块需要状态更新
        com.Ft.method_debuglogger.service.ChunkStatePoller.markChunkForUpdate(pos);

        // 定期更新类型和状态信息（每30秒）
        if (stats.needsTypeUpdate()) {
            updateBlockTypeAndState(pos, stats);
        }
    }

    /**
     * 更新方块的类型和状态信息
     */
    private static void updateBlockTypeAndState(BlockPos pos, PositionStats stats) {
        try {
            BlockTypeInfo typeInfo = BlockTypeUtil.getBlockTypeInfo(pos);
            ChunkLoadState chunkState = ChunkStateUtil.getChunkLoadState(pos);
            stats.updateTypeAndState(pos, typeInfo, chunkState);
        } catch (Exception e) {
            LOGGER.warn("更新方块类型和状态信息失败: {}", e.getMessage());
            // 设置默认值
            stats.updateTypeAndState(pos,
                    new BlockTypeInfo("未知", "获取失败", "unknown", System.currentTimeMillis()),
                    ChunkLoadState.UNKNOWN);
        }
    }

    /**
     * 获取监控的位置数量
     */
    public static int getPositionCount() {
        return POSITION_STATS.size();
    }

    /**
     * 获取总调用次数
     */
    public static long getTotalCalls() {
        return TOTAL_CALLS.get();
    }

    /**
     * 获取唯一区块数量
     */
    public static int getUniqueChunkCount() {
        Set<ChunkPos> uniqueChunks = new HashSet<>();

        for (Map.Entry<BlockPos, PositionStats> entry : POSITION_STATS.entrySet()) {
            BlockPos pos = entry.getKey();
            PositionStats stats = entry.getValue();
            uniqueChunks.add(stats.getChunkPos(pos));
        }

        return uniqueChunks.size();
    }

    /**
     * 发送消息到游戏内聊天（OP玩家可见）
     */
    public static void sendToChat(String message) {
        sendToChat(Component.literal(message));
    }

    /**
     * 发送组件消息到游戏内聊天
     */
    public static void sendToChat(Component component) {
        try {
            ServerLevel serverLevel = ServerLifecycleHooks.getCurrentServer().overworld();
            if (serverLevel == null) {
                LOGGER.warn("无法获取服务器等级，无法发送聊天消息");
                return;
            }

            // 在游戏主线程中发送消息
            serverLevel.getServer().execute(() -> {
                for (ServerPlayer player : serverLevel.getServer().getPlayerList().getPlayers()) {
                    if (player.hasPermissions(2)) { // OP权限
                        player.sendSystemMessage(component);
                    }
                }
            });

        } catch (Exception e) {
            LOGGER.warn("发送聊天消息失败: {}", e.getMessage());
        }
    }

    // ===== 报告生成方法 =====

    /**
     * 生成完整控制台报告（显示全部数据）
     */
    public static String generateFullConsoleReport() {
        if (POSITION_STATS.isEmpty()) {
            return "════════ GetPos 监控报告 ════════\n暂无调用数据\n══════════════════════════════════════";
        }

        StringBuilder report = new StringBuilder();
        report.append("════════ GetPos 完整监控报告 ════════\n");
        report.append(String.format("报告时间: %s\n", TIME_FORMAT.format(new Date())));
        report.append(String.format("总调用次数: %,d\n", TOTAL_CALLS.get()));
        report.append(String.format("监控位置数: %,d\n", POSITION_STATS.size()));
        report.append("\n");

        // 先显示方块占用情况（全部数据）
        appendBlockTypeStatistics(report, false);
        report.append("\n");

        // 后显示区块情况（全部数据）
        appendChunkStateStatistics(report, false);
        report.append("\n");

        // 显示详细位置信息（全部数据）
        appendPositionDetails(report, false);

        report.append("══════════════════════════════════════\n");
        return report.toString();
    }

    /**
     * 生成游戏内报告（显示前50个方块和前30个区块）
     */
    public static String generateInGameReport() {
        if (POSITION_STATS.isEmpty()) {
            return "§6════════ GetPos 监控报告 ════════\n§7暂无调用数据\n§6══════════════════════════════════";
        }

        StringBuilder report = new StringBuilder();
        report.append("§6════════ GetPos 监控报告 ════════\n");
        report.append(String.format("§7报告时间: §f%s\n", TIME_FORMAT.format(new Date())));
        report.append(String.format("§7总调用次数: §e%,d\n", TOTAL_CALLS.get()));
        report.append(String.format("§7监控位置数: §e%,d\n", POSITION_STATS.size()));
        report.append("\n");

        // 区块状态统计（前30个）
        appendChunkStateStatistics(report, true);
        report.append("\n");

        // 方块类型统计（前50个）
        appendBlockTypeStatistics(report, true);

        report.append("§6══════════════════════════════════\n");
        return report.toString();
    }

    /**
     * 添加方块类型统计
     */
    private static void appendBlockTypeStatistics(StringBuilder report, boolean limitOutput) {
        Map<String, TypeStats> typeStats = new HashMap<>();

        for (PositionStats stats : POSITION_STATS.values()) {
            if (stats.blockTypeInfo != null) {
                String typeKey = stats.blockTypeInfo.toString();
                TypeStats typeStat = typeStats.computeIfAbsent(typeKey, k -> new TypeStats());
                typeStat.addCall(stats.callCount);
            }
        }

        if (limitOutput) {
            // 游戏内报告：显示前50个
            report.append("§a方块类型统计 (前50个):\n");

            List<Map.Entry<String, TypeStats>> sortedTypes = typeStats.entrySet().stream()
                    .sorted((a, b) -> Long.compare(b.getValue().totalCalls, a.getValue().totalCalls))
                    .limit(50)
                    .collect(Collectors.toList());

            for (Map.Entry<String, TypeStats> entry : sortedTypes) {
                String typeName = entry.getKey();
                TypeStats stats = entry.getValue();

                String line = String.format("§f  %s: §e%,d次",
                        abbreviate(typeName, 40), stats.totalCalls);

                report.append(line).append("\n");
            }

            if (typeStats.size() > 50) {
                report.append(String.format("§8... 还有 %,d 种方块未显示\n", typeStats.size() - 50));
            }
        } else {
            // 控制台报告：显示全部数据
            report.append("方块类型统计 (全部数据):\n");

            List<Map.Entry<String, TypeStats>> sortedTypes = typeStats.entrySet().stream()
                    .sorted((a, b) -> Long.compare(b.getValue().totalCalls, a.getValue().totalCalls))
                    .collect(Collectors.toList());

            for (Map.Entry<String, TypeStats> entry : sortedTypes) {
                String typeName = entry.getKey();
                TypeStats stats = entry.getValue();

                String line = String.format("  %s: %,d次", typeName, stats.totalCalls);
                report.append(line).append("\n");
            }

            report.append(String.format("总计: %,d 种方块类型\n", typeStats.size()));
        }
    }

    /**
     * 添加区块状态统计
     */
    private static void appendChunkStateStatistics(StringBuilder report, boolean limitOutput) {
        // 按区块分组统计
        Map<ChunkPos, ChunkStats> chunkStats = new HashMap<>();

        for (Map.Entry<BlockPos, PositionStats> entry : POSITION_STATS.entrySet()) {
            BlockPos pos = entry.getKey();
            PositionStats stats = entry.getValue();
            ChunkPos chunkPos = new ChunkPos(pos);

            ChunkStats chunkStat = chunkStats.computeIfAbsent(chunkPos, k -> new ChunkStats());
            chunkStat.addCall(stats.callCount, stats.chunkState, pos);
        }

        if (limitOutput) {
            // 游戏内报告：显示前30个
            report.append("§a区块状态统计 (前30个):\n");

            List<Map.Entry<ChunkPos, ChunkStats>> sortedChunks = chunkStats.entrySet().stream()
                    .sorted((a, b) -> {
                        // 先按状态优先级，再按调用次数
                        int stateCompare = Integer.compare(
                                b.getValue().getHighestState().getPriority(),
                                a.getValue().getHighestState().getPriority()
                        );
                        if (stateCompare != 0) return stateCompare;
                        return Long.compare(b.getValue().totalCalls, a.getValue().totalCalls);
                    })
                    .limit(30)
                    .collect(Collectors.toList());

            for (Map.Entry<ChunkPos, ChunkStats> entry : sortedChunks) {
                ChunkPos chunkPos = entry.getKey();
                ChunkStats stats = entry.getValue();
                ChunkLoadState highestState = stats.getHighestState();

                String line = String.format("§f  [%d,%d]: §e%,d次 §7| §6%s",
                        chunkPos.x, chunkPos.z, stats.totalCalls, highestState.getDisplayName());

                report.append(line).append("\n");
            }

            if (chunkStats.size() > 30) {
                report.append(String.format("§8... 还有 %,d 个区块未显示\n", chunkStats.size() - 30));
            }
        } else {
            // 控制台报告：显示全部数据
            report.append("区块状态统计 (全部数据):\n");

            List<Map.Entry<ChunkPos, ChunkStats>> sortedChunks = chunkStats.entrySet().stream()
                    .sorted((a, b) -> {
                        // 先按状态优先级，再按调用次数
                        int stateCompare = Integer.compare(
                                b.getValue().getHighestState().getPriority(),
                                a.getValue().getHighestState().getPriority()
                        );
                        if (stateCompare != 0) return stateCompare;
                        return Long.compare(b.getValue().totalCalls, a.getValue().totalCalls);
                    })
                    .collect(Collectors.toList());

            for (Map.Entry<ChunkPos, ChunkStats> entry : sortedChunks) {
                ChunkPos chunkPos = entry.getKey();
                ChunkStats stats = entry.getValue();
                ChunkLoadState highestState = stats.getHighestState();

                String line = String.format("  [%d,%d]: %,d次 | %s",
                        chunkPos.x, chunkPos.z, stats.totalCalls, highestState.getDisplayName());

                report.append(line).append("\n");
            }

            report.append(String.format("总计: %,d 个区块\n", chunkStats.size()));
        }
    }

    /**
     * 添加详细位置信息
     */
    private static void appendPositionDetails(StringBuilder report, boolean limitOutput) {
        if (limitOutput) return; // 游戏内不显示详细位置

        report.append("详细位置信息:\n");

        List<Map.Entry<BlockPos, PositionStats>> sortedPositions = POSITION_STATS.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue().callCount, a.getValue().callCount))
                .collect(Collectors.toList());

        int count = 0;
        for (Map.Entry<BlockPos, PositionStats> entry : sortedPositions) {
            if (count >= 100) break; // 控制台最多显示100个

            BlockPos pos = entry.getKey();
            PositionStats stats = entry.getValue();

            String typeInfo = stats.blockTypeInfo != null ?
                    stats.blockTypeInfo.toString() : "未知";
            String chunkState = stats.chunkState != null ?
                    stats.chunkState.getDisplayName() : "未知";

            report.append(String.format("  %s: %,d次 | %s | %s\n",
                    pos.toShortString(), stats.callCount, typeInfo, chunkState));

            count++;
        }

        if (POSITION_STATS.size() > 100) {
            report.append(String.format("... 还有 %,d 个位置未显示\n", POSITION_STATS.size() - 100));
        }
    }

    /**
     * 缩写文本
     */
    private static String abbreviate(String text, int maxLength) {
        if (text.length() <= maxLength) return text;
        return text.substring(0, maxLength - 3) + "...";
    }

    /**
     * 批量更新多个位置的区块状态
     */
    public static void batchUpdateChunkStates(Set<BlockPos> positions, ChunkLoadState newState) {
        if (positions == null || positions.isEmpty() || newState == null) return;

        int updatedCount = 0;
        long startTime = System.currentTimeMillis();

        for (BlockPos pos : positions) {
            PositionStats stats = POSITION_STATS.get(pos);
            if (stats != null) {
                stats.updateChunkStateOnly(newState);
                updatedCount++;
            }
        }

        long duration = System.currentTimeMillis() - startTime;

        if (DEBUG_LOGGING && updatedCount > 0) {
            System.out.printf("[ReportGenerator] 批量更新了%d个位置的区块状态为%s, 耗时%dms%n",
                    updatedCount, newState, duration);
        }
    }

    /**
     * 获取指定区块中的所有位置
     */
    public static Set<BlockPos> getPositionsInChunk(ChunkPos chunkPos) {
        Set<BlockPos> positions = new HashSet<>();

        if (chunkPos == null || POSITION_STATS.isEmpty()) {
            return positions;
        }

        for (Map.Entry<BlockPos, PositionStats> entry : POSITION_STATS.entrySet()) {
            BlockPos pos = entry.getKey();
            if (pos != null && new ChunkPos(pos).equals(chunkPos)) {
                positions.add(pos);
            }
        }

        return positions;
    }

    /**
     * 获取所有被监控的区块
     */
    public static Set<ChunkPos> getAllMonitoredChunks() {
        Set<ChunkPos> chunks = new HashSet<>();

        for (BlockPos pos : POSITION_STATS.keySet()) {
            if (pos != null) {
                chunks.add(new ChunkPos(pos));
            }
        }

        return chunks;
    }

    /**
     * 启动区块状态轮询服务
     */
    public static void startChunkStatePolling() {
        com.Ft.method_debuglogger.service.ChunkStatePoller.start();
    }

    /**
     * 停止区块状态轮询服务
     */
    public static void stopChunkStatePolling() {
        com.Ft.method_debuglogger.service.ChunkStatePoller.stop();
    }

    /**
     * 获取区块状态轮询服务状态
     */
    public static String getChunkPollingStatus() {
        return com.Ft.method_debuglogger.service.ChunkStatePoller.getServiceStatus();
    }

    /**
     * 验证所有位置的区块状态一致性
     */
    public static void validateChunkStateConsistency() {
        if (POSITION_STATS.isEmpty()) return;

        int inconsistentCount = 0;
        int totalChecked = 0;

        for (Map.Entry<BlockPos, PositionStats> entry : POSITION_STATS.entrySet()) {
            BlockPos pos = entry.getKey();
            PositionStats stats = entry.getValue();

            if (pos != null && stats != null && stats.chunkState != null) {
                // 获取当前的区块状态
                ChunkLoadState currentState = ChunkStateUtil.getChunkLoadState(pos);

                if (currentState != stats.chunkState) {
                    // 状态不一致，更新为当前状态
                    stats.updateChunkStateOnly(currentState);
                    inconsistentCount++;
                }

                totalChecked++;
            }
        }

        if (inconsistentCount > 0 && DEBUG_LOGGING) {
            System.out.printf("[StateConsistency] 检查了%d个位置，修正了%d个不一致状态%n",
                    totalChecked, inconsistentCount);
        }
    }

    // ===== 自动报告功能 =====

    /**
     * 检查并生成自动报告
     */
    public static void checkAndGenerateAutoReports() {
        if (POSITION_STATS.isEmpty()) {
            return;
        }

        // 生成方块报告（如果启用）
        if (AutoReportConfig.shouldGenerateBlockReport()) {
            generateAutoBlockReport();
        }

        // 生成区块报告（如果启用且晚于方块报告）
        if (AutoReportConfig.shouldGenerateChunkReport()) {
            generateAutoChunkReport();
        }
    }

    /**
     * 生成自动方块报告
     */
    public static void generateAutoBlockReport() {
        try {
            LOGGER.info("生成自动方块报告...");

            // 生成报告内容
            String report = generateAutoBlockReportContent();

            // 发送到控制台
            System.out.println(report);

            // 发送到游戏内（如果启用游戏内输出）
            if (ENABLE_AUTO_CHAT_OUTPUT) {
                sendToChat("§6[自动报告] 方块占用统计已生成 §7- 查看控制台获取详情");
            }

            LOGGER.info("自动方块报告生成完成");

        } catch (Exception e) {
            LOGGER.error("生成方块报告失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 生成自动区块报告
     */
    public static void generateAutoChunkReport() {
        try {
            LOGGER.info("生成自动区块报告...");

            // 生成报告内容
            String report = generateAutoChunkReportContent();

            // 发送到控制台
            System.out.println(report);

            // 发送到游戏内（如果启用游戏内输出）
            if (ENABLE_AUTO_CHAT_OUTPUT) {
                sendToChat("§6[自动报告] 区块状态统计已生成 §7- 查看控制台获取详情");
            }

            LOGGER.info("自动区块报告生成完成");

        } catch (Exception e) {
            LOGGER.error("生成区块报告失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 生成自动方块报告内容
     */
    private static String generateAutoBlockReportContent() {
        if (POSITION_STATS.isEmpty()) {
            return "════════ [自动报告] 方块占用统计 ════════\n暂无调用数据\n══════════════════════════════════════";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("════════ [自动报告] 方块占用统计 ════════\n");
        sb.append(String.format("报告时间: %s\n", TIME_FORMAT.format(new Date())));
        sb.append(String.format("统计间隔: %d秒\n", AutoReportConfig.getReportInterval()));
        sb.append(String.format("总调用次数: %,d\n", TOTAL_CALLS.get()));
        sb.append(String.format("监控位置数: %,d\n", POSITION_STATS.size()));
        sb.append("\n");

        // 显示前300个最活跃的方块位置
        appendTopBlockPositions(sb, 300);
        sb.append("\n");

        // 显示全部方块类型（取消数量限制）
        appendAllBlockTypes(sb);

        sb.append("══════════════════════════════════════\n");
        return sb.toString();
    }

    /**
     * 生成自动区块报告内容
     */
    private static String generateAutoChunkReportContent() {
        if (POSITION_STATS.isEmpty()) {
            return "════════ [自动报告] 区块状态统计 ════════\n暂无调用数据\n══════════════════════════════════════";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("════════ [自动报告] 区块状态统计 ════════\n");
        sb.append(String.format("报告时间: %s\n", TIME_FORMAT.format(new Date())));
        sb.append(String.format("统计间隔: %d秒\n", AutoReportConfig.getReportInterval()));
        sb.append(String.format("总调用次数: %,d\n", TOTAL_CALLS.get()));
        sb.append(String.format("区块数量: %,d\n", getUniqueChunkCount()));
        sb.append("\n");

        // 显示全部区块状态（每个区块单独显示）
        appendAllChunkStates(sb);

        sb.append("══════════════════════════════════════\n");
        return sb.toString();
    }

    /**
     * 添加前N个方块位置
     */
    private static void appendTopBlockPositions(StringBuilder report, int limit) {
        report.append(String.format("前 %d 个最活跃的方块位置:\n", limit));

        List<Map.Entry<BlockPos, PositionStats>> sortedPositions = POSITION_STATS.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue().callCount, a.getValue().callCount))
                .limit(limit)
                .collect(Collectors.toList());

        int count = 0;
        for (Map.Entry<BlockPos, PositionStats> entry : sortedPositions) {
            count++;
            BlockPos pos = entry.getKey();
            PositionStats stats = entry.getValue();

            String typeInfo = stats.blockTypeInfo != null ?
                    stats.blockTypeInfo.toString() : "未知";
            String chunkState = stats.chunkState != null ?
                    stats.chunkState.getDisplayName() : "未知";

            report.append(String.format("%6d. %s: %,6d次 | %s | %s\n",
                    count, pos.toShortString(), stats.callCount, typeInfo, chunkState));
        }

        if (POSITION_STATS.size() > limit) {
            report.append(String.format("... 还有 %,d 个位置未显示\n", POSITION_STATS.size() - limit));
        }
    }

    /**
     * 添加全部方块类型
     */
    private static void appendAllBlockTypes(StringBuilder report) {
        report.append("全部方块类型:\n");

        Map<String, TypeStats> typeStats = new HashMap<>();

        for (PositionStats stats : POSITION_STATS.values()) {
            if (stats.blockTypeInfo != null) {
                String typeKey = stats.blockTypeInfo.toString();
                TypeStats typeStat = typeStats.computeIfAbsent(typeKey, k -> new TypeStats());
                typeStat.addCall(stats.callCount);
            }
        }

        List<Map.Entry<String, TypeStats>> sortedTypes = typeStats.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue().totalCalls, a.getValue().totalCalls))
                .collect(Collectors.toList());

        for (Map.Entry<String, TypeStats> entry : sortedTypes) {
            String typeName = entry.getKey();
            TypeStats stats = entry.getValue();

            report.append(String.format("  %s: %,d次\n", typeName, stats.totalCalls));
        }

        report.append(String.format("总计: %,d 种方块类型\n", typeStats.size()));
    }

    /**
     * 添加全部区块状态
     */
    private static void appendAllChunkStates(StringBuilder report) {
        report.append("全部区块状态:\n");

        // 按区块分组统计
        Map<ChunkPos, ChunkStats> chunkStats = new HashMap<>();

        for (Map.Entry<BlockPos, PositionStats> entry : POSITION_STATS.entrySet()) {
            BlockPos pos = entry.getKey();
            PositionStats stats = entry.getValue();
            ChunkPos chunkPos = new ChunkPos(pos);

            ChunkStats chunkStat = chunkStats.computeIfAbsent(chunkPos, k -> new ChunkStats());
            chunkStat.addCall(stats.callCount, stats.chunkState, pos);
        }

        // 按调用次数排序
        List<Map.Entry<ChunkPos, ChunkStats>> sortedChunks = chunkStats.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue().totalCalls, a.getValue().totalCalls))
                .collect(Collectors.toList());

        for (Map.Entry<ChunkPos, ChunkStats> entry : sortedChunks) {
            ChunkPos chunkPos = entry.getKey();
            ChunkStats stats = entry.getValue();
            ChunkLoadState highestState = stats.getHighestState();

            report.append(String.format("  [%d,%d]: %,d次 | %s | %d个方块\n",
                    chunkPos.x, chunkPos.z, stats.totalCalls, highestState.getDisplayName(), stats.getPositionCount()));
        }

        report.append(String.format("总计: %,d 个区块\n", chunkStats.size()));
    }

    // ===== 数据管理和工具方法 =====

    /**
     * 重置所有统计数据和缓存
     */
    public static void resetStatistics() {
        try {
            LOGGER.info("重置所有统计数据...");

            // 清空统计数据
            POSITION_STATS.clear();
            TOTAL_CALLS.set(0);

            // 清空工具类缓存
            BlockTypeUtil.clearCache();
            ChunkStateUtil.clearCache();

            // 重置自动报告计时器
            AutoReportConfig.resetReportTimers();

            LOGGER.info("所有统计数据已重置");

        } catch (Exception e) {
            LOGGER.error("重置统计数据失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 获取当前统计摘要
     */
    public static Map<String, Object> getCurrentStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalCalls", TOTAL_CALLS.get());
        stats.put("positionCount", POSITION_STATS.size());
        stats.put("uniqueChunkCount", getUniqueChunkCount());
        stats.put("collectionTimeSeconds", (System.currentTimeMillis() - START_TIME) / 1000);
        stats.put("averageCallsPerSecond", calculateAverageCallsPerSecond());
        return stats;
    }

    /**
     * 计算平均每秒调用次数
     */
    private static double calculateAverageCallsPerSecond() {
        long totalSeconds = (System.currentTimeMillis() - START_TIME) / 1000;
        if (totalSeconds == 0) return 0.0;
        return (double) TOTAL_CALLS.get() / totalSeconds;
    }

    /**
     * 获取数据收集时间（秒）
     */
    public static long getCollectionTimeSeconds() {
        return (System.currentTimeMillis() - START_TIME) / 1000;
    }

    /**
     * 获取方块类型统计
     */
    public static Map<String, Long> getBlockTypeStatistics() {
        Map<String, Long> typeStats = new HashMap<>();

        for (PositionStats stats : POSITION_STATS.values()) {
            if (stats.blockTypeInfo != null) {
                String typeKey = stats.blockTypeInfo.toString();
                typeStats.merge(typeKey, stats.callCount, Long::sum);
            }
        }

        return typeStats.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (e1, e2) -> e1,
                        LinkedHashMap::new
                ));
    }

    /**
     * 获取区块状态统计
     */
    public static Map<ChunkLoadState, Long> getChunkStateCallStatistics() {
        Map<ChunkLoadState, Long> stateStats = new HashMap<>();

        for (PositionStats stats : POSITION_STATS.values()) {
            if (stats.chunkState != null) {
                stateStats.merge(stats.chunkState, stats.callCount, Long::sum);
            }
        }

        return stateStats.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (e1, e2) -> e1,
                        LinkedHashMap::new
                ));
    }

    /**
     * 获取最活跃的方块位置（前N个）
     */
    public static List<Map.Entry<BlockPos, Long>> getTopBlockPositions(int limit) {
        return POSITION_STATS.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue().callCount, a.getValue().callCount))
                .limit(limit)
                .map(entry -> Map.entry(entry.getKey(), entry.getValue().callCount))
                .collect(Collectors.toList());
    }

    /**
     * 检查是否有监控数据
     */
    public static boolean hasData() {
        return !POSITION_STATS.isEmpty();
    }

    /**
     * 获取系统状态摘要
     */
    public static String getSystemStatus() {
        return String.format(
                "GetPos监控系统状态:\n" +
                        "  运行时间: %d秒\n" +
                        "  总调用次数: %,d\n" +
                        "  监控位置数: %,d\n" +
                        "  唯一区块数: %,d\n" +
                        "  平均调用频率: %.2f次/秒\n" +
                        "  自动报告状态: %s",
                getCollectionTimeSeconds(),
                getTotalCalls(),
                getPositionCount(),
                getUniqueChunkCount(),
                calculateAverageCallsPerSecond(),
                AutoReportConfig.getConfigSummary()
        );
    }

    /**
     * 当采样被禁用时调用，执行最后一次dump并清空数据
     */
    public static void onSamplingDisabled() {
        // 生成最后一次dump报告
        generateDumpReport();

        // 清空所有采样数据
        resetStatistics();

        // 记录日志
        System.out.println("数据采样已关闭，已生成最后一次dump报告并清空数据");
    }

    /**
     * 清理过期数据（保留最近的数据）
     */
    public static void cleanupOldData(long maxAgeMillis) {
        if (POSITION_STATS.isEmpty()) return;

        long currentTime = System.currentTimeMillis();
        long removedCount = 0;

        Iterator<Map.Entry<BlockPos, PositionStats>> iterator = POSITION_STATS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, PositionStats> entry = iterator.next();
            PositionStats stats = entry.getValue();

            // 如果数据超过最大年龄且最近没有调用，则移除
            if (currentTime - stats.lastCallTime > maxAgeMillis) {
                iterator.remove();
                removedCount++;
            }
        }

        if (removedCount > 0) {
            LOGGER.info("清理了 {} 个过期数据条目", removedCount);
        }
    }

    /**
     * 手动触发数据更新
     */
    public static void forceDataUpdate() {
        LOGGER.info("手动触发数据更新...");

        int updatedCount = 0;
        for (Map.Entry<BlockPos, PositionStats> entry : POSITION_STATS.entrySet()) {
            BlockPos pos = entry.getKey();
            PositionStats stats = entry.getValue();

            // 强制更新类型和状态信息
            updateBlockTypeAndState(pos, stats);
            updatedCount++;
        }

        LOGGER.info("数据更新完成，更新了 {} 个位置", updatedCount);
    }

    /**
     * 验证数据完整性
     */
    public static boolean validateDataIntegrity() {
        try {
            // 检查总调用次数是否与各位置调用次数之和一致
            long calculatedTotal = POSITION_STATS.values().stream()
                    .mapToLong(stats -> stats.callCount)
                    .sum();

            boolean totalMatches = (calculatedTotal == TOTAL_CALLS.get());

            // 检查是否有无效的位置数据
            boolean hasInvalidData = POSITION_STATS.entrySet().stream()
                    .anyMatch(entry ->
                            entry.getKey() == null ||
                                    entry.getValue() == null ||
                                    entry.getValue().callCount < 0
                    );

            LOGGER.debug("数据完整性检查: 总调用次数匹配={}, 无效数据={}", totalMatches, hasInvalidData);

            return totalMatches && !hasInvalidData;

        } catch (Exception e) {
            LOGGER.error("数据完整性检查失败: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * 获取区块状态分布统计
     */
    public static Map<ChunkLoadState, Integer> getChunkStateCountStatistics() {
        Map<ChunkLoadState, Integer> stats = new HashMap<>();

        for (PositionStats posStats : POSITION_STATS.values()) {
            if (posStats.chunkState != null) {
                stats.merge(posStats.chunkState, 1, Integer::sum);
            }
        }

        return stats;
    }

    // ===== 静态初始化块 =====

    static {
        // 初始化时创建dump目录
        try {
            Path dumpDir = Paths.get(DUMP_DIRECTORY);
            if (!Files.exists(dumpDir)) {
                Files.createDirectories(dumpDir);
                LOGGER.info("创建dump目录: {}", dumpDir.toAbsolutePath());
            }
        } catch (IOException e) {
            LOGGER.error("创建dump目录失败: {}", e.getMessage(), e);
        }

        // 注册关闭钩子，确保数据保存
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            LOGGER.info("系统关闭，保存最终统计报告...");
            if (hasData()) {
                generateDumpReport();
            }
        }));
    }

    /**
     * 生成并保存dump报告
     */
    public static void generateDumpReport() {
        if (POSITION_STATS.isEmpty()) {
            sendToChat("§c无法生成dump报告：暂无调用数据");
            return;
        }

        try {
            // 创建dump目录
            Path dumpDir = Paths.get(DUMP_DIRECTORY);
            if (!Files.exists(dumpDir)) {
                Files.createDirectories(dumpDir);
            }

            // 生成文件名
            String fileName = String.format("getpos_dump_%s.txt", FILE_TIME_FORMAT.format(new Date()));
            Path filePath = dumpDir.resolve(fileName);

            // 生成报告内容
            String report = generateDumpReportContent();

            // 写入文件
            try (BufferedWriter writer = new BufferedWriter(new FileWriter(filePath.toFile()))) {
                writer.write(report);
            }

            // 发送成功消息
            String message = String.format("§aDump报告已保存: §f%s", filePath.toString());
            sendToChat(message);

            LOGGER.info("Dump报告已保存: {}", filePath.toString());

        } catch (IOException e) {
            String errorMsg = String.format("§c保存dump报告失败: §f%s", e.getMessage());
            sendToChat(errorMsg);
            LOGGER.error("保存dump报告失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 生成dump报告内容
     */
    private static String generateDumpReportContent() {
        StringBuilder report = new StringBuilder();
        report.append("════════ GetPos Dump 报告 ════════\n");
        report.append(String.format("生成时间: %s\n", TIME_FORMAT.format(new Date())));
        report.append(String.format("总调用次数: %,d\n", TOTAL_CALLS.get()));
        report.append(String.format("监控位置数: %,d\n", POSITION_STATS.size()));
        report.append("\n");

        // 1. 显示全部方块位置（按调用次数排序）
        appendAllBlockPositions(report);
        report.append("\n");

        // 2. 显示全部区块状态（每个区块单独显示）
        appendAllChunkStates(report);
        report.append("\n");

        // 3. 显示全部方块类型（取消数量限制）
        appendAllBlockTypes(report);
        report.append("\n");

        // 4. 汇总信息
        appendSummaryInfo(report);

        report.append("══════════════════════════════════════\n");
        return report.toString();
    }

    /**
     * 添加全部方块位置
     */
    private static void appendAllBlockPositions(StringBuilder report) {
        report.append("全部方块位置（按调用次数排序）:\n");

        List<Map.Entry<BlockPos, PositionStats>> sortedPositions = POSITION_STATS.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue().callCount, a.getValue().callCount))
                .collect(Collectors.toList());

        int count = 0;
        for (Map.Entry<BlockPos, PositionStats> entry : sortedPositions) {
            count++;
            BlockPos pos = entry.getKey();
            PositionStats stats = entry.getValue();

            String typeInfo = stats.blockTypeInfo != null ?
                    stats.blockTypeInfo.toString() : "未知";
            String chunkState = stats.chunkState != null ?
                    stats.chunkState.getDisplayName() : "未知";

            report.append(String.format("%6d. %s: %,d次 | %s | %s\n",
                    count, pos.toShortString(), stats.callCount, typeInfo, chunkState));
        }
    }


    /**
     * 添加汇总信息
     */
    private static void appendSummaryInfo(StringBuilder report) {
        report.append("汇总信息:\n");

        // 计算区块统计
        Map<ChunkPos, ChunkStats> chunkStats = new HashMap<>();
        for (Map.Entry<BlockPos, PositionStats> entry : POSITION_STATS.entrySet()) {
            BlockPos pos = entry.getKey();
            PositionStats stats = entry.getValue();
            ChunkPos chunkPos = new ChunkPos(pos);

            ChunkStats chunkStat = chunkStats.computeIfAbsent(chunkPos, k -> new ChunkStats());
            chunkStat.addCall(stats.callCount, stats.chunkState, pos);
        }

        // 计算类型统计
        Map<String, TypeStats> typeStats = new HashMap<>();
        for (PositionStats stats : POSITION_STATS.values()) {
            if (stats.blockTypeInfo != null) {
                String typeKey = stats.blockTypeInfo.toString();
                TypeStats typeStat = typeStats.computeIfAbsent(typeKey, k -> new TypeStats());
                typeStat.addCall(stats.callCount);
            }
        }

        report.append(String.format("  总调用次数: %,d\n", TOTAL_CALLS.get()));
        report.append(String.format("  总方块位置数: %,d\n", POSITION_STATS.size()));
        report.append(String.format("  总区块数: %,d\n", chunkStats.size()));
        report.append(String.format("  总方块类型数: %,d\n", typeStats.size()));

        // 添加区块状态分布
        report.append("\n区块状态分布:\n");
        Map<ChunkLoadState, Integer> stateDistribution = getChunkStateCountStatistics();
        for (ChunkLoadState state : ChunkLoadState.values()) {
            Integer count = stateDistribution.get(state);
            if (count != null) {
                report.append(String.format("  %s: %,d个区块\n", state.getDisplayName(), count));
            }
        }
    }
}