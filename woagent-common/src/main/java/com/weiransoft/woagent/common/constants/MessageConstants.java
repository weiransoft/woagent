package com.weiransoft.woagent.common.constants;

/**
 * 国际化消息键常量类
 * 
 * 统一管理所有国际化消息的键常量，避免在代码中硬编码消息键字符串。
 * 使用常量可以提高代码的可维护性和可读性，IDE 可以提供自动补全和重构支持。
 * 
 * 命名规范：
 * - 按业务模块分组，使用模块名前缀
 * - 使用下划线分隔单词
 * - 常量值对应 messages.properties 中的键名
 * 
 * 使用示例：
 * <pre>
 *     // 使用常量获取国际化消息
 *     String msg = I18nUtil.getMessage(MessageConstants.AGENT_CREATED);
 *     
 *     // 使用常量获取带参数的消息
 *     String msg = I18nUtil.getMessage(MessageConstants.AGENT_NOT_FOUND, agentId);
 * </pre>
 * 
 * 与 messages.properties 的对应关系：
 * - 常量名 AGENT_CREATED 对应键 "agent.created"
 * - 常量名 SWARM_NOT_FOUND 对应键 "swarm.not_found"
 * 
 * @author woagent
 * @version 1.0
 * @since 2024-01-01
 */
public final class MessageConstants {

    /**
     * 私有构造器，防止实例化
     * 此类仅作为常量容器使用
     */
    private MessageConstants() {
        throw new UnsupportedOperationException("常量类不允许实例化");
    }

    // ======================== 通用消息 ========================

    /** 操作成功 */
    public static final String COMMON_SUCCESS = "common.success";
    /** 操作失败 */
    public static final String COMMON_FAILURE = "common.failure";
    /** 系统错误 */
    public static final String COMMON_ERROR = "common.error";
    /** 资源不存在 */
    public static final String COMMON_NOT_FOUND = "common.not_found";
    /** 未授权访问 */
    public static final String COMMON_UNAUTHORIZED = "common.unauthorized";
    /** 禁止访问 */
    public static final String COMMON_FORBIDDEN = "common.forbidden";
    /** 请求参数错误 */
    public static final String COMMON_BAD_REQUEST = "common.bad_request";
    /** 服务器内部错误 */
    public static final String COMMON_INTERNAL_ERROR = "common.internal_error";
    /** 服务不可用 */
    public static final String COMMON_SERVICE_UNAVAILABLE = "common.service_unavailable";
    /** 请求超时 */
    public static final String COMMON_TIMEOUT = "common.timeout";
    /** 资源已存在 */
    public static final String COMMON_DUPLICATE = "common.duplicate";
    /** 验证失败 */
    public static final String COMMON_VALIDATION_FAILED = "common.validation_failed";
    /** 缺少必需参数 */
    public static final String COMMON_PARAMETER_MISSING = "common.parameter_missing";
    /** 参数值无效 */
    public static final String COMMON_PARAMETER_INVALID = "common.parameter_invalid";
    /** 参数类型不匹配 */
    public static final String COMMON_PARAMETER_TYPE_MISMATCH = "common.parameter_type_mismatch";
    /** 请求体无效 */
    public static final String COMMON_REQUEST_BODY_INVALID = "common.request_body_invalid";
    /** 非法参数 */
    public static final String COMMON_ILLEGAL_ARGUMENT = "common.illegal_argument";
    /** 非法状态 */
    public static final String COMMON_ILLEGAL_STATE = "common.illegal_state";
    /** 空指针错误 */
    public static final String COMMON_NULL_POINTER = "common.null_pointer";
    /** 运行时错误 */
    public static final String COMMON_RUNTIME_ERROR = "common.runtime_error";
    /** 未知错误 */
    public static final String COMMON_UNKNOWN_ERROR = "common.unknown_error";

    // ======================== 认证授权消息 ========================

