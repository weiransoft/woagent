package com.weiransoft.woagent.business.task;

import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.collaboration.TaskStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 任务处理服务，负责智能体接收到任务后的完整处理流程
 * 包括任务分析、依赖处理、团队协同和BOSS批准等
 */
@Service
public class TaskProcessingService {

    private final LLMService llmService;
    private final TaskManager taskManager;

    private static final Logger log = LoggerFactory.getLogger(TaskProcessingService.class);

    // 任务处理状态，用于跟踪任务处理进度
    private final Map<String, TaskProcessingStatus> processingStatuses = new ConcurrentHashMap<>();

    /**
     * 构造函数，通过构造器注入依赖
     * @param llmService LLM 服务
     * @param taskManager 任务管理器
     */
    public TaskProcessingService(LLMService llmService, TaskManager taskManager) {
        this.llmService = llmService;
        this.taskManager = taskManager;
    }

    /**
     * 处理智能体接收到的任务
     * @param task 接收到的任务
     * @param agentId 智能体ID
     * @return 处理结果
     */
    public Mono<TaskProcessingResult> processTask(Task task, String agentId) {
        // 设置任务处理状态为处理中
        processingStatuses.put(task.getId(), TaskProcessingStatus.PROCESSING);

        return analyzeTaskRequirements(task, agentId)
                .flatMap(analysisResult -> {
                    // 分析任务依赖
                    return analyzeTaskDependencies(task, analysisResult);
                })
                .flatMap(taskWithDependencies -> {
                    // 生成任务计划
                    return generateTaskPlan(taskWithDependencies);
                })
                .flatMap(taskPlan -> {
                    // 协调团队任务分配
                    return coordinateTeamTasks(taskPlan);
                })
                .flatMap(teamTaskPlan -> {
                    // 向BOSS报告并获取批准
                    return getBossApproval(teamTaskPlan);
                })
                .flatMap(approvedPlan -> {
                    // 发布任务到团队成员
                    return publishTasksToTeam(approvedPlan);
                })
                .doOnSuccess(result -> {
                    // 更新任务处理状态为完成
                    processingStatuses.put(task.getId(), TaskProcessingStatus.COMPLETED);
                })
                .doOnError(error -> {
                    // 更新任务处理状态为失败
                    processingStatuses.put(task.getId(), TaskProcessingStatus.FAILED);
                });
    }

    /**
     * 使用LLM分析任务需求
     * @param task 任务
     * @param agentId 智能体ID
     * @return 分析结果
     */
    private Mono<TaskAnalysisResult> analyzeTaskRequirements(Task task, String agentId) {
        // 构建LLM提示词
        String prompt = String.format("分析以下任务的需求，包括任务目标、所需资源、潜在风险、预计完成时间等：\n" +
                "任务标题：%s\n" +
                "任务描述：%s\n" +
                "任务优先级：%s\n" +
                "任务类型：%s\n" +
                "请提供详细的分析结果，包括任务的具体要求、可能的子任务、所需的专业技能等。",
                task.getTitle(),
                task.getDescription(),
                task.getBusinessPriorityEnum().name(),
                task.getBusinessTypeEnum().name());

        // 调用LLM服务分析任务需求
        return llmService.chat(prompt)
                .map(llmResponse -> {
                    String analysisText = llmResponse.content();
                    TaskAnalysisResult result = new TaskAnalysisResult();
                    result.setTaskId(task.getId());
                    result.setAnalysisText(analysisText);
                    result.setSubtasks(extractSubtasks(analysisText));
                    result.setRequiredSkills(extractRequiredSkills(analysisText));
                    result.setEstimatedTime(extractEstimatedTime(analysisText));
                    return result;
                })
                .onErrorResume(error -> {
                    log.error("任务需求分析失败: {}", error.getMessage());
                    // 出错时返回默认分析结果
                    TaskAnalysisResult defaultResult = new TaskAnalysisResult();
                    defaultResult.setTaskId(task.getId());
                    defaultResult.setAnalysisText("任务分析失败，使用默认分析结果");
                    defaultResult.setSubtasks(new ArrayList<>());
                    defaultResult.setRequiredSkills(new ArrayList<>());
                    defaultResult.setEstimatedTime(0);
                    return Mono.just(defaultResult);
                });
    }

