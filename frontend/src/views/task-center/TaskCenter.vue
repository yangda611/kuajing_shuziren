<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { taskApi } from '@/api/task'
import type { TaskTraceVO } from '@/types/api'
import { ElMessage } from 'element-plus'
import { gsap } from 'gsap'

const traceIdInput = ref('')
const tasks = ref<TaskTraceVO[]>([])
const loading = ref(false)

async function handleRefresh() {
  if (!traceIdInput.value.trim()) {
    ElMessage.warning('请输入Trace ID')
    return
  }
  loading.value = true
  try {
    const res = await taskApi.getTrace(traceIdInput.value.trim())
    tasks.value = res.data.data
    await new Promise((r) => setTimeout(r, 50))
    gsap.from('.task-card', {
      y: 16,
      opacity: 0,
      duration: 0.4,
      stagger: 0.07,
      ease: 'power2.out',
      clearProps: 'transform,opacity',
    })
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '查询失败'
    ElMessage.error(msg)
  } finally {
    loading.value = false
  }
}

function getStatusColor(status: string): string {
  switch (status) {
    case 'SUCCESS':                return 'var(--success)'
    case 'RUNNING': case 'PROCESSING': return 'var(--accent)'
    case 'FAILED':                 return 'var(--error)'
    default:                       return 'var(--text-muted)'
  }
}

function getStatusBg(status: string): string {
  switch (status) {
    case 'SUCCESS':                return 'rgba(0, 200, 150, 0.1)'
    case 'RUNNING': case 'PROCESSING': return 'rgba(78, 110, 242, 0.1)'
    case 'FAILED':                 return 'rgba(240, 72, 100, 0.1)'
    default:                       return 'rgba(144, 149, 165, 0.1)'
  }
}

function getStatusText(status: string): string {
  switch (status) {
    case 'SUCCESS':                return '成功'
    case 'RUNNING': case 'PROCESSING': return '运行中'
    case 'FAILED':                 return '失败'
    case 'PENDING':                return '等待中'
    default:                       return status
  }
}

function getTaskTypeLabel(taskType: string): string {
  switch (taskType) {
    case 'REWRITE':        return '文案改写'
    case 'LEGAL_REVIEW':   return '法务审核'
    case 'VOICE_GENERATE': return '配音生成'
    case 'AVATAR_GENERATE': return '数字人生成'
    case 'COMPOSE':        return '成片合成'
    case 'PUBLISH':        return '发布'
    default:               return taskType
  }
}

onMounted(() => {
  gsap.from('.page-enter', {
    y: 20,
    opacity: 0,
    duration: 0.5,
    stagger: 0.1,
    ease: 'power2.out',
    clearProps: 'transform,opacity',
  })
})
</script>

<template>
  <div class="page-container task-page">
    <!-- Header -->
    <div class="page-header page-enter">
      <div class="page-header-top">
        <div>
          <h1 class="page-title">任务中心</h1>
          <p class="page-subtitle">流水线执行状态监控</p>
        </div>
      </div>
    </div>

    <!-- Search bar -->
    <div class="search-bar page-enter">
      <el-input
        v-model="traceIdInput"
        placeholder="输入 Trace ID 查询流水线状态"
        clearable
        size="large"
        class="search-input"
      >
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
      <el-button type="primary" size="large" :loading="loading" @click="handleRefresh">
        <el-icon style="margin-right: 6px"><Refresh /></el-icon>
        查询 / 刷新
      </el-button>
    </div>

    <!-- Empty state -->
    <div v-if="tasks.length === 0 && !loading" class="empty-state page-enter">
      <div class="empty-icon-wrap">
        <div class="empty-icon-circle">
          <el-icon size="32"><Clock /></el-icon>
        </div>
      </div>
      <p class="empty-title">暂无任务</p>
      <p class="empty-sub">请输入 Trace ID 查询流水线任务状态</p>
    </div>

    <!-- Pipeline cards -->
    <template v-if="tasks.length > 0">
      <div class="pipeline-header page-enter">
        <span class="pipeline-label">流水线</span>
        <span class="pipeline-traceid mono">{{ traceIdInput }}</span>
      </div>

      <div v-loading="loading" class="task-cards-grid">
        <div
          v-for="(task, idx) in tasks"
          :key="task.id"
          class="task-card"
          :style="{ '--status-color': getStatusColor(task.status), '--status-bg': getStatusBg(task.status) }"
        >
          <div class="task-card-top">
            <div class="task-index-wrap">
              <span class="task-index">{{ String(idx + 1).padStart(2, '0') }}</span>
            </div>
            <div class="task-type-wrap">
              <span class="task-type">{{ getTaskTypeLabel(task.taskType) }}</span>
              <span class="task-biz mono">{{ task.bizId }}</span>
            </div>
            <span
              class="task-status-badge"
              :style="{ color: getStatusColor(task.status), background: getStatusBg(task.status) }"
            >
              <span
                class="status-dot"
                :class="{ pulsing: task.status === 'RUNNING' || task.status === 'PROCESSING' }"
                :style="{ background: getStatusColor(task.status) }"
              />
              {{ getStatusText(task.status) }}
            </span>
          </div>
          <div class="task-card-divider" :style="{ background: getStatusColor(task.status) }" />
          <div class="task-card-body">
            <div class="task-info-row">
              <span class="task-info-key">重试次数</span>
              <span class="task-info-val">{{ task.retryCount }}</span>
            </div>
            <div v-if="task.nextRetryTime" class="task-info-row">
              <span class="task-info-key">下次重试</span>
              <span class="task-info-val">{{ new Date(task.nextRetryTime).toLocaleString('zh-CN') }}</span>
            </div>
          </div>
        </div>
      </div>

      <!-- Detail table -->
      <div class="detail-table-wrap page-enter">
        <h3 class="section-title">详细数据</h3>
        <el-table :data="tasks" style="width: 100%">
          <el-table-column label="阶段" width="130">
            <template #default="{ row }">{{ getTaskTypeLabel(row.taskType) }}</template>
          </el-table-column>
          <el-table-column prop="bizId" label="Biz ID" />
          <el-table-column label="状态" width="110">
            <template #default="{ row }">
              <div class="table-status-cell">
                <span
                  class="status-dot"
                  :style="{ background: getStatusColor(row.status) }"
                />
                {{ getStatusText(row.status) }}
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="retryCount" label="重试" width="60" />
          <el-table-column label="下次重试" width="180">
            <template #default="{ row }">
              {{ row.nextRetryTime ? new Date(row.nextRetryTime).toLocaleString('zh-CN') : '-' }}
            </template>
          </el-table-column>
        </el-table>
      </div>
    </template>
  </div>
