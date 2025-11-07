package com.Ft.method_debuglogger;

import com.Ft.method_debuglogger.commands.DebugCommand;
import com.Ft.method_debuglogger.commands.GetPosReportCommand;
import com.Ft.method_debuglogger.util.ReportGenerator;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Arrays;
import java.util.List;

@Mod("method_debuglogger")
public class MethodDebugLoggerMod {
    public static final Logger LOGGER = LogManager.getLogger("MethodDebugLogger");
    public static final String MODID = "method_debuglogger";

    public MethodDebugLoggerMod() {
        LOGGER.info("══════════════════════════════════════");
        LOGGER.info("Method Debug Logger Mod 初始化开始");

        // 注册FML事件总线（用于FMLCommonSetupEvent等）
        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::setup);

        // 🔧 关键修复：注册到Forge事件总线（用于RegisterCommandsEvent等）
        MinecraftForge.EVENT_BUS.register(this);

        LOGGER.info("✅ 事件总线注册完成");
        LOGGER.info("══════════════════════════════════════");
    }

    private void setup(final FMLCommonSetupEvent event) {
        LOGGER.info("✅ FML 设置完成");

        // 可以在主线程中执行一些初始化
        event.enqueueWork(() -> {
            LOGGER.info("✅ 模组初始化完成，等待服务器启动");
        });
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        LOGGER.info("🔄 命令注册事件触发");

        try {
            // 注册主命令
            GetPosReportCommand.register(event.getDispatcher());
            LOGGER.info("✅ 主命令注册: /getposreport");

            // 注册调试命令
            DebugCommand.register(event.getDispatcher());
            LOGGER.info("✅ 调试命令注册: /debuggetpos");

            // 验证命令是否真的注册了
            verifyAllCommands(event.getDispatcher());

        } catch (Exception e) {
            LOGGER.error("❌ 命令注册异常: {}", e.getMessage(), e);
        }
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("✅ 服务器启动完成");
        LOGGER.info("✅ 模组完全就绪，命令应该可用");

        // 最终验证
        testCommandsAvailability();
        initializeComponentsAfterServerStart();
    }

    private void verifyAllCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        List<String> expectedCommands = Arrays.asList("getposreport", "debuggetpos");

        LOGGER.info("🔍 开始验证命令注册状态:");

        expectedCommands.forEach(cmd -> {
            boolean exists = dispatcher.getRoot().getChildren().stream()
                    .anyMatch(node -> cmd.equals(node.getName()));

            if (exists) {
                LOGGER.info("   ✅ /{} - 注册成功", cmd);
            } else {
                LOGGER.error("   ❌ /{} - 未找到!", cmd);
            }
        });
    }

    private void testCommandsAvailability() {
        LOGGER.info("🧪 命令可用性测试:");
        LOGGER.info("  请在游戏中尝试以下命令:");
        LOGGER.info("  - /getposreport - 显示帮助");
        LOGGER.info("  - /debuggetpos - 调试信息");
        LOGGER.info("如果命令不存在，请检查权限和重新登录");
    }

    private void initializeComponentsAfterServerStart() {
        try {
            // 启动区块状态轮询服务（替代事件监听）
            ReportGenerator.startChunkStatePolling();
            LOGGER.info("✅ 区块状态轮询服务已启动");

        } catch (Exception e) {
            LOGGER.error("❌ 初始化失败: {}", e.getMessage(), e);
        }
    }

    // 添加服务器停止事件清理资源
    @SubscribeEvent
    public void onServerStopping(net.minecraftforge.event.server.ServerStoppingEvent event) {
        LOGGER.info("🛑 服务器停止中，清理资源...");
        ReportGenerator.stopChunkStatePolling();
        LOGGER.info("✅ 资源清理完成");
    }
}