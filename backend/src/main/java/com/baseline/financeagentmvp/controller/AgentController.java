// 声明控制器类所在的包路径
package com.baseline.financeagentmvp.controller;

// 导入审核记录实体类
import com.baseline.financeagentmvp.entity.AuditRecord;
// 新增：导入部门预算实体类，供 /budgets 接口返回部门预算列表使用
import com.baseline.financeagentmvp.entity.DeptBudget;
// 导入审核记录表仓库
import com.baseline.financeagentmvp.repository.AuditRecordRepository;
// 导入部门预算表仓库
import com.baseline.financeagentmvp.repository.DeptBudgetRepository;
// 导入封装好的 3 个财务 Agent 工具类
import com.baseline.financeagentmvp.tools.FinanceTools;
// 导入 Lombok 构造器注入注解
import lombok.RequiredArgsConstructor;
// 导入 Spring AI 高层对话客户端
import org.springframework.ai.chat.client.ChatClient;
// 导入 Spring Web REST 接口相关注解
import org.springframework.web.bind.annotation.*;
// 导入 Spring 处理表单上传文件的包装类 MultipartFile
import org.springframework.web.multipart.MultipartFile;

// 导入 NIO 文件工具类，用于创建本地临时文件
import java.nio.file.Files;
// 导入 NIO 路径对象
import java.nio.file.Path;
// 导入集合接口 List
import java.util.List;
// 导入键值对接口 Map
import java.util.Map;

// 声明为 REST 风格控制器，所有方法返回值自动序列化为 JSON 响应体
@RestController
// 统一为当前类下所有接口加上路径前缀 /api/agent
@RequestMapping("/api/agent")
// 开启跨域支持，允许本地不同端口的 Vue 前端（如 5173）直接调用后端（8080）
@CrossOrigin(origins = "*")
// 自动生成全参构造方法，完成下方 4 个 final 成员变量的依赖注入
@RequiredArgsConstructor
public class AgentController {

    // 注入已在 AgentConfig 中绑定财务 SOP 的 ChatClient
    private final ChatClient chatClient;
    // 注入包含 3 个 @Tool 技能的 FinanceTools 实例
    private final FinanceTools financeTools;
    // 注入审核记录表操作仓库
    private final AuditRecordRepository auditRepo;
    // 注入部门预算表操作仓库
    private final DeptBudgetRepository budgetRepo;

    // 接口 1：POST /api/agent/audit —— 接收前端上传的 CSV 账单并触发 Agent 自主审核
    @PostMapping("/audit")
    public Map<String, Object> auditBill(
            // 绑定 HTTP 表单中名为 "file" 的上传文件字段
            @RequestParam("file") MultipartFile file,
            // 绑定 HTTP 表单中名为 "department" 的报销部门名称字段
            @RequestParam("department") String department) throws Exception {

        // 在操作系统临时目录创建前缀为 bill_、后缀为 .csv 的唯一空文件，防止多并发上传互相覆盖
        Path tempFile = Files.createTempFile("bill_", ".csv");
        // 将上传的内存/网络文件流实际写入该磁盘临时文件，供 Tool 1 按路径读取
        file.transferTo(tempFile.toFile());

        // 拼接本次任务的用户提示词，把部门名和服务器上的文件绝对路径告诉大模型
        String userPrompt = String.format("请审核[%s]提交的报销账单，文件路径为：%s",
                department, tempFile.toAbsolutePath());

        // 启动 Spring AI 的 Agent 调用链
        String reply = chatClient.prompt()
                // 填充用户指令（System Prompt 已在 AgentConfig 里默认绑定）
                .user(userPrompt)
                // 挂载 FinanceTools，将 3 个 @Tool 方法转为 JSON Schema 发给大模型并授权回调
                .tools(financeTools)
                // 阻塞执行完整的“大模型下发指令 ↔ 本地反射跑 Java 工具 ↔ 结果回传模型”多轮循环
                .call()
                // 提取循环结束后大模型生成的最终自然语言审核报告
                .content();

        // 组装不可变 Map 并自动序列化为 JSON 返回：包含 Agent 的文本报告 + 数据库最新全部审核记录
        return Map.of(
                "reply", reply,
                "records", auditRepo.findAll()
        );
    }

    // 接口 2：GET /api/agent/records —— 查询历史所有审核台账记录
    @GetMapping("/records")
    public List<AuditRecord> listRecords() {
        // 查询并返回 MySQL audit_record 表中的全部记录
        return auditRepo.findAll();
    }

    // 接口 3：POST /api/agent/approve/{id}?pass=true/false —— 人工审批闭环接口（Human-in-the-Loop）
    @PostMapping("/approve/{id}")
    public AuditRecord manualApprove(
            // 从 URL 路径中提取待审批单据的主键 ID
            @PathVariable Long id,
            // 从查询参数中提取人工决策（true=批准通过，false=驳回）
            @RequestParam boolean pass) {
        // 根据 ID 查询审核记录，如果该单号不存在则抛出异常
        AuditRecord record = auditRepo.findById(id).orElseThrow();
        // 状态机幂等校验：只允许处理“待人工审批”的单据，防止已审批单据被重复点击导致预算重复扣减
        if (!"PENDING_APPROVAL".equals(record.getStatus())) {
            return record;
        }
        // 根据人工决定更新单据状态为 APPROVED 或 REJECTED
        record.setStatus(pass ? "APPROVED" : "REJECTED");
        // 在原有 Agent 审核理由末尾追加人工审批标记，确保全链路可审计追溯
        record.setReason(record.getReason() + (pass ? " | [人工审批通过]" : " | [人工审批驳回]"));
        // 只有人工批准通过时，才补执行部门预算扣减
        if (pass) {
            // 按部门名查询预算池记录
            budgetRepo.findByDepartment(record.getDepartment()).ifPresent(b -> {
                // 累加已用预算
                b.setUsedBudget(b.getUsedBudget().add(record.getTotalAmount()));
                // 将最新预算保存回 dept_budget 表
                budgetRepo.save(b);
            });
        }
        // 保存更新后的审核记录并返回给前端刷新表格
        return auditRepo.save(record);
    }

    // 接口 4（新增）：GET /api/agent/budgets —— 查询各部门实时预算池，供前端顶部看板进度条渲染
    @GetMapping("/budgets")
    public List<DeptBudget> listBudgets() {
        // 查询并返回 MySQL dept_budget 表中的全部部门预算记录
        return budgetRepo.findAll();
    }
}