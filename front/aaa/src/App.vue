<!-- template 区域：定义页面的 HTML 结构与 Vue 模板指令 -->
<template>
  <!-- 页面最外层居中容器 -->
  <div class="page-wrap">
    <!-- 顶部标题栏：左侧展示系统名称与副标题，右侧放置手动刷新按钮 -->
    <div class="header">
      <!-- 左侧标题文本区 -->
      <div>
        <!-- 主标题 -->
        <h2>AI 财务审核数字员工工作台</h2>
        <!-- 技术栈与核心卖点副标题 -->
        <span class="sub">Spring AI Function Calling · 语义合规风控 · Human-in-the-Loop 人工审批闭环</span>
      </div>
      <!-- 点击触发 loadData 重新拉取预算与记录；:loading 绑定加载态防止重复点击 -->
      <el-button @click="loadData" :loading="loadingData" plain>刷新数据</el-button>
    </div>

    <!-- 1. 部门预算实时看板：el-row 栅格行，gutter="16" 设置列间距为 16px -->
    <el-row :gutter="16" class="mb-16">
      <!-- 栅格列：占 12/24（即每行并排展示 2 个部门），v-for 遍历后端返回的 budgets 数组，:key 绑定唯一 id -->
      <el-col :span="12" v-for="b in budgets" :key="b.id">
        <!-- Element Plus 卡片容器，shadow="never" 使用简洁无阴影边框风格 -->
        <el-card shadow="never">
          <!-- 卡片头部：左侧显示部门名，右侧显示已用金额与总预算（转为 Number 并保留两位小数） -->
          <div class="budget-head">
            <!-- 加粗展示部门预算池名称 -->
            <strong>{{ b.department }} 预算池</strong>
            <!-- 展示已用预算 / 总预算 -->
            <span>已用 ¥{{ Number(b.usedBudget).toFixed(2) }} / 总额 ¥{{ Number(b.totalBudget).toFixed(2) }}</span>
          </div>
          <!-- 预算消耗进度条：:percentage 计算百分比；使用率达到 85% 及以上时切换为红色 exception 告警样式 -->
          <el-progress
            :percentage="calcPercent(b.usedBudget, b.totalBudget)"
            :status="calcPercent(b.usedBudget, b.totalBudget) >= 85 ? 'exception' : ''"
          />
          <!-- 卡片底部：实时计算并展示剩余可用金额（总预算 - 已用预算） -->
          <div class="budget-foot">
            剩余可用：<strong>¥{{ (Number(b.totalBudget) - Number(b.usedBudget)).toFixed(2) }}</strong>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 2. 主业务操作区：左侧 9 栏为上传与报告区，右侧 15 栏为审核台账表格 -->
    <el-row :gutter="16">
      <!-- 左侧操作列（占 9/24 宽度） -->
      <el-col :span="9">
        <!-- 账单上传卡片 -->
        <el-card shadow="never" header="上传报销账单 (CSV)">
          <!-- 表单容器，label-position="top" 让标签位于输入框正上方 -->
          <el-form label-position="top">
            <!-- 表单项 1：报销部门下拉框 -->
            <el-form-item label="报销部门">
              <!-- v-model 双向绑定选中的部门名称，宽度撑满父容器 -->
              <el-select v-model="department" placeholder="选择部门" style="width: 100%">
                <!-- 动态渲染数据库里查出来的全部部门选项 -->
                <el-option
                  v-for="b in budgets"
                  :key="b.department"
                  :label="b.department"
                  :value="b.department"
                />
              </el-select>
            </el-form-item>

            <!-- 表单项 2：CSV 文件拖拽上传区 -->
            <el-form-item label="账单文件（格式：部门,报销项,金额）">
              <!--
                ref="uploadRef"：获取组件实例，提交后用于调用 clearFiles() 清空文件列表
                drag：开启拖拽上传模式
                action="#"：禁用组件自带的默认上传地址（改由下方按钮通过 axios 手动提交）
                accept=".csv"：限制文件选择框只展示 CSV 文件
                :limit="1"：每次仅允许选中 1 个账单文件
                :auto-upload="false"：选完文件不立即发请求，等点击提交按钮再发
                :on-change：选中文件时触发 handleFileChange 保存原始 File 对象
                :on-remove：移除文件时清空 selectedFile 状态
              -->
              <el-upload
                ref="uploadRef"
                drag
                action="#"
                accept=".csv"
                :limit="1"
                :auto-upload="false"
                :on-change="handleFileChange"
                :on-remove="() => (selectedFile = null)"
              >
                <!-- 拖拽区内部引导提示 -->
                <div class="upload-tip">将 CSV 文件拖到此处，或 <em>点击选取</em></div>
              </el-upload>
            </el-form-item>

            <!-- 提交审核按钮：auditing 为 true 时进入加载转圈态并切换文案，点击触发 submitAudit -->
            <el-button
              type="primary"
              style="width: 100%"
              :loading="auditing"
              @click="submitAudit"
            >
              <!-- 根据是否正在调用大模型动态切换按钮提示文本 -->
              {{ auditing ? '数字员工正在清洗、查库与风控推理...' : '提交 AI 数字员工审核' }}
            </el-button>
          </el-form>
        </el-card>

        <!-- Agent 审核报告卡片：仅当 agentReply 有内容（v-if）时才渲染展示 -->
        <el-card shadow="never" header="Agent 审核报告" class="mt-16" v-if="agentReply">
          <!-- 使用 pre 标签保留大模型回复中的换行和排版格式 -->
          <pre class="reply-box">{{ agentReply }}</pre>
        </el-card>
      </el-col>

      <!-- 右侧台账列（占 15/24 宽度） -->
      <el-col :span="15">
        <!-- 审核记录台账卡片 -->
        <el-card shadow="never" header="审核记录台账（audit_record）">
          <!-- 数据表格：绑定 records 数组，开启斑马纹（stripe）、边框（border）和紧凑尺寸（size="small"） -->
          <el-table :data="records" stripe border size="small">
            <!-- 单号列，直接读取 row.id -->
            <el-table-column prop="id" label="单号" width="60" align="center" />
            <!-- 部门列，直接读取 row.department -->
            <el-table-column prop="department" label="部门" width="85" />
            <!-- 有效金额列：使用作用域插槽格式化货币符号和两位小数，右对齐便于财务核对 -->
            <el-table-column label="有效金额" width="100" align="right">
              <!-- #default="{ row }" 解构获取当前行数据对象 -->
              <template #default="{ row }">¥{{ Number(row.totalAmount).toFixed(2) }}</template>
            </el-table-column>
            <!-- 审核状态列：根据 status 枚举值渲染不同颜色的状态标签 -->
            <el-table-column label="状态" width="115" align="center">
              <!-- 状态列自定义插槽 -->
              <template #default="{ row }">
                <!-- 自动通过或人工通过：绿色标签 -->
                <el-tag v-if="row.status === 'APPROVED'" type="success">已通过</el-tag>
                <!-- 触发风控等待审批：橙色告警标签 -->
                <el-tag v-else-if="row.status === 'PENDING_APPROVAL'" type="warning">待人工审批</el-tag>
                <!-- 人工驳回：红色危险标签 -->
                <el-tag v-else type="danger">已驳回</el-tag>
              </template>
            </el-table-column>
            <!-- 审核结论列：show-overflow-tooltip 内容过长时自动省略，鼠标悬停气泡展示全文 -->
            <el-table-column prop="reason" label="审核结论与风控依据" show-overflow-tooltip />
            <!-- 操作列：仅对 PENDING_APPROVAL 状态展示人工审批按钮，其余显示已闭环 -->
            <el-table-column label="操作" width="100" align="center">
              <!-- 操作列自定义插槽 -->
              <template #default="{ row }">
                <!-- 待审批单据展示黄色“人工审批”按钮，点击打开审批弹窗 -->
                <el-button
                  v-if="row.status === 'PENDING_APPROVAL'"
                  type="warning"
                  size="small"
                  @click="openApproveDialog(row)"
                >
                  人工审批
                </el-button>
                <!-- 已通过或已驳回单据不可重复审批，展示灰色提示文本 -->
                <span v-else class="done-text">已闭环</span>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <!-- 3. 异常单人工审批弹窗（Human-in-the-Loop）：v-model 绑定 dialogVisible 控制显示与隐藏 -->
    <el-dialog
      v-model="dialogVisible"
      title="触发风控拦截 · 等待人工审批"
      width="500px"
    >
      <!-- 弹窗内容主体：确保 currentRecord 非空时再渲染 -->
      <div v-if="currentRecord" class="dialog-body">
        <!-- 顶部橙色风险提示条，明确告知用户尚未扣款 -->
        <el-alert
          title="AI 数字员工检测到异常或高风险项，已暂停预算扣减，请人工复核决策。"
          type="warning"
          :closable="false"
          show-icon
          class="mb-16"
        />
        <!-- 单列带边框的描述列表，结构化展示待审单据的核心详情 -->
        <el-descriptions :column="1" border size="small">
          <!-- 展示单号 -->
          <el-descriptions-item label="审核单号">#{{ currentRecord.id }}</el-descriptions-item>
          <!-- 展示申请部门 -->
          <el-descriptions-item label="申请部门">{{ currentRecord.department }}</el-descriptions-item>
          <!-- 加粗展示本次报销有效总额 -->
          <el-descriptions-item label="有效总额">
            <strong>¥{{ Number(currentRecord.totalAmount).toFixed(2) }}</strong>
          </el-descriptions-item>
          <!-- 展示大模型或系统风控给出的具体拦截原因 -->
          <el-descriptions-item label="拦截原因">{{ currentRecord.reason }}</el-descriptions-item>
        </el-descriptions>
      </div>
      <!-- 弹窗底部操作按钮插槽 -->
      <template #footer>
        <!-- 关闭弹窗按钮，保持待审批状态留待后续处理 -->
        <el-button @click="dialogVisible = false">稍后处理</el-button>
        <!-- 人工驳回按钮，调用 handleApprove(false) 走后端驳回逻辑（不扣预算） -->
        <el-button type="danger" :loading="approving" @click="handleApprove(false)">
          驳回申请
        </el-button>
        <!-- 人工批准按钮，调用 handleApprove(true) 走后端通过逻辑并扣减预算 -->
        <el-button type="success" :loading="approving" @click="handleApprove(true)">
          批准通过并扣减预算
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<!-- script setup 区域：Vue 3 组合式 API 业务逻辑脚本 -->
<script setup>
// 导入 ref（声明响应式变量）和 onMounted（组件挂载完成后的生命周期钩子）
import { ref, onMounted } from 'vue'
// 导入 axios 库，用于向 Spring Boot 后端发送异步 HTTP 请求
import axios from 'axios'
// 导入 Element Plus 的轻提示工具 ElMessage，用于弹出成功/警告/错误提示条
import { ElMessage } from 'element-plus'

