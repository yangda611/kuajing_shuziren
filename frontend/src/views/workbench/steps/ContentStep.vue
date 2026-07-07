<script setup lang="ts">
import { computed, ref, reactive, onMounted, nextTick } from 'vue'
import { contentApi } from '@/api/content'
import { taskApi } from '@/api/task'
import type { ParseContentParams } from '@/api/content'
import type { ContentDraftVO } from '@/types/api'
import { ElMessage } from 'element-plus'
import { gsap } from 'gsap'

const emit = defineEmits<{
  done: [params: { traceId: string; contentDraftId: number }]
}>()

const loading = ref(false)
const loadingStage = ref<'idle' | 'fetching' | 'optimizing'>('idle')
const draft = ref<ContentDraftVO | null>(null)
const selectedPlatform = ref<'DOUYIN' | 'KUAISHOU' | 'WECHAT' | 'XIAOHONGSHU'>('DOUYIN')
const reviewText = ref('')
const activeStage = ref<0 | 1 | 2>(0)

const REWRITE_POLL_INTERVAL_MS = 2000
const REWRITE_MAX_POLL_ATTEMPTS = 90

const form = reactive<ParseContentParams>({
  sourceType: 'PARSE_VIDEO',
  referenceUrl: '',
  pipelineMode: 'manual',
  platform: 'DOUYIN',
})

const platformOptions = [
  { label: '抖音', value: 'DOUYIN' },
  { label: '快手', value: 'KUAISHOU' },
  { label: '微信公众号', value: 'WECHAT' },
  { label: '小红书', value: 'XIAOHONGSHU' },
] as const

const platformLabelMap = platformOptions.reduce<Record<string, string>>((map, item) => {
  map[item.value] = item.label
  return map
}, {})

const stageItems = computed(() => [
  { id: 0, number: '01', title: '粘贴链接', done: Boolean(draft.value), active: activeStage.value === 0 },
  { id: 1, number: '02', title: '提取文案', done: Boolean(draft.value?.rawText), active: activeStage.value === 1 },
  { id: 2, number: '03', title: '优化文案', done: Boolean(draft.value?.rewrittenText), active: activeStage.value === 2 },
])

const currentStage = computed(() => stageItems.value[activeStage.value])
const currentStageTitle = computed(() => currentStage.value?.title ?? '粘贴链接')

function platformLabel(value?: string) {
  return value ? (platformLabelMap[value] || value) : platformLabelMap[selectedPlatform.value]
}

function rewriteErrorMessage(error?: string) {
  if (!error) return '文案优化任务执行失败'
  if (error.includes('Agnes text generation provider config is missing')) {
    return '文案优化服务配置缺失：请配置 AGNES_API_KEY 后重试'
  }
  if (error.includes('Agnes AI service temporarily unavailable')) {
    return '文案优化服务暂时不可用，请稍后重试'
  }
  return error
}

async function assertRewriteTaskHealthy(traceId: string, draftId: number) {
  const res = await taskApi.getTrace(traceId)
  const rewriteTask = [...(res.data.data || [])]
    .filter((task) => task.taskType === 'CONTENT_REWRITE' && String(task.bizId) === String(draftId))
    .sort((a, b) => b.id - a.id)[0]

  if (!rewriteTask) return
  if (rewriteTask.status === 'DEAD') {
    throw new Error(rewriteErrorMessage(rewriteTask.errorMessage))
  }
  if (rewriteTask.errorMessage && ['FAILED', 'RETRYING'].includes(rewriteTask.status)) {
    throw new Error(rewriteErrorMessage(rewriteTask.errorMessage))
  }
}

function syncReviewText(next: ContentDraftVO | null) {
  reviewText.value = next?.rewrittenText || next?.rawText || ''
}

function canOpenStage(stage: number) {
  if (stage === 0) return true
  if (stage === 1) return Boolean(draft.value) || isThinking('fetching')
  if (stage === 2) return Boolean(draft.value?.rawText) || isThinking('optimizing')
  return false
}

function setStage(stage: number) {
  if (canOpenStage(stage)) {
    activeStage.value = stage as 0 | 1 | 2
    nextTickAnimation()
  }
}