</template>

<style lang="scss" scoped>
@use '@/styles/theme' as *;

.task-page {
  padding: var(--spacing-xl) var(--spacing-2xl);
  max-width: 1200px;
}

/* Header */
.page-header {
  margin-bottom: var(--spacing-xl);
}

.page-header-top {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
}

.page-title {
  font-size: var(--font-size-xl);
  font-weight: 700;
  color: var(--text-primary);
  margin: 0 0 4px;
}

.page-subtitle {
  color: var(--text-secondary);
  font-size: var(--font-size-sm);
  margin: 0;
}

/* Search bar */
.search-bar {
  display: flex;
  gap: 12px;
  align-items: center;
  margin-bottom: var(--spacing-xl);
}

.search-input {
  max-width: 480px;

  :deep(.el-input__wrapper) {
    background: var(--bg-surface) !important;
    border-color: var(--border-default) !important;
    border-radius: var(--radius-md) !important;
  }
}

/* Empty state */
.empty-state {
  text-align: center;
  padding: 80px 0;
}

.empty-icon-wrap {
  margin-bottom: 20px;
}

.empty-icon-circle {
  width: 72px;
  height: 72px;
  border-radius: 50%;
  background: var(--bg-surface);
  border: 1px solid var(--border-default);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: var(--text-muted);
}

.empty-title {
  font-size: var(--font-size-md);
  color: var(--text-secondary);
  margin: 0 0 6px;
  font-weight: 500;
}

.empty-sub {
  font-size: var(--font-size-sm);
  color: var(--text-muted);
  margin: 0;
}

/* Pipeline header */
.pipeline-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: var(--spacing-lg);
}

.pipeline-label {
  font-size: 11px;
  color: var(--text-muted);
  text-transform: uppercase;
  letter-spacing: 1px;
  font-weight: 600;
}

.pipeline-traceid {
  font-family: var(--font-mono);
  font-size: var(--font-size-sm);
  color: var(--accent);
  background: var(--accent-dim);
  padding: 4px 12px;
  border-radius: var(--radius-sm);
  border: 1px solid rgba(78, 110, 242, 0.2);
}

/* Task cards grid */
.task-cards-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
  gap: var(--spacing-md);
  margin-bottom: var(--spacing-xl);
}

.task-card {
  background: var(--bg-surface);
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
  overflow: hidden;
  box-shadow: var(--shadow-sm);
  transition: border-color var(--transition-base), box-shadow var(--transition-base), transform var(--transition-base);

  &:hover {
    border-color: var(--status-color, var(--border-hover));
    box-shadow: 0 0 20px rgba(0,0,0,0.3);
    transform: translateY(-2px);
  }
}

.task-card-top {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 14px 14px 12px;
}

.task-index-wrap {
  width: 28px;
  height: 28px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--bg-secondary);
  border-radius: var(--radius-sm);
  border: 1px solid var(--border-default);
}

.task-index {
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--text-muted);
  font-weight: 600;
}

.task-type-wrap {
  flex: 1;
  min-width: 0;
}

.task-type {
  display: block;
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--text-primary);
}

.task-biz {
  display: block;
  font-family: var(--font-mono);
  font-size: 10px;
  color: var(--text-muted);
  margin-top: 2px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.task-status-badge {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 11px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: var(--radius-sm);
  flex-shrink: 0;
}

.status-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  flex-shrink: 0;

  &.pulsing {
    animation: pulse-ring 1.5s ease-in-out infinite;
  }
}

.task-card-divider {
  height: 2px;
  opacity: 0.6;
}

.task-card-body {
  padding: 12px 14px 14px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.task-info-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 8px;
}

.task-info-key {
  font-size: 11px;
  color: var(--text-muted);
  flex-shrink: 0;
}

.task-info-val {
  font-size: 11px;
  color: var(--text-secondary);
  text-align: right;
  word-break: break-all;
}

.mono {
  font-family: var(--font-mono);
}

/* Detail table */
.detail-table-wrap {
  margin-top: var(--spacing-lg);
}

.section-title {
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--text-secondary);
  margin: 0 0 var(--spacing-md);
  text-transform: uppercase;
  letter-spacing: 0.8px;
}

.table-status-cell {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--text-primary);
  font-size: var(--font-size-sm);
}
</style>
