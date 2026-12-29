CREATE DATABASE IF NOT EXISTS finance_agent DEFAULT CHARSET utf8mb4;
USE finance_agent;

-- 1. 部门预算表
CREATE TABLE dept_budget (
                             id BIGINT AUTO_INCREMENT PRIMARY KEY,
                             department VARCHAR(50) NOT NULL UNIQUE COMMENT '部门名称',
                             total_budget DECIMAL(12, 2) NOT NULL COMMENT '总预算',
                             used_budget DECIMAL(12, 2) NOT NULL DEFAULT 0.00 COMMENT '已用预算'
);

-- 2. 审核记录表
CREATE TABLE audit_record (
                              id BIGINT AUTO_INCREMENT PRIMARY KEY,
                              department VARCHAR(50) NOT NULL COMMENT '部门名称',
                              total_amount DECIMAL(12, 2) NOT NULL COMMENT '本次报销总额',
                              status VARCHAR(30) NOT NULL COMMENT 'APPROVED / REJECTED / PENDING_APPROVAL',
                              reason TEXT COMMENT '审核结论与异常说明',
                              created_at DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- 初始化测试数据
INSERT INTO dept_budget (department, total_budget, used_budget) VALUES
                                                                    ('研发部', 50000.00, 12000.00),
                                                                    ('市场部', 20000.00, 18000.00);