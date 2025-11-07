package com.Ft.method_debuglogger.commands;

import com.Ft.method_debuglogger.util.AutoReportConfig;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

public class DebugCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("debuggetpos")
                .requires(source -> source.hasPermission(2))
                .executes(DebugCommand::showSystemStatus)
                .then(Commands.literal("test")
                        .executes(DebugCommand::testSystem)
                )
                .then(Commands.literal("reload")
                        .executes(DebugCommand::reloadCommands)
                )
                .then(Commands.literal("forcereload")
                        .executes(DebugCommand::forceReload)
                )
                .then(Commands.literal("sampling")
                        .executes(DebugCommand::toggleSampling)
                )
        );
    }

    private static int showSystemStatus(CommandContext<CommandSourceStack> context) {
        boolean isSamplingEnabled = AutoReportConfig.isSamplingEnabled();
        boolean isAutoReportEnabled = AutoReportConfig.isAutoReportEnabled();
        context.getSource().sendSuccess(() ->
                        Component.literal("§6GetPos 调试信息:\n" +
                                "§7命令状态: §f已注册\n" +
                                "§7模组状态: §f运行中\n" +
                                "§7数据采样: " + (isSamplingEnabled ? "§a启用" : "§c禁用") + "\n" +
                                "§7自动报告: " + (isAutoReportEnabled ? "§a启用" : "§c禁用") + "\n" +
                                "§7使用 §f/debuggetpos test §7测试功能\n" +
                                "§7使用 §f/debuggetpos reload §7重载命令\n" +
                                "§7使用 §f/debuggetpos forcereload §7强制重载\n" +
                                "§7使用 §f/debuggetpos sampling §7切换数据采样"),
                false
        );
        return 1;
    }

    private static int testSystem(CommandContext<CommandSourceStack> context) {
        context.getSource().sendSuccess(() ->
                        Component.literal("§a系统测试通过！\n" +
                                "§7如果能看到此消息，说明命令系统工作正常"),
                false
        );
        return 1;
    }

    private static int reloadCommands(CommandContext<CommandSourceStack> context) {
        context.getSource().sendSuccess(() ->
                        Component.literal("§e请使用 §f/reload §e命令重载所有命令"),
                false
        );
        return 1;
    }

    private static int forceReload(CommandContext<CommandSourceStack> context) {
        context.getSource().getServer().execute(() -> {
            try {
                // 尝试执行重载命令
                context.getSource().getServer().getCommands()
                        .performPrefixedCommand(context.getSource(), "reload");

                context.getSource().sendSuccess(() ->
                                Component.literal("§a已尝试执行重载命令"),
                        false
                );
            } catch (Exception e) {
                context.getSource().sendSuccess(() ->
                                Component.literal("§c重载失败: " + e.getMessage()),
                        false
                );
            }
        });
        return 1;
    }

    private static int toggleSampling(CommandContext<CommandSourceStack> context) {
        boolean newState = AutoReportConfig.toggleSampling();

        context.getSource().sendSuccess(() ->
                Component.literal(newState ?
                        "§a数据采样已启用" : "§c数据采样已禁用"), false);

        if (!newState) {
            context.getSource().sendSuccess(() ->
                    Component.literal("§6已自动生成最后一次数据dump并清空采样数据"), false);
        }

        // 显示当前状态
        String status = AutoReportConfig.getConfigSummary();
        context.getSource().sendSuccess(() ->
                Component.literal("§6当前状态: §7" + status), false);

        return 1;
    }
}