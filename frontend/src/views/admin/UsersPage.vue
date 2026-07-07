<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '@/api/admin'
import { useAuthStore } from '@/store/auth'
import type { TaskJobVO, UserWithMembershipVO } from '@/types/api'
import { unwrapPage } from '@/utils/apiShape'

const authStore = useAuthStore()

const users = ref<UserWithMembershipVO[]>([])
const total = ref(0)
const loading = ref(false)
const dialogVisible = ref(false)
const quotaDialogVisible = ref(false)
const adjustingUserId = ref<number | null>(null)
const quotaUserId = ref<number | null>(null)
const roleChangingId = ref<number | null>(null)
const taskDrawerVisible = ref(false)
const taskLoading = ref(false)
const taskUser = ref<UserWithMembershipVO | null>(null)
const userTasks = ref<TaskJobVO[]>([])

const form = reactive({
  page: 1,
  size: 20,
  phone: '',
})

const adjustForm = reactive({
  totalMonths: 12,
})

const quotaForm = reactive({
  avatarVideoLimit: 1,
  audioLimit: 3,
})

fetchUsers()

async function fetchUsers() {
  loading.value = true
  try {
    const res = await adminApi.getUsers(form.page, form.size, form.phone || undefined)
    const page = unwrapPage<UserWithMembershipVO>(res.data)
    users.value = page.data
    total.value = page.total
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '加载失败'
    ElMessage.error(msg)
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  form.page = 1
  fetchUsers()
}

function handlePageChange(page: number) {
  form.page = page
  fetchUsers()
}

function openAdjustDialog(userId: number) {
  adjustingUserId.value = userId
  adjustForm.totalMonths = 12
  dialogVisible.value = true
}

function openQuotaDialog(row: UserWithMembershipVO) {
  quotaUserId.value = row.id
  quotaForm.avatarVideoLimit = row.avatarVideoLimit ?? 0
  quotaForm.audioLimit = row.audioLimit ?? 0
  quotaDialogVisible.value = true
}

async function handleAdjust() {
  if (!adjustingUserId.value) return
  try {
    await adminApi.adjustMembership(adjustingUserId.value, adjustForm.totalMonths)
    ElMessage.success('套餐分配成功')
    dialogVisible.value = false
    await fetchUsers()
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '分配失败'
    ElMessage.error(msg)
  }
}

async function handleQuotaAdjust() {
  if (!quotaUserId.value) return
  try {
    await adminApi.adjustMaterialQuota(quotaUserId.value, quotaForm.avatarVideoLimit, quotaForm.audioLimit)
    ElMessage.success('素材额度已更新')
    quotaDialogVisible.value = false
    await fetchUsers()
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '额度更新失败'
    ElMessage.error(msg)
  }
}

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

function taskStatusType(status: string) {
  if (status === 'SUCCESS') return 'success'
  if (status === 'FAILED' || status === 'DEAD') return 'danger'
  if (status === 'RUNNING' || status === 'RETRYING') return 'warning'
  return 'info'
}

async function openTaskDrawer(row: UserWithMembershipVO) {
  taskUser.value = row
  taskDrawerVisible.value = true
  taskLoading.value = true
  try {
    const res = await adminApi.getUserTasks(row.id, { page: 1, size: 50 })
    userTasks.value = unwrapPage<TaskJobVO>(res.data).data
  } catch (e: unknown) {
    ElMessage.error(e instanceof Error ? e.message : '任务记录加载失败')
  } finally {
    taskLoading.value = false
  }
}

function roleLabel(row: UserWithMembershipVO) {
  if (row.superAdmin || row.role === 'SUPER_ADMIN') return '超级管理员'
  if (row.admin || row.role === 'ADMIN') return '管理员'
  return '普通用户'
}

function roleTagType(row: UserWithMembershipVO) {
  if (row.superAdmin || row.role === 'SUPER_ADMIN') return 'danger'
  if (row.admin || row.role === 'ADMIN') return 'warning'
  return 'info'
}

async function changeRole(row: UserWithMembershipVO, role: 'USER' | 'ADMIN') {
  const actionText = role === 'ADMIN' ? '设为管理员' : '取消管理员'
  try {
    await ElMessageBox.confirm(`确定要将 ${row.phone} ${actionText}吗？`, '角色变更', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning',
    })
    roleChangingId.value = row.id
    await adminApi.changeUserRole(row.id, role)
    ElMessage.success('角色已更新')
    await fetchUsers()
    await authStore.fetchMe()
  } catch (e: unknown) {
    if (e === 'cancel' || e === 'close') return
    const msg = e instanceof Error ? e.message : '角色更新失败'
    ElMessage.error(msg)
  } finally {
    roleChangingId.value = null
  }
}
</script>

