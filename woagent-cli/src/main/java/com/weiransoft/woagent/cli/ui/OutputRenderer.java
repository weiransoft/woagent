package com.weiransoft.woagent.cli.ui;

import com.weiransoft.woagent.business.swarm.ChatMessage;
import com.weiransoft.woagent.business.swarm.Swarm;
import com.weiransoft.woagent.business.skill.SkillManager.InstalledSkill;
import com.weiransoft.woagent.business.task.Task;

import java.util.List;

/**
 * 输出渲染器
 * CLI 独有 UI 组件
 *
 * 支持两种渲染模式：
 * 1. 普通模式 - 简洁的彩色输出
 * 2. Claude 风格模式 - 丰富的终端输出体验
 *
 * @since 1.0.0
 */
public class OutputRenderer {

    private static final String RESET = "\033[0m";
    private static final String RED = "\033[31m";
    private static final String GREEN = "\033[32m";
    private static final String YELLOW = "\033[33m";
    private static final String CYAN = "\033[36m";
    private static final String BOLD = "\033[1m";

    private boolean claudeStyleEnabled = true;

    /**
     * 启用/禁用 Claude 风格渲染
     */
    public void setClaudeStyleEnabled(boolean enabled) {
        this.claudeStyleEnabled = enabled;
    }

    /**
     * 渲染执行结果
     *
     * @param result 执行结果
     */
    public void renderResult(Object result) {
        if (result == null) {
            renderSuccess("操作成功");
            return;
        }

        if (result instanceof Task) {
            renderTask((Task) result);
        } else if (result instanceof List) {
            renderList((List<?>) result);
        } else if (result instanceof Swarm) {
            renderSwarm((Swarm) result);
        } else if (result instanceof ChatMessage) {
            renderChatMessage((ChatMessage) result);
        } else if (result instanceof String) {
            renderText((String) result);
        } else {
            renderGeneric(result);
        }
    }

    /**
     * 渲染 Claude 风格的响应结果
     * 支持 Markdown 渲染和代码高亮
     *
     * @param result 执行结果
     */
    public void renderClaudeStyleResult(Object result) {
        if (result == null) {
            renderSuccess("操作成功");
            return;
        }

        if (result instanceof String) {
            String text = (String) result;
            // 使用 ClaudeStyleRenderer 渲染 Markdown
            ClaudeStyleRenderer.renderMarkdown(text);
        } else {
            renderResult(result);
        }
    }

    /**
     * 渲染任务
     */
    public void renderTask(Task task) {
        println(BOLD + CYAN + "任务: " + RESET + task.getTitle());
        println("  ID: " + task.getId());
        println("  状态: " + task.getStatus());
        println("  优先级: " + task.getPriority());
        if (task.getDescription() != null) {
            println("  描述: " + task.getDescription());
        }
    }

    /**
     * 渲染 Swarm
     */
    public void renderSwarm(Swarm swarm) {
        println(BOLD + CYAN + "Swarm: " + RESET + swarm.getName());
        println("  ID: " + swarm.getSwarmId());
        if (swarm.getDescription() != null) {
            println("  描述: " + swarm.getDescription());
        }
        println("  成员数: " + swarm.getAgents().size());
    }

    /**
     * 渲染消息
     */
    public void renderChatMessage(ChatMessage message) {
        String sender = message.getAgentRole() + ":" + message.getSenderName();
        println(YELLOW + "[" + sender + "]" + RESET + " " + message.getContent());
    }

    /**
     * 渲染消息（简写）
     */
    public void renderMessage(ChatMessage message) {
        renderChatMessage(message);
    }

    /**
     * 渲染列表
     */
    public void renderList(List<?> items) {
        if (items == null || items.isEmpty()) {
            println("没有找到结果");
            return;
        }

        Object first = items.get(0);
        if (first instanceof Task) {
            renderTaskTable(castToTaskList(items));
        } else if (first instanceof Swarm) {
            renderSwarmTable(castToSwarmList(items));
        } else if (first instanceof InstalledSkill) {
            renderSkillTable(castToSkillList(items));
        } else {
            renderGenericTable(items);
        }
    }

