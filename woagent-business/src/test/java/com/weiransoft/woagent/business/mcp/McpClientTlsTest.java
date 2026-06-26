package com.weiransoft.woagent.business.mcp;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

/**
 * McpClient TLS 证书校验测试
 * <p>验证修复后的 isTrustAllCertificates 默认返回 false（启用真实证书校验），
 * 仅当环境变量 WOAGENT_MCP_TRUST_ALL=true 时才信任所有证书</p>
 */
@DisplayName("McpClient TLS 证书校验测试")
class McpClientTlsTest {

    @Test
    @DisplayName("7.1 isTrustAllCertificates 默认 false（真实证书校验启用）")
    void test7_1_trustAllDefaultsFalse() throws Exception {
        McpClient client = new McpClient();
        Method m = McpClient.class.getDeclaredMethod("isTrustAllCertificates");
        m.setAccessible(true);
        boolean result = (boolean) m.invoke(client);
        // 当 env WOAGENT_MCP_TRUST_ALL 未设置或非 true/1 时，必须返回 false
        // 测试环境的 env 不会主动设置该值（CI 默认安全），所以应返回 false
        // 若测试机的 env 误设置该值，本测试可能失败，需要修正 env 后再跑
        if (System.getenv("WOAGENT_MCP_TRUST_ALL") == null) {
            assertFalse(result, "未设置 WOAGENT_MCP_TRUST_ALL 时必须返回 false（真实校验启用）");
        }
    }

    @Test
    @DisplayName("7.2 McpClient 构造成功")
    void test7_2_mcpClientConstructor() {
        McpClient client = new McpClient();
        assertNotNull(client);
    }
}