    /**
     * 分析任务依赖
     * @param task 任务
     * @param analysisResult 任务分析结果
     * @return 包含依赖的任务
     */
    private Mono<Task> analyzeTaskDependencies(Task task, TaskAnalysisResult analysisResult) {
        // 从分析结果中提取依赖信息
        List<String> dependencies = extractDependencies(analysisResult.getAnalysisText());
        task.setDependencies(dependencies);

        // 模拟依赖图检查
        // 实际项目中应该使用真实的依赖图
        return Mono.just(task);
    }

    /**
     * 生成任务计划
     * @param task 任务
     * @return 任务计划
     */
    private Mono<TaskPlan> generateTaskPlan(Task task) {
        TaskPlan plan = new TaskPlan();
        plan.setMainTask(task);
        plan.setSubtasks(new ArrayList<>());

        // 构建LLM提示词，用于生成子任务
        String prompt = String.format("基于以下任务信息，生成详细的子任务列表：\n" +
                "任务标题：%s\n" +
                "任务描述：%s\n" +
                "任务优先级：%s\n" +
                "任务类型：%s\n" +
                "请按照以下格式输出子任务：\n" +
                "1. 子任务标题1\n" +
                "   描述：子任务1描述\n" +
                "   预计时间：XX小时\n" +
                "2. 子任务标题2\n" +
                "   描述：子任务2描述\n" +
                "   预计时间：XX小时\n" +
                "...\n" +
                "请确保子任务覆盖完整的任务范围，并且逻辑合理。",
                task.getTitle(),
                task.getDescription(),
                task.getBusinessPriorityEnum().name(),
                task.getBusinessTypeEnum().name());

        // 调用LLM服务生成子任务
        return llmService.chat(prompt)
                .map(llmResponse -> {
                    // 解析LLM生成的子任务
                    List<Task> subtasks = parseSubtasksFromLLMResponse(llmResponse.content());
                    plan.setSubtasks(subtasks);
                    return plan;
                })
                .onErrorResume(error -> {
                    // 出错时使用默认子任务
                    log.error("生成子任务失败: {}", error.getMessage());
                    return generateDefaultSubtasks(plan, task);
                });
    }

    /**
     * 从LLM响应中解析子任务
     * @param llmResponse LLM响应
     * @return 子任务列表
     */
    private List<Task> parseSubtasksFromLLMResponse(String llmResponse) {
        List<Task> subtasks = new ArrayList<>();
        try {
            // 增强的解析逻辑，支持多种格式的子任务描述
            String[] lines = llmResponse.split("\\n");
            Task currentTask = null;
            StringBuilder description = new StringBuilder();
            long estimatedTime = 0;

            for (String line : lines) {
                line = line.trim();
                if (line.matches("\\d+\\. .+")) {
                    // 新子任务开始
                    if (currentTask != null) {
                        currentTask.setDescription(description.toString().trim());
                        // 设置预计时间（如果已解析）
                        if (estimatedTime > 0) {
                            // 这里可以根据需要设置任务的预计时间
                        }
                        subtasks.add(currentTask);
                    }
                    String title = line.substring(line.indexOf(".") + 2);
                    currentTask = new Task(
                            UUID.randomUUID().toString(),
                            title,
                            "",
                            TaskStatus.PENDING,
                            TaskPriority.MEDIUM,
                            TaskType.OTHER,
                            null,
                            null,
                            null,
                            TaskAssigneeType.UNASSIGNED,
                            null
                    );
                    description.setLength(0);
                    estimatedTime = 0;
                } else if (line.startsWith("描述：") || line.startsWith("Description:")) {
                    description.append(line.substring(line.indexOf("：") != -1 ? line.indexOf("：") + 1 : line.indexOf(":") + 1)).append(" ");
                } else if (line.startsWith("预计时间：") || line.startsWith("Estimated time:")) {
                    String timeStr = line.substring(line.indexOf("：") != -1 ? line.indexOf("：") + 1 : line.indexOf(":") + 1).trim();
                    // 解析预计时间
                    estimatedTime = parseEstimatedTime(timeStr);
                } else if (line.startsWith("优先级：") || line.startsWith("Priority:")) {
                    if (currentTask != null) {
                        String priorityStr = line.substring(line.indexOf("：") != -1 ? line.indexOf("：") + 1 : line.indexOf(":") + 1).trim();
                        TaskPriority priority = parsePriority(priorityStr);
                        currentTask.setBusinessPriorityEnum(priority);
                    }
                } else if (line.startsWith("类型：") || line.startsWith("Type:")) {
                    if (currentTask != null) {
                        String typeStr = line.substring(line.indexOf("：") != -1 ? line.indexOf("：") + 1 : line.indexOf(":") + 1).trim();
                        TaskType type = parseTaskType(typeStr);
                        currentTask.setBusinessTypeEnum(type);
                    }
                } else if (!line.isEmpty() && currentTask != null) {
                    // 处理没有前缀的描述行
                    description.append(line).append(" ");
                }
            }

            // 添加最后一个子任务
            if (currentTask != null) {
                currentTask.setDescription(description.toString().trim());
                subtasks.add(currentTask);
            }
        } catch (Exception e) {
            log.error("解析子任务失败: {}", e.getMessage());
        }
        return subtasks;
    }
    