    /**
     * 渲染任务表格
     */
    private void renderTaskTable(List<Task> tasks) {
        println();
        println(String.format("%-20s %-10s %-10s %s",
            "ID", "状态", "优先级", "标题"));
        println("--------------------------------------------------------------------------------");

        for (Task task : tasks) {
            String title = task.getTitle();
            if (title != null && title.length() > 40) {
                title = title.substring(0, 37) + "...";
            }
            println(String.format("%-20s %-10s %-10s %s",
                task.getId(),
                task.getStatus(),
                task.getPriority(),
                title));
        }
        println();
    }

    /**
     * 渲染 Swarm 表格
     */
    private void renderSwarmTable(List<Swarm> swarms) {
        println();
        println(String.format("%-20s %s", "ID", "名称"));
        println("--------------------------------------------------------------------------------");

        for (Swarm swarm : swarms) {
            String name = swarm.getName();
            if (name != null && name.length() > 50) {
                name = name.substring(0, 47) + "...";
            }
            println(String.format("%-20s %s", swarm.getSwarmId(), name));
        }
        println();
    }

    /**
     * 渲染技能表格
     */
    private void renderSkillTable(List<InstalledSkill> skills) {
        println();
        println(String.format("%-30s %s", "名称", "版本"));
        println("--------------------------------------------------------------------------------");

        for (InstalledSkill skill : skills) {
            println(String.format("%-30s %s", skill.getName(), skill.getVersion()));
        }
        println();
    }

    /**
     * 渲染通用表格
     */
    private void renderGenericTable(List<?> items) {
        println();
        for (Object item : items) {
            println("  - " + item.toString());
        }
        println();
    }

    /**
     * 渲染帮助信息
     */
    public void renderHelp() {
        println();
        println(BOLD + "WoAgent CLI 帮助" + RESET);
        println();
        println("=== 基础命令 ===");
        println("  help, ?          显示帮助信息");
        println("  exit, quit, bye  退出");
        println("  clear            清除屏幕");
        println();
        println("=== 任务命令 ===");
        println("  create task <标题>              创建任务");
        println("  list tasks                      列出任务");
        println("  task <id>                       查看任务详情");
        println();
        println("=== Swarm 命令 ===");
        println("  swarm create <name>             创建 Swarm");
        println("  swarm list                      列出 Swarm");
        println("  swarm chat <id> <msg>          向 Swarm 发送消息");
        println();
        println("=== 技能命令 ===");
        println("  skill list                      列出技能");
        println("  skill search <keyword>          搜索技能");
        println();
        println("=== 工作流命令 ===");
        println("  workflow list                   列出工作流");
        println("  workflow start <id>            启动工作流");
        println();
    }

    /**
     * 渲染思考中状态
     */
    public void renderThinking(String message) {
        System.out.print(CYAN + "⏳ " + RESET);
        System.out.print(message);
        System.out.print("...\r");
        System.out.flush();
    }

    /**
     * 渲染成功消息
     */
    public void renderSuccess(String message) {
        println(GREEN + "✓ " + RESET + message);
    }

    /**
     * 渲染错误消息
     */
    public void renderError(String message) {
        System.err.println(RED + "✗ " + RESET + message);
    }

    /**
     * 渲染警告消息
     */
    public void renderWarning(String message) {
        println(YELLOW + "⚠ " + RESET + message);
    }

    /**
     * 渲染信息消息
     */
    public void renderInfo(String message) {
        println(CYAN + "ℹ " + RESET + message);
    }

    /**
     * 渲染文本
     */
    public void renderText(String text) {
        println(text);
    }

    /**
     * 渲染通用对象
     */
    private void renderGeneric(Object obj) {
        println(obj.toString());
    }

    /**
     * 渲染执行时间
     */
    public void renderExecutionTime(long durationMs) {
        println(YELLOW + "  执行时间: " + durationMs + "ms" + RESET);
    }

    private void println() {
        System.out.println();
    }

    private void println(String s) {
        System.out.println(s);
    }

    @SuppressWarnings("unchecked")
    private List<Task> castToTaskList(List<?> list) {
        return (List<Task>) list;
    }

    @SuppressWarnings("unchecked")
    private List<Swarm> castToSwarmList(List<?> list) {
        return (List<Swarm>) list;
    }

    @SuppressWarnings("unchecked")
    private List<InstalledSkill> castToSkillList(List<?> list) {
        return (List<InstalledSkill>) list;
    }
}