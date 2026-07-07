<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { publishApi } from '@/api/publish'
import type { PublishAccountVO } from '@/types/api'
import { ElMessage, ElMessageBox } from 'element-plus'
import { gsap } from 'gsap'
import { asArray } from '@/utils/apiShape'

const accounts = ref<PublishAccountVO[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const submitting = ref(false)

const form = reactive({
  platform: 'DOUYIN',
  platformAccountId: '',
})

const platforms = [
  { value: 'DOUYIN', label: '抖音', icon: 'DOUYIN' },
  { value: 'KUAISHOU', label: '快手', icon: 'KUAISHOU' },
  { value: 'WECHAT', label: '微信视频号', icon: 'WECHAT' },
  { value: 'XIAOHONGSHU', label: '小红书', icon: 'XIAOHONGSHU' },
]

onMounted(async () => {
  await fetchAccounts()
  gsap.from('.page-enter', {
    y: 24,
    opacity: 0,
    duration: 0.5,
    stagger: 0.1,
    ease: 'power2.out',
    clearProps: 'transform,opacity',
  })
})

async function fetchAccounts() {
  loading.value = true
  try {
    const res = await publishApi.getAccounts()
    accounts.value = asArray<PublishAccountVO>(res.data.data)
  } catch {
    ElMessage.warning('加载账号失败')
  } finally {
    loading.value = false
  }
}

function getPlatformLabel(platform: string): string {
  return platforms.find((p) => p.value === platform)?.label || platform
}

function getPlatformBadgeClass(platform: string): string {
  switch (platform) {
    case 'DOUYIN': return 'platform-douyin'
    case 'KUAISHOU': return 'platform-kuaishou'
    case 'WECHAT': return 'platform-wechat'
    case 'XIAOHONGSHU': return 'platform-xiaohongshu'
    default: return ''
  }
}

async function handleBind() {
  submitting.value = true
  try {
    await publishApi.bindAccount(form.platform, form.platformAccountId)
    ElMessage.success('绑定成功')
    dialogVisible.value = false
    form.platformAccountId = ''
    await fetchAccounts()
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '绑定失败'
    ElMessage.error(msg)
  } finally {
    submitting.value = false
  }
}

async function handleUnbind(account: PublishAccountVO) {
  try {
    await ElMessageBox.confirm(
      `确定要解绑 ${getPlatformLabel(account.platform)} 账号 ${account.platformAccountId} 吗？`,
      '确认解绑',
      {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning',
      }
    )
  } catch {
    return
  }
  try {
    await publishApi.unbindAccount(account.id)
    ElMessage.success('解绑成功')
    await fetchAccounts()
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '解绑失败'
    ElMessage.error(msg)
  }
}
</script>

<template>
  <div class="page-container accounts-page">
    <!-- Header -->
    <div class="page-header page-enter">
      <div class="page-header-top">
        <div>
          <h1 class="page-title">发布账号管理</h1>
          <p class="page-subtitle">管理已绑定的平台发布账号</p>
        </div>
        <div class="page-header-stat">
          <span class="stat-number">{{ accounts.length }}</span>
          <span class="stat-label">个已绑定</span>
        </div>
      </div>
      <el-button type="primary" size="large" @click="dialogVisible = true">
        <el-icon style="margin-right: 6px"><Plus /></el-icon>
        绑定新账号
      </el-button>
    </div>

    <!-- Account cards + table -->
    <div v-if="accounts.length > 0" class="page-enter">
      <div class="account-cards-grid">
        <div
          v-for="account in accounts"
          :key="account.id"
          class="account-card"
        >
          <div class="account-card-top">
            <span class="platform-badge" :class="getPlatformBadgeClass(account.platform)">
              {{ getPlatformLabel(account.platform) }}
            </span>
            <el-tag
              :type="account.status === 'ACTIVE' ? 'success' : 'info'"
              size="small"
              effect="dark"
            >
              {{ account.status === 'ACTIVE' ? '活跃' : account.status }}
            </el-tag>
          </div>
          <div class="account-card-body">
            <div class="account-id-row">
              <span class="account-id-label">账号ID</span>
              <span class="account-id-value mono">{{ account.platformAccountId }}</span>
            </div>
            <div class="account-expire-row">
              <span class="account-id-label">Token 到期</span>
              <span class="account-id-value">
                {{ account.tokenExpireTime ? new Date(account.tokenExpireTime).toLocaleDateString('zh-CN') : '无' }}
              </span>
            </div>
          </div>
          <div class="account-card-footer">
            <el-button type="danger" size="small" plain @click="handleUnbind(account)">解绑</el-button>
          </div>
        </div>
      </div>

      <!-- Table view -->
      <div class="table-section">
        <h3 class="section-title">列表视图</h3>
        <el-table v-loading="loading" :data="accounts" style="width: 100%">
          <el-table-column label="平台" width="150">
            <template #default="{ row }">
              <span class="platform-label-cell">
                <span class="platform-dot-mini" :class="getPlatformBadgeClass(row.platform)" />
                {{ getPlatformLabel(row.platform) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column prop="platformAccountId" label="平台账号ID" />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'info'" size="small">
                {{ row.status === 'ACTIVE' ? '活跃' : row.status }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="Token到期" width="180">
            <template #default="{ row }">
              {{ row.tokenExpireTime ? new Date(row.tokenExpireTime).toLocaleDateString('zh-CN') : '-' }}
            </template>
          </el-table-column>
          <el-table-column label="操作" width="100">
            <template #default="{ row }">
              <el-button type="danger" size="small" plain @click="handleUnbind(row)">解绑</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <!-- Empty state -->
    <div v-if="accounts.length === 0 && !loading" class="empty-state page-enter">
      <div class="empty-icon-wrap">
        <div class="empty-icon-circle">
          <el-icon size="32"><Link /></el-icon>
        </div>
      </div>
      <p class="empty-title">暂未绑定平台账号</p>
      <p class="empty-sub">点击上方按钮绑定您的第一个发布账号</p>
    </div>

    <!-- Bind dialog -->
    <el-dialog v-model="dialogVisible" title="绑定发布平台账号" width="480px">
      <el-form :model="form" label-width="100px">
        <el-form-item label="选择平台">
          <el-select v-model="form.platform" style="width: 100%">
            <el-option v-for="p in platforms" :key="p.value" :label="p.label" :value="p.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="平台账号ID">
          <el-input v-model="form.platformAccountId" placeholder="输入该平台的账号ID" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleBind">确定绑定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style lang="scss" scoped>
@use '@/styles/theme' as *;

.accounts-page {
  padding: var(--spacing-xl) var(--spacing-2xl);
  max-width: 1200px;
}

/* Header */
.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: var(--spacing-xl);
}

.page-header-top {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.page-title {
  font-size: var(--font-size-xl);
  font-weight: 700;
  color: var(--text-primary);
  margin: 0;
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
  margin-top: 4px;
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

/* Account cards grid */
.account-cards-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: var(--spacing-md);
  margin-bottom: var(--spacing-xl);
}

.account-card {
  background: var(--bg-surface);
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
  overflow: hidden;
  transition: border-color var(--transition-base), box-shadow var(--transition-base);

  &:hover {
    border-color: var(--border-hover);
    box-shadow: var(--shadow-lg);
  }
}

.account-card-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 14px 16px 12px;
}

.platform-badge {
  font-size: var(--font-size-sm);
  font-weight: 600;
  padding: 3px 10px;
  border-radius: var(--radius-sm);
  letter-spacing: 0.3px;

  &.platform-douyin {
    background: rgba(78, 110, 242, 0.1);
    color: var(--accent);
    border: 1px solid rgba(78, 110, 242, 0.2);
  }
  &.platform-kuaishou {
    background: rgba(245, 166, 35, 0.1);
    color: var(--warning);
    border: 1px solid rgba(245, 166, 35, 0.2);
  }
  &.platform-wechat {
    background: rgba(0, 200, 150, 0.1);
    color: var(--success);
    border: 1px solid rgba(0, 200, 150, 0.2);
  }
  &.platform-xiaohongshu {
    background: rgba(240, 72, 100, 0.1);
    color: var(--error);
    border: 1px solid rgba(240, 72, 100, 0.2);
  }
}

.account-card-body {
  padding: 0 16px 14px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.account-id-row,
.account-expire-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
}

.account-id-label {
  font-size: var(--font-size-xs);
  color: var(--text-muted);
  flex-shrink: 0;
}

.account-id-value {
  font-size: var(--font-size-xs);
  color: var(--text-secondary);
  text-align: right;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.account-card-footer {
  padding: 10px 16px 14px;
  border-top: 1px solid var(--border-default);
}

/* Table section */
.table-section {
  margin-top: var(--spacing-md);
}

.section-title {
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--text-secondary);
  margin: 0 0 var(--spacing-md);
  text-transform: uppercase;
  letter-spacing: 0.8px;
}

.platform-label-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}

.platform-dot-mini {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex-shrink: 0;

  &.platform-douyin { background: var(--accent); }
  &.platform-kuaishou { background: var(--warning); }
  &.platform-wechat { background: var(--success); }
  &.platform-xiaohongshu { background: var(--error); }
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

.mono {
  font-family: var(--font-mono);
}
</style>
