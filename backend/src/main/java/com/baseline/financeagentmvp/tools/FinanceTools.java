// 声明工具类所在的包路径
package com.baseline.financeagentmvp.tools;

// 导入审核记录实体类（映射 audit_record 表）
import com.baseline.financeagentmvp.entity.AuditRecord;
// 导入审核记录表的数据访问接口
import com.baseline.financeagentmvp.repository.AuditRecordRepository;
// 导入部门预算表的数据访问接口
import com.baseline.financeagentmvp.repository.DeptBudgetRepository;
// 导入 Lombok 注解，自动生成包含所有 final 字段的构造方法（实现构造器依赖注入）
import lombok.RequiredArgsConstructor;
// 导入 Spring AI 的 @Tool 注解，用于将 Java 方法暴露为大模型可识别的外部工具
import org.springframework.ai.tool.annotation.Tool;
// 导入 Spring AI 的 @ToolParam 注解，用于向大模型描述每个入参的含义与约束
import org.springframework.ai.tool.annotation.ToolParam;
// 导入 @Component 注解，将当前类交给 Spring 容器管理
import org.springframework.stereotype.Component;

// 导入高精度数值类 BigDecimal，避免金融金额计算产生浮点数精度误差
import java.math.BigDecimal;
// 导入 Java NIO 文件工具类，用于读取本地 CSV 文件
import java.nio.file.Files;
// 导入文件路径抽象类 Path
import java.nio.file.Path;
// 导入动态数组实现类 ArrayList
import java.util.ArrayList;
// 导入 List 集合接口
import java.util.List;

// 注册为 Spring Bean，使 AgentController 可以直接注入并挂载到 ChatClient
@Component
// 自动生成 FinanceTools(DeptBudgetRepository, AuditRecordRepository) 构造方法
@RequiredArgsConstructor
public class FinanceTools {

    // 注入部门预算仓库，供查预算和扣减预算使用
    private final DeptBudgetRepository budgetRepo;
    // 注入审核记录仓库，供审核结果持久化落库使用
    private final AuditRecordRepository auditRepo;

    /**
     * Tool 1：业务数据清洗、明细提取与数值异常检测
     */
    // 通过 description 向大模型说明此工具的用途，大模型会据此决定在 SOP 第一步调用它
    @Tool(description = "读取并清洗上传的CSV账单文件，过滤空行和脏数据，计算有效总额，输出报销明细并识别单笔超过5000元的大额异常项。")
    public String cleanAndValidateBill(
            // 通过 @ToolParam 告诉大模型该参数需要填入用户提示词里的本地 CSV 路径
            @ToolParam(description = "服务器上保存的CSV文件路径") String filePath) {
        // 使用 try-catch 捕获文件读取异常，避免工具抛异常中断整个 Agent 对话链路
        try {
            // 按默认 UTF-8 编码将 CSV 文件按行全部读入内存列表
            List<String> lines = Files.readAllLines(Path.of(filePath));
            // 初始化本次账单的有效总金额为 0
            BigDecimal validTotal = BigDecimal.ZERO;
            // 初始化被过滤掉的脏数据行数计数器
            int dirtyRows = 0;
            // 初始化数值异常告警列表（存放非正数金额或单笔超 5000 元的明细）
            List<String> anomalies = new ArrayList<>();
            // 新增：初始化有效报销明细列表，把每笔报销项名称和金额传给大模型做“语义合规判断”
            List<String> validItems = new ArrayList<>();

            // 从下标 1 开始遍历（跳过下标 0 的表头行“部门,报销项,金额”）
            for (int i = 1; i < lines.size(); i++) {
                // 获取当前行并去除首尾空格与不可见空白符
                String line = lines.get(i).trim();
                // 如果是空行，脏数据计数加 1 并跳过本轮循环
                if (line.isEmpty()) {
                    dirtyRows++;
                    continue;
                }
                // 按英文逗号切分列数据：cols[0]=部门, cols[1]=报销项, cols[2]=金额
                String[] cols = line.split(",");
                // 若列数少于 3 列，或金额列为空白，视为残缺脏数据行并跳过
                if (cols.length < 3 || cols[2].trim().isEmpty()) {
                    dirtyRows++;
                    continue;
                }
                // 尝试把第 3 列字符串解析成高精度数字 BigDecimal
                try {
                    // 去除金额前后空格并转换为 BigDecimal 对象
                    BigDecimal amount = new BigDecimal(cols[2].trim());
                    // 校验金额是否小于等于 0（compareTo 返回 <= 0 表示非正数）
                    if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                        // 将非正数异常记录到告警列表（i + 1 为文件实际行号），不计入有效总额
                        anomalies.add("第" + (i + 1) + "行金额非正数: " + amount);
                        continue;
                    }
                    // 将合法金额累加进有效总额
                    validTotal = validTotal.add(amount);
                    // 记录该笔有效报销的具体名目和金额（如“办公用品-PS5游戏机(2999元)”），供大模型审核合理性
                    validItems.add(cols[1].trim() + "(" + amount + "元)");
                    // 数值风控规则：检查单笔金额是否严格大于 5000 元
                    if (amount.compareTo(new BigDecimal("5000")) > 0) {
                        // 超过 5000 元则写入异常告警列表（注意：大额合法支出仍保留在有效总额里）
                        anomalies.add("第" + (i + 1) + "行[" + cols[1] + "]单笔超5000元: " + amount);
                    }
                } catch (NumberFormatException e) {
                    // 如果金额列是非数字文本（例如 "abc"），捕获转换异常，记为脏数据跳过而不让程序崩溃
                    dirtyRows++;
                }
            }

            // 将汇总好的有效总额、有效报销明细、脏数据行数和异常告警拼成清晰文本，回传给大模型进行下一步推理
            return String.format("清洗完成。有效总金额: %s 元；有效明细: [%s]；过滤脏数据行: %d 行；异常告警: %s",
                    validTotal,
                    validItems.isEmpty() ? "无" : String.join(", ", validItems),
                    dirtyRows,
                    anomalies.isEmpty() ? "无" : String.join("; ", anomalies));
        } catch (Exception e) {
            // 若文件不存在或权限/编码错误，将异常信息作为文本返回给大模型感知
            return "文件读取失败: " + e.getMessage();
        }
    }

    /**
     * Tool 2：查库对账（获取部门实时预算）
     */
    // 向大模型暴露查询部门预算的工具
    @Tool(description = "根据部门名称查询MySQL中的部门总预算、已用预算和剩余可用预算。")
    public String queryBudgetFromDB(
            // 向大模型说明需要传入部门名称字符串
            @ToolParam(description = "部门名称，例如：研发部、市场部") String department) {
        // 调用 JPA 按部门名查询 dept_budget 表，返回 Optional<DeptBudget> 防止空指针
        return budgetRepo.findByDepartment(department)
                // 如果查到了该部门的记录，则进入 map Lambda 表达式计算剩余预算
                .map(b -> {
                    // 使用 BigDecimal.subtract 做精确减法：剩余预算 = 总预算 - 已用预算
                    BigDecimal remaining = b.getTotalBudget().subtract(b.getUsedBudget());
                    // 将总预算、已用预算和剩余预算格式化为文本回传给大模型
                    return String.format("部门[%s] 总预算: %s, 已用: %s, 剩余可用: %s",
                            b.getDepartment(), b.getTotalBudget(), b.getUsedBudget(), remaining);
                })
                // 如果数据库里查不到该部门，走 orElse 返回兜底提示文本
                .orElse("未查到部门[" + department + "]的预算记录");
    }

    /**
     * Tool 3：审核结果落库与扣款（内置双重代码级兜底，配合 Human-in-the-loop）
     */
    // 向大模型暴露结果提交工具，并在描述中再次约束异常情况必须提交 PENDING_APPROVAL
    @Tool(description = "提交最终的报销审核结果并写入数据库。注意：若存在单笔超5000元、超预算或疑似违规消费，状态必须传 PENDING_APPROVAL 等待人工审批。")
    public String submitAuditResult(
            // 入参 1：报销部门名称
            @ToolParam(description = "部门名称") String department,
            // 入参 2：清洗后得出的有效总金额
            @ToolParam(description = "本次报销有效总金额") BigDecimal totalAmount,
            // 入参 3：状态枚举——刻意只暴露 APPROVED 和 PENDING_APPROVAL，从源头限制 AI 不能直接驳回
            @ToolParam(description = "审核状态：仅允许 APPROVED(自动通过) 或 PENDING_APPROVAL(需人工审批)") String status,
            // 入参 4：大模型给出的审核结论与风控理由
            @ToolParam(description = "审核结论及依据") String reason) {

        // 工程级兜底 1（权限最小化）：即使大模型幻觉传入 REJECTED 或其他非法状态，也强制改为待人工审批，防止误杀后无法人工改判
        if (!"APPROVED".equals(status) && !"PENDING_APPROVAL".equals(status)) {
            status = "PENDING_APPROVAL";
            reason = "[系统权限兜底-AI无直接驳回权，转人工复核] " + reason;
        }

        // 工程级兜底 2（资金红线）：即使大模型幻觉想直接自动放行，只要有效总额超 5000 元，代码层强制拦截为待人工审批
        if ("APPROVED".equals(status) && totalAmount.compareTo(new BigDecimal("5000")) > 0) {
            status = "PENDING_APPROVAL";
            reason = "[系统风控强制拦截-总额超5000] " + reason;
        }

        // 创建一条新的审核流水实体对象
        AuditRecord record = new AuditRecord();
        // 设置部门名称
        record.setDepartment(department);
        // 设置本次有效报销总金额
        record.setTotalAmount(totalAmount);
        // 设置经过代码层兜底校验后的最终审核状态
        record.setStatus(status);
        // 设置审核结论及风控依据
        record.setReason(reason);
        // 执行 INSERT 写入 MySQL 的 audit_record 表，并返回带有自增主键 ID 的实体对象
        AuditRecord saved = auditRepo.save(record);

        // 仅当最终状态为 APPROVED（自动通过）时才立刻扣减部门预算；PENDING_APPROVAL 挂起单据不动资金
        if ("APPROVED".equals(status)) {
            // 查出对应部门的预算记录，若存在则累加已用预算
            budgetRepo.findByDepartment(department).ifPresent(b -> {
                // 精确加法：最新已用预算 = 原已用预算 + 本次报销总额
                b.setUsedBudget(b.getUsedBudget().add(totalAmount));
                // 执行 UPDATE 更新回 MySQL 的 dept_budget 表
                budgetRepo.save(b);
            });
        }

        // 将数据库生成的单号 ID 和最终落地状态回传给大模型，让大模型在最终答复中准确汇报给用户
        return String.format("审核记录已入库，单号ID: %d，当前状态: %s", saved.getId(), saved.getStatus());
    }
}