#!/bin/bash
# WoAgent vLLM 全功能集成测试脚本
# 分批运行 VLLMIntegrationTest 中的所有剩余测试

PROJECT_DIR="/Users/wangwei/claw/WoAgent"
OUTPUT_FILE="$PROJECT_DIR/tests/scripts/vllm-test-output.log"

echo "=========================================" | tee "$OUTPUT_FILE"
echo "WoAgent vLLM 全功能集成测试" | tee -a "$OUTPUT_FILE"
echo "时间: $(date)" | tee -a "$OUTPUT_FILE"
echo "=========================================" | tee -a "$OUTPUT_FILE"

cd "$PROJECT_DIR"

run_tests() {
    local batch_name="$1"
    local tests="$2"
    echo "" | tee -a "$OUTPUT_FILE"
    echo "--- 批次: $batch_name ---" | tee -a "$OUTPUT_FILE"
    echo "测试: $tests" | tee -a "$OUTPUT_FILE"
    mvn test -pl woagent-core -Dtest="$tests" -DfailIfNoTests=false --no-transfer-progress 2>&1 | grep -E "(Tests run:|BUILD|testChat|testStream|testModel|testEnglish|testMixed|testLong|testScientific|testCode|ERROR|WARN.*LLM)" | tee -a "$OUTPUT_FILE"
    echo "--- 完成: $batch_name ---" | tee -a "$OUTPUT_FILE"
}

# 批次1: 格式化提示 + 渐进式对话
run_tests "格式化+渐进式" "VLLMIntegrationTest#testChatWithSystemPromptFormatting+testProgressiveConversation"

# 批次2: maxTokens + 双参数 + 科学常识
run_tests "maxTokens+双参数+科学" "VLLMIntegrationTest#testChatWithMaxTokens+testChatWithBothParams+testScientificKnowledgeQA"

# 批次3: 英文+混合语言+长文本
run_tests "英文+混合+长文本" "VLLMIntegrationTest#testEnglishChat+testMixedLanguageChat+testLongTextSummary"

# 批次4: 流式对话 + 模型切换
run_tests "流式对话+模型切换" "VLLMIntegrationTest#testStreamBasicChat+testStreamWithSystemPrompt+testModelSwitch"

echo "" | tee -a "$OUTPUT_FILE"
echo "=========================================" | tee -a "$OUTPUT_FILE"
echo "全部测试完成: $(date)" | tee -a "$OUTPUT_FILE"
echo "=========================================" | tee -a "$OUTPUT_FILE"

# 汇总结果
echo "" | tee -a "$OUTPUT_FILE"
echo "========== 测试结果汇总 ==========" | tee -a "$OUTPUT_FILE"
grep "Tests run:" "$OUTPUT_FILE" | tee -a "$OUTPUT_FILE"