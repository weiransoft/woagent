package com.weiransoft.woagent.core.cost.annotation;

import java.lang.annotation.*;

/**
 * 成本跟踪注解
 * 标记需要跟踪成本的方法
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface TrackCost {
    
    /**
     * 供应商名称
     * 如果为空，则从上下文中获取
     */
    String providerName() default "";
    
    /**
     * 模型名称参数名
     * 指定方法参数中包含模型名称的参数名
     */
    String modelNameParam() default "modelName";
    
    /**
     * 输入参数名
     * 指定方法参数中包含输入数据的参数名
     */
    String inputParam() default "input";
    
    /**
     * 是否启用预算检查
     */
    boolean checkBudget() default true;
}