    /** 登录成功 */
    public static final String AUTH_LOGIN_SUCCESS = "auth.login_success";
    /** 登录失败 */
    public static final String AUTH_LOGIN_FAILED = "auth.login_failed";
    /** 登出成功 */
    public static final String AUTH_LOGOUT_SUCCESS = "auth.logout_success";
    /** 令牌无效 */
    public static final String AUTH_TOKEN_INVALID = "auth.token_invalid";
    /** 令牌已过期 */
    public static final String AUTH_TOKEN_EXPIRED = "auth.token_expired";
    /** 缺少认证令牌 */
    public static final String AUTH_TOKEN_MISSING = "auth.token_missing";
    /** 权限不足 */
    public static final String AUTH_PERMISSION_DENIED = "auth.permission_denied";
    /** 用户名或密码错误 */
    public static final String AUTH_USERNAME_OR_PASSWORD_ERROR = "auth.username_or_password_error";
    /** 用户不存在 */
    public static final String AUTH_USER_NOT_FOUND = "auth.user_not_found";
    /** 角色不存在 */
    public static final String AUTH_ROLE_NOT_FOUND = "auth.role_not_found";
    /** 访问被拒绝 */
    public static final String AUTH_ACCESS_DENIED = "auth.access_denied";
    /** 需要认证 */
    public static final String AUTH_UNAUTHORIZED = "auth.unauthorized";

    // ======================== 智能体消息 ========================

    /** 智能体创建成功 */
    public static final String AGENT_CREATED = "agent.created";
    /** 智能体更新成功 */
    public static final String AGENT_UPDATED = "agent.updated";
    /** 智能体删除成功 */
    public static final String AGENT_DELETED = "agent.deleted";
    /** 智能体不存在 */
    public static final String AGENT_NOT_FOUND = "agent.not_found";
    /** 智能体已存在 */
    public static final String AGENT_ALREADY_EXISTS = "agent.already_exists";
    /** 智能体执行失败 */
    public static final String AGENT_EXECUTION_FAILED = "agent.execution_failed";
    /** 智能体状态更新成功 */
    public static final String AGENT_STATUS_UPDATED = "agent.status_updated";
    /** 智能体配置保存成功 */
    public static final String AGENT_CONFIGURATION_SAVED = "agent.configuration_saved";

    // ======================== 协作组消息 ========================

    /** 协作组创建成功 */
    public static final String SWARM_CREATED = "swarm.created";
    /** 协作组更新成功 */
    public static final String SWARM_UPDATED = "swarm.updated";
    /** 协作组删除成功 */
    public static final String SWARM_DELETED = "swarm.deleted";
    /** 协作组不存在 */
    public static final String SWARM_NOT_FOUND = "swarm.not_found";
    /** 协作组已存在 */
    public static final String SWARM_ALREADY_EXISTS = "swarm.already_exists";
    /** 协作组成员不存在 */
    public static final String SWARM_MEMBER_NOT_FOUND = "swarm.member_not_found";
    /** 协作组成员已存在 */
    public static final String SWARM_MEMBER_ALREADY_EXISTS = "swarm.member_already_exists";
    /** 协作组成员添加成功 */
    public static final String SWARM_MEMBER_ADDED = "swarm.member_added";
    /** 协作组成员移除成功 */
    public static final String SWARM_MEMBER_REMOVED = "swarm.member_removed";
    /** 协作组执行已启动 */
    public static final String SWARM_EXECUTION_STARTED = "swarm.execution_started";
    /** 协作组执行完成 */
    public static final String SWARM_EXECUTION_COMPLETED = "swarm.execution_completed";
    /** 协作组执行失败 */
    public static final String SWARM_EXECUTION_FAILED = "swarm.execution_failed";

    // ======================== 任务消息 ========================

