package com.Ft.method_debuglogger.util;

import com.Ft.method_debuglogger.data.ChunkLoadState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.server.ServerLifecycleHooks;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ChunkStateUtil {

    private static final Map<Long, ChunkStateCacheEntry> CACHE = new ConcurrentHashMap<>();
    private static final long CACHE_DURATION = 5000; // 5秒缓存

    private static class ChunkStateCacheEntry {
        ChunkLoadState state;
        long timestamp;

        ChunkStateCacheEntry(ChunkLoadState state, long timestamp) {
            this.state = state;
            this.timestamp = timestamp;
        }
    }

    /**
     * 获取区块加载状态
     */
    public static ChunkLoadState getChunkLoadState(BlockPos pos) {
        ChunkPos chunkPos = new ChunkPos(pos);
        long chunkKey = chunkPos.toLong();

        // 检查缓存
        ChunkStateCacheEntry cached = CACHE.get(chunkKey);
        long currentTime = System.currentTimeMillis();
        if (cached != null && currentTime - cached.timestamp < CACHE_DURATION) {
            return cached.state;
        }

        // 计算新状态
        ChunkLoadState newState = calculateChunkState(chunkPos);
        CACHE.put(chunkKey, new ChunkStateCacheEntry(newState, currentTime));
        return newState;
    }

    /**
     * 计算区块状态（适配四档制）
     */
    private static ChunkLoadState calculateChunkState(ChunkPos chunkPos) {
        ServerLevel level = getServerLevel();
        if (level == null) return ChunkLoadState.UNKNOWN;

        try {
            // 1. 检查强制加载
            if (isChunkForceloaded(level, chunkPos)) {
                return ChunkLoadState.FORCE_LOADED;
            }

            // 2. 检查是否加载
            if (isChunkLoaded(level, chunkPos)) {
                int refStrength = getChunkReferenceStrength(level, chunkPos);
                if (refStrength >= 8) return ChunkLoadState.ACTIVE_LOADED;
                if (refStrength > 0) return ChunkLoadState.WEAK_LOADED;
                return ChunkLoadState.WEAK_LOADED; // 最低的加载状态
            }

            // 3. 已卸载（合并内存中和磁盘中的状态）
            return ChunkLoadState.UNLOADED;

        } catch (Exception e) {
            return ChunkLoadState.UNKNOWN;
        }
    }

    /**
     * 检查区块是否已加载（兼容1.20.1版本）
     */
    private static boolean isChunkLoaded(ServerLevel level, ChunkPos chunkPos) {
        try {
            // 方法1: 使用 hasChunk 方法
            return level.hasChunk(chunkPos.x, chunkPos.z);
        } catch (Exception e) {
            try {
                // 方法2: 尝试获取区块
                LevelChunk chunk = level.getChunk(chunkPos.x, chunkPos.z);
                return chunk != null;
            } catch (Exception e2) {
                return false;
            }
        }
    }

    /**
     * 获取区块引用强度（兼容1.20.1版本）
     */
    private static int getChunkReferenceStrength(ServerLevel level, ChunkPos chunkPos) {
        try {
            if (!isChunkLoaded(level, chunkPos)) return 0;

            LevelChunk chunk = level.getChunk(chunkPos.x, chunkPos.z);
            if (chunk == null) return 0;

            int score = 0;

            // 方块实体数量（使用兼容的方法）
            score += Math.min(chunk.getBlockEntities().size() * 2, 6);

            // 实体数量 - 使用简化方法（避免复杂的实体检测）
            score += Math.min(estimateEntityCount(level, chunkPos), 4);

            // 是否在出生点附近
            if (isNearSpawn(level, chunkPos)) {
                score += 3;
            }

            return Math.min(score, 10);

        } catch (Exception e) {
            return 1;
        }
    }

    /**
     * 估算实体数量（简化版本）
     */
    private static int estimateEntityCount(ServerLevel level, ChunkPos chunkPos) {
        // 简化实现：使用方块实体数量作为参考
        try {
            LevelChunk chunk = level.getChunk(chunkPos.x, chunkPos.z);
            return chunk != null ? chunk.getBlockEntities().size() : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    /**
     * 检查是否强制加载
     */
    private static boolean isChunkForceloaded(ServerLevel level, ChunkPos chunkPos) {
        try {
            return level.getForcedChunks().contains(chunkPos.toLong());
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 获取区块加载状态（通过ChunkPos）- 新增方法
     */
    public static ChunkLoadState getChunkLoadState(ChunkPos chunkPos) {
        long chunkKey = chunkPos.toLong();
        long currentTime = System.currentTimeMillis();

        // 检查缓存
        ChunkStateCacheEntry cached = CACHE.get(chunkKey);
        if (cached != null && currentTime - cached.timestamp < CACHE_DURATION) {
            return cached.state;
        }

        // 计算新状态
        ChunkLoadState newState = calculateChunkState(chunkPos);
        CACHE.put(chunkKey, new ChunkStateCacheEntry(newState, currentTime));
        return newState;
    }

    /**
     * 清理过期的内存缓存 - 新增方法
     */
    public static void cleanupExpiredMemoryCache(long expireTime) {
        long currentTime = System.currentTimeMillis();
        CACHE.entrySet().removeIf(entry ->
                currentTime - entry.getValue().timestamp > expireTime
        );
    }

    /**
     * 检查区块是否在内存中
     */
    private static boolean isChunkInMemory(ServerLevel level, ChunkPos chunkPos) {
        // 简化实现：如果区块可以获取但不处于加载状态，则认为在内存中
        return isChunkLoaded(level, chunkPos);
    }

    /**
     * 获取内存状态统计信息（公共方法）
     */
    public static String getMemoryStateStats() {
        return String.format("缓存条目数: %d", CACHE.size());
    }

    /**
     * 检查是否在出生点附近
     */
    private static boolean isNearSpawn(ServerLevel level, ChunkPos chunkPos) {
        try {
            ChunkPos spawnChunk = new ChunkPos(level.getSharedSpawnPos());
            int distance = Math.max(
                    Math.abs(spawnChunk.x - chunkPos.x),
                    Math.abs(spawnChunk.z - chunkPos.z)
            );
            return distance <= 6; // 6个区块范围内
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 清除缓存
     */
    public static void clearCache() {
        CACHE.clear();
    }

    /**
     * 通过事件更新区块状态
     */
    public static void updateChunkStateFromEvent(ChunkPos chunkPos, ChunkLoadState newState) {
        if (chunkPos == null || newState == null) return;

        long chunkKey = chunkPos.toLong();
        CACHE.put(chunkKey, new ChunkStateCacheEntry(newState, System.currentTimeMillis()));
    }

    @Nullable
    private static ServerLevel getServerLevel() {
        try {
            return ServerLifecycleHooks.getCurrentServer().overworld();
        } catch (Exception e) {
            return null;
        }
    }
}