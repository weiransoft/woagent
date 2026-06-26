package com.weiransoft.woagent.common.exceptions;

/**
 * 错误代码枚举
 * 定义系统中所有的错误代码
 */
public enum ErrorCode {

    // 通用错误 (1000-1999)
    SUCCESS(1000, "操作成功"),
    UNKNOWN_ERROR(1001, "未知错误"),
    INVALID_PARAMETER(1002, "参数无效"),
    MISSING_PARAMETER(1003, "缺少必要参数"),
    INVALID_FORMAT(1004, "格式错误"),

    // 认证授权错误 (2000-2999)
    UNAUTHORIZED(2000, "未授权访问"),
    TOKEN_INVALID(2001, "Token 无效"),
    TOKEN_EXPIRED(2002, "Token 已过期"),
    USERNAME_OR_PASSWORD_ERROR(2003, "用户名或密码错误"),
    USER_NOT_FOUND(2004, "用户不存在"),
    PERMISSION_DENIED(2005, "权限不足"),
    ROLE_NOT_FOUND(2006, "角色不存在"),

    // 任务相关错误 (3000-3999)
    TASK_NOT_FOUND(3000, "任务不存在"),
    TASK_ALREADY_EXISTS(3001, "任务已存在"),
    TASK_STATUS_INVALID(3002, "任务状态无效"),
    TASK_DEPENDENCY_ERROR(3003, "任务依赖错误"),
    TASK_EXECUTION_FAILED(3004, "任务执行失败"),

    // 工作流相关错误 (4000-4999)
    WORKFLOW_NOT_FOUND(4000, "工作流不存在"),
    WORKFLOW_ALREADY_EXISTS(4001, "工作流已存在"),
    WORKFLOW_EXECUTION_FAILED(4002, "工作流执行失败"),
    WORKFLOW_NODE_NOT_FOUND(4003, "工作流节点不存在"),
    WORKFLOW_TEMPLATE_NOT_FOUND(4004, "工作流模板不存在"),

    // 审批相关错误 (5000-5999)
    APPROVAL_NOT_FOUND(5000, "审批不存在"),
    APPROVAL_ALREADY_APPROVED(5001, "审批已通过"),
    APPROVAL_ALREADY_REJECTED(5002, "审批已拒绝"),
    APPROVAL_EXPIRED(5003, "审批已过期"),
    APPROVAL_POLICY_NOT_FOUND(5004, "审批策略不存在"),

    // 工具相关错误 (6000-6999)
    TOOL_NOT_FOUND(6000, "工具不存在"),
    TOOL_EXECUTION_FAILED(6001, "工具执行失败"),
    TOOL_TIMEOUT(6002, "工具执行超时"),
    TOOL_PERMISSION_DENIED(6003, "工具权限不足"),

    // 记忆相关错误 (7000-7999)
    MEMORY_NOT_FOUND(7000, "记忆不存在"),
    MEMORY_STORAGE_FAILED(7001, "记忆存储失败"),
    MEMORY_RETRIEVAL_FAILED(7002, "记忆检索失败"),

    // 智能体相关错误 (8000-8999)
    AGENT_NOT_FOUND(8000, "智能体不存在"),
    AGENT_ALREADY_EXISTS(8001, "智能体已存在"),
    AGENT_EXECUTION_FAILED(8002, "智能体执行失败"),

    // 集群相关错误 (9000-9999)
    SWARM_NOT_FOUND(9000, "集群不存在"),
    SWARM_ALREADY_EXISTS(9001, "集群已存在"),
    SWARM_MEMBER_NOT_FOUND(9002, "集群成员不存在"),
    SWARM_MEMBER_ALREADY_EXISTS(9003, "集群成员已存在"),

    // 数据库错误 (10000-10999)
    DATABASE_ERROR(10000, "数据库错误"),
    DATABASE_CONNECTION_ERROR(10001, "数据库连接错误"),
    DATABASE_QUERY_ERROR(10002, "数据库查询错误"),
    DATABASE_UPDATE_ERROR(10003, "数据库更新错误"),
    DATABASE_DELETE_ERROR(10004, "数据库删除错误"),

    // 外部服务错误 (11000-11999)
    EXTERNAL_SERVICE_ERROR(11000, "外部服务错误"),
    LLM_SERVICE_ERROR(11001, "LLM 服务错误"),
    LLM_SERVICE_TIMEOUT(11002, "LLM 服务超时"),
    LLM_SERVICE_UNAVAILABLE(11003, "LLM 服务不可用"),

    // 系统错误 (12000-12999)
    SYSTEM_ERROR(12000, "系统错误"),
    SYSTEM_BUSY(12001, "系统繁忙"),
    SYSTEM_MAINTENANCE(12002, "系统维护中");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
