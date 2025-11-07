package com.Ft.method_debuglogger.data;

/**
 * 方块类型信息数据类
 */
public class BlockTypeInfo {
    private final String displayName;
    private final String blockEntityType;
    private final String registryName;
    private final long lastUpdateTime;

    public BlockTypeInfo(String displayName, String blockEntityType, String registryName, long lastUpdateTime) {
        this.displayName = displayName;
        this.blockEntityType = blockEntityType;
        this.registryName = registryName;
        this.lastUpdateTime = lastUpdateTime;
    }

    // Getters
    public String getDisplayName() { return displayName; }
    public String getBlockEntityType() { return blockEntityType; }
    public String getRegistryName() { return registryName; }
    public long getLastUpdateTime() { return lastUpdateTime; }

    @Override
    public String toString() {
        if ("无方块实体".equals(blockEntityType)) {
            return displayName;
        }
        return displayName + " (" + blockEntityType + ")";
    }

    public String toDetailedString() {
        return String.format("%s | 实体: %s | ID: %s", displayName, blockEntityType, registryName);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        BlockTypeInfo that = (BlockTypeInfo) obj;
        return registryName.equals(that.registryName) && blockEntityType.equals(that.blockEntityType);
    }

    @Override
    public int hashCode() {
        return registryName.hashCode() * 31 + blockEntityType.hashCode();
    }
}