// 定义 Spring Boot 后端 Agent 接口的基础 URL 前缀
const API_BASE = 'http://localhost:8080/api/agent'

// 响应式数组：存储各部门预算池列表（来自 GET /budgets）
const budgets = ref([])
// 响应式数组：存储全部历史审核台账记录（来自 GET /records）
const records = ref([])
// 响应式字符串：当前下拉框选中的报销部门，默认选“研发部”
const department = ref('研发部')
// 响应式对象：保存用户选中待上传的原始 CSV File 对象
const selectedFile = ref(null)
// 模板引用：绑定页面上的 <el-upload> 组件实例，便于提交后清空已选文件
const uploadRef = ref(null)

// 布尔状态：控制“刷新数据”按钮的加载转圈动画
const loadingData = ref(false)
// 布尔状态：控制“提交审核”按钮的加载态，防止大模型推理期间用户重复提交
const auditing = ref(false)
// 布尔状态：控制弹窗内“批准/驳回”按钮的加载态，防止重复审批
const approving = ref(false)
// 响应式字符串：存放大模型最新返回的中文审核报告
const agentReply = ref('')

// 布尔状态：控制人工审批弹窗是否打开
const dialogVisible = ref(false)
// 响应式对象：存放当前正在弹窗里审核的那一条 AuditRecord 数据
const currentRecord = ref(null)