function nextTickAnimation() {
  nextTick(() => requestAnimationFrame(() => {
    const panel = document.querySelector<HTMLElement>('.stage-panel.is-current')
    if (!panel) return
    gsap.fromTo(
      panel,
      { opacity: 0, y: 14 },
      { opacity: 1, y: 0, duration: 0.35, ease: 'power2.out', clearProps: 'transform,opacity' },
    )
  }))
}

async function handleGenerate() {
  const referenceUrl = (form.referenceUrl ?? '').trim()
  if (!referenceUrl) {
    ElMessage.warning('请先粘贴分享链接')
    return
  }

  loading.value = true
  loadingStage.value = 'fetching'
  activeStage.value = 1
  nextTickAnimation()
  try {
    const res = await contentApi.parse({
      sourceType: 'PARSE_VIDEO',
      referenceUrl,
      pipelineMode: 'manual',
    })
    draft.value = res.data.data
    syncReviewText(res.data.data)
    activeStage.value = 1
    nextTickAnimation()
    ElMessage.success('文案已提取')
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '提取失败'
    activeStage.value = 0
    ElMessage.error(msg)
  } finally {
    loading.value = false
    loadingStage.value = 'idle'
  }
}

async function handleOptimize() {
  if (!draft.value) return
  loading.value = true
  loadingStage.value = 'optimizing'
  activeStage.value = 2
  nextTickAnimation()
  try {
    await contentApi.rewrite(draft.value.id, { platform: selectedPlatform.value })
    ElMessage.info('AI 正在优化文案，通常需要 1-3 分钟')
    ElMessage.success('已提交优化')

    let retries = 0
    while (retries < REWRITE_MAX_POLL_ATTEMPTS) {
      await new Promise((r) => setTimeout(r, REWRITE_POLL_INTERVAL_MS))
      const res = await contentApi.getByTraceId(draft.value.traceId)
      const updated = res.data.data
      if (updated.rewrittenText) {
        draft.value = updated
        syncReviewText(updated)
        activeStage.value = 2
        nextTickAnimation()
        ElMessage.success('优化完成')
        return
      }
      await assertRewriteTaskHealthy(draft.value.traceId, draft.value.id)
      retries++
    }
    ElMessage.warning('优化仍在后台处理中，请稍后刷新或到任务中心查看')
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '优化失败'
    ElMessage.error(msg)
  } finally {
    loading.value = false
    loadingStage.value = 'idle'
  }
}

async function handleSaveRewrite() {
  if (!draft.value) return
  loading.value = true
  try {
    const res = await contentApi.saveRewriteText(draft.value.id, reviewText.value)
    draft.value = res.data.data
    ElMessage.success('已更新优化文案')
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '保存失败'
    ElMessage.error(msg)
  } finally {
    loading.value = false
  }
}

async function handleAccept() {
  if (!draft.value) return
  emit('done', { traceId: draft.value.traceId, contentDraftId: draft.value.id })
}

function isThinking(stage: 'fetching' | 'optimizing') {
  return loading.value && loadingStage.value === stage
}

onMounted(() => {
  gsap.from('.content-step-inner', {
    y: 16,
    opacity: 0,
    duration: 0.4,
    ease: 'power2.out',
    clearProps: 'transform,opacity',
  })
})
</script>

