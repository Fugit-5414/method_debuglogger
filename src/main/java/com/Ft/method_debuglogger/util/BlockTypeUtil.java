package com.Ft.method_debuglogger.util;

import com.Ft.method_debuglogger.data.BlockTypeInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.server.ServerLifecycleHooks;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

public class BlockTypeUtil {

    private static final Map<BlockPos, BlockTypeInfo> CACHE = new HashMap<>();
    private static final long CACHE_DURATION = 30000; // 30秒缓存

    /**
     * 获取方块类型信息
     */
    public static BlockTypeInfo getBlockTypeInfo(BlockPos pos) {
        // 检查缓存
        BlockTypeInfo cached = CACHE.get(pos);
        if (cached != null &&
                System.currentTimeMillis() - cached.getLastUpdateTime() < CACHE_DURATION) {
            return cached;
        }

        ServerLevel level = getServerLevel();
        if (level == null) {
            return new BlockTypeInfo("未知", "服务器未就绪", "unknown", System.currentTimeMillis());
        }

        try {
            BlockState blockState = level.getBlockState(pos);
            if (blockState.isAir()) {
                BlockTypeInfo info = new BlockTypeInfo("空气", "无方块实体", "minecraft:air", System.currentTimeMillis());
                CACHE.put(pos, info);
                return info;
            }

            // 获取注册名
            ResourceLocation registryName = ForgeRegistries.BLOCKS.getKey(blockState.getBlock());
            String regName = registryName != null ? registryName.toString() : "未注册";

            // 获取方块实体类型
            BlockEntity blockEntity = level.getBlockEntity(pos);
            String entityType = blockEntity != null ?
                    simplifyEntityName(blockEntity.getClass().getSimpleName()) : "无方块实体";

            // 获取显示名称
            String displayName = getDisplayName(blockState);

            BlockTypeInfo info = new BlockTypeInfo(displayName, entityType, regName, System.currentTimeMillis());
            CACHE.put(pos, info);
            return info;

        } catch (Exception e) {
            return new BlockTypeInfo("错误", e.getMessage(), "error", System.currentTimeMillis());
        }
    }

    /**
     * 简化实体类名
     */
    private static String simplifyEntityName(String className) {
        if (className.endsWith("BlockEntity")) {
            return className.substring(0, className.length() - 11);
        }
        if (className.endsWith("TileEntity")) {
            return className.substring(0, className.length() - 10);
        }
        return className;
    }

    /**
     * 获取显示名称
     */
    private static String getDisplayName(BlockState blockState) {
        String descriptionId = blockState.getBlock().getDescriptionId();

        // 提取modid和路径
        String[] parts = descriptionId.split("\\.");
        if (parts.length >= 2) {
            String modId = parts[0];
            String path = parts[parts.length - 1];

            // 处理常见前缀
            if (path.startsWith("block_")) path = path.substring(6);
            if (path.startsWith("tile_")) path = path.substring(5);

            // 转换为友好名称
            path = path.replace('_', ' ');
            path = capitalizeWords(path);

            return modId + ":" + path;
        }

        return descriptionId;
    }

    /**
     * 单词首字母大写
     */
    private static String capitalizeWords(String text) {
        if (text == null || text.isEmpty()) return text;

        StringBuilder result = new StringBuilder();
        String[] words = text.split(" ");
        for (String word : words) {
            if (!word.isEmpty()) {
                result.append(Character.toUpperCase(word.charAt(0)))
                        .append(word.substring(1).toLowerCase())
                        .append(" ");
            }
        }
        return result.toString().trim();
    }

    @Nullable
    private static ServerLevel getServerLevel() {
        try {
            return ServerLifecycleHooks.getCurrentServer().overworld();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 清除缓存
     */
    public static void clearCache() {
        CACHE.clear();
    }
}