// 工具函数：计算部门预算使用百分比（保留 1 位小数，最高封顶 100% 避免进度条溢出）
const calcPercent = (used, total) => {
  // 将总预算安全转为数字类型
  const t = Number(total)
  // 防御除零错误：如果总预算无效或 <= 0，直接返回 0
  if (!t || t <= 0) return 0
  // 计算 (已用 / 总预算) * 100，保留 1 位小数并限制最大值不超过 100
  return Math.min(100, Number(((Number(used) / t) * 100).toFixed(1)))
}

// 核心数据拉取函数：并发获取最新部门预算和审核台账
const loadData = async () => {
  // 开启刷新按钮加载态
  loadingData.value = true
  // 捕获网络异常或后端未启动错误
  try {
    // 使用 Promise.all 同时并发请求预算接口和审核记录接口，缩短等待时间
    const [budgetRes, recordRes] = await Promise.all([
      axios.get(`${API_BASE}/budgets`),
      axios.get(`${API_BASE}/records`)
    ])
    // 将后端返回的预算数组赋值给 budgets，触发看板自动重新渲染
    budgets.value = budgetRes.data
    // 拷贝记录数组并按单号 id 降序排列，让最新审核的单据永远排在表格第一行
    records.value = [...recordRes.data].sort((a, b) => b.id - a.id)
    // 如果当前未选部门且数据库有部门数据，自动默认选中第一个部门
    if (budgets.value.length && !department.value) {
      department.value = budgets.value[0].department
    }
  } catch (e) {
    // 后端未启动或网络异常时弹出友好错误提示
    ElMessage.error('连接后端失败，请确认 Spring Boot (8080) 已启动')
  } finally {
    // 无论请求成功还是失败，最终都关闭加载状态
    loadingData.value = false
  }
}