    /**
     * 解析预计时间字符串
     * @param timeStr 时间字符串
     * @return 预计时间（毫秒）
     */
    private long parseEstimatedTime(String timeStr) {
        try {
            // 处理不同格式的时间字符串
            timeStr = timeStr.toLowerCase();
            
            if (timeStr.contains("小时") || timeStr.contains("hour")) {
                // 提取数字部分
                String numStr = timeStr.replaceAll("[^0-9.]", "");
                double hours = Double.parseDouble(numStr);
                return (long) (hours * 60 * 60 * 1000);
            } else if (timeStr.contains("天") || timeStr.contains("day")) {
                String numStr = timeStr.replaceAll("[^0-9.]", "");
                double days = Double.parseDouble(numStr);
                return (long) (days * 24 * 60 * 60 * 1000);
            } else if (timeStr.contains("分钟") || timeStr.contains("minute")) {
                String numStr = timeStr.replaceAll("[^0-9.]", "");
                double minutes = Double.parseDouble(numStr);
                return (long) (minutes * 60 * 1000);
            }
        } catch (Exception e) {
            log.error("解析预计时间失败: {}", e.getMessage());
        }
        return 0;
    }
    
    /**
     * 解析优先级字符串
     * @param priorityStr 优先级字符串
     * @return 任务优先级
     */
    private TaskPriority parsePriority(String priorityStr) {
        priorityStr = priorityStr.toLowerCase();
        if (priorityStr.contains("高") || priorityStr.contains("high")) {
            return TaskPriority.HIGH;
        } else if (priorityStr.contains("中") || priorityStr.contains("medium")) {
            return TaskPriority.MEDIUM;
        } else if (priorityStr.contains("低") || priorityStr.contains("low")) {
            return TaskPriority.LOW;
        }
        return TaskPriority.MEDIUM; // 默认中优先级
    }
    
    /**
     * 解析任务类型字符串
     * @param typeStr 任务类型字符串
     * @return 任务类型
     */
    private TaskType parseTaskType(String typeStr) {
        typeStr = typeStr.toLowerCase();
        if (typeStr.contains("紧急") || typeStr.contains("urgent")) {
            return TaskType.URGENT;
        } else if (typeStr.contains("常规") || typeStr.contains("routine")) {
            return TaskType.ROUTINE;
        } else if (typeStr.contains("复杂") || typeStr.contains("complex")) {
            return TaskType.COMPLEX;
        }
        return TaskType.OTHER; // 默认其他类型
    }

