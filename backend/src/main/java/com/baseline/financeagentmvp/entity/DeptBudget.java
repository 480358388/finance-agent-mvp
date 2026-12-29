// 声明实体类所在的包路径
package com.baseline.financeagentmvp.entity;

// 导入 Jakarta JPA 持久化注解（@Entity、@Table、@Id 等）
import jakarta.persistence.*;
// 导入 Lombok 的 @Data 注解，编译期自动生成 getter/setter/toString/equals/hashCode
import lombok.Data;

// 导入高精度数值类 BigDecimal，避免金融金额计算出现浮点数精度丢失
import java.math.BigDecimal;

// 自动生成所有字段的访问器与通用方法
@Data
// 声明该类为 JPA 实体，与数据库表建立 ORM 映射
@Entity
// 指定映射到 MySQL 中的 dept_budget 表
@Table(name = "dept_budget")
public class DeptBudget {
    // 标识该字段为数据库表主键
    @Id
    // 指定主键采用数据库自增策略（对应 MySQL 的 AUTO_INCREMENT）
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    // 部门名称（自动映射为数据库 department 列）
    private String department;
    // 部门总预算金额（自动按驼峰转下划线映射为 total_budget 列）
    private BigDecimal totalBudget;
    // 部门已使用预算金额（自动映射为 used_budget 列）
    private BigDecimal usedBudget;
}