// 文件选择回调：当用户拖拽或点击选择 CSV 文件后，提取底层的原生 File 对象存进 selectedFile
const handleFileChange = (uploadFile) => {
  selectedFile.value = uploadFile.raw
}

// 核心提交函数：打包文件与部门名称发给后端触发 AI 数字员工审核
const submitAudit = async () => {
  // 前置校验 1：必须先选好报销部门
  if (!department.value) {
    ElMessage.warning('请先选择报销部门')
    return
  }
  // 前置校验 2：必须先选中 CSV 账单文件
  if (!selectedFile.value) {
    ElMessage.warning('请先选择要上传的 CSV 账单文件')
    return
  }

  // 记录提交前数据库中最大的单号 ID，用于事后精准识别本次刚生成的新单据
  const prevMaxId = records.value.length ? records.value[0].id : 0
  // 构建浏览器原生 FormData 对象（对应 HTTP multipart/form-data 表单上传协议）
  const formData = new FormData()
  // 填入文件字段，键名 "file" 必须与后端 @RequestParam("file") 完全一致
  formData.append('file', selectedFile.value)
  // 填入部门字段，键名 "department" 必须与后端 @RequestParam("department") 完全一致
  formData.append('department', department.value)

  // 开启审核按钮加载态
  auditing.value = true
  try {
    // 发送 POST 请求到 /api/agent/audit，等待后端大模型多轮 Tool Calling 执行完毕
    const res = await axios.post(`${API_BASE}/audit`, formData)
    // 将后端返回的 Agent 自然语言总结渲染到左侧报告卡片中
    agentReply.value = res.data.reply
    // 重新拉取预算池和台账表格，实时更新进度条和新记录
    await loadData()

    // 清空上传组件里的文件显示，并将 selectedFile 复位为 null，方便继续测试下一份账单
    uploadRef.value?.clearFiles()
    selectedFile.value = null

    // 取出最新排在第一行的记录
    const latest = records.value[0]
    // 如果确实生成了新单号（id > prevMaxId）且状态为待人工审批，自动触发弹窗引导人工介入
    if (latest && latest.id > prevMaxId && latest.status === 'PENDING_APPROVAL') {
      ElMessage.warning(`单号 #${latest.id} 触发风控拦截，请人工复核`)
      openApproveDialog(latest)
    } else {
      // 正常单自动通过时弹出绿色成功提示
      ElMessage.success('数字员工审核完成')
    }
  } catch (e) {
    // 捕获后端 500 报错（如 API 欠费、超时等）并提示排查控制台
    ElMessage.error('审核请求异常，请查看后端 IDEA 控制台日志')
  } finally {
    // 无论成功或失败，恢复按钮可点击状态
    auditing.value = false
  }
}

