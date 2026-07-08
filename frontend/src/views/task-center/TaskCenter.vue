<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { taskApi } from '@/api/task'
import type { TaskJobVO } from '@/types/api'
import { unwrapPage } from '@/utils/apiShape'

const tasks = ref<TaskJobVO[]>([])
const total = ref(0)
const loading = ref(false)
const drawerVisible = ref(false)
const selectedTask = ref<TaskJobVO | null>(null)
const streamConnected = ref(false)
let taskStream: EventSource | null = null

const filters = reactive({
  page: 1,
  size: 12,
  taskType: '',
  status: '',
  traceId: '',
})

const hasActiveFilters = computed(() => Boolean(filters.taskType || filters.status || filters.traceId))

function taskTypeLabel(type: string) {
  const map: Record<string, string> = {
    CONTENT_REWRITE: '文案生成',
    LEGAL_REVIEW: '合规审核',
    VOICE_GEN: '配音生成',
    AVATAR_GEN: '数字人合成',
    COMPOSE: '成片合成',
    PUBLISH: '一键发布',
  }
  return map[type] || type
}

function statusText(status: string) {
  const map: Record<string, string> = {
    PENDING: '排队中',
    RUNNING: '生成中',
    SUCCESS: '已完成',
    FAILED: '失败',
    RETRYING: '重试中',
    DEAD: '已终止',
  }
  return map[status] || status
}

function statusTag(status: string) {
  if (status === 'SUCCESS') return 'success'
  if (status === 'FAILED' || status === 'DEAD') return 'danger'
  if (status === 'RUNNING' || status === 'RETRYING') return 'warning'
  return 'info'
}

function formatTime(value?: string) {
  return value ? new Date(value).toLocaleString('zh-CN') : '-'
}

function parseJson(value?: string): Record<string, unknown> {
  if (!value) return {}
  try {
    const parsed = JSON.parse(value)
    return parsed && typeof parsed === 'object' ? parsed : {}
  } catch {
    return {}
  }
}

function pickString(candidates: unknown[]) {
  return candidates.find((item) => typeof item === 'string' && item.trim()) as string || ''
}

function pickVideoUrl(task: TaskJobVO | null) {
  if (!task) return ''
  const result = parseJson(task.resultJson)
  const payload = parseJson(task.payloadJson)
  return pickString([
    result.videoUrl,
    result.video_url,
    result.finalVideoUrl,
    result.final_video_url,
    result.downloadUrl,
    result.download_url,
    result.fileUrl,
    result.file_url,
    result.url,
    result.output,
    payload.videoUrl,
    payload.video_url,
  ])
}

function parseTimeMs(value: string) {
  const ms = new Date(value.replace(' ', 'T')).getTime()
  return Number.isFinite(ms) ? ms : 0
}

function pickVideoExpireTime(task: TaskJobVO | null) {
  if (!task) return ''
  const result = parseJson(task.resultJson)
  const explicitExpireTime = pickString([
    result.expireTime,
    result.expire_time,
    result.videoExpireTime,
    result.video_expire_time,
    result.expiresAt,
    result.expires_at,
  ])
  if (explicitExpireTime) return explicitExpireTime

  const createdAt = parseTimeMs(task.createTime)
  if (!createdAt) return ''
  if (task.taskType === 'AVATAR_GEN') {
    return new Date(createdAt + 24 * 60 * 60 * 1000).toISOString()
  }
  if (task.taskType === 'COMPOSE') {
    return new Date(createdAt + 72 * 60 * 60 * 1000).toISOString()
  }
  return ''
}

function isVideoExpired(task: TaskJobVO | null) {
  if (!pickVideoUrl(task)) return false
  const expireTime = pickVideoExpireTime(task)
  return Boolean(expireTime && parseTimeMs(expireTime) <= Date.now())
}

function applyTaskPage(value: unknown) {
  let page = unwrapPage<TaskJobVO>(value)
  if (filters.traceId.trim()) {
    const keyword = filters.traceId.trim()
    const filtered = page.data.filter((task) => task.traceId.includes(keyword))
    page = {
      ...page,
      data: filtered,
      total: filtered.length,
    }
  }
  tasks.value = page.data
  total.value = page.total
  if (selectedTask.value) {
    const latest = page.data.find((task) => task.id === selectedTask.value?.id)
    if (latest) selectedTask.value = latest
  }
}

