package com.weiransoft.woagent.core.security.validation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.regex.Pattern;

/**
 * 输入验证管理器
 * 全面的输入验证，防止注入攻击
 *
 * 根据安全模块 PRD：
 * - 实现类型检查
 * - 实现格式验证
 * - 实现范围检查
 */
public class InputValidationManager {

    private static final Logger logger = LoggerFactory.getLogger(InputValidationManager.class);

    /**
     * 验证规则映射
     */
    private final Map<String, ValidationRule> validationRules;

    /**
     * 构造方法
     */
    public InputValidationManager() {
        this.validationRules = new HashMap<>();
        // 初始化常用验证规则
        initDefaultRules();
    }

    /**
     * 初始化默认验证规则
     */
    private void initDefaultRules() {
        // 电子邮件验证规则
        addRule("email", new ValidationRule(
                "电子邮件格式",
                Pattern.compile("^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$"),
                "请输入有效的电子邮件地址"
        ));

        // 手机号码验证规则
        addRule("phone", new ValidationRule(
                "手机号码格式",
                Pattern.compile("^1[3-9]\\d{9}$"),
                "请输入有效的手机号码"
        ));

        // 用户名验证规则
        addRule("username", new ValidationRule(
                "用户名格式",
                Pattern.compile("^[a-zA-Z0-9_-]{3,16}$"),
                "用户名长度应在3-16个字符之间，只能包含字母、数字、下划线和连字符"
        ));

        // 密码验证规则
        addRule("password", new ValidationRule(
                "密码格式",
                Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)[a-zA-Z\\d@$!%*?&]{8,}$"),
                "密码长度至少为8个字符，必须包含大小写字母和数字"
        ));

        // URL验证规则
        addRule("url", new ValidationRule(
                "URL格式",
                Pattern.compile("^https?:\\/\\/(www\\.)?[-a-zA-Z0-9@:%._\\+~#=]{1,256}\\.[a-zA-Z0-9()]{1,6}\\b([-a-zA-Z0-9()@:%_\\+.~#?&//=]*)$"),
                "请输入有效的URL地址"
        ));