// 打开人工审批弹窗：将点击的某一行（或刚拦截的最新单据）存入 currentRecord 并展示弹窗
const openApproveDialog = (row) => {
  currentRecord.value = row
  dialogVisible.value = true
}

// 执行人工审批动作：pass=true 表示批准通过并扣预算，pass=false 表示驳回
const handleApprove = async (pass) => {
  // 防御性判断：确保当前确实选中了待审批记录
  if (!currentRecord.value) return
  // 开启弹窗审批按钮加载态
  approving.value = true
  try {
    // 调用后端人工审批闭环接口 POST /api/agent/approve/{id}?pass=true/false
    await axios.post(`${API_BASE}/approve/${currentRecord.value.id}?pass=${pass}`)
    // 根据操作结果弹出对应的成功提示
    ElMessage.success(pass ? '人工审批通过，已扣减部门预算' : '已驳回该笔报销申请')
    // 关闭审批弹窗
    dialogVisible.value = false
    // 立即刷新预算进度条和审核台账，展现扣款与状态变更后的最新数据
    await loadData()
  } catch (e) {
    // 审批请求异常提示
    ElMessage.error('审批操作失败')
  } finally {
    // 关闭按钮加载态
    approving.value = false
  }
}

// 生命周期钩子：页面首次加载挂载到浏览器 DOM 后，自动调用一次 loadData 拉取初始数据
onMounted(loadData)
</script>

<!-- style scoped 区域：局部样式表，scoped 属性确保这些 CSS 仅作用于当前组件不污染全局 -->
<style scoped>
/* 页面主容器：限制最大宽度 1240px 并水平居中，四周留出 24px 内边距 */
.page-wrap {
  max-width: 1240px;
  margin: 0 auto;
  padding: 24px;
  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
}
/* 顶部标题栏：使用 Flex 弹性布局，左右两端对齐且垂直居中 */
.header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}
/* 主标题微调上下外边距，避免与副标题间距过大 */
.header h2 {
  margin: 0 0 4px 0;
}
/* 副标题字体缩小并设为浅灰色，突出主次层级 */
.sub {
  font-size: 13px;
  color: #666;
}
/* 通用下边距工具类（16px） */
.mb-16 {
  margin-bottom: 16px;
}
/* 通用上边距工具类（16px） */
.mt-16 {
  margin-top: 16px;
}
/* 预算卡片顶部：部门名称与金额统计左右两端对齐 */
.budget-head {
  display: flex;
  justify-content: space-between;
  margin-bottom: 10px;
  font-size: 14px;
}
/* 预算卡片底部：剩余可用金额右对齐展示 */
.budget-foot {
  margin-top: 8px;
  font-size: 13px;
  color: #555;
  text-align: right;
}
/* 拖拽上传区域提示文字的上下留白与字体颜色 */
.upload-tip {
  padding: 18px 0;
  color: #606266;
}
/* Agent 回复报告容器：取消默认边距，允许长文本自动换行并保持舒适行高 */
.reply-box {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-word;
  font-family: inherit;
  font-size: 13px;
  line-height: 1.6;
  color: #303133;
}
/* 台账操作列“已闭环”文字：小号浅灰色弱化显示 */
.done-text {
  font-size: 12px;
  color: #909399;
}
</style>