    /**
     * 生成默认子任务（当LLM生成失败时使用）
     * @param plan 任务计划
     * @param task 主任务
     * @return 任务计划
     */
    private Mono<TaskPlan> generateDefaultSubtasks(TaskPlan plan, Task task) {
        plan.getSubtasks().add(new Task(
                UUID.randomUUID().toString(),
                "分析任务需求",
                "详细分析任务的具体需求和目标",
                TaskStatus.PENDING,
                task.getBusinessPriorityEnum(),
                task.getBusinessTypeEnum(),
                task.getId(),
                null,
                null,
                TaskAssigneeType.UNASSIGNED,
                null
        ));

        plan.getSubtasks().add(new Task(
                UUID.randomUUID().toString(),
                "执行任务",
                "按照需求执行任务内容",
                TaskStatus.PENDING,
                task.getBusinessPriorityEnum(),
                task.getBusinessTypeEnum(),
                task.getId(),
                null,
                null,
                TaskAssigneeType.UNASSIGNED,
                null
        ));

        plan.getSubtasks().add(new Task(
                UUID.randomUUID().toString(),
                "验证任务结果",
                "验证任务执行结果是否符合要求",
                TaskStatus.PENDING,
                task.getBusinessPriorityEnum(),
                task.getBusinessTypeEnum(),
                task.getId(),
                null,
                null,
                TaskAssigneeType.UNASSIGNED,
                null
        ));

        return Mono.just(plan);
    }

    /**
     * 协调团队任务分配
     * @param taskPlan 任务计划
     * @return 团队任务计划
     */
    private Mono<TeamTaskPlan> coordinateTeamTasks(TaskPlan taskPlan) {
        TeamTaskPlan teamPlan = new TeamTaskPlan();
        teamPlan.setTaskPlan(taskPlan);
        teamPlan.setTeamAssignments(new HashMap<>());

        // 模拟团队成员及其技能和工作负载
        Map<String, Map<String, Object>> teamMembersInfo = new HashMap<>();
        teamMembersInfo.put("agent1", Map.of(
                "skills", Arrays.asList("开发", "测试"),
                "workload", 2 // 当前工作负载（任务数）
        ));
        teamMembersInfo.put("agent2", Map.of(
                "skills", Arrays.asList("设计", "文档"),
                "workload", 1
        ));
        teamMembersInfo.put("agent3", Map.of(
                "skills", Arrays.asList("开发", "设计"),
                "workload", 3
        ));

        // 为每个子任务分配最合适的团队成员
        for (Task subtask : taskPlan.getSubtasks()) {
            // 分析子任务所需技能
            List<String> requiredSkills = analyzeTaskSkills(subtask);
            
            // 找到最合适的团队成员
            String bestAssignee = findBestAssignee(requiredSkills, teamMembersInfo);
            
            if (bestAssignee != null) {
                // 分配任务
                subtask.setBusinessAssigneeTypeEnum(TaskAssigneeType.INDIVIDUAL);
                subtask.setAssignees(Collections.singletonList(bestAssignee));
                
                // 添加到团队分配中
                teamPlan.getTeamAssignments().put(subtask.getId(), bestAssignee);
                
                // 更新工作负载
                Map<String, Object> memberInfo = teamMembersInfo.get(bestAssignee);
                if (memberInfo != null) {
                    int currentWorkload = (int) memberInfo.get("workload");
                    teamMembersInfo.put(bestAssignee, Map.of(
                            "skills", memberInfo.get("skills"),
                            "workload", currentWorkload + 1
                    ));
                }
            }
        }

        return Mono.just(teamPlan);
    }

    /**
     * 分析任务所需技能
     * @param task 任务
     * @return 所需技能列表
     */
    private List<String> analyzeTaskSkills(Task task) {
        List<String> skills = new ArrayList<>();
        String title = task.getTitle().toLowerCase();
        String description = task.getDescription().toLowerCase();
        
        // 简单的技能分析逻辑，实际项目中可以使用更复杂的NLP技术
        if (title.contains("开发") || description.contains("开发") || title.contains("code") || description.contains("code")) {
            skills.add("开发");
        }
        if (title.contains("测试") || description.contains("测试") || title.contains("test") || description.contains("test")) {
            skills.add("测试");
        }
        if (title.contains("设计") || description.contains("设计") || title.contains("design") || description.contains("design")) {
            skills.add("设计");
        }
        if (title.contains("文档") || description.contains("文档") || title.contains("doc") || description.contains("doc")) {
            skills.add("文档");
        }
        
        // 如果没有分析出技能，返回默认技能
        if (skills.isEmpty()) {
            skills.add("通用");
        }
        
        return skills;
    }

