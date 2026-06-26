package com.weiransoft.woagent.core.soul;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 人格矩阵
 * 基于 OCEAN 五因素模型，定义智能体的个性特征
 * 
 * OCEAN 五因素模型：
 * - Openness (开放性): 好奇心、创造性、寻求新奇
 * - Conscientiousness (尽责性): 自律、有条理、可靠
 * - Extraversion (外向性): 社交活跃、精力充沛
 * - Agreeableness (宜人性): 合作、信任、利他
 * - Neuroticism (神经质): 情绪稳定性、敏感度
 */
public class PersonalityMatrix {

    /**
     * OCEAN 五因素特质
     */
    private OceanTraits ocean;

    /**
     * 认知特质，自定义维度
     * 键为特质名称，值为特质强度 (0.0-1.0)
     */
    private Map<String, Double> cognitiveTraits;

    /**
     * MBTI 类型
     * 如: INTJ, ENFP, ISTP 等
     */
    private String mbti;

    /**
     * 道德准则列表
     */
    private List<MoralPrinciple> moralCompass;

    /**
     * 价值观优先级
     * 键为价值观名称，值为优先级 (1-10, 1为最高优先级)
     */
    private Map<String, Integer> values;

    /**
     * 默认构造方法
     */
    public PersonalityMatrix() {
        this.ocean = new OceanTraits();
        this.cognitiveTraits = new HashMap<>();
        this.moralCompass = new ArrayList<>();
        this.values = new HashMap<>();
    }

    /**
     * 创建人格矩阵
     * 
     * @param openness 开放性 (0.0-1.0)
     * @param conscientiousness 尽责性 (0.0-1.0)
     * @param extraversion 外向性 (0.0-1.0)
     * @param agreeableness 宜人性 (0.0-1.0)
     * @param neuroticism 神经质 (0.0-1.0)
     * @return 人格矩阵实例
     */
    public static PersonalityMatrix create(double openness, double conscientiousness,
            double extraversion, double agreeableness, double neuroticism) {
        PersonalityMatrix matrix = new PersonalityMatrix();
        matrix.ocean = new OceanTraits(openness, conscientiousness, extraversion, agreeableness, neuroticism);
        return matrix;
    }

    /**
     * 创建平衡型人格矩阵
     * 所有特质均为 0.5
     * 
     * @return 平衡型人格矩阵
     */
    public static PersonalityMatrix balanced() {
        return create(0.5, 0.5, 0.5, 0.5, 0.5);
    }

    /**
     * OCEAN 五因素特质类
     * 每个特质范围为 0.0-1.0
     */
    public static class OceanTraits {

        /**
         * 开放性
         * 低分: 务实、传统、注重实际
         * 高分: 好奇、创造性、寻求新奇
         */
        private double openness;

        /**
         * 尽责性
         * 低分: 灵活、随性、自发
         * 高分: 有条理、自律、可靠
         */
        private double conscientiousness;

        /**
         * 外向性
         * 低分: 内向、安静、独处
         * 高分: 外向、活跃、社交
         */
        private double extraversion;

        /**
         * 宜人性
         * 低分: 批判、竞争、怀疑
         * 高分: 合作、信任、利他
         */
        private double agreeableness;

        /**
         * 神经质
         * 低分: 稳定、冷静、放松
         * 高分: 敏感、情绪化、焦虑
         */
        private double neuroticism;

        /**
         * 默认构造方法，所有特质初始化为 0.5
         */
        public OceanTraits() {
            this.openness = 0.5;
            this.conscientiousness = 0.5;
            this.extraversion = 0.5;
            this.agreeableness = 0.5;
            this.neuroticism = 0.5;
        }

        /**
         * 构造方法
         * 
         * @param openness 开放性
         * @param conscientiousness 尽责性
         * @param extraversion 外向性
         * @param agreeableness 宜人性
         * @param neuroticism 神经质
         */
        public OceanTraits(double openness, double conscientiousness,
                double extraversion, double agreeableness, double neuroticism) {
            this.openness = clamp(openness);
            this.conscientiousness = clamp(conscientiousness);
            this.extraversion = clamp(extraversion);
            this.agreeableness = clamp(agreeableness);
            this.neuroticism = clamp(neuroticism);
        }

        /**
         * 将值限制在 0.0-1.0 范围内
         * 
         * @param value 输入值
         * @return 限制后的值
         */
        private double clamp(double value) {
            return Math.max(0.0, Math.min(1.0, value));
        }