    /** 任务创建成功 */
    public static final String TASK_CREATED = "task.created";
    /** 任务更新成功 */
    public static final String TASK_UPDATED = "task.updated";
    /** 任务删除成功 */
    public static final String TASK_DELETED = "task.deleted";
    /** 任务不存在 */
    public static final String TASK_NOT_FOUND = "task.not_found";
    /** 任务已存在 */
    public static final String TASK_ALREADY_EXISTS = "task.already_exists";
    /** 任务状态无效 */
    public static final String TASK_STATUS_INVALID = "task.status_invalid";
    /** 任务依赖错误 */
    public static final String TASK_DEPENDENCY_ERROR = "task.dependency_error";
    /** 任务执行失败 */
    public static final String TASK_EXECUTION_FAILED = "task.execution_failed";
    /** 任务执行完成 */
    public static final String TASK_EXECUTION_COMPLETED = "task.execution_completed";
    /** 任务已取消 */
    public static final String TASK_CANCELLED = "task.cancelled";

    // ======================== 工作流消息 ========================

    /** 工作流创建成功 */
    public static final String WORKFLOW_CREATED = "workflow.created";
    /** 工作流更新成功 */
    public static final String WORKFLOW_UPDATED = "workflow.updated";
    /** 工作流删除成功 */
    public static final String WORKFLOW_DELETED = "workflow.deleted";
    /** 工作流不存在 */
    public static final String WORKFLOW_NOT_FOUND = "workflow.not_found";
    /** 工作流已存在 */
    public static final String WORKFLOW_ALREADY_EXISTS = "workflow.already_exists";
    /** 工作流执行失败 */
    public static final String WORKFLOW_EXECUTION_FAILED = "workflow.execution_failed";
    /** 工作流执行完成 */
    public static final String WORKFLOW_EXECUTION_COMPLETED = "workflow.execution_completed";
    /** 工作流节点不存在 */
    public static final String WORKFLOW_NODE_NOT_FOUND = "workflow.node_not_found";
    /** 工作流模板不存在 */
    public static final String WORKFLOW_TEMPLATE_NOT_FOUND = "workflow.template_not_found";

    // ======================== 审批消息 ========================

    /** 审批创建成功 */
    public static final String APPROVAL_CREATED = "approval.created";
    /** 审批已通过 */
    public static final String APPROVAL_APPROVED = "approval.approved";
    /** 审批已拒绝 */
    public static final String APPROVAL_REJECTED = "approval.rejected";
    /** 审批不存在 */
    public static final String APPROVAL_NOT_FOUND = "approval.not_found";
    /** 审批已通过（重复操作） */
    public static final String APPROVAL_ALREADY_APPROVED = "approval.already_approved";
    /** 审批已拒绝（重复操作） */
    public static final String APPROVAL_ALREADY_REJECTED = "approval.already_rejected";
    /** 审批已过期 */
    public static final String APPROVAL_EXPIRED = "approval.expired";
    /** 审批策略不存在 */
    public static final String APPROVAL_POLICY_NOT_FOUND = "approval.policy_not_found";

    // ======================== 工具消息 ========================

    /** 工具执行成功 */
    public static final String TOOL_EXECUTION_SUCCESS = "tool.execution_success";
    /** 工具执行失败 */
    public static final String TOOL_EXECUTION_FAILED = "tool.execution_failed";
    /** 工具不存在 */
    public static final String TOOL_NOT_FOUND = "tool.not_found";
    /** 工具执行超时 */
    public static final String TOOL_TIMEOUT = "tool.timeout";
    /** 工具权限不足 */
    public static final String TOOL_PERMISSION_DENIED = "tool.permission_denied";

    // ======================== 记忆消息 ========================

    /** 记忆保存成功 */
    public static final String MEMORY_SAVED = "memory.saved";
    /** 记忆检索成功 */
    public static final String MEMORY_RETRIEVED = "memory.retrieved";
    /** 记忆删除成功 */
    public static final String MEMORY_DELETED = "memory.deleted";
    /** 记忆不存在 */
    public static final String MEMORY_NOT_FOUND = "memory.not_found";
    /** 记忆存储失败 */
    public static final String MEMORY_STORAGE_FAILED = "memory.storage_failed";
    /** 记忆检索失败 */
    public static final String MEMORY_RETRIEVAL_FAILED = "memory.retrieval_failed";