    /**
     * 找到最合适的团队成员
     * @param requiredSkills 所需技能
     * @param teamMembersInfo 团队成员信息
     * @return 最合适的团队成员ID
     */
    @SuppressWarnings("unchecked")
    private String findBestAssignee(List<String> requiredSkills, Map<String, Map<String, Object>> teamMembersInfo) {
        String bestAssignee = null;
        int bestScore = -1;
        int minWorkload = Integer.MAX_VALUE;
        
        for (Map.Entry<String, Map<String, Object>> entry : teamMembersInfo.entrySet()) {
            String memberId = entry.getKey();
            Map<String, Object> memberInfo = entry.getValue();
            List<String> memberSkills = (List<String>) memberInfo.get("skills");
            int workload = (int) memberInfo.get("workload");
            
            // 计算技能匹配度
            int skillScore = 0;
            for (String skill : requiredSkills) {
                if (memberSkills.contains(skill) || memberSkills.contains("通用")) {
                    skillScore += 1;
                }
            }
            
            // 综合考虑技能匹配度和工作负载
            int totalScore = skillScore * 3 - workload; // 技能权重更高
            
            // 选择得分最高的成员
            if (totalScore > bestScore || (totalScore == bestScore && workload < minWorkload)) {
                bestScore = totalScore;
                bestAssignee = memberId;
                minWorkload = workload;
            }
        }
        
        return bestAssignee;
    }

    /**
     * 向BOSS报告并获取批准
     * @param teamTaskPlan 团队任务计划
     * @return 批准后的计划
     */
    private Mono<TeamTaskPlan> getBossApproval(TeamTaskPlan teamTaskPlan) {
        // 构建BOSS批准请求
        StringBuilder approvalRequest = new StringBuilder();
        approvalRequest.append("请求批准以下任务计划：\n");
        approvalRequest.append("主任务：").append(teamTaskPlan.getTaskPlan().getMainTask().getTitle()).append("\n");
        approvalRequest.append("子任务：\n");
        for (Task subtask : teamTaskPlan.getTaskPlan().getSubtasks()) {
            approvalRequest.append("- " + subtask.getTitle() + " (分配给: " + subtask.getAssignees().get(0) + ")\n");
        }

        // 模拟BOSS批准（实际项目中可以调用BOSS智能体进行批准）
        System.out.println("向BOSS发送批准请求：\n" + approvalRequest.toString());
        System.out.println("BOSS批准了任务计划");

        return Mono.just(teamTaskPlan);
    }

    /**
     * 发布任务到团队成员
     * @param teamTaskPlan 批准后的团队任务计划
     * @return 处理结果
     */
    private Mono<TaskProcessingResult> publishTasksToTeam(TeamTaskPlan teamTaskPlan) {
        TaskProcessingResult result = new TaskProcessingResult();
        result.setSuccess(true);
        result.setMessage("任务处理成功");
        result.setTaskId(teamTaskPlan.getTaskPlan().getMainTask().getId());
        result.setSubtaskIds(new ArrayList<>());

        // 保存主任务
        Task mainTask = teamTaskPlan.getTaskPlan().getMainTask();
        return taskManager.processTask(mainTask, "system", false)
                .flatMap(mainTaskResult -> {
                    // 保存子任务
                    Mono<Void> saveSubtasks = Mono.when(
                            teamTaskPlan.getTaskPlan().getSubtasks().stream()
                                    .map(subtask -> {
                                        result.getSubtaskIds().add(subtask.getId());
                                        return taskManager.processTask(subtask, "system", false);
                                    })
                                    .toArray(Mono[]::new)
                    );

                    return saveSubtasks.then(Mono.just(result));
                });
    }

