package com.weiransoft.woagent.core.intent;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

/**
 * 意图类型枚举
 * 定义系统支持的所有意图类型
 * 
 * 每个意图类型包含：
 * - 类型名称：用于识别意图的唯一标识
 * - 描述：意图的功能描述
 * - 参数定义：该意图需要的参数列表
 * - 是否必需认证：执行该意图是否需要用户认证
 * 
 * @since 1.0.0
 */
public enum IntentType {
    
    // ==================== 任务管理意图 ====================
    /**
     * 创建任务
     * 用于创建新的任务项
     */
    CREATE_TASK("CREATE_TASK", "创建任务", 
        List.of("title", "description", "priority", "assignee"), 
        true),
    
    /**
     * 列出任务
     * 查看任务列表，支持分页和过滤
     */
    LIST_TASK("LIST_TASK", "列出任务", 
        List.of("limit", "offset", "status", "assignee"), 
        true),
    
    /**
     * 查看任务详情
     * 获取单个任务的详细信息
     */
    GET_TASK("GET_TASK", "查看任务详情", 
        List.of("taskId"), 
        true),
    
    /**
     * 更新任务
     * 更新任务的属性或状态
     */
    UPDATE_TASK("UPDATE_TASK", "更新任务", 
        List.of("taskId", "title", "description", "status", "priority"), 
        true),
    
    /**
     * 删除任务
     * 删除指定的任务
     */
    DELETE_TASK("DELETE_TASK", "删除任务", 
        List.of("taskId"), 
        true),
    
    /**
     * 完成任务
     * 将任务状态标记为已完成
     */
    COMPLETE_TASK("COMPLETE_TASK", "完成任务", 
        List.of("taskId"), 
        true),
    
    // ==================== 团队（Swarm）管理意图 ====================
    /**
     * 创建团队
     * 创建新的智能体团队
     */
    CREATE_SWARM("CREATE_SWARM", "创建团队", 
        List.of("name", "description", "members"), 
        true),
    
    /**
     * 列出团队
     * 查看团队列表
     */
    LIST_SWARM("LIST_SWARM", "列出团队", 
        List.of("limit", "offset"), 
        true),
    
    /**
     * 查看团队详情
     * 获取团队的详细信息和成员列表
     */
    GET_SWARM("GET_SWARM", "查看团队详情", 
        List.of("swarmId"), 
        true),
    
    /**
     * 团队对话
     * 向团队发送消息
     */
    SWARM_CHAT("SWARM_CHAT", "团队对话", 
        List.of("swarmId", "message"), 
        true),
    
    /**
     * 查看团队成员
     * 获取团队的成员列表
     */
    GET_SWARM_MEMBERS("GET_SWARM_MEMBERS", "查看团队成员", 
        List.of("swarmId"), 
        true),
    
    /**
     * 加入团队
     * 智能体加入指定团队
     */
    JOIN_SWARM("JOIN_SWARM", "加入团队", 
        List.of("swarmId", "agentId"), 
        true),
    
    /**
     * 离开团队
     * 智能体离开指定团队
     */
    LEAVE_SWARM("LEAVE_SWARM", "离开团队", 
        List.of("swarmId", "agentId"), 
        true),
    
    // ==================== 技能（Skill）管理意图 ====================
    /**
     * 列出技能
     * 查看已安装的技能列表
     */
    SKILL_LIST("SKILL_LIST", "列出技能", 
        List.of("limit", "offset", "category"), 
        true),
    
    /**
     * 搜索技能
     * 根据关键词搜索技能
     */
    SKILL_SEARCH("SKILL_SEARCH", "搜索技能", 
        List.of("keyword", "limit"), 
        true),
    
    /**
     * 执行技能
     * 执行指定的技能
     */
    EXECUTE_SKILL("EXECUTE_SKILL", "执行技能", 
        List.of("skillName", "parameters"), 
        true),
    
    /**
     * 安装技能
     * 安装新的技能
     */
    INSTALL_SKILL("INSTALL_SKILL", "安装技能", 
        List.of("skillName", "version", "source"), 
        true),
    
    /**
     * 卸载技能
     * 卸载已安装的技能
     */
    UNINSTALL_SKILL("UNINSTALL_SKILL", "卸载技能", 
        List.of("skillName"), 
        true),
    
    // ==================== 工作流（Workflow）管理意图 ====================
    /**
     * 列出工作流
     * 查看可用的工作流列表
     */
    WORKFLOW_LIST("WORKFLOW_LIST", "列出工作流", 
        List.of("limit", "offset", "status"), 
        true),
    
    /**
     * 启动工作流
     * 启动指定的工作流
     */
    WORKFLOW_START("WORKFLOW_START", "启动工作流", 
        List.of("workflowId", "parameters"), 
        true),
    
    /**
     * 查看工作流详情
     * 获取工作流的详细信息
     */
    WORKFLOW_GET("WORKFLOW_GET", "查看工作流详情", 
        List.of("workflowId"), 
        true),
    
    /**
     * 删除工作流
     * 删除指定的工作流
     */
    WORKFLOW_DELETE("WORKFLOW_DELETE", "删除工作流", 
        List.of("workflowId"), 
        true),
    
    /**
     * 停止工作流
     * 停止正在运行的工作流
     */
    WORKFLOW_STOP("WORKFLOW_STOP", "停止工作流", 
        List.of("workflowId"), 
        true),
    
    // ==================== 工具（Tool）管理意图 ====================
    /**
     * 列出工具
     * 查看可用的工具列表
     */
    TOOL_LIST("TOOL_LIST", "列出工具", 
        List.of("limit", "offset", "category"), 
        true),
    