function closeTaskStream() {
  if (taskStream) {
    taskStream.close()
    taskStream = null
  }
  streamConnected.value = false
}

function openTaskStream() {
  closeTaskStream()
  const token = localStorage.getItem('token')
  if (!token) return

  const params = new URLSearchParams({
    token,
    page: String(filters.page),
    size: String(filters.size),
  })
  if (filters.taskType) params.set('taskType', filters.taskType)
  if (filters.status) params.set('status', filters.status)

  const source = new EventSource(`/api/task/my/stream?${params.toString()}`)
  taskStream = source
  source.addEventListener('open', () => {
    streamConnected.value = true
  })
  source.addEventListener('tasks', (event) => {
    applyTaskPage(JSON.parse((event as MessageEvent<string>).data))
  })
  source.addEventListener('error', () => {
    streamConnected.value = false
  })
}

async function loadTasks() {
  loading.value = true
  try {
    const res = await taskApi.getMyTasks({
      page: filters.page,
      size: filters.size,
      taskType: filters.taskType || undefined,
      status: filters.status || undefined,
    })
    applyTaskPage(res.data)
  } catch (e: unknown) {
    ElMessage.error(e instanceof Error ? e.message : '任务加载失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  filters.page = 1
  void loadTasks().then(openTaskStream)
}

function resetFilters() {
  filters.taskType = ''
  filters.status = ''
  filters.traceId = ''
  filters.page = 1
  void loadTasks().then(openTaskStream)
}

function openDetail(row: TaskJobVO) {
  selectedTask.value = row
  drawerVisible.value = true
}

onMounted(async () => {
  await loadTasks()
  openTaskStream()
})

onBeforeUnmount(() => {
  closeTaskStream()
})
</script>

<template>
  <div class="page-container task-page">
    <header class="page-header motion-item">
      <div>
        <h1 class="page-title">任务中心</h1>
        <p class="page-subtitle">数字人合成会进入后台队列，完成后可在这里预览和下载结果。</p>
      </div>
      <div class="header-actions">
        <span class="stream-state" :class="{ online: streamConnected }">
          {{ streamConnected ? '实时同步中' : '实时同步断开' }}
        </span>
      <el-button :loading="loading" @click="loadTasks">
        <el-icon><Refresh /></el-icon>
        刷新
      </el-button>
      </div>
    </header>

    <section class="toolbar-panel motion-item">
      <el-select v-model="filters.taskType" clearable placeholder="任务类型" style="width: 150px" @change="handleSearch">
        <el-option label="数字人合成" value="AVATAR_GEN" />
        <el-option label="配音生成" value="VOICE_GEN" />
        <el-option label="文案生成" value="CONTENT_REWRITE" />
      </el-select>
      <el-select v-model="filters.status" clearable placeholder="状态" style="width: 130px" @change="handleSearch">
        <el-option label="排队中" value="PENDING" />
        <el-option label="生成中" value="RUNNING" />
        <el-option label="已完成" value="SUCCESS" />
        <el-option label="失败" value="FAILED" />
      </el-select>
      <el-input
        v-model="filters.traceId"
        placeholder="Trace ID"
        clearable
        class="trace-input"
        @keyup.enter="handleSearch"
      >
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
      <el-button type="primary" @click="handleSearch">筛选</el-button>
      <el-button v-if="hasActiveFilters" @click="resetFilters">重置</el-button>
    </section>

    <section class="table-panel motion-item">
      <el-table v-loading="loading" :data="tasks" stripe border row-key="id" @row-click="openDetail">
        <el-table-column prop="id" label="ID" width="90" />
        <el-table-column label="任务类型" width="140">
          <template #default="{ row }">{{ taskTypeLabel(row.taskType) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="traceId" label="Trace ID" min-width="220" show-overflow-tooltip />
        <el-table-column prop="bizId" label="业务ID" width="120" />
        <el-table-column label="更新时间" width="180">
          <template #default="{ row }">{{ formatTime(row.updateTime) }}</template>
        </el-table-column>
        <el-table-column label="结果" width="150" fixed="right">
          <template #default="{ row }">
            <el-tag v-if="isVideoExpired(row)" type="info" size="small">已过期</el-tag>
            <el-button v-else-if="pickVideoUrl(row)" size="small" type="primary" plain @click.stop="openDetail(row)">
              预览/下载
            </el-button>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <div class="pagination-wrap motion-item">
      <el-pagination
        v-model:current-page="filters.page"
        v-model:page-size="filters.size"
        :total="total"
        :page-sizes="[12, 20, 50]"
        layout="total, sizes, prev, pager, next"
        @current-change="() => loadTasks().then(openTaskStream)"
        @size-change="handleSearch"
      />
    </div>

    <el-drawer v-model="drawerVisible" title="任务详情" size="520px">
      <template v-if="selectedTask">
        <div class="detail-stack">
          <div class="detail-row">
            <span>任务类型</span>
            <strong>{{ taskTypeLabel(selectedTask.taskType) }}</strong>
          </div>
          <div class="detail-row">
            <span>状态</span>
            <el-tag :type="statusTag(selectedTask.status)" size="small">{{ statusText(selectedTask.status) }}</el-tag>
          </div>
          <div class="detail-row">
            <span>Trace ID</span>
            <code>{{ selectedTask.traceId }}</code>
          </div>
          <div class="detail-row">
            <span>创建时间</span>
            <strong>{{ formatTime(selectedTask.createTime) }}</strong>
          </div>
          <el-alert
            v-if="isVideoExpired(selectedTask)"
            type="warning"
            show-icon
            :closable="false"
            title="视频已过期，无法预览或下载。"
          />
          <video v-else-if="pickVideoUrl(selectedTask)" :src="pickVideoUrl(selectedTask)" controls playsinline class="result-video" />
          <el-button
            v-if="pickVideoUrl(selectedTask) && !isVideoExpired(selectedTask)"
            type="primary"
            tag="a"
            :href="pickVideoUrl(selectedTask)"
            download
          >
            下载视频
          </el-button>
          <el-alert
            v-if="selectedTask.status === 'RUNNING' || selectedTask.status === 'PENDING'"
            type="info"
            show-icon
            :closable="false"
            title="数字人合成通常需要几分钟，你可以先去处理其他内容，完成后这里会保留记录。"
          />
          <el-alert
            v-if="selectedTask.errorMessage"
            type="error"
            show-icon
            :closable="false"
            :title="selectedTask.errorMessage"
          />
        </div>
      </template>
    </el-drawer>
  </div>
</template>

<style scoped>
.task-page {
  padding: 32px 36px;
  max-width: 1320px;
}

.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;
}

.header-actions {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.stream-state {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--text-secondary);
  font-size: 12px;
  white-space: nowrap;
}

.stream-state::before {
  content: '';
  width: 7px;
  height: 7px;
  border-radius: 999px;
  background: var(--warning);
  box-shadow: 0 0 10px rgba(245, 166, 35, 0.35);
}

.stream-state.online::before {
  background: var(--success);
  box-shadow: 0 0 10px rgba(0, 200, 150, 0.35);
}

.page-title {
  margin: 0 0 6px;
  font-size: var(--font-size-xl);
  font-weight: 700;
}

.page-subtitle,
.muted {
  margin: 0;
  color: var(--text-secondary);
}

.toolbar-panel,
.table-panel {
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
  background: var(--bg-secondary);
}

.toolbar-panel {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding: 14px;
  margin-bottom: 16px;
}

.trace-input {
  width: 260px;
}

.table-panel {
  padding: 10px;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}

.detail-stack {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.detail-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--border-default);
}

.detail-row span {
  color: var(--text-secondary);
}

.detail-row code {
  max-width: 320px;
  word-break: break-all;
}

.result-video {
  width: 100%;
  max-height: 62vh;
  border-radius: var(--radius-md);
  background: #000;
}

@media (max-width: 768px) {
  .task-page {
    padding: 18px;
  }

  .trace-input {
    width: 100%;
  }
}
</style>