    /**
     * 从分析文本中提取子任务
     * @param analysisText 分析文本
     * @return 子任务列表
     */
    private List<String> extractSubtasks(String analysisText) {
        List<String> subtasks = new ArrayList<>();
        try {
            // 使用正则表达式从分析文本中提取子任务
            // 匹配以数字和点开头的子任务
            java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("\\d+\\.\\s*(.+?)(?=\\d+\\.|$)");
            java.util.regex.Matcher matcher = pattern.matcher(analysisText);
            
            while (matcher.find()) {
                String subtask = matcher.group(1).trim();
                if (!subtask.isEmpty()) {
                    subtasks.add(subtask);
                }
            }
            
            // 如果没有匹配到，尝试匹配其他格式
            if (subtasks.isEmpty()) {
                // 匹配包含"子任务"、"步骤"等关键词的行
                String[] lines = analysisText.split("\\n");
                for (String line : lines) {
                    line = line.trim();
                    if ((line.contains("子任务") || line.contains("步骤")) && !line.isEmpty()) {
                        // 提取子任务内容
                        int colonIndex = line.indexOf("：");
                        if (colonIndex != -1) {
                            String subtask = line.substring(colonIndex + 1).trim();
                            if (!subtask.isEmpty()) {
                                subtasks.add(subtask);
                            }
                        } else {
                            // 尝试提取行中的任务内容
                            String subtask = line.replaceAll("^.*?(子任务|步骤)\\s*[：:]*\\s*", "").trim();
                            if (!subtask.isEmpty()) {
                                subtasks.add(subtask);
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.error("提取子任务失败: {}", e.getMessage());
        }
        return subtasks;
    }

    /**
     * 从分析文本中提取所需技能
     * @param analysisText 分析文本
     * @return 技能列表
     */
    private List<String> extractRequiredSkills(String analysisText) {
        List<String> skills = new ArrayList<>();
        try {
            // 定义常见技能关键词
            List<String> skillKeywords = Arrays.asList(
                "开发", "编程", "编码", "测试", "设计", "文档", "分析", "管理",
                "开发", "测试", "设计", "文档", "分析", "管理", "code", "test",
                "design", "document", "analyze", "manage"
            );
            
            String lowerText = analysisText.toLowerCase();
            for (String keyword : skillKeywords) {
                if (lowerText.contains(keyword.toLowerCase()) && !skills.contains(keyword)) {
                    skills.add(keyword);
                }
            }
            
            // 尝试从"所需技能"、"技能要求"等部分提取
            String[] lines = analysisText.split("\\n");
            boolean inSkillsSection = false;
            for (String line : lines) {
                line = line.trim();
                if (line.contains("所需技能") || line.contains("技能要求") || line.contains("required skills")) {
                    inSkillsSection = true;
                    continue;
                }
                
                if (inSkillsSection) {
                    if (line.isEmpty() || line.matches("\\d+\\. .+")) {
                        // 遇到空行或新的列表项，结束技能部分
                        break;
                    }
                    // 提取技能名称
                    String skill = line.replaceAll("^[\\s\".'-]+|[\\s\".'-]+$", "").trim();
                    if (!skill.isEmpty() && !skills.contains(skill)) {
                        skills.add(skill);
                    }
                }
            }
        } catch (Exception e) {
            log.error("提取所需技能失败: {}", e.getMessage());
        }
        return skills;
    }

    /**
     * 从分析文本中提取预计完成时间
     * @param analysisText 分析文本
     * @return 预计完成时间（毫秒）
     */
    private long extractEstimatedTime(String analysisText) {
        try {
            // 尝试从文本中提取时间信息
            String lowerText = analysisText.toLowerCase();
            
            // 匹配时间格式，如"8小时"、"2天"、"30分钟"
            java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("(\\d+(\\.\\d+)?)\\s*(小时|天|分钟|hour|day|minute)");
            java.util.regex.Matcher matcher = pattern.matcher(lowerText);
            
            if (matcher.find()) {
                double value = Double.parseDouble(matcher.group(1));
                String unit = matcher.group(3).toLowerCase();
                
                if (unit.contains("小时") || unit.contains("hour")) {
                    return (long) (value * 60 * 60 * 1000);
                } else if (unit.contains("天") || unit.contains("day")) {
                    return (long) (value * 24 * 60 * 60 * 1000);
                } else if (unit.contains("分钟") || unit.contains("minute")) {
                    return (long) (value * 60 * 1000);
                }
            }
        } catch (Exception e) {
            log.error("提取预计完成时间失败: {}", e.getMessage());
        }
        return 8 * 60 * 60 * 1000; // 默认8小时
    }

    /**
     * 从分析文本中提取依赖
     * @param analysisText 分析文本
     * @return 依赖列表
     */
    private List<String> extractDependencies(String analysisText) {
        List<String> dependencies = new ArrayList<>();
        try {
            // 尝试从文本中提取依赖信息
            String[] lines = analysisText.split("\\n");
            boolean inDependenciesSection = false;
            
            for (String line : lines) {
                line = line.trim();
                if (line.contains("依赖") || line.contains("depend")) {
                    inDependenciesSection = true;
                    continue;
                }
                
                if (inDependenciesSection) {
                    if (line.isEmpty() || line.matches("\\d+\\. .+")) {
                        // 遇到空行或新的列表项，结束依赖部分
                        break;
                    }
                    // 提取依赖项
                    String dependency = line.replaceAll("^[\\s\".'-]+|[\\s\".'-]+$", "").trim();
                    if (!dependency.isEmpty() && !dependencies.contains(dependency)) {
                        dependencies.add(dependency);
                    }
                }
            }
            
            // 如果没有找到依赖部分，尝试匹配包含"依赖"关键词的句子
            if (dependencies.isEmpty()) {
                java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("依赖[：:]*\\s*(.+?)([。.!?]|$)");
                java.util.regex.Matcher matcher = pattern.matcher(analysisText);
                
                while (matcher.find()) {
                    String dependency = matcher.group(1).trim();
                    if (!dependency.isEmpty() && !dependencies.contains(dependency)) {
                        dependencies.add(dependency);
                    }
                }
            }
        } catch (Exception e) {
            log.error("提取依赖失败: {}", e.getMessage());
        }
        return dependencies;
    }

    /**
     * 任务处理状态枚举
     */
    public enum TaskProcessingStatus {
        PROCESSING,
        COMPLETED,
        FAILED
    }

    /**
     * 任务分析结果
     */
    public static class TaskAnalysisResult {
        private String taskId;
        private String analysisText;
        private List<String> subtasks;
        private List<String> requiredSkills;
        private long estimatedTime;

        // Getters and setters
        public String getTaskId() { return taskId; }
        public void setTaskId(String taskId) { this.taskId = taskId; }
        public String getAnalysisText() { return analysisText; }
        public void setAnalysisText(String analysisText) { this.analysisText = analysisText; }
        public List<String> getSubtasks() { return subtasks; }
        public void setSubtasks(List<String> subtasks) { this.subtasks = subtasks; }
        public List<String> getRequiredSkills() { return requiredSkills; }
        public void setRequiredSkills(List<String> requiredSkills) { this.requiredSkills = requiredSkills; }
        public long getEstimatedTime() { return estimatedTime; }
        public void setEstimatedTime(long estimatedTime) { this.estimatedTime = estimatedTime; }
    }

    /**
     * 任务计划
     */
    public static class TaskPlan {
        private Task mainTask;
        private List<Task> subtasks;

        // Getters and setters
        public Task getMainTask() { return mainTask; }
        public void setMainTask(Task mainTask) { this.mainTask = mainTask; }
        public List<Task> getSubtasks() { return subtasks; }
        public void setSubtasks(List<Task> subtasks) { this.subtasks = subtasks; }
    }

    /**
     * 团队任务计划
     */
    public static class TeamTaskPlan {
        private TaskPlan taskPlan;
        private Map<String, String> teamAssignments; // 任务ID -> 团队成员ID

        // Getters and setters
        public TaskPlan getTaskPlan() { return taskPlan; }
        public void setTaskPlan(TaskPlan taskPlan) { this.taskPlan = taskPlan; }
        public Map<String, String> getTeamAssignments() { return teamAssignments; }
        public void setTeamAssignments(Map<String, String> teamAssignments) { this.teamAssignments = teamAssignments; }
    }

    /**
     * 任务处理结果
     */
    public static class TaskProcessingResult {
        private boolean success;
        private String message;
        private String taskId;
        private List<String> subtaskIds;

        // Getters and setters
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
        public String getTaskId() { return taskId; }
        public void setTaskId(String taskId) { this.taskId = taskId; }
        public List<String> getSubtaskIds() { return subtaskIds; }
        public void setSubtaskIds(List<String> subtaskIds) { this.subtaskIds = subtaskIds; }
    }
}
