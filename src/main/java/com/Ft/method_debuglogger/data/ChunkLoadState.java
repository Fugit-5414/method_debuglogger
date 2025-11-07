package com.Ft.method_debuglogger.data;

/**
 * 区块加载状态枚举 - 简化为4个等级
 */
public enum ChunkLoadState {
    FORCE_LOADED("强制加载", 4, "区块被命令或mod强制加载"),
    ACTIVE_LOADED("活跃加载", 3, "区块被玩家或实体主动加载"),
    WEAK_LOADED("弱加载", 2, "区块被周围区块引用"),
    UNLOADED("已卸载", 1, "区块已卸载（合并内存和磁盘状态）"),
    UNKNOWN("未知", 0, "无法确定区块状态");

    private final String displayName;
    private final int priority;
    private final String description;

    ChunkLoadState(String displayName, int priority, String description) {
        this.displayName = displayName;
        this.priority = priority;
        this.description = description;
    }

    public String getDisplayName() { return displayName; }
    public int getPriority() { return priority; }
    public String getDescription() { return description; }

    public boolean isLoaded() {
        return this == FORCE_LOADED || this == ACTIVE_LOADED || this == WEAK_LOADED;
    }

    public static ChunkLoadState[] getByPriority() {
        return new ChunkLoadState[]{FORCE_LOADED, ACTIVE_LOADED, WEAK_LOADED, UNLOADED, UNKNOWN};
    }
}