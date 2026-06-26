package com.weiransoft.woagent.core.security.tools;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 工具安全检查注解
 * 用于标记需要进行安全检查的工具方法
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ToolSecurityCheck {
    /**
     * 工具ID
     * @return 工具ID
     */
    String toolId();
    
    /**
     * 是否跳过风险评估
     * @return 是否跳过风险评估
     */
    boolean skipRiskAssessment() default false;
    
    /**
     * 是否跳过权限检查
     * @return 是否跳过权限检查
     */
    boolean skipPermissionCheck() default false;
    
    /**
     * 是否跳过审批检查
     * @return 是否跳过审批检查
     */
    boolean skipApprovalCheck() default false;
}