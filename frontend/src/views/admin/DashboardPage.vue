<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { adminApi } from '@/api/admin'
import type { AdminDashboardVO } from '@/types/api'

const loading = ref(false)
const dashboard = ref<AdminDashboardVO | null>(null)

const stats = computed(() => {
  const d = dashboard.value
  if (!d) return []
  return [
    { label: '总用户', value: d.totalUsers, hint: `管理员 ${d.adminUsers}` },
    { label: '有效会员', value: d.activeMembers, hint: '当前未过期套餐用户' },
    { label: '今日订单', value: d.paidOrdersToday, hint: `收入 ¥${Number(d.revenueToday || 0).toFixed(2)}` },
    { label: '待处理任务', value: d.pendingTasks, hint: `失败 ${d.failedTasks}` },
  ]
})

const production = computed(() => {
  const d = dashboard.value
  if (!d) return []
  return [
    { label: '今日文案', value: d.contentDraftsToday },
    { label: '今日配音', value: d.voiceSuccessToday },
    { label: '今日数字人', value: d.avatarSuccessToday },
    { label: '今日发布成功', value: d.publishSuccessToday },
    { label: '素材总数', value: d.totalMaterials },
    { label: '发布账号', value: d.publishAccounts },
  ]
})

onMounted(fetchDashboard)

async function fetchDashboard() {
  loading.value = true
  try {
    const res = await adminApi.getDashboard()
    dashboard.value = res.data.data
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '加载失败'
    ElMessage.error(msg)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="admin-layout admin-dashboard" v-loading="loading">
    <div class="dashboard-header">
      <div>
        <h1>数据看板</h1>
        <p>今日运营、内容生产、素材和任务队列概览。</p>
      </div>
      <el-button type="primary" @click="fetchDashboard">刷新</el-button>
    </div>

    <section class="metric-grid">
      <div v-for="item in stats" :key="item.label" class="metric-card">
        <span>{{ item.label }}</span>
        <strong>{{ item.value }}</strong>
        <small>{{ item.hint }}</small>
      </div>
    </section>

    <section class="panel">
      <div class="panel-title">生产数据</div>
      <div class="production-grid">
        <div v-for="item in production" :key="item.label" class="production-item">
          <span>{{ item.label }}</span>
          <strong>{{ item.value }}</strong>
        </div>
      </div>
    </section>
  </div>
</template>

<style lang="scss" scoped>
.admin-dashboard {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.dashboard-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;

  h1 {
    margin: 0;
  }

  p {
    margin: 8px 0 0;
    color: var(--text-secondary);
  }
}

.metric-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.metric-card,
.panel {
  background: var(--bg-secondary);
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
}

.metric-card {
  min-height: 116px;
  padding: 18px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;

  span,
  small {
    color: var(--text-secondary);
  }

  strong {
    font-size: 32px;
    color: var(--text-primary);
    line-height: 1;
  }
}

.panel {
  padding: 18px;
}

.panel-title {
  font-weight: 700;
  color: var(--text-primary);
  margin-bottom: 14px;
}

.production-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.production-item {
  min-height: 72px;
  padding: 14px;
  border-radius: var(--radius-sm);
  background: var(--bg-primary);
  border: 1px solid var(--border-default);
  display: flex;
  align-items: center;
  justify-content: space-between;

  span {
    color: var(--text-secondary);
  }

  strong {
    font-size: 24px;
    color: var(--accent);
  }
}

@media (max-width: 900px) {
  .metric-grid,
  .production-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 600px) {
  .metric-grid,
  .production-grid {
    grid-template-columns: 1fr;
  }
}
</style>
