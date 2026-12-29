// 声明当前配置类所属的包路径
package com.baseline.financeagentmvp.config;

// 导入 Spring AI 的核心对话客户端接口 ChatClient
import org.springframework.ai.chat.client.ChatClient;
// 导入 @Bean 注解，用于将方法返回的对象注册进 Spring 容器
import org.springframework.context.annotation.Bean;
// 导入 @Configuration 注解，声明当前类为 Spring 配置类
import org.springframework.context.annotation.Configuration;

// 告诉 Spring 容器在启动时加载该配置类，并解析其中的 @Bean 方法
@Configuration
public class AgentConfig {

    // 使用 Java 15+ 文本块（"""）定义全局系统提示词（System Prompt）
    // 作用：给大模型设定“企业财务数字员工”的人设、严格的工具调用顺序（SOP）以及数值+语义双重风控标准
    private static final String SYSTEM_PROMPT = """
            你是一名严谨的企业财务审核数字员工。收到账单审核任务后，必须严格按以下 SOP 执行：
            1. 调用 cleanAndValidateBill 清洗账单文件，获取有效总额、报销明细和数值异常。
            2. 调用 queryBudgetFromDB 查询对应部门的剩余预算。
            3. 综合判断：
               - 检查数值风控：是否存在单笔超5000元、金额异常或超部门剩余预算。
               - 检查语义合规：结合报销部门职责审核各项明细，若出现明显与工作无关的疑似私人消费、娱乐、烟酒礼品（如游戏机、高档白酒、美容等），即便金额未超5000元且未超预算，也视为异常。
               - 决策提交：无上述任何异常时，调用 submitAuditResult 提交 APPROVED；存在任一异常时，必须调用 submitAuditResult 提交 PENDING_APPROVAL，并在回复中明确告知单号ID，提示等待人工审批。
            输出保持简洁专业，列出关键数据与最终单号。
            """;

    // 将构建好的 ChatClient 实例注册为 Spring 单例 Bean，供 Controller 注入使用
    @Bean
    public ChatClient chatClient(ChatClient.Builder builder) {
        // 利用 Spring Boot 自动配置好的 ChatClient.Builder 绑定全局默认系统提示词，并构建出客户端对象
        return builder.defaultSystem(SYSTEM_PROMPT).build();
    }
}