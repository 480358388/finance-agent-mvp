# AI 财务审核数字员工工作台 (Finance Agent MVP)

基于 **Spring AI (Function Calling)** 与 **Vue 3** 构建的智能财务报销审核系统。系统将大模型的语义理解能力与传统后端的硬规则风控相结合，实现从账单上传、脏数据清洗、预算校验、语义合规审计到 **Human-in-the-Loop（人工审批闭环）** 的完整业务流程。

---

## 核心功能与亮点

* **自动化账单清洗**：支持上传 CSV 格式报销账单，自动过滤负数、非数字、空值等脏数据并统计有效金额。
* **部门预算池实时监控**：基于 MySQL 持久化管理各部门预算总额与已用额度，审核通过后自动扣减，超支自动拦截。
* **LLM 语义合规风控**：通过 Spring AI Function Calling 驱动大模型自主调用业务工具，精准识别**私人娱乐消费**（如 KTV、游戏机）及**跨部门错报**（如研发部报销市场推广费）等传统规则难以发现的隐蔽风险。
* **硬规则兜底机制**：在代码层强制拦截超额账单（如总额超 ¥5,000），即便大模型判断明细合规也会强制转入人工复核，防止 AI 幻觉导致的资金风险。
* **Human-in-the-Loop 人工闭环**：高风险或超额单据自动挂起为 `PENDING_APPROVAL` 状态，前端弹窗展示风控依据，支持财务人员一键“批准并扣减预算”或“驳回申请”。

---

## 技术栈

| 模块 | 技术选型 |
| :--- | :--- |
| **后端框架** | Java 17, Spring Boot 3.4.5, Spring Data JPA |
| **AI 编排** | Spring AI (Function Calling / Tool Calling), DeepSeek API |
| **数据库** | MySQL 8.0 (`dept_budget`, `audit_record`) |
| **前端框架** | Vue 3, Vite, Element Plus, Axios |

---

## 业务执行流程

1. 前端选择报销部门并上传 CSV 账单（格式：`部门,报销项目,金额`）。
2. 后端接收文件并唤醒 AI Agent，Agent 依次通过 Function Calling 调用：
   * `cleanAndValidateBill`：解析账单并剔除脏数据。
   * 预算查询工具：校验部门剩余可用预算。
3. AI 综合预算状态、金额阈值与报销事由的语义合规性，生成审核报告并写入台账：
   * **低风险且合规**：自动通过（`APPROVED`）并实时扣减预算。
   * **存在异常/超额/语义违规**：挂起为待审批（`PENDING_APPROVAL`），交由人工复核。

---

## 快速启动

### 1. 数据库准备
在 MySQL 中创建数据库，并在 `dept_budget` 表中初始化部门预算数据（如研发部、市场部）。

### 2. 启动后端 (`backend`)
1. 在 `src/main/resources/application.yml` 中配置你的 MySQL 连接信息及 DeepSeek API Key。
2. 使用 IntelliJ IDEA 或 Maven 启动 Spring Boot 应用（默认端口 `8080`）。

### 3. 启动前端 (`frontend`)
```bash
cd frontend
npm install
npm run dev