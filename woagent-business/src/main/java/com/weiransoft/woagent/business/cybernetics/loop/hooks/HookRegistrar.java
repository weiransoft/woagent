package com.weiransoft.woagent.business.cybernetics.loop.hooks;

import com.weiransoft.woagent.business.cybernetics.loop.Hook;
import com.weiransoft.woagent.business.cybernetics.loop.HookChain;
import com.weiransoft.woagent.business.cybernetics.loop.HookPhase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Cybernetics 闭环 Hook 自动注册器
 *
 * 在 Spring Boot 启动完成后，将 7 个标准 Hook 自动注册到 HookChain。
 * 启动时统一注册有以下好处：
 * <ol>
 *   <li>避免业务代码中显式注册</li>
 *   <li>支持条件装配（Hook 缺失时不报错）</li>
 *   <li>注册时检查链合法性（重复 order、缺失 name 等）</li>
 * </ol>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
@Component
public class HookRegistrar {

    private static final Logger logger = LoggerFactory.getLogger(HookRegistrar.class);

    private final HookChain hookChain;
    private final List<Hook> hooks;

    @Autowired
    public HookRegistrar(HookChain hookChain, List<Hook> hooks) {
        this.hookChain = hookChain;
        this.hooks = hooks;
        logger.info("HookRegistrar 初始化完成，待注册 Hook 数量: {}", hooks.size());
    }

    /**
     * 在 Spring Boot 启动完成后注册所有 Hook
     */
    @EventListener(ApplicationReadyEvent.class)
    @Order(0)
    public void registerAllHooks() {
        if (hooks == null || hooks.isEmpty()) {
            logger.warn("无 Hook 可注册，请检查 @Component 注解");
            return;
        }

        int registered = 0;
        for (Hook hook : hooks) {
            try {
                hookChain.register(hook);
                registered++;
                logger.info("Hook 注册: phase={}, name={}, order={}",
                        hook.phase().getCode(), hook.name(), hook.order());
            } catch (Exception e) {
                logger.error("Hook 注册失败: phase={}, name={}, error={}",
                        hook.phase().getCode(), hook.name(), e.getMessage(), e);
            }
        }

        // 验证链
        List<String> errors = hookChain.validate();
        if (!errors.isEmpty()) {
            logger.warn("HookChain 验证发现问题: {}", errors);
        } else {
            logger.info("HookChain 验证通过: 已注册 {} 个 Hook", registered);
        }

        // 打印阶段统计
        java.util.Map<HookPhase, Integer> stats = hookChain.phaseStats();
        StringBuilder sb = new StringBuilder("HookChain 阶段统计: ");
        for (java.util.Map.Entry<HookPhase, Integer> e : stats.entrySet()) {
            sb.append(e.getKey().getCode()).append("=").append(e.getValue()).append(" ");
        }
        logger.info(sb.toString());
    }
}
