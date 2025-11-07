package com.Ft.method_debuglogger.service;

import com.Ft.method_debuglogger.data.ChunkLoadState;
import com.Ft.method_debuglogger.util.ChunkStateUtil;
import com.Ft.method_debuglogger.util.ReportGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 区块状态轮询服务 - 替代事件监听的安全方案
 */
public class ChunkStatePoller {
    private static final Logger LOGGER = LogManager.getLogger("ChunkStatePoller");

    // 轮询配置
    private static final long POLL_INTERVAL_MS = 30000; // 30秒轮询一次
    private static final int BATCH_SIZE = 50; // 每批处理50个区块

    // 服务状态
    private static final AtomicBoolean running = new AtomicBoolean(false);
    private static ScheduledExecutorService scheduler;

    // 跟踪信息
    private static final Map<ChunkPos, ChunkStateInfo> chunkStates = new ConcurrentHashMap<>();
    private static final Set<ChunkPos> pendingUpdate = ConcurrentHashMap.newKeySet();

    /**
     * 启动轮询服务
     */
    public static void start() {
        if (running.get()) {
            LOGGER.warn("区块状态轮询服务已在运行");
            return;
        }

        try {
            scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "ChunkStatePoller");
                t.setDaemon(true);
                return t;
            });

            // 立即执行一次全量更新
            scheduler.schedule(ChunkStatePoller::fullStateUpdate, 1, TimeUnit.SECONDS);

            // 定期执行增量更新
            scheduler.scheduleAtFixedRate(ChunkStatePoller::incrementalStateUpdate,
                    POLL_INTERVAL_MS, POLL_INTERVAL_MS, TimeUnit.MILLISECONDS);

            running.set(true);
            LOGGER.info("✅ 区块状态轮询服务已启动，轮询间隔: {}ms", POLL_INTERVAL_MS);

        } catch (Exception e) {
            LOGGER.error("❌ 启动区块状态轮询服务失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 停止轮询服务
     */
    public static void stop() {
        if (!running.get()) return;

        running.set(false);
        if (scheduler != null) {
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                scheduler.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }

        chunkStates.clear();
        pendingUpdate.clear();
        LOGGER.info("⏹️ 区块状态轮询服务已停止");
    }

    /**
     * 全量状态更新 - 更新所有被监控的区块
     */
    private static void fullStateUpdate() {
        if (!running.get()) return;

        try {
            Set<ChunkPos> monitoredChunks = ReportGenerator.getAllMonitoredChunks();
            if (monitoredChunks.isEmpty()) {
                LOGGER.debug("暂无被监控的区块，跳过全量更新");
                return;
            }

            LOGGER.info("🔄 开始全量区块状态更新，区块数量: {}", monitoredChunks.size());
            int updated = updateChunkStatesBatch(new ArrayList<>(monitoredChunks));
            LOGGER.info("✅ 全量区块状态更新完成，更新了 {} 个区块", updated);

        } catch (Exception e) {
            LOGGER.error("全量区块状态更新失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 增量状态更新 - 只更新需要检查的区块
     */
    private static void incrementalStateUpdate() {
        if (!running.get()) return;

        try {
            // 获取需要更新的区块（包括新监控的和状态可能变化的）
            Set<ChunkPos> chunksToUpdate = getChunksNeedingUpdate();
            if (chunksToUpdate.isEmpty()) {
                LOGGER.debug("没有需要更新的区块，跳过增量更新");
                return;
            }

            int updated = updateChunkStatesBatch(new ArrayList<>(chunksToUpdate));
            if (updated > 0) {
                LOGGER.debug("增量区块状态更新完成，更新了 {} 个区块", updated);
            }

        } catch (Exception e) {
            LOGGER.error("增量区块状态更新失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 批量更新区块状态
     */
    private static int updateChunkStatesBatch(List<ChunkPos> chunks) {
        if (chunks.isEmpty()) return 0;

        int updated = 0;
        int batchCount = 0;

        for (ChunkPos chunkPos : chunks) {
            if (batchCount >= BATCH_SIZE) {
                // 分批处理，避免单次操作过多
                try {
                    Thread.sleep(100); // 短暂休息
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
                batchCount = 0;
            }

            if (updateSingleChunkState(chunkPos)) {
                updated++;
            }
            batchCount++;
        }

        return updated;
    }

    /**
     * 更新单个区块状态
     */
    private static boolean updateSingleChunkState(ChunkPos chunkPos) {
        try {
            ChunkLoadState currentState = ChunkStateUtil.getChunkLoadState(chunkPos);
            ChunkLoadState previousState = getCachedState(chunkPos);

            // 更新缓存
            chunkStates.put(chunkPos, new ChunkStateInfo(currentState, System.currentTimeMillis()));

            // 如果状态发生变化，更新ReportGenerator
            if (previousState != currentState) {
                updateReportGeneratorForChunk(chunkPos, currentState);
                LOGGER.debug("区块 [{}] 状态变化: {} -> {}",
                        chunkPos, previousState, currentState);
                return true;
            }

            return false;

        } catch (Exception e) {
            LOGGER.warn("更新区块 [{}] 状态失败: {}", chunkPos, e.getMessage());
            return false;
        }
    }

    /**
     * 更新ReportGenerator中的区块状态
     */
    private static void updateReportGeneratorForChunk(ChunkPos chunkPos, ChunkLoadState newState) {
        try {
            Set<BlockPos> positionsInChunk = ReportGenerator.getPositionsInChunk(chunkPos);
            if (!positionsInChunk.isEmpty()) {
                ReportGenerator.batchUpdateChunkStates(positionsInChunk, newState);
            }
        } catch (Exception e) {
            LOGGER.warn("更新ReportGenerator区块状态失败: {}", e.getMessage());
        }
    }

    /**
     * 标记区块需要更新（当有新的getPos调用时调用）
     */
    public static void markChunkForUpdate(BlockPos blockPos) {
        if (blockPos == null) return;

        ChunkPos chunkPos = new ChunkPos(blockPos);
        pendingUpdate.add(chunkPos);

        // 如果是新区块，立即更新一次
        if (!chunkStates.containsKey(chunkPos)) {
            updateSingleChunkState(chunkPos);
        }
    }

    /**
     * 获取需要更新的区块列表
     */
    private static Set<ChunkPos> getChunksNeedingUpdate() {
        Set<ChunkPos> chunks = new HashSet<>();

        // 1. 添加待更新的区块
        chunks.addAll(pendingUpdate);
        pendingUpdate.clear();

        // 2. 添加长时间未检查的区块
        long currentTime = System.currentTimeMillis();
        for (Map.Entry<ChunkPos, ChunkStateInfo> entry : chunkStates.entrySet()) {
            if (currentTime - entry.getValue().lastUpdateTime > POLL_INTERVAL_MS * 2) {
                chunks.add(entry.getKey());
            }
        }

        return chunks;
    }

    /**
     * 获取缓存的区块状态
     */
    public static ChunkLoadState getCachedState(ChunkPos chunkPos) {
        ChunkStateInfo info = chunkStates.get(chunkPos);
        return info != null ? info.state : ChunkLoadState.UNKNOWN;
    }

    /**
     * 获取服务状态信息
     */
    public static String getServiceStatus() {
        return String.format(
                "区块状态轮询服务状态:\n" +
                        "  运行状态: %s\n" +
                        "  跟踪区块数: %d\n" +
                        "  待更新区块: %d\n" +
                        "  轮询间隔: %d秒",
                running.get() ? "运行中" : "已停止",
                chunkStates.size(),
                pendingUpdate.size(),
                POLL_INTERVAL_MS / 1000
        );
    }

    /**
     * 区块状态信息内部类
     */
    private static class ChunkStateInfo {
        final ChunkLoadState state;
        final long lastUpdateTime;

        ChunkStateInfo(ChunkLoadState state, long lastUpdateTime) {
            this.state = state;
            this.lastUpdateTime = lastUpdateTime;
        }
    }
}