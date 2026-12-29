// 声明数据访问层接口所在的包路径
package com.baseline.financeagentmvp.repository;

// 导入对应的审核记录实体类
import com.baseline.financeagentmvp.entity.AuditRecord;
// 导入 Spring Data JPA 通用仓库接口
import org.springframework.data.jpa.repository.JpaRepository;

// 继承 JpaRepository 后直接获得 save()、findAll()、findById() 等基础 CRUD 能力，无需手写 SQL
public interface AuditRecordRepository extends JpaRepository<AuditRecord, Long> {
}