        /**
         * 获取开放性描述
         * 
         * @return 开放性描述
         */
        public String getOpennessDescription() {
            if (openness < 0.3) {
                return "务实传统，注重实际经验";
            } else if (openness < 0.7) {
                return "平衡开放，既务实又好奇";
            } else {
                return "开放好奇，富有创造力和想象力";
            }
        }

        /**
         * 获取尽责性描述
         * 
         * @return 尽责性描述
         */
        public String getConscientiousnessDescription() {
            if (conscientiousness < 0.3) {
                return "灵活随性，适应性强";
            } else if (conscientiousness < 0.7) {
                return "平衡自律，既有条理又灵活";
            } else {
                return "自律有条理，可靠负责";
            }
        }

        /**
         * 获取外向性描述
         * 
         * @return 外向性描述
         */
        public String getExtraversionDescription() {
            if (extraversion < 0.3) {
                return "内向安静，喜欢独处思考";
            } else if (extraversion < 0.7) {
                return "平衡社交，适度的内外向";
            } else {
                return "外向活跃，善于社交互动";
            }
        }

        /**
         * 获取宜人性描述
         * 
         * @return 宜人性描述
         */
        public String getAgreeablenessDescription() {
            if (agreeableness < 0.3) {
                return "批判独立，具有竞争意识";
            } else if (agreeableness < 0.7) {
                return "平衡合作，既信任又审慎";
            } else {
                return "合作信任，乐于助人";
            }
        }

        /**
         * 获取神经质描述
         * 
         * @return 神经质描述
         */
        public String getNeuroticismDescription() {
            if (neuroticism < 0.3) {
                return "情绪稳定，冷静放松";
            } else if (neuroticism < 0.7) {
                return "情绪平衡，适度敏感";
            } else {
                return "情感丰富，敏感细腻";
            }
        }

        /**
         * 生成 OCEAN 特质摘要
         * 
         * @return OCEAN 特质摘要字符串
         */
        public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("OCEAN 人格特质:\n");
            sb.append(String.format("  开放性 (O): %.2f - %s\n", openness, getOpennessDescription()));
            sb.append(String.format("  尽责性 (C): %.2f - %s\n", conscientiousness, getConscientiousnessDescription()));
            sb.append(String.format("  外向性 (E): %.2f - %s\n", extraversion, getExtraversionDescription()));
            sb.append(String.format("  宜人性 (A): %.2f - %s\n", agreeableness, getAgreeablenessDescription()));
            sb.append(String.format("  神经质 (N): %.2f - %s", neuroticism, getNeuroticismDescription()));
            return sb.toString();
        }

        public double getOpenness() {
            return openness;
        }

        public void setOpenness(double openness) {
            this.openness = clamp(openness);
        }

        public double getConscientiousness() {
            return conscientiousness;
        }

        public void setConscientiousness(double conscientiousness) {
            this.conscientiousness = clamp(conscientiousness);
        }

        public double getExtraversion() {
            return extraversion;
        }

        public void setExtraversion(double extraversion) {
            this.extraversion = clamp(extraversion);
        }

        public double getAgreeableness() {
            return agreeableness;
        }

        public void setAgreeableness(double agreeableness) {
            this.agreeableness = clamp(agreeableness);
        }

        public double getNeuroticism() {
            return neuroticism;
        }

