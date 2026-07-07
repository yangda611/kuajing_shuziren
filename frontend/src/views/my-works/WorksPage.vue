<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { composeApi } from '@/api/compose'
import type { ComposeWorkVO } from '@/types/api'
import { ElMessage } from 'element-plus'
import { gsap } from 'gsap'
import { asArray } from '@/utils/apiShape'

const works = ref<ComposeWorkVO[]>([])
const loading = ref(false)
const traceIdInput = ref('')

async function handleSearch() {
  if (!traceIdInput.value.trim()) {
    ElMessage.warning('请输入Trace ID')
    return
  }
  loading.value = true
  try {
    const res = await composeApi.getWorksByTraceId(traceIdInput.value.trim())
    works.value = asArray<ComposeWorkVO>(res.data.data)
    await new Promise((r) => setTimeout(r, 50))
    gsap.from('.work-card', {
      y: 20,
      opacity: 0,
      duration: 0.4,
      stagger: 0.08,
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

function openInNewWindow(url: string) {
  window.open(url, '_blank')
}

function getStatusType(status: string): 'success' | 'danger' | 'warning' | 'info' {
  switch (status) {
    case 'SUCCESS':    return 'success'
    case 'FAILED':     return 'danger'
    case 'PROCESSING': return 'warning'
    default:           return 'info'
  }
}

onMounted(() => {
  gsap.from('.page-enter', {
    y: 24,
    opacity: 0,
    duration: 0.5,
    stagger: 0.1,
    ease: 'power2.out',
    clearProps: 'transform,opacity',
  })
})
</script>

<template>
  <div class="page-container works-page">
    <!-- Header -->
    <div class="page-header page-enter">
      <div class="page-header-top">
        <div>
          <h1 class="page-title">我的作品</h1>
          <p class="page-subtitle">管理并下载您的视频成品</p>
        </div>
        <div class="page-header-stat">
          <span class="stat-number">{{ works.length }}</span>
          <span class="stat-label">个作品</span>
        </div>
      </div>
    </div>

    <!-- Search bar -->
    <div class="search-bar page-enter">
      <el-input
        v-model="traceIdInput"
        placeholder="输入 Trace ID 查询"
        clearable
        size="large"
        class="search-input"
      >
        <template #prefix>
          <el-icon><Search /></el-icon>
        </template>
      </el-input>
      <el-button type="primary" size="large" :loading="loading" @click="handleSearch" class="search-btn">
        <el-icon style="margin-right: 6px"><Search /></el-icon>
        查询
      </el-button>
    </div>

    <!-- Empty state -->
    <div v-if="works.length === 0 && !loading" class="empty-state page-enter">
      <div class="empty-icon-wrap">
        <div class="empty-icon-circle">
          <el-icon size="32"><FolderOpened /></el-icon>
        </div>
      </div>
      <p class="empty-title">暂无作品</p>
      <p class="empty-sub">请在工作台完成创作后查询</p>
    </div>

    <!-- Works grid -->
    <div v-loading="loading" class="works-grid">
      <div v-for="work in works" :key="work.id" class="work-card dark-card">
        <!-- Card header -->
        <div class="card-header">
          <div class="card-title-wrap">
            <span class="card-title">{{ work.coverTitle || '未命名作品' }}</span>
            <span class="card-trace mono">{{ work.traceId }}</span>
          </div>
          <el-tag :type="getStatusType(work.status)" size="small">{{ work.status }}</el-tag>
        </div>

        <!-- Video preview -->
        <div v-if="work.finalVideoUrl" class="video-preview">
          <video :src="work.finalVideoUrl" controls preload="metadata" />
        </div>
        <div v-else class="video-placeholder">
          <div class="placeholder-ring">
            <el-icon size="28"><VideoPlay /></el-icon>
          </div>
          <span>视频处理中</span>
        </div>

        <!-- Info -->
        <div class="card-info">
          <div class="info-row">
            <span class="info-label">模板</span>
            <span class="info-value">{{ work.templateCode || '-' }}</span>
          </div>
          <div class="info-row">
            <span class="info-label">到期时间</span>
            <span class="info-value">{{ work.expireTime || '-' }}</span>
          </div>
        </div>

        <!-- Actions -->
        <div class="card-actions">
          <el-button v-if="work.finalVideoUrl" type="primary" size="small">
            <a :href="work.finalVideoUrl" download style="color: inherit; text-decoration: none">
              <el-icon style="margin-right: 4px"><Download /></el-icon>下载
            </a>
          </el-button>
          <el-button v-if="work.finalVideoUrl" size="small" @click="openInNewWindow(work.finalVideoUrl)">
            新窗口查看
          </el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<style lang="scss" scoped>
@use '@/styles/theme' as *;

.works-page {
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

.page-header-stat {
  display: flex;
  align-items: baseline;
  gap: 6px;
  padding: 8px 16px;
  background: var(--bg-surface);
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
}

.stat-number {
  font-size: var(--font-size-lg);
  font-weight: 700;
  color: var(--accent);
  font-family: var(--font-mono);
}

.stat-label {
  font-size: var(--font-size-xs);
  color: var(--text-muted);
}

/* Search bar */
.search-bar {
  display: flex;
  gap: 12px;
  align-items: center;
  margin-bottom: var(--spacing-xl);
}

.search-input {
  max-width: 440px;

  :deep(.el-input__wrapper) {
    background: var(--bg-surface) !important;
    border-color: var(--border-default) !important;
    border-radius: var(--radius-md) !important;
  }
}

.search-btn {
  flex-shrink: 0;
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

/* Works grid */
.works-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: var(--spacing-lg);
}

.work-card {
  background: var(--bg-surface);
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
  padding: 0;
  overflow: hidden;
  backdrop-filter: blur(10px);
  box-shadow: var(--shadow-sm);
  transition: border-color var(--transition-base), box-shadow var(--transition-base), transform var(--transition-base);

  &:hover {
    border-color: var(--border-hover);
    box-shadow: var(--shadow-lg);
    transform: translateY(-2px);
  }
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  padding: 16px 16px 12px;
  border-bottom: 1px solid var(--border-default);
  gap: 12px;
}

.card-title-wrap {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
  flex: 1;
}

.card-title {
  font-weight: 600;
  font-size: var(--font-size-sm);
  color: var(--text-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.card-trace {
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--accent);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.video-preview {
  background: #000;

  video {
    width: 100%;
    display: block;
    max-height: 180px;
    object-fit: cover;
  }
}

.video-placeholder {
  height: 120px;
  background: var(--bg-secondary);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  color: var(--text-muted);
  font-size: var(--font-size-xs);
}

.placeholder-ring {
  width: 48px;
  height: 48px;
  border-radius: 50%;
  border: 1px solid var(--border-default);
  display: flex;
  align-items: center;
  justify-content: center;
  opacity: 0.5;
}

.card-info {
  padding: 12px 16px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.info-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}

.info-label {
  font-size: var(--font-size-xs);
  color: var(--text-muted);
  flex-shrink: 0;
}

.info-value {
  font-size: var(--font-size-xs);
  color: var(--text-secondary);
  text-align: right;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.card-actions {
  padding: 12px 16px 16px;
  display: flex;
  gap: 8px;
  border-top: 1px solid var(--border-default);
}
</style>