<template>
  <div class="content-step-inner">
    <div class="step-rail">
      <button
        v-for="stage in stageItems"
        :key="stage.id"
        class="rail-node"
        :class="{ active: stage.active, done: stage.done }"
        :disabled="stage.id > activeStage"
        @click="setStage(stage.id)"
      >
        <span class="rail-badge">{{ stage.number }}</span>
        <span class="rail-title">{{ stage.title }}</span>
        <span class="rail-state" v-if="stage.active">当前</span>
      </button>
    </div>

    <section class="flow-shell">
      <Transition name="panel-fade" mode="out-in">
        <div :key="activeStage" class="stage-panel is-current">
          <template v-if="activeStage === 0">
            <div class="stage-header">
              <h2>1. 粘贴分享链接</h2>
              <p>先把视频链接丢进来，后面再提取和优化。</p>
            </div>

            <el-input
              v-model="form.referenceUrl"
              type="textarea"
              :rows="8"
              placeholder="粘贴视频分享链接"
              class="share-input"
            />

            <div class="stage-actions">
              <el-button type="primary" :loading="isThinking('fetching')" @click="handleGenerate">
                {{ isThinking('fetching') ? 'Thinking...' : '获取文案' }}
              </el-button>
              <el-button :disabled="!draft" @click="setStage(1)">下一步</el-button>
            </div>
          </template>

          <template v-else-if="activeStage === 1">
            <div class="stage-header">
              <h2>2. 提取文案</h2>
              <p>显示视频里提取出来的原始口播，不限制字数。</p>
            </div>

            <div v-if="isThinking('fetching') && !draft" class="thinking-card">
              <div class="thinking-dot" />
              <div>
                <strong>Thinking...</strong>
                <p>正在提取视频中的口播内容。</p>
              </div>
            </div>

            <div v-else class="data-card data-card-lg">
              <div class="mini-meta">
                <div v-if="draft?.videoTitle">
                  <span class="label">视频标题</span>
                  <strong>{{ draft.videoTitle }}</strong>
                </div>
                <div v-if="draft?.author">
                  <span class="label">作者</span>
                  <strong>{{ draft.author }}</strong>
                </div>
              </div>
              <div class="label">分享链接</div>
              <div class="mono-box">{{ draft?.referenceUrl }}</div>
              <div class="label">提取文案</div>
              <div class="copy-box">{{ draft?.rawText || '等待提取结果' }}</div>
            </div>

            <div class="stage-actions">
              <el-button plain @click="setStage(0)">上一步</el-button>
              <el-button type="primary" :loading="isThinking('optimizing')" @click="setStage(2)">
                去优化
              </el-button>
            </div>
          </template>

          <template v-else>
            <div class="stage-header">
              <h2>3. 优化文案</h2>
              <p>先选平台，再优化，输出必须是口播文案。</p>
            </div>

            <div class="opt-layout">
              <div class="platform-card">
                <div class="label">选择平台专家</div>
                <el-segmented v-model="selectedPlatform" :options="platformOptions" />
                <div class="platform-hint">当前专家：{{ platformLabel() }}</div>
                <div class="platform-actions">
                  <el-button type="primary" :loading="isThinking('optimizing')" @click="handleOptimize">
                    {{ isThinking('optimizing') ? 'Thinking...' : '优化文案' }}
                  </el-button>
                  <el-button plain @click="setStage(1)">上一步</el-button>
                </div>
              </div>

              <div class="data-card">
                <div v-if="isThinking('optimizing')" class="thinking-card inline">
                  <div class="thinking-dot" />
                  <div>
                    <strong>Thinking...</strong>
                    <p>正在按你选的平台优化口播文案。</p>
                  </div>
                </div>
                <div class="label">优化文案</div>
                <el-input v-model="reviewText" type="textarea" :rows="14" class="copy-editor" />
                <div class="stage-actions">
                  <el-button plain @click="handleSaveRewrite">保存当前文案</el-button>
                  <el-button :disabled="!draft" @click="handleAccept">进入下一步</el-button>
                </div>
              </div>
            </div>
          </template>
        </div>
      </Transition>

      <div v-if="draft" class="status-strip">
        <span class="status-pill">当前阶段：{{ currentStageTitle }}</span>
        <span class="status-pill muted">平台：{{ platformLabel(draft.optimizationPlatform) }}</span>
      </div>
    </section>
  </div>
</template>

