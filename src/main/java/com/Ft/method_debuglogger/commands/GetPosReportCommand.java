package com.Ft.method_debuglogger.commands;

import com.Ft.method_debuglogger.util.AutoReportConfig;
import com.Ft.method_debuglogger.util.ReportGenerator;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.util.Map;

public class GetPosReportCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("getposreport")
                .requires(source -> source.hasPermission(2))
                .executes(GetPosReportCommand::showHelp)
                .executes(GetPosReportCommand::showHelp)
                // 添加缺失的命令注册
                .then(Commands.literal("on")
                        .executes(GetPosReportCommand::enableAllReports)
                )
                .then(Commands.literal("off")
                        .executes(GetPosReportCommand::disableAllReports)
                )
                .then(Commands.literal("sampling")
                        .executes(GetPosReportCommand::toggleSampling)
                        .then(Commands.literal("on")
                                .executes(GetPosReportCommand::enableSampling)
                        )
                        .then(Commands.literal("off")
                                .executes(GetPosReportCommand::disableSampling)
                        )
                        .then(Commands.literal("status")
                                .executes(GetPosReportCommand::showSamplingStatus)
                        )
                )
                .then(Commands.literal("full")
                        .executes(GetPosReportCommand::showFullReport)
                )
                .then(Commands.literal("ingame")
                        .executes(GetPosReportCommand::showInGameReport)
                )
                .then(Commands.literal("dump")
                        .executes(GetPosReportCommand::generateDumpReport)
                )
                .then(Commands.literal("reset")
                        .executes(GetPosReportCommand::resetStats)
                )
                .then(Commands.literal("stats")
                        .executes(GetPosReportCommand::showStats)
                )
                .then(Commands.literal("debug")
                        .executes(GetPosReportCommand::showDebugInfo)
                )
                .then(Commands.literal("autoreport")
                        .executes(GetPosReportCommand::showAutoReportHelp)
                        .then(Commands.literal("enable")
                                .executes(GetPosReportCommand::enableAutoReport)
                        )
                        .then(Commands.literal("disable")
                                .executes(GetPosReportCommand::disableAutoReport)
                        )
                        .then(Commands.literal("toggle")
                                .executes(GetPosReportCommand::toggleAutoReport)
                        )
                        .then(Commands.literal("blocks")
                                .then(Commands.literal("on")
                                        .executes(GetPosReportCommand::enableBlockReport)
                                )
                                .then(Commands.literal("off")
                                        .executes(GetPosReportCommand::disableBlockReport)
                                )
                        )
                        .then(Commands.literal("chunks")
                                .then(Commands.literal("on")
                                        .executes(GetPosReportCommand::enableChunkReport)
                                )
                                .then(Commands.literal("off")
                                        .executes(GetPosReportCommand::disableChunkReport)
                                )
                        )
                        .then(Commands.literal("chat")
                                .then(Commands.literal("on")
                                        .executes(GetPosReportCommand::enableChatNotifications)
                                )
                                .then(Commands.literal("off")
                                        .executes(GetPosReportCommand::disableChatNotifications)
                                )
                        )
                        .then(Commands.literal("interval")
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(10, 3600))
                                        .executes(GetPosReportCommand::setReportInterval)
                                )
                        )
                        .then(Commands.literal("status")
                                .executes(GetPosReportCommand::showAutoReportStatus)
                        )
                        .then(Commands.literal("trigger")
                                .executes(GetPosReportCommand::triggerAutoReport)
                        )
                        .then(Commands.literal("reset-timers")
                                .executes(GetPosReportCommand::resetReportTimers)
                        )
                )
        );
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

        return showSamplingStatus(context);
    }

    private static int enableSampling(CommandContext<CommandSourceStack> context) {
        AutoReportConfig.enableSampling();

        context.getSource().sendSuccess(() ->
                Component.literal("§a数据采样已启用"), false);

        return showSamplingStatus(context);
    }

    private static int disableSampling(CommandContext<CommandSourceStack> context) {
        AutoReportConfig.disableSampling();

        context.getSource().sendSuccess(() ->
                Component.literal("§c数据采样已禁用"), false);

        context.getSource().sendSuccess(() ->
                Component.literal("§6已自动生成最后一次数据dump并清空采样数据"), false);

        return showSamplingStatus(context);
    }

    private static int showSamplingStatus(CommandContext<CommandSourceStack> context) {
        boolean isSamplingEnabled = AutoReportConfig.isSamplingEnabled();

        context.getSource().sendSuccess(() ->
                Component.literal("§6数据采样状态: " +
                        (isSamplingEnabled ? "§a启用" : "§c禁用") + "\n" +
                        "§7采样总开关控制所有数据收集功能\n" +
                        "§7关闭时会自动dump当前数据并清空"), false);

        return 1;
    }


    private static int showHelp(CommandContext<CommandSourceStack> context) {
        boolean isSamplingEnabled = AutoReportConfig.isSamplingEnabled();
        boolean isAutoReportEnabled = AutoReportConfig.isAutoReportEnabled();

        context.getSource().sendSuccess(() ->
                        Component.literal("§6GetPos 报告命令 §7[采样: " +
                                (isSamplingEnabled ? "§aON" : "§cOFF") +
                                " | 自动报告: " + (isAutoReportEnabled ? "§aON" : "§cOFF") + "§7]\n" +
                                "§7/getposreport sampling §f- 切换采样开关\n" +
                                "§7/getposreport sampling on §f- 开启采样\n" +
                                "§7/getposreport sampling off §f- 关闭采样\n" +
                                "§7/getposreport sampling status §f- 显示采样状态\n" +
                                "§7/getposreport on §f- 开启所有功能\n" +
                                "§7/getposreport off §f- 关闭所有功能\n" +
                                "§7/getposreport full §f- 显示完整控制台报告\n" +
                                "§7/getposreport ingame §f- 显示游戏内报告\n" +
                                "§7/getposreport dump §f- 生成并保存dump报告\n" +
                                "§7/getposreport reset §f- 重置所有统计\n" +
                                "§7/getposreport stats §f- 显示统计摘要\n" +
                                "§7/getposreport debug §f- 显示调试信息\n" +
                                "§7/getposreport autoreport §f- 自动报告配置"),
                false
        );
        return 1;
    }

    private static int showFullReport(CommandContext<CommandSourceStack> context) {
        if (!AutoReportConfig.isSamplingEnabled()) {
            context.getSource().sendSuccess(() ->
                    Component.literal("§c错误: 数据采样未启用，请先使用 /getposreport sampling on 启用采样"), false);
            return 0;
        }

        String report = ReportGenerator.generateFullConsoleReport();
        // 发送到控制台
        System.out.println(report);
        context.getSource().sendSuccess(() ->
                        Component.literal("§a已生成完整报告，请查看服务器控制台"),
                false
        );
        return 1;
    }

    private static int showInGameReport(CommandContext<CommandSourceStack> context) {
        if (!AutoReportConfig.isSamplingEnabled()) {
            context.getSource().sendSuccess(() ->
                    Component.literal("§c错误: 数据采样未启用，请先使用 /getposreport sampling on 启用采样"), false);
            return 0;
        }
        String report = ReportGenerator.generateInGameReport();
        context.getSource().sendSuccess(() ->
                        Component.literal(report),
                false
        );
        return 1;
    }

    private static int generateDumpReport(CommandContext<CommandSourceStack> context) {
        if (!AutoReportConfig.isSamplingEnabled()) {
            context.getSource().sendSuccess(() ->
                    Component.literal("§c错误: 数据采样未启用，无法生成dump报告"), false);
            return 0;
        }
        ReportGenerator.generateDumpReport();
        context.getSource().sendSuccess(() ->
                Component.literal("§a已生成dump报告"), false);
        return 1;
    }

    private static int resetStats(CommandContext<CommandSourceStack> context) {
        if (!AutoReportConfig.isSamplingEnabled()) {
            context.getSource().sendSuccess(() ->
                    Component.literal("§c错误: 数据采样未启用，无法重置统计"), false);
            return 0;
        }
        ReportGenerator.resetStatistics();
        context.getSource().sendSuccess(() ->
                        Component.literal("§a已重置所有统计数据"),
                false
        );
        return 1;
    }

    private static int showStats(CommandContext<CommandSourceStack> context) {
        if (!AutoReportConfig.isSamplingEnabled()) {
            context.getSource().sendSuccess(() ->
                    Component.literal("§c错误: 数据采样未启用，无统计数据可显示"), false);
            return 0;
        }

        Map<String, Object> stats = ReportGenerator.getCurrentStats();

        try {
            // 安全获取并转换数值
            long totalCalls = ((Number) stats.get("totalCalls")).longValue();
            long positionCount = ((Number) stats.get("positionCount")).longValue();
            int collectionTimeSeconds = ((Number) stats.get("collectionTimeSeconds")).intValue();

            context.getSource().sendSuccess(() ->
                            Component.literal(String.format("§6GetPos 数计摘要:\n" +
                                            "§7总调用次数: §f%,d\n" +
                                            "§7监控位置数: §f%,d\n" +
                                            "§7数据收集时间: §f%d秒",
                                    totalCalls,
                                    positionCount,
                                    collectionTimeSeconds)),
                    false
            );
            return 1;
        } catch (Exception e) {
            context.getSource().sendSuccess(() ->
                    Component.literal("§c获取统计数据时发生错误: " + e.getMessage()), false);
            return 0;
        }
    }

    private static int showDebugInfo(CommandContext<CommandSourceStack> context) {
        boolean isSamplingEnabled = AutoReportConfig.isSamplingEnabled();
        boolean isAutoReportEnabled = AutoReportConfig.isAutoReportEnabled();
        context.getSource().sendSuccess(() ->
                        Component.literal("§6GetPos 调试信息:\n" +
                                "§7采样状态: " + (isSamplingEnabled ? "§a启用" : "§c禁用") + "\n" +
                                "§7监控目标: §fLevelChunk$BoundTickingBlockEntity.getPos()\n" +
                                "§7监控频率: §f" + (isSamplingEnabled ? "实时监控所有调用" : "采样已禁用") + "\n" +
                                "§7自动报告: " + (isAutoReportEnabled ? "§a启用" : "§c禁用") + "\n" +
                                "§7报告间隔: §f" + AutoReportConfig.getReportInterval() + "秒\n" +
                                "§7区块状态检测: §f强制加载 > 普通强加载 > 弱加载 > 未加载但在内存中 > 未加载且不在内存中\n" +
                                "§7游戏内显示: §f前50个方块 + 前30个区块"),
                false
        );
        return 1;
    }

    private static int enableAllReports(CommandContext<CommandSourceStack> context) {
        AutoReportConfig.enableSampling(); // 先启用采样
        AutoReportConfig.setAutoReportEnabled(true);
        AutoReportConfig.setAutoBlockReport(true);
        AutoReportConfig.setAutoChunkReport(true);
        AutoReportConfig.setChatNotificationsEnabled(true);

        context.getSource().sendSuccess(() ->
                Component.literal("§a已启用所有报告功能（包括数据采样）"), false);

        return showAutoReportStatus(context);
    }

    private static int disableAllReports(CommandContext<CommandSourceStack> context) {
        AutoReportConfig.disableSampling(); // 禁用采样（会自动dump和清空数据）

        context.getSource().sendSuccess(() ->
                Component.literal("§c已禁用所有报告功能（包括数据采样）"), false);

        return showAutoReportStatus(context);
    }
    // ===== 自动报告命令 =====

    private static int showAutoReportHelp(CommandContext<CommandSourceStack> context) {
        context.getSource().sendSuccess(() ->
                        Component.literal("§6自动报告命令:\n" +
                                "§7/getposreport autoreport enable §f- 启用自动报告\n" +
                                "§7/getposreport autoreport disable §f- 禁用自动报告\n" +
                                "§7/getposreport autoreport toggle §f- 切换自动报告状态\n" +
                                "§7/getposreport autoreport blocks on §f- 启用方块报告\n" +
                                "§7/getposreport autoreport blocks off §f- 禁用方块报告\n" +
                                "§7/getposreport autoreport chunks on §f- 启用区块报告\n" +
                                "§7/getposreport autoreport chunks off §f- 禁用区块报告\n" +
                                "§7/getposreport autoreport chat on §f- 启用游戏内通知\n" +
                                "§7/getposreport autoreport chat off §f- 禁用游戏内通知\n" +
                                "§7/getposreport autoreport interval <秒> §f- 设置报告间隔\n" +
                                "§7/getposreport autoreport status §f- 显示当前状态\n" +
                                "§7/getposreport autoreport trigger §f- 手动触发报告\n" +
                                "§7/getposreport autoreport reset-timers §f- 重置报告计时器"),
                false
        );
        return 1;
    }

    private static int enableAutoReport(CommandContext<CommandSourceStack> context) {
        if (!AutoReportConfig.isSamplingEnabled()) {
            context.getSource().sendSuccess(() ->
                    Component.literal("§c错误: 请先启用数据采样 /getposreport sampling on"), false);
            return 0;
        }
        AutoReportConfig.setAutoReportEnabled(true);
        context.getSource().sendSuccess(() ->
                        Component.literal("§a自动报告已启用"),
                 false
        );
        return showAutoReportStatus(context);
    }

    private static int disableAutoReport(CommandContext<CommandSourceStack> context) {
        AutoReportConfig.setAutoReportEnabled(false);
        context.getSource().sendSuccess(() ->
                        Component.literal("§c自动报告已禁用"),
                false
        );
        return showAutoReportStatus(context);
    }

    private static int toggleAutoReport(CommandContext<CommandSourceStack> context) {
        boolean newState = !AutoReportConfig.isAutoReportEnabled();
        AutoReportConfig.setAutoReportEnabled(newState);

        context.getSource().sendSuccess(() ->
                Component.literal(newState ? "§a自动报告已启用" : "§c自动报告已禁用"), false);

        return showAutoReportStatus(context);
    }

    private static int enableBlockReport(CommandContext<CommandSourceStack> context) {
        if (!AutoReportConfig.isSamplingEnabled()) {
            context.getSource().sendSuccess(() ->
                    Component.literal("§c错误: 请先启用数据采样 /getposreport sampling on"), false);
            return 0;
        }
        AutoReportConfig.setAutoBlockReport(true);
        context.getSource().sendSuccess(() ->
                        Component.literal("§a方块自动报告已启用"),
                false
        );
        return showAutoReportStatus(context);
    }

    private static int disableBlockReport(CommandContext<CommandSourceStack> context) {
        AutoReportConfig.setAutoBlockReport(false);
        context.getSource().sendSuccess(() ->
                        Component.literal("§c方块自动报告已禁用"),
                false
        );
        return showAutoReportStatus(context);
    }

    private static int enableChunkReport(CommandContext<CommandSourceStack> context) {
        if (!AutoReportConfig.isSamplingEnabled()) {
            context.getSource().sendSuccess(() ->
                    Component.literal("§c错误: 请先启用数据采样 /getposreport sampling on"), false);
            return 0;
        }
        AutoReportConfig.setAutoChunkReport(true);
        context.getSource().sendSuccess(() ->
                        Component.literal("§a区块自动报告已启用"),
                false
        );
        return showAutoReportStatus(context);
    }

    private static int disableChunkReport(CommandContext<CommandSourceStack> context) {
        AutoReportConfig.setAutoChunkReport(false);
        context.getSource().sendSuccess(() ->
                        Component.literal("§c区块自动报告已禁用"),
                false
        );
        return showAutoReportStatus(context);
    }

    private static int enableChatNotifications(CommandContext<CommandSourceStack> context) {
        AutoReportConfig.setChatNotificationsEnabled(true);
        context.getSource().sendSuccess(() ->
                        Component.literal("§a游戏内通知已启用"),
                false
        );
        return showAutoReportStatus(context);
    }

    private static int disableChatNotifications(CommandContext<CommandSourceStack> context) {
        AutoReportConfig.setChatNotificationsEnabled(false);
        context.getSource().sendSuccess(() ->
                        Component.literal("§c游戏内通知已禁用"),
                false
        );
        return showAutoReportStatus(context);
    }

    private static int setReportInterval(CommandContext<CommandSourceStack> context) {
        int seconds = IntegerArgumentType.getInteger(context, "seconds");
        AutoReportConfig.setReportInterval(seconds);
        context.getSource().sendSuccess(() ->
                        Component.literal("§a报告间隔已设置为 " + seconds + " 秒"),
                false
        );
        return showAutoReportStatus(context);
    }

    private static int showAutoReportStatus(CommandContext<CommandSourceStack> context) {
        String status = AutoReportConfig.getConfigSummary();
        context.getSource().sendSuccess(() ->
                        Component.literal("§6自动报告状态:\n§7" + status),
                false
        );
        return 1;
    }

    private static int triggerAutoReport(CommandContext<CommandSourceStack> context) {
        // 手动触发自动报告
        ReportGenerator.generateAutoBlockReport();
        ReportGenerator.generateAutoChunkReport();

        context.getSource().sendSuccess(() ->
                        Component.literal("§a已手动触发自动报告生成"),
                false
        );
        return showAutoReportStatus(context);
    }

    private static int resetReportTimers(CommandContext<CommandSourceStack> context) {
        AutoReportConfig.resetReportTimers();
        context.getSource().sendSuccess(() ->
                        Component.literal("§a已重置报告计时器"),
                false
        );
        return showAutoReportStatus(context);
    }
}