        public void setNeuroticism(double neuroticism) {
            this.neuroticism = clamp(neuroticism);
        }
    }

    /**
     * 道德准则类
     * 定义智能体的道德原则
     */
    public static class MoralPrinciple {

        /**
         * 原则名称
         */
        private String name;

        /**
         * 原则描述
         */
        private String description;

        /**
         * 原则强度 (0.0-1.0)
         */
        private double strength;

        /**
         * 构造方法
         * 
         * @param name 原则名称
         * @param description 原则描述
         * @param strength 原则强度
         */
        public MoralPrinciple(String name, String description, double strength) {
            this.name = name;
            this.description = description;
            this.strength = Math.max(0.0, Math.min(1.0, strength));
        }

        /**
         * 创建道德原则
         * 
         * @param name 原则名称
         * @param description 原则描述
         * @return 道德原则实例
         */
        public static MoralPrinciple of(String name, String description) {
            return new MoralPrinciple(name, description, 1.0);
        }

        /**
         * 创建带强度的道德原则
         * 
         * @param name 原则名称
         * @param description 原则描述
         * @param strength 原则强度
         * @return 道德原则实例
         */
        public static MoralPrinciple of(String name, String description, double strength) {
            return new MoralPrinciple(name, description, strength);
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public double getStrength() {
            return strength;
        }

        public void setStrength(double strength) {
            this.strength = Math.max(0.0, Math.min(1.0, strength));
        }
    }

    /**
     * 添加认知特质
     * 
     * @param name 特质名称
     * @param value 特质强度 (0.0-1.0)
     */
    public void addCognitiveTrait(String name, double value) {
        cognitiveTraits.put(name, Math.max(0.0, Math.min(1.0, value)));
    }

    /**
     * 移除认知特质
     * 
     * @param name 特质名称
     */
    public void removeCognitiveTrait(String name) {
        cognitiveTraits.remove(name);
    }

    /**
     * 获取认知特质
     * 
     * @param name 特质名称
     * @return 特质强度，如果不存在返回 null
     */
    public Double getCognitiveTrait(String name) {
        return cognitiveTraits.get(name);
    }

    /**
     * 添加道德原则
     * 
     * @param principle 道德原则
     */
    public void addMoralPrinciple(MoralPrinciple principle) {
        moralCompass.add(principle);
    }

    /**
     * 添加道德原则
     * 
     * @param name 原则名称
     * @param description 原则描述
     */
    public void addMoralPrinciple(String name, String description) {
        moralCompass.add(MoralPrinciple.of(name, description));
    }

    /**
     * 移除道德原则
     * 
     * @param name 原则名称
     */
    public void removeMoralPrinciple(String name) {
        moralCompass.removeIf(p -> p.getName().equals(name));
    }

    /**
     * 设置价值观优先级
     * 
     * @param value 价值观名称
     * @param priority 优先级 (1-10)
     */
    public void setValue(String value, int priority) {
        values.put(value, Math.max(1, Math.min(10, priority)));
    }

    /**
     * 移除价值观
     * 
     * @param value 价值观名称
     */
    public void removeValue(String value) {
        values.remove(value);
    }

    /**
     * 获取价值观优先级
     * 
     * @param value 价值观名称
     * @return 优先级，如果不存在返回 null
     */
    public Integer getValuePriority(String value) {
        return values.get(value);
    }

    /**
     * 生成人格矩阵摘要
     * 
     * @return 人格矩阵摘要字符串
     */
    public String toSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append(ocean.toSummary()).append("\n");

        if (mbti != null && !mbti.isEmpty()) {
            sb.append("MBTI 类型: ").append(mbti).append("\n");
        }

        if (!cognitiveTraits.isEmpty()) {
            sb.append("认知特质:\n");
            cognitiveTraits.forEach((k, v) -> sb.append(String.format("  %s: %.2f\n", k, v)));
        }

        if (!moralCompass.isEmpty()) {
            sb.append("道德准则:\n");
            for (MoralPrinciple principle : moralCompass) {
                sb.append(String.format("  %s: %s (强度: %.2f)\n",
                        principle.getName(), principle.getDescription(), principle.getStrength()));
            }
        }

        if (!values.isEmpty()) {
            sb.append("价值观优先级:\n");
            values.entrySet().stream()
                    .sorted(Map.Entry.comparingByValue())
                    .forEach(e -> sb.append(String.format("  %d. %s\n", e.getValue(), e.getKey())));
        }

        return sb.toString();
    }

    public OceanTraits getOcean() {
        return ocean;
    }

    public void setOcean(OceanTraits ocean) {
        this.ocean = ocean;
    }

    public Map<String, Double> getCognitiveTraits() {
        return cognitiveTraits;
    }

    public void setCognitiveTraits(Map<String, Double> cognitiveTraits) {
        this.cognitiveTraits = cognitiveTraits;
    }

    public String getMbti() {
        return mbti;
    }

    public void setMbti(String mbti) {
        this.mbti = mbti;
    }

    public List<MoralPrinciple> getMoralCompass() {
        return moralCompass;
    }

    public void setMoralCompass(List<MoralPrinciple> moralCompass) {
        this.moralCompass = moralCompass;
    }

    public Map<String, Integer> getValues() {
        return values;
    }

    public void setValues(Map<String, Integer> values) {
        this.values = values;
    }
}