        // IP地址验证规则
        addRule("ip", new ValidationRule(
                "IP地址格式",
                Pattern.compile("^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$"),
                "请输入有效的IP地址"
        ));
    }

    /**
     * 添加验证规则
     *
     * @param name 规则名称
     * @param rule 验证规则
     */
    public void addRule(String name, ValidationRule rule) {
        if (name != null && rule != null) {
            validationRules.put(name, rule);
            logger.info("添加验证规则: {}", name);
        }
    }

    /**
     * 验证输入
     *
     * @param input 输入对象
     * @param schema 验证模式
     * @return 验证结果
     */
    public Mono<ValidationResult> validateInput(Object input, ValidationSchema schema) {
        return Mono.fromCallable(() -> {
            Objects.requireNonNull(input, "输入对象不能为空");
            Objects.requireNonNull(schema, "验证模式不能为空");

            List<ValidationError> errors = new ArrayList<>();

            // 类型检查
            if (!schema.getType().isInstance(input)) {
                errors.add(new ValidationError(
                        "type",
                        "类型不匹配",
                        "输入类型与预期类型不匹配"
                ));
            }

            // 格式验证
            if (schema.getFormat() != null) {
                ValidationRule rule = validationRules.get(schema.getFormat());
                if (rule != null) {
                    boolean valid = rule.validate(input.toString());
                    if (!valid) {
                        errors.add(new ValidationError(
                                "format",
                                "格式验证失败",
                                rule.getErrorMessage()
                        ));
                    }
                }
            }

            // 范围检查
            if (input instanceof Number) {
                Number number = (Number) input;
                if (schema.getMin() != null && number.doubleValue() < schema.getMin()) {
                    errors.add(new ValidationError(
                            "min",
                            "值小于最小值",
                            String.format("输入值必须大于或等于 %s", schema.getMin())
                    ));
                }
                if (schema.getMax() != null && number.doubleValue() > schema.getMax()) {
                    errors.add(new ValidationError(
                            "max",
                            "值大于最大值",
                            String.format("输入值必须小于或等于 %s", schema.getMax())
                    ));
                }
            }

            // 长度检查
            if (input instanceof String) {
                String str = (String) input;
                if (schema.getMinLength() != null && str.length() < schema.getMinLength()) {
                    errors.add(new ValidationError(
                            "minLength",
                            "长度小于最小值",
                            String.format("输入长度必须大于或等于 %d", schema.getMinLength())
                    ));
                }
                if (schema.getMaxLength() != null && str.length() > schema.getMaxLength()) {
                    errors.add(new ValidationError(
                            "maxLength",
                            "长度大于最大值",
                            String.format("输入长度必须小于或等于 %d", schema.getMaxLength())
                    ));
                }
            }

            // 枚举检查
            if (schema.getEnumValues() != null && !schema.getEnumValues().isEmpty()) {
                boolean inEnum = schema.getEnumValues().contains(input);
                if (!inEnum) {
                    errors.add(new ValidationError(
                            "enum",
                            "值不在枚举范围内",
                            String.format("输入值必须是以下之一: %s", String.join(", ", schema.getEnumValues().stream().map(Object::toString).collect(java.util.stream.Collectors.toList())))
                    ));
                }
            }

            // 自定义验证器
            if (schema.getValidator() != null) {
                try {
                    boolean valid = schema.getValidator().validate(input);
                    if (!valid) {
                        errors.add(new ValidationError(
                                "custom",
                                "自定义验证失败",
                                "输入未通过自定义验证"
                        ));
                    }
                } catch (Exception e) {
                    errors.add(new ValidationError(
                            "custom",
                            "自定义验证异常",
                            e.getMessage()
                    ));
                }
            }

            boolean isValid = errors.isEmpty();
            logger.debug("输入验证: {} - {}", input, isValid ? "通过" : "失败");
            return new ValidationResult(isValid, errors);
        });
    }

    /**
     * 清理输入
     *
     * @param input 输入对象
     * @return 清理后的输入
     */
    public Mono<Object> sanitizeInput(Object input) {
        return Mono.fromCallable(() -> {
            if (input == null) {
                return null;
            }

            if (input instanceof String) {
                String str = (String) input;
                // 移除首尾空格
                str = str.trim();
                // 转义特殊字符，防止注入攻击
                str = str.replace("<", "&lt;")
                        .replace(">", "&gt;")
                        .replace("&", "&amp;")
                        .replace("\"", "&quot;")
                        .replace("'", "&#39;");
                logger.debug("清理输入: {} -> {}", input, str);
                return str;
            } else if (input instanceof Number) {
                // 数字类型不需要特殊处理
                return input;
            } else if (input instanceof Boolean) {
                // 布尔类型不需要特殊处理
                return input;
            } else if (input instanceof Collection) {
                // 集合类型，递归清理
                Collection<?> collection = (Collection<?>) input;
                List<Object> sanitized = new ArrayList<>();
                for (Object item : collection) {
                    sanitized.add(sanitizeInput(item).block());
                }
                return sanitized;
            } else if (input instanceof Map) {
                // 映射类型，递归清理
                Map<?, ?> map = (Map<?, ?>) input;
                Map<Object, Object> sanitized = new HashMap<>();
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    Object key = entry.getKey();
                    Object value = entry.getValue();
                    sanitized.put(sanitizeInput(key).block(), sanitizeInput(value).block());
                }
                return sanitized;
            } else {
                // 其他类型，返回原对象
                return input;
            }
        });
    }

    /**
     * 获取验证规则
     *
     * @param name 规则名称
     * @return 验证规则
     */
    public ValidationRule getRule(String name) {
        return validationRules.get(name);
    }

    /**
     * 验证规则类
     */
    public static class ValidationRule {
        private final String name;
        private final Pattern pattern;
        private final String errorMessage;

        public ValidationRule(String name, Pattern pattern, String errorMessage) {
            this.name = name;
            this.pattern = pattern;
            this.errorMessage = errorMessage;
        }

        public boolean validate(String input) {
            return pattern.matcher(input).matches();
        }

        public String getName() {
            return name;
        }

        public Pattern getPattern() {
            return pattern;
        }

        public String getErrorMessage() {
            return errorMessage;
        }
    }

    /**
     * 验证模式类
     */
    public static class ValidationSchema {
        private final Class<?> type;
        private String format;
        private Double min;
        private Double max;
        private Integer minLength;
        private Integer maxLength;
        private List<Object> enumValues;
        private Validator validator;

        public ValidationSchema(Class<?> type) {
            this.type = type;
        }

        public Class<?> getType() {
            return type;
        }

        public String getFormat() {
            return format;
        }

        public ValidationSchema setFormat(String format) {
            this.format = format;
            return this;
        }

        public Double getMin() {
            return min;
        }

        public ValidationSchema setMin(Double min) {
            this.min = min;
            return this;
        }

        public Double getMax() {
            return max;
        }

        public ValidationSchema setMax(Double max) {
            this.max = max;
            return this;
        }

        public Integer getMinLength() {
            return minLength;
        }

        public ValidationSchema setMinLength(Integer minLength) {
            this.minLength = minLength;
            return this;
        }

        public Integer getMaxLength() {
            return maxLength;
        }

        public ValidationSchema setMaxLength(Integer maxLength) {
            this.maxLength = maxLength;
            return this;
        }

        public List<Object> getEnumValues() {
            return enumValues;
        }

        public ValidationSchema setEnumValues(List<Object> enumValues) {
            this.enumValues = enumValues;
            return this;
        }

        public Validator getValidator() {
            return validator;
        }

        public ValidationSchema setValidator(Validator validator) {
            this.validator = validator;
            return this;
        }
    }

    /**
     * 验证结果类
     */
    public static class ValidationResult {
        private final boolean valid;
        private final List<ValidationError> errors;

        public ValidationResult(boolean valid, List<ValidationError> errors) {
            this.valid = valid;
            this.errors = errors != null ? errors : new ArrayList<>();
        }

        public boolean isValid() {
            return valid;
        }

        public List<ValidationError> getErrors() {
            return errors;
        }
    }

    /**
     * 验证错误类
     */
    public static class ValidationError {
        private final String field;
        private final String code;
        private final String message;

        public ValidationError(String field, String code, String message) {
            this.field = field;
            this.code = code;
            this.message = message;
        }

        public String getField() {
            return field;
        }

        public String getCode() {
            return code;
        }

        public String getMessage() {
            return message;
        }
    }

    /**
     * 自定义验证器接口
     */
    public interface Validator {
        boolean validate(Object input);
    }
}