    // ======================== 数据库消息 ========================

    /** 数据库错误 */
    public static final String DATABASE_ERROR = "database.error";
    /** 数据库连接错误 */
    public static final String DATABASE_CONNECTION_ERROR = "database.connection_error";
    /** 数据库查询错误 */
    public static final String DATABASE_QUERY_ERROR = "database.query_error";
    /** 数据库更新错误 */
    public static final String DATABASE_UPDATE_ERROR = "database.update_error";
    /** 数据库删除错误 */
    public static final String DATABASE_DELETE_ERROR = "database.delete_error";
    /** 数据库插入错误 */
    public static final String DATABASE_INSERT_ERROR = "database.insert_error";

    // ======================== LLM 服务消息 ========================

    /** LLM 服务错误 */
    public static final String LLM_SERVICE_ERROR = "llm.service_error";
    /** LLM 服务超时 */
    public static final String LLM_SERVICE_TIMEOUT = "llm.service_timeout";
    /** LLM 服务不可用 */
    public static final String LLM_SERVICE_UNAVAILABLE = "llm.service_unavailable";
    /** LLM 请求失败 */
    public static final String LLM_REQUEST_FAILED = "llm.request_failed";
    /** LLM 响应无效 */
    public static final String LLM_RESPONSE_INVALID = "llm.response_invalid";

    // ======================== 系统消息 ========================

    /** 系统维护中 */
    public static final String SYSTEM_MAINTENANCE = "system.maintenance";
    /** 系统繁忙 */
    public static final String SYSTEM_BUSY = "system.busy";
    /** 系统启动成功 */
    public static final String SYSTEM_STARTUP = "system.startup";
    /** 系统正在关闭 */
    public static final String SYSTEM_SHUTDOWN = "system.shutdown";
    /** 系统运行正常 */
    public static final String SYSTEM_HEALTH_OK = "system.health_ok";
    /** 系统健康状态降级 */
    public static final String SYSTEM_HEALTH_DEGRADED = "system.health_degraded";
    /** 系统配置更新成功 */
    public static final String SYSTEM_CONFIG_UPDATED = "system.config_updated";

    // ======================== 验证消息 ========================

    /** 字段为必填项 */
    public static final String VALIDATION_NOT_NULL = "validation.not_null";
    /** 字段不能为空 */
    public static final String VALIDATION_NOT_EMPTY = "validation.not_empty";
    /** 字段不能为空白 */
    public static final String VALIDATION_NOT_BLANK = "validation.not_blank";
    /** 大小限制 */
    public static final String VALIDATION_SIZE = "validation.size";
    /** 最小值限制 */
    public static final String VALIDATION_MIN = "validation.min";
    /** 最大值限制 */
    public static final String VALIDATION_MAX = "validation.max";
    /** 邮箱格式无效 */
    public static final String VALIDATION_EMAIL = "validation.email";
    /** 格式无效 */
    public static final String VALIDATION_PATTERN = "validation.pattern";
    /** 值必须为正数 */
    public static final String VALIDATION_POSITIVE = "validation.positive";
    /** 范围限制 */
    public static final String VALIDATION_RANGE = "validation.range";

    // ======================== 配置消息 ========================

    /** 配置保存成功 */
    public static final String CONFIG_SAVED = "config.saved";
    /** 配置更新成功 */
    public static final String CONFIG_UPDATED = "config.updated";
    /** 配置删除成功 */
    public static final String CONFIG_DELETED = "config.deleted";
    /** 配置不存在 */
    public static final String CONFIG_NOT_FOUND = "config.not_found";
    /** 无效的配置键 */
    public static final String CONFIG_INVALID_KEY = "config.invalid_key";
    /** 配置为只读 */
    public static final String CONFIG_READONLY = "config.readonly";
}