<style scoped>
.content-step-inner {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.step-rail {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.rail-node {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px 16px;
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
  background: rgba(255, 255, 255, 0.03);
  color: var(--text-primary);
  text-align: left;
  transition: transform var(--transition-fast), border-color var(--transition-fast), background var(--transition-fast);
}

.rail-node:hover:not(:disabled) {
  transform: translateY(-1px);
  border-color: var(--border-hover);
}

.rail-node:disabled {
  cursor: default;
  opacity: 0.7;
}

.rail-node.active {
  border-color: var(--accent);
  background: rgba(78, 110, 242, 0.14);
}

.rail-node.done {
  border-color: rgba(0, 200, 150, 0.35);
}

.rail-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: rgba(78, 110, 242, 0.12);
  color: var(--accent);
  font-weight: 700;
  font-family: var(--font-mono);
  flex-shrink: 0;
}

.rail-title {
  font-weight: 600;
}

.rail-state {
  margin-left: auto;
  font-size: 12px;
  color: var(--text-secondary);
}

.flow-shell {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.stage-panel {
  border: 1px solid var(--border-default);
  border-radius: var(--radius-lg);
  background: linear-gradient(180deg, rgba(26, 29, 40, 0.95), rgba(20, 23, 32, 0.98));
  padding: 20px;
  box-shadow: var(--shadow-md);
}

.stage-header {
  margin-bottom: 14px;
}

.stage-header h2 {
  margin: 0 0 6px;
  color: var(--text-primary);
  font-size: var(--font-size-lg);
}

.stage-header p {
  margin: 0;
  color: var(--text-secondary);
  font-size: var(--font-size-sm);
}

.share-input :deep(.el-textarea__inner),
.copy-editor :deep(.el-textarea__inner) {
  background: rgba(13, 15, 20, 0.68) !important;
}

.stage-actions,
.platform-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 14px;
}

.stage-actions :deep(.el-button),
.platform-actions :deep(.el-button) {
  min-width: 126px;
}

.data-card {
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
  background: rgba(255, 255, 255, 0.03);
  padding: 14px;
}

.data-card-lg {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.mini-meta {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.label {
  display: block;
  margin-bottom: 8px;
  color: var(--text-secondary);
  font-size: var(--font-size-sm);
}

.copy-box,
.mono-box {
  padding: 12px 14px;
  border: 1px solid var(--border-default);
  border-radius: var(--radius-sm);
  background: rgba(255, 255, 255, 0.03);
  color: var(--text-primary);
  white-space: pre-wrap;
  word-break: break-word;
  line-height: 1.7;
  max-height: 260px;
  overflow: auto;
}

.thinking-card {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 14px 16px;
  margin-bottom: 14px;
  border: 1px solid rgba(78, 110, 242, 0.3);
  border-radius: var(--radius-md);
  background: rgba(78, 110, 242, 0.08);
}

.thinking-card.inline {
  margin-bottom: 12px;
}

.thinking-card strong {
  display: block;
  color: var(--text-primary);
}

.thinking-card p {
  margin: 4px 0 0;
  color: var(--text-secondary);
  font-size: var(--font-size-sm);
}

.thinking-dot {
  width: 10px;
  height: 10px;
  margin-top: 6px;
  border-radius: 50%;
  background: var(--accent);
  box-shadow: 0 0 0 0 rgba(78, 110, 242, 0.5);
  animation: pulse-dot 1.5s ease-in-out infinite;
}

.mono-box {
  color: var(--text-secondary);
}

.opt-layout {
  display: grid;
  grid-template-columns: minmax(0, 340px) minmax(0, 1fr);
  gap: 14px;
  align-items: start;
}

.platform-card {
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
  background: rgba(255, 255, 255, 0.03);
  padding: 14px;
}

.platform-card :deep(.el-segmented) {
  width: 100%;
  padding: 4px;
  border: 1px solid rgba(78, 110, 242, 0.22);
  background: rgba(78, 110, 242, 0.08);
}

.platform-card :deep(.el-segmented__item-selected) {
  background: var(--accent) !important;
  color: #fff !important;
}

.platform-hint {
  margin-top: 10px;
  color: var(--text-secondary);
  font-size: var(--font-size-sm);
}

.status-strip {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.status-pill {
  display: inline-flex;
  align-items: center;
  padding: 8px 12px;
  border-radius: 999px;
  border: 1px solid var(--border-default);
  background: rgba(255, 255, 255, 0.03);
  color: var(--text-primary);
  font-size: 12px;
}

.status-pill.muted {
  color: var(--text-secondary);
}

.panel-fade-enter-active,
.panel-fade-leave-active {
  transition: opacity 0.25s ease, transform 0.25s ease;
}

.panel-fade-enter-from,
.panel-fade-leave-to {
  opacity: 0;
  transform: translateY(10px);
}

@keyframes pulse-dot {
  0% { box-shadow: 0 0 0 0 rgba(78, 110, 242, 0.45); }
  70% { box-shadow: 0 0 0 10px rgba(78, 110, 242, 0); }
  100% { box-shadow: 0 0 0 0 rgba(78, 110, 242, 0); }
}

@media (max-width: 1100px) {
  .step-rail,
  .opt-layout,
  .mini-meta {
    grid-template-columns: 1fr;
  }
}
</style>