    /**
     * 搜索工具
     * 根据关键词搜索工具
     */
    TOOL_SEARCH("TOOL_SEARCH", "搜索工具", 
        List.of("keyword", "limit"), 
        true),
    
    /**
     * 查看工具详情
     * 获取工具的详细信息
     */
    GET_TOOL("GET_TOOL", "查看工具详情", 
        List.of("toolName"), 
        true),
    
    /**
     * 执行工具
     * 执行指定的工具
     */
    EXECUTE_TOOL("EXECUTE_TOOL", "执行工具", 
        List.of("toolName", "parameters"), 
        true),
    
    // ==================== 搜索和查询意图 ====================
    /**
     * 联网搜索
     * 使用搜索引擎查询实时信息
     */
    WEB_SEARCH("WEB_SEARCH", "联网搜索", 
        List.of("query", "limit"), 
        false),
    
    /**
     * 一般搜索
     * 在系统内进行搜索
     */
    SEARCH("SEARCH", "一般搜索", 
        List.of("query", "scope", "limit"), 
        true),
    
    // ==================== 系统意图 ====================
    /**
     * 帮助
     * 显示帮助信息
     */
    HELP("HELP", "帮助", 
        List.of("command"), 
        false),
    
    /**
     * 退出
     * 退出当前会话或系统
     */
    EXIT("EXIT", "退出", 
        Collections.emptyList(), 
        false),
    
    /**
     * 清除
     * 清除屏幕或上下文
     */
    CLEAR("CLEAR", "清除", 
        Collections.emptyList(), 
        false),
    
    /**
     * 一般对话
     * 无法识别的意图时的默认类型
     */
    GENERAL("GENERAL", "一般对话", 
        List.of("query"), 
        false),
    
    /**
     * 未知意图
     * 表示无法理解的输入
     */
    UNKNOWN("UNKNOWN", "未知意图", 
        List.of("query"), 
        false);
    
    /** 意图类型名称 */
    private final String name;
    
    /** 意图描述 */
    private final String description;
    
    /** 支持的参数列表 */
    private final List<String> parameters;
    
    /** 是否需要认证 */
    private final boolean requiresAuthentication;
    
    /** 意图类型缓存（名称 -> 枚举） */
    private static final Map<String, IntentType> CACHE = new HashMap<>();
    
    static {
        // 初始化缓存
        for (IntentType type : IntentType.values()) {
            CACHE.put(type.name, type);
        }
    }
    
    /**
     * 构造函数
     * 
     * @param name 类型名称
     * @param description 类型描述
     * @param parameters 参数列表
     * @param requiresAuthentication 是否需要认证
     */
    IntentType(String name, String description, List<String> parameters, boolean requiresAuthentication) {
        this.name = name;
        this.description = description;
        this.parameters = Collections.unmodifiableList(parameters != null ? parameters : Collections.emptyList());
        this.requiresAuthentication = requiresAuthentication;
    }
    
    /**
     * 获取类型名称
     * 
     * @return 类型名称
     */
    public String getName() {
        return name;
    }
    
    /**
     * 获取类型描述
     * 
     * @return 类型描述
     */
    public String getDescription() {
        return description;
    }
    
    /**
     * 获取参数列表
     * 
     * @return 参数列表
     */
    public List<String> getParameters() {
        return parameters;
    }
    
    /**
     * 判断是否需要认证
     * 
     * @return 是否需要认证
     */
    public boolean requiresAuthentication() {
        return requiresAuthentication;
    }
    
    /**
     * 根据名称获取意图类型
     * 
     * @param name 类型名称
     * @return 意图类型，如果不存在则返回 null
     */
    public static IntentType fromName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return null;
        }
        return CACHE.get(name.trim().toUpperCase());
    }
    
    /**
     * 根据名称获取意图类型（带默认值）
     * 
     * @param name 类型名称
     * @param defaultValue 默认值
     * @return 意图类型，如果不存在则返回默认值
     */
    public static IntentType fromNameOrDefault(String name, IntentType defaultValue) {
        IntentType type = fromName(name);
        return type != null ? type : defaultValue;
    }
    
    /**
     * 判断给定的名称是否是有效的意图类型
     * 
     * @param name 类型名称
     * @return 是否有效
     */
    public static boolean isValid(String name) {
        return fromName(name) != null;
    }
    
    /**
     * 获取所有支持的意图类型名称
     * 
     * @return 类型名称列表
     */
    public static List<String> getAllNames() {
        List<String> names = new java.util.ArrayList<>();
        for (IntentType type : IntentType.values()) {
            names.add(type.name);
        }
        return Collections.unmodifiableList(names);
    }
    
    /**
     * 获取所有需要认证的意图类型
     * 
     * @return 需要认证的意图类型列表
     */
    public static List<IntentType> getAuthenticatedTypes() {
        List<IntentType> types = new java.util.ArrayList<>();
        for (IntentType type : IntentType.values()) {
            if (type.requiresAuthentication) {
                types.add(type);
            }
        }
        return Collections.unmodifiableList(types);
    }
    
    /**
     * 获取所有不需要认证的意图类型
     * 
     * @return 不需要认证的意图类型列表
     */
    public static List<IntentType> getPublicTypes() {
        List<IntentType> types = new java.util.ArrayList<>();
        for (IntentType type : IntentType.values()) {
            if (!type.requiresAuthentication) {
                types.add(type);
            }
        }
        return Collections.unmodifiableList(types);
    }
    
    /**
     * 判断该意图类型是否支持指定的参数
     * 
     * @param parameterName 参数名
     * @return 是否支持
     */
    public boolean supportsParameter(String parameterName) {
        return parameters.contains(parameterName);
    }
    
    @Override
    public String toString() {
        return String.format("%s(%s)", name, description);
    }
}
