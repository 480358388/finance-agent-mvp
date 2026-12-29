// 声明数据访问层接口所在的包路径
package com.baseline.financeagentmvp.repository;

// 导入对应的部门预算实体类
import com.baseline.financeagentmvp.entity.DeptBudget;
// 导入 Spring Data JPA 通用仓库接口，内置增删改查方法
import org.springframework.data.jpa.repository.JpaRepository;

// 导入 Optional 容器类，用于安全处理“查无此部门”的空值情况
import java.util.Optional;

// 继承 JpaRepository<实体类型, 主键类型>，Spring 会在运行时自动生成 SQL 实现代理类
public interface DeptBudgetRepository extends JpaRepository<DeptBudget, Long> {
    // 按方法名派生查询：自动生成 SELECT * FROM dept_budget WHERE department = ?
    Optional<DeptBudget> findByDepartment(String department);
}