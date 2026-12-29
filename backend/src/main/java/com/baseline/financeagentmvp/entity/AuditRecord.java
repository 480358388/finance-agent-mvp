// 声明实体类所在的包路径
package com.baseline.financeagentmvp.entity;

// 导入 Jakarta JPA 持久化注解
import jakarta.persistence.*;
// 导入 Lombok 的 @Data 注解
import lombok.Data;

// 导入高精度金额类型
import java.math.BigDecimal;
// 导入日期时间类型，记录审核单生成时间
import java.time.LocalDateTime;

// 编译期自动生成 getter/setter 等样板代码
@Data
// 声明为 JPA 数据库实体
@Entity
// 映射到 MySQL 中的 audit_record 表
@Table(name = "audit_record")
public class AuditRecord {
    // 标识主键（即对外展示的审核单号 ID）
    @Id
    // 使用数据库自增主键策略
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    // 提交报销的部门名称
    private String department;
    // 清洗后的本次报销有效总金额（映射为 total_amount 列）
    private BigDecimal totalAmount;
    // 审核状态：APPROVED（已通过）/ PENDING_APPROVAL（待人工审批）/ REJECTED（已驳回）
    private String status;
    // 审核结论、异常详情及人工审批追加说明
    private String reason;
    // 记录创建时间，对象实例化时默认取当前系统时间（映射为 created_at 列）
    private LocalDateTime createdAt = LocalDateTime.now();
}