<template>
  <div class="admin-layout user-admin-page">
    <div class="page-header">
      <div>
        <h1>用户管理</h1>
        <p>管理员可以分配套餐，超级管理员可额外分配管理员权限。</p>
      </div>
    </div>

    <section class="toolbar-panel">
      <el-input
        v-model="form.phone"
        placeholder="搜索手机号"
        class="phone-search"
        clearable
        @keyup.enter="handleSearch"
      />
      <el-button type="primary" @click="handleSearch">搜索</el-button>
    </section>

    <section class="table-panel">
      <el-table v-loading="loading" :data="users" border stripe>
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="phone" label="手机号" min-width="140" />
        <el-table-column prop="nickname" label="昵称" min-width="120">
          <template #default="{ row }">
            {{ row.nickname || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="角色" width="130">
          <template #default="{ row }">
            <el-tag :type="roleTagType(row)" size="small">
              {{ roleLabel(row) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="账号状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '正常' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="套餐状态" width="110">
          <template #default="{ row }">
            <el-tag :type="row.membershipActive ? 'success' : 'info'" size="small">
              {{ row.membershipActive ? '有效' : '未开通' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="套餐到期" min-width="170">
          <template #default="{ row }">
            {{ row.membershipExpireTime || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="素材额度" min-width="170">
          <template #default="{ row }">
            数字人 {{ row.avatarVideosUsed || 0 }}/{{ row.avatarVideoLimit || 0 }} · 音频 {{ row.audiosUsed || 0 }}/{{ row.audioLimit || 0 }}
          </template>
        </el-table-column>
        <el-table-column label="操作" min-width="260" fixed="right">
          <template #default="{ row }">
            <div class="row-actions">
              <el-button size="small" type="warning" @click="openAdjustDialog(row.id)">
                分配套餐
              </el-button>
              <el-button size="small" type="primary" plain @click="openQuotaDialog(row)">
                素材额度
              </el-button>
              <el-button size="small" plain @click="openTaskDrawer(row)">
                历史任务
              </el-button>
              <template v-if="authStore.isSuperAdmin">
                <el-button
                  v-if="!row.admin && !row.superAdmin"
                  size="small"
                  type="primary"
                  :loading="roleChangingId === row.id"
                  @click="changeRole(row, 'ADMIN')"
                >
                  设为管理员
                </el-button>
                <el-button
                  v-else-if="row.admin && !row.superAdmin"
                  size="small"
                  :loading="roleChangingId === row.id"
                  @click="changeRole(row, 'USER')"
                >
                  取消管理员
                </el-button>
              </template>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <div class="pagination-wrap">
      <el-pagination
        v-model:current-page="form.page"
        :page-size="form.size"
        :total="total"
        layout="total, prev, pager, next"
        @current-change="handlePageChange"
      />
    </div>

    <el-dialog v-model="dialogVisible" title="分配套餐" width="420px">
      <el-form :model="adjustForm" label-width="120px">
        <el-form-item label="套餐总月数">
          <el-input-number v-model="adjustForm.totalMonths" :min="1" :max="120" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleAdjust">确定</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="quotaDialogVisible" title="素材额度" width="420px">
      <el-form :model="quotaForm" label-width="130px">
        <el-form-item label="数字人视频额度">
          <el-input-number v-model="quotaForm.avatarVideoLimit" :min="0" :max="999" />
        </el-form-item>
        <el-form-item label="音频额度">
          <el-input-number v-model="quotaForm.audioLimit" :min="0" :max="999" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="quotaDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleQuotaAdjust">确定</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="taskDrawerVisible" :title="taskUser ? `${taskUser.phone} 的历史任务` : '历史任务'" size="620px">
      <el-table v-loading="taskLoading" :data="userTasks" stripe border row-key="id">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column label="类型" width="130">
          <template #default="{ row }">{{ taskTypeLabel(row.taskType) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="taskStatusType(row.status)" size="small">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="traceId" label="Trace ID" min-width="190" show-overflow-tooltip />
        <el-table-column prop="updateTime" label="更新时间" min-width="170" />
      </el-table>
    </el-drawer>
  </div>
</template>

<style lang="scss" scoped>
.user-admin-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.page-header {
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

.toolbar-panel,
.table-panel {
  background: var(--bg-secondary);
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
}

.toolbar-panel {
  display: flex;
  gap: 12px;
  padding: 14px;
}

.phone-search {
  max-width: 260px;
}

.table-panel {
  padding: 10px;
}

.row-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
}

@media (max-width: 700px) {
  .toolbar-panel {
    flex-direction: column;
  }

  .phone-search {
    max-width: none;
  }
}
</style>
