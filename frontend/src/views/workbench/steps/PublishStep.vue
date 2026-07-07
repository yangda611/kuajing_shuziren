<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { publishApi } from '@/api/publish'
import type { PublishAccountVO, PublishTaskVO } from '@/types/api'
import { ElMessage } from 'element-plus'
import { gsap } from 'gsap'
import { asArray } from '@/utils/apiShape'

const props = defineProps<{
  composeWorkId: number
  traceId: string
}>()

const accounts = ref<PublishAccountVO[]>([])
const loadingAccounts = ref(false)
const publishing = ref(false)
const tasks = ref<PublishTaskVO[]>([])

const form = reactive({
  publishTitle: '',
  hashtags: '',
  publishMode: 'manual',
  selectedAccountIds: [] as number[],
})

const platforms = [
  { code: 'DOUYIN', label: '抖音' },
  { code: 'KUAISHOU', label: '快手' },
  { code: 'WECHAT', label: '微信视频号' },
  { code: 'XIAOHONGSHU', label: '小红书' },
]

onMounted(async () => {
  loadingAccounts.value = true
  try {
    const res = await publishApi.getAccounts()
    accounts.value = asArray<PublishAccountVO>(res.data.data)
  } catch {
    ElMessage.warning('加载发布账号失败')
  } finally {
    loadingAccounts.value = false
  }
  gsap.from('.publish-step-inner', {
    y: 16,
    opacity: 0,
    duration: 0.4,
    ease: 'power2.out',
    clearProps: 'transform,opacity',
  })
})

async function handlePublish() {
  if (form.selectedAccountIds.length === 0) {
    ElMessage.warning('请选择至少一个发布平台')
    return
  }
  publishing.value = true
  try {
    const res = await publishApi.createTasks({
      composeWorkId: props.composeWorkId,
      publishTitle: form.publishTitle,
      hashtags: form.hashtags,
      publishMode: form.publishMode,
      platformAccountIds: form.selectedAccountIds,
    })
    tasks.value = asArray<PublishTaskVO>(res.data.data)
    ElMessage.success('发布任务已创建')
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '发布失败'
    ElMessage.error(msg)
  } finally {
    publishing.value = false
  }
}

function getPlatformLabel(accountId: number): string {
  const acc = accounts.value.find((a) => a.id === accountId)
  if (!acc) return '未知'
  const p = platforms.find((p) => p.code === acc.platform)
  return p ? p.label : acc.platform
}

function getStatusType(status: string): 'info' | 'success' | 'danger' | 'warning' {
  switch (status) {
    case 'SUCCESS': return 'success'
    case 'FAILED': return 'danger'
    case 'PROCESSING': return 'warning'
    default: return 'info'
  }
}
</script>

<template>
  <div class="publish-step-inner">
    <h2>第5步：一键发布</h2>

    <el-form-item label="发布标题">
      <el-input v-model="form.publishTitle" placeholder="发布标题（留空则使用视频默认标题）" />
    </el-form-item>

    <el-form-item label="话题标签">
      <el-input v-model="form.hashtags" placeholder="输入话题标签，用逗号分隔" />
    </el-form-item>

    <el-form-item label="选择平台">
      <el-checkbox-group v-model="form.selectedAccountIds">
        <div v-if="accounts.length === 0" style="color: var(--text-secondary)">
          暂未绑定平台账号，请先到"发布账号"页面绑定
        </div>
        <el-checkbox
          v-for="acc in accounts"
          :key="acc.id"
          :value="acc.id"
          :label="getPlatformLabel(acc.id)"
          style="margin-right: 16px"
        />
      </el-checkbox-group>
    </el-form-item>

    <el-form-item label="发布模式">
      <el-radio-group v-model="form.publishMode">
        <el-radio value="manual">手动发布</el-radio>
        <el-radio value="auto">自动发布</el-radio>
      </el-radio-group>
    </el-form-item>

    <el-button
      type="primary"
      :loading="publishing"
      @click="handlePublish"
      style="width: 100%"
      :disabled="accounts.length === 0"
    >
      发布
    </el-button>

    <div v-if="tasks.length > 0" style="margin-top: 24px">
      <el-divider />
      <h3>发布状态</h3>
      <el-table :data="tasks" border style="width: 100%">
        <el-table-column label="平台" width="120">
          <template #default="{ row }">
            {{ getPlatformLabel(row.publishAccountId) }}
          </template>
        </el-table-column>
        <el-table-column prop="publishTitle" label="标题" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="getStatusType(row.status)">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="platformPostId" label="平台帖子ID" width="160" />
        <el-table-column prop="failReason" label="失败原因" min-width="150" />
      </el-table>
    </div>
  </div>
</template>
