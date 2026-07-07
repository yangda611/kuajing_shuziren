<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { adminApi } from '@/api/admin'
import type { TaskJobVO } from '@/types/api'
import { unwrapPage } from '@/utils/apiShape'

const tasks = ref<TaskJobVO[]>([])
const total = ref(0)
const loading = ref(false)
const drawerVisible = ref(false)
const selectedTask = ref<TaskJobVO | null>(null)

const filters = reactive({
  page: 1,
  size: 20,
  userId: undefined as number | undefined,
  taskType: '',
  status: '',
})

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

function pickVideoUrl(task: TaskJobVO | null) {
  if (!task) return ''
  const result = parseJson(task.resultJson)
  const candidates = [result.videoUrl, result.video_url, result.url, result.output]
  return candidates.find((item) => typeof item === 'string' && item) as string || ''
}

async function loadTasks() {
  loading.value = true
  try {
    const res = await adminApi.getTasks({
      page: filters.page,
      size: filters.size,
      userId: filters.userId || undefined,
      taskType: filters.taskType || undefined,
      status: filters.status || undefined,
    })
    const page = unwrapPage<TaskJobVO>(res.data)
    tasks.value = page.data
    total.value = page.total
  } catch (e: unknown) {
    ElMessage.error(e instanceof Error ? e.message : '任务加载失败')
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  filters.page = 1
  void loadTasks()
}

function openDetail(row: TaskJobVO) {
  selectedTask.value = row
  drawerVisible.value = true
}

onMounted(loadTasks)
</script>

<template>
  <div class="admin-layout tasks-admin-page">
    <div class="page-header">
      <div>
        <h1>任务记录</h1>
        <p>查看全部后台任务，按用户、类型和状态筛选，排查长任务与失败原因。</p>
      </div>
    </div>

    <section class="toolbar-panel">
      <el-input-number v-model="filters.userId" :min="0" controls-position="right" placeholder="用户ID" />
      <el-select v-model="filters.taskType" clearable placeholder="任务类型" style="width: 150px">
        <el-option label="数字人合成" value="AVATAR_GEN" />
        <el-option label="配音生成" value="VOICE_GEN" />
        <el-option label="文案生成" value="CONTENT_REWRITE" />
      </el-select>
      <el-select v-model="filters.status" clearable placeholder="状态" style="width: 130px">
        <el-option label="排队中" value="PENDING" />
        <el-option label="生成中" value="RUNNING" />
        <el-option label="已完成" value="SUCCESS" />
        <el-option label="失败" value="FAILED" />
        <el-option label="终止" value="DEAD" />
      </el-select>
      <el-button type="primary" @click="handleSearch">筛选</el-button>
      <el-button :loading="loading" @click="loadTasks">刷新</el-button>
    </section>

    <section class="table-panel">
      <el-table v-loading="loading" :data="tasks" stripe border row-key="id" @row-click="openDetail">
        <el-table-column prop="id" label="ID" width="90" />
        <el-table-column prop="userId" label="用户" width="100" />
        <el-table-column label="类型" width="140">
          <template #default="{ row }">{{ taskTypeLabel(row.taskType) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" size="small">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="traceId" label="Trace ID" min-width="220" show-overflow-tooltip />
        <el-table-column prop="bizId" label="业务ID" width="120" />
        <el-table-column label="重试" width="80">
          <template #default="{ row }">{{ row.retryCount }}/{{ row.maxRetry }}</template>
        </el-table-column>
        <el-table-column label="更新时间" width="180">
          <template #default="{ row }">{{ formatTime(row.updateTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button size="small" @click.stop="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <div class="pagination-wrap">
      <el-pagination
        v-model:current-page="filters.page"
        v-model:page-size="filters.size"
        :page-sizes="[20, 50, 100]"
        :total="total"
        layout="total, sizes, prev, pager, next"
        @current-change="loadTasks"
        @size-change="handleSearch"
      />
    </div>

    <el-drawer v-model="drawerVisible" title="任务详情" size="560px">
      <div v-if="selectedTask" class="detail-stack">
        <div class="detail-row"><span>用户ID</span><strong>{{ selectedTask.userId || '-' }}</strong></div>
        <div class="detail-row"><span>任务类型</span><strong>{{ taskTypeLabel(selectedTask.taskType) }}</strong></div>
        <div class="detail-row"><span>状态</span><el-tag :type="statusTag(selectedTask.status)" size="small">{{ selectedTask.status }}</el-tag></div>
        <div class="detail-row"><span>Trace ID</span><code>{{ selectedTask.traceId }}</code></div>
        <video v-if="pickVideoUrl(selectedTask)" :src="pickVideoUrl(selectedTask)" controls playsinline class="result-video" />
        <el-button v-if="pickVideoUrl(selectedTask)" type="primary" tag="a" :href="pickVideoUrl(selectedTask)" download>下载视频</el-button>
        <el-alert v-if="selectedTask.errorMessage" type="error" show-icon :closable="false" :title="selectedTask.errorMessage" />
        <el-collapse>
          <el-collapse-item title="Payload JSON" name="payload"><pre>{{ selectedTask.payloadJson || '-' }}</pre></el-collapse-item>
          <el-collapse-item title="Result JSON" name="result"><pre>{{ selectedTask.resultJson || '-' }}</pre></el-collapse-item>
        </el-collapse>
      </div>
    </el-drawer>
  </div>
</template>

<style scoped>
.tasks-admin-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.page-header h1 {
  margin: 0;
}

.page-header p {
  margin: 8px 0 0;
  color: var(--text-secondary);
}

.toolbar-panel,
.table-panel {
  background: var(--bg-secondary);
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
}

.toolbar-panel {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  padding: 14px;
}

.table-panel {
  padding: 10px;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
}

.detail-stack {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.detail-row {
  display: flex;
  justify-content: space-between;
  gap: 14px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--border-default);
}

.detail-row span {
  color: var(--text-secondary);
}

.detail-row code {
  max-width: 360px;
  word-break: break-all;
}

.result-video {
  width: 100%;
  max-height: 58vh;
  border-radius: var(--radius-md);
  background: #000;
}

pre {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-word;
  font-size: 12px;
  color: var(--text-secondary);
}
</style>
