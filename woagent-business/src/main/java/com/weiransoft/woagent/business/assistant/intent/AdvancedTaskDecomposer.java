package com.weiransoft.woagent.business.assistant.intent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 高级任务分解器
 * 能够更智能地分解任务为子任务
 */
public class AdvancedTaskDecomposer {

    /**
     * 子任务
     */
    public static class SubTask {
        private String id;
        private String name;
        private String description;
        private TaskType type;
        private String agentType;
        private List<String> dependencies;
        private int priority;
        private String parameters;

        public SubTask() {
            this.id = UUID.randomUUID().toString();
            this.dependencies = new ArrayList<>();
            this.priority = 0;
        }

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public TaskType getType() { return type; }
        public void setType(TaskType type) { this.type = type; }
        public String getAgentType() { return agentType; }
        public void setAgentType(String agentType) { this.agentType = agentType; }
        public List<String> getDependencies() { return dependencies; }
        public void setDependencies(List<String> dependencies) { this.dependencies = dependencies; }
        public int getPriority() { return priority; }
        public void setPriority(int priority) { this.priority = priority; }
        public String getParameters() { return parameters; }
        public void setParameters(String parameters) { this.parameters = parameters; }
    }

    /**
     * 任务类型
     */
    public enum TaskType {
        RESEARCH,
        DEVELOPMENT,
        TESTING,
        DOCUMENTATION,
        DEPLOYMENT,
        ANALYSIS,
        COORDINATION,
        UNKNOWN
    }

    /**
     * 分解任务
     * 
     * @param intent 识别到的意图
     * @return 子任务列表
     */
    public List<SubTask> decompose(AdvancedIntentRecognizer.UserIntent intent) {
        List<SubTask> subTasks = new ArrayList<>();

        if (intent == null) {
            return subTasks;
        }

        AdvancedIntentRecognizer.IntentType intentType = intent.getType();

        switch (intentType) {
            case CREATE_TEAM:
                subTasks.addAll(decomposeCreateTeam(intent));
                break;
            case CREATE_WORKFLOW:
                subTasks.addAll(decomposeCreateWorkflow(intent));
                break;
            case EXECUTE_TASK:
                subTasks.addAll(decomposeExecuteTask(intent));
                break;
            default:
                SubTask unknownTask = new SubTask();
                unknownTask.setName("未知任务");
                unknownTask.setDescription("无法识别的任务类型");
                unknownTask.setType(TaskType.UNKNOWN);
                subTasks.add(unknownTask);
        }

        return subTasks;
    }

    /**
     * 分解创建团队任务
     */
    private List<SubTask> decomposeCreateTeam(AdvancedIntentRecognizer.UserIntent intent) {
        List<SubTask> subTasks = new ArrayList<>();

        SubTask researchTask = new SubTask();
        researchTask.setName("调研团队需求");
        researchTask.setDescription("分析并确定团队需要的角色和能力");
        researchTask.setType(TaskType.RESEARCH);
        researchTask.setAgentType("RESEARCH_AGENT");
        researchTask.setPriority(1);
        subTasks.add(researchTask);

        SubTask configTask = new SubTask();
        configTask.setName("配置团队成员");
        configTask.setDescription("根据需求配置团队成员");
        configTask.setType(TaskType.COORDINATION);
        configTask.setAgentType("CONFIG_AGENT");
        configTask.setPriority(2);
        configTask.getDependencies().add(researchTask.getId());
        subTasks.add(configTask);

        SubTask initTask = new SubTask();
        initTask.setName("初始化团队");
        initTask.setDescription("创建并初始化团队环境");
        initTask.setType(TaskType.COORDINATION);
        initTask.setAgentType("TEAM_AGENT");
        initTask.setPriority(3);
        initTask.getDependencies().add(configTask.getId());
        subTasks.add(initTask);

        return subTasks;
    }

    /**
     * 分解创建工作流任务
     */
    private List<SubTask> decomposeCreateWorkflow(AdvancedIntentRecognizer.UserIntent intent) {
        List<SubTask> subTasks = new ArrayList<>();

        SubTask designTask = new SubTask();
        designTask.setName("设计工作流");
        designTask.setDescription("设计和规划工作流");
        designTask.setType(TaskType.RESEARCH);
        designTask.setAgentType("RESEARCH_AGENT");
        designTask.setPriority(1);
        subTasks.add(designTask);

        SubTask implementTask = new SubTask();
        implementTask.setName("实现工作流");
        implementTask.setDescription("实现工作流逻辑");
        implementTask.setType(TaskType.DEVELOPMENT);
        implementTask.setAgentType("DEV_AGENT");
        implementTask.setPriority(2);
        implementTask.getDependencies().add(designTask.getId());
        subTasks.add(implementTask);

        SubTask testTask = new SubTask();
        testTask.setName("测试工作流");
        testTask.setDescription("测试工作流功能");
        testTask.setType(TaskType.TESTING);
        testTask.setAgentType("TEST_AGENT");
        testTask.setPriority(3);
        testTask.getDependencies().add(implementTask.getId());
        subTasks.add(testTask);

        return subTasks;
    }

    /**
     * 分解执行任务
     */
    private List<SubTask> decomposeExecuteTask(AdvancedIntentRecognizer.UserIntent intent) {
        List<SubTask> subTasks = new ArrayList<>();

        SubTask executeTask = new SubTask();
        executeTask.setName("执行任务");
        executeTask.setDescription(intent.getDescription());
        executeTask.setType(TaskType.UNKNOWN);
        executeTask.setAgentType("TASK_AGENT");
        executeTask.setPriority(1);
        subTasks.add(executeTask);

        return subTasks;
    }

    /**
     * 验证任务依赖
     * 
     * @param subTasks 子任务列表
     * @return 是否有效
     */
    public boolean validateDependencies(List<SubTask> subTasks) {
        for (SubTask task : subTasks) {
            for (String depId : task.getDependencies()) {
                boolean found = false;
                for (SubTask other : subTasks) {
                    if (other.getId().equals(depId)) {
                        found = true;
                        break;
                    }
                }
                if (!found) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * 拓扑排序子任务
     * 
     * @param subTasks 子任务列表
     * @return 排序后的任务列表
     */
    public List<SubTask> topologicalSort(List<SubTask> subTasks) {
        List<SubTask> sorted = new ArrayList<>();
        List<SubTask> remaining = new ArrayList<>(subTasks);

        while (!remaining.isEmpty()) {
            boolean progress = false;
            for (SubTask task : new ArrayList<>(remaining)) {
                boolean depsSatisfied = true;
                for (String depId : task.getDependencies()) {
                    boolean foundInSorted = false;
                    for (SubTask sortedTask : sorted) {
                        if (sortedTask.getId().equals(depId)) {
                            foundInSorted = true;
                            break;
                        }
                    }
                    if (!foundInSorted) {
                        depsSatisfied = false;
                        break;
                    }
                }
                if (depsSatisfied) {
                    sorted.add(task);
                    remaining.remove(task);
                    progress = true;
                }
            }
            if (!progress) {
                sorted.addAll(remaining);
                break;
            }
        }

        return sorted;
    }
}
