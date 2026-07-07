<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { gsap } from 'gsap'
import { materialApi } from '@/api/material'
import { avatarApi } from '@/api/avatar'
import type { AvatarClipVO, MaterialVO } from '@/types/api'
import { asArray } from '@/utils/apiShape'
import { cachedResource } from '@/utils/resourceCache'
import { officialVideoMaterials } from '@/utils/routeWarmup'

const props = defineProps<{
  voiceClipId: number
  traceId: string
}>()

defineEmits<{
  done: [params: { avatarClipId: number }]
}>()

const materials = ref<MaterialVO[]>([])
const selectedMaterialId = ref<number | null>(null)
const selectedCategory = ref('')
const selectedScope = ref('')
const loading = ref(false)
const generating = ref(false)
const clip = ref<AvatarClipVO | null>(null)
let pollTimer: ReturnType<typeof window.setTimeout> | undefined

const selectedMaterial = computed(() =>
  materials.value.find((item) => item.id === selectedMaterialId.value) ?? null
)

const categories = computed(() => Array.from(new Set(materials.value.map((item) => item.category).filter(Boolean))))
const isWorking = computed(() => clip.value?.status === 'PENDING' || clip.value?.status === 'RUNNING')

async function loadTemplates() {
  loading.value = true
  try {
    materials.value = selectedScope.value === 'OFFICIAL' && !selectedCategory.value
      ? await officialVideoMaterials()
      : await cachedResource(
          `material:list:${selectedScope.value || 'ALL'}:VIDEO:${selectedCategory.value || ''}`,
          async () => {
            const res = await materialApi.list('VIDEO', selectedScope.value || undefined, selectedCategory.value || undefined)
            return asArray<MaterialVO>(res.data.data)
          },
          selectedScope.value === 'USER' ? 30_000 : 2 * 60_000,
        )
    if (!materials.value.some((item) => item.id === selectedMaterialId.value)) {
      selectedMaterialId.value = null
    }
    if (!selectedMaterialId.value && materials.value.length > 0) {
      selectedMaterialId.value = materials.value[0].id
    }
  } catch {
    ElMessage.warning('加载数字人模板失败')
  } finally {
    loading.value = false
  }
}

async function handleGenerate() {
  if (!selectedMaterial.value) {
    ElMessage.warning('请先选择数字人视频')
    return
  }
  generating.value = true
  try {
    const profileRes = await avatarApi.createProfile({
      sourceMaterialId: selectedMaterial.value.id,
      name: selectedMaterial.value.displayName || `数字人 ${selectedMaterial.value.id}`,
    })
    const res = await avatarApi.generate(props.voiceClipId, profileRes.data.data.id)
    clip.value = res.data.data
    ElMessage.success('数字人合成任务已提交，预计需要几分钟')
    schedulePoll()
  } catch (e: unknown) {
    ElMessage.error(e instanceof Error ? e.message : '提交合成失败')
  } finally {
    generating.value = false
  }
}

function schedulePoll() {
  if (!clip.value || !isWorking.value) return
  if (pollTimer) window.clearTimeout(pollTimer)
  pollTimer = window.setTimeout(async () => {
    try {
      const res = await avatarApi.getClipsByTraceId(props.traceId)
      const latest = asArray<AvatarClipVO>(res.data.data).find((item) => item.id === clip.value?.id)
      if (latest) clip.value = latest
    } finally {
      schedulePoll()
    }
  }, 5000)
}

function formatSize(bytes?: number) {
  if (!bytes) return '-'
  return `${(bytes / 1024 / 1024).toFixed(1)}MB`
}

function posterVideoUrl(item: MaterialVO) {
  if (!item.url) return ''
  return item.url.includes('#') ? item.url : `${item.url}#t=0.6`
}

function seekPreviewFrame(event: Event) {
  const video = event.target as HTMLVideoElement
  if (Number.isFinite(video.duration) && video.duration > 1 && video.currentTime < 0.5) {
    video.currentTime = Math.min(0.6, video.duration - 0.1)
  }
}

onMounted(async () => {
  await loadTemplates()
  gsap.from('.avatar-template-step .motion-item', {
    y: 14,
    opacity: 0,
    duration: 0.35,
    stagger: 0.04,
    ease: 'power2.out',
    clearProps: 'transform,opacity',
  })
})

onBeforeUnmount(() => {
  if (pollTimer) window.clearTimeout(pollTimer)
})
</script>

<template>
  <div class="avatar-template-step">
    <header class="step-head motion-item">
      <div>
        <h2>第 3 步：数字人合成</h2>
        <p>选择官方或个人数字人视频模板后提交合成。接口处理时间较长，通常需要几分钟，可离开页面并在任务中心查看结果。</p>
      </div>
    </header>

    <section class="template-layout">
      <div class="template-browser motion-item">
        <div class="filter-row">
          <el-select v-model="selectedScope" clearable placeholder="来源" style="width: 150px" @change="loadTemplates">
            <el-option label="官方素材" value="OFFICIAL" />
            <el-option label="我的素材" value="USER" />
          </el-select>
          <el-select v-model="selectedCategory" clearable placeholder="分类" style="width: 190px" @change="loadTemplates">
            <el-option v-for="item in categories" :key="item" :label="item" :value="item" />
          </el-select>
        </div>

        <div v-loading="loading" class="template-grid">
          <div v-if="materials.length === 0" class="empty-block">暂无数字人视频</div>
          <button
            v-for="item in materials"
            :key="item.id"
            type="button"
            class="template-card motion-item"
            :class="{ active: item.id === selectedMaterialId }"
            @click="selectedMaterialId = item.id"
          >
            <video
              :key="`${item.id}-${item.url}`"
              :src="posterVideoUrl(item)"
              muted
              playsinline
              preload="metadata"
              @loadedmetadata="seekPreviewFrame"
            />
            <span class="source-badge">{{ item.scope === 'OFFICIAL' ? '官方' : '我的' }}</span>
            <strong>{{ item.displayName || `模板 #${item.id}` }}</strong>
            <small>{{ item.category || '未分类' }} / {{ item.durationSeconds || '-' }}s / {{ formatSize(item.sizeBytes) }}</small>
          </button>
        </div>
      </div>

      <aside class="selected-panel motion-item">
        <div class="preview-shell">
          <video
            v-if="selectedMaterial"
            :key="`${selectedMaterial.id}-${selectedMaterial.url}`"
            :src="selectedMaterial.url"
            controls
            autoplay
            muted
            loop
            playsinline
            preload="metadata"
          />
          <div v-else class="empty-block">请选择模板</div>
        </div>

        <div class="selected-info">
          <h3>{{ selectedMaterial?.displayName || '未选择数字人' }}</h3>
          <p>{{ selectedMaterial?.category || '-' }}</p>
          <el-button
            type="primary"
            :loading="generating"
            :disabled="!selectedMaterial || isWorking"
            class="block-btn"
            @click="handleGenerate"
          >
            合成数字人
          </el-button>
        </div>

        <div v-if="clip" class="result-box">
          <div class="result-head">
            <el-tag :type="clip.status === 'SUCCESS' ? 'success' : clip.status === 'FAILED' ? 'danger' : 'warning'">
              {{ clip.status === 'SUCCESS' ? '已完成' : clip.status === 'FAILED' ? '失败' : '生成中' }}
            </el-tag>
            <router-link to="/task-center">去任务中心</router-link>
          </div>
          <p v-if="isWorking">正在后台合成，页面会自动刷新状态。你也可以先去做其他操作。</p>
          <video v-if="clip.videoUrl" :src="clip.videoUrl" controls playsinline class="result-video" />
          <el-button v-if="clip.videoUrl" type="primary" tag="a" :href="clip.videoUrl" download class="block-btn">
            下载视频
          </el-button>
        </div>
      </aside>
    </section>
  </div>
</template>

<style scoped>
.avatar-template-step {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.step-head,
.template-browser,
.selected-panel {
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
  background: rgba(255, 255, 255, 0.035);
}

.step-head {
  padding: 18px;
}

.step-head h2 {
  margin: 0 0 6px;
}

.step-head p,
.selected-info p,
.result-box p {
  margin: 0;
  color: var(--text-secondary);
}

.template-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 16px;
}

.template-browser,
.selected-panel {
  padding: 14px;
}

.filter-row {
  display: flex;
  gap: 12px;
  margin-bottom: 14px;
}

.template-grid {
  min-height: 360px;
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(170px, 1fr));
  gap: 12px;
}

.template-card {
  position: relative;
  text-align: left;
  color: var(--text-primary);
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
  background: rgba(255, 255, 255, 0.03);
  padding: 8px;
  cursor: pointer;
  transition: border-color var(--transition-fast), transform var(--transition-fast);
}

.template-card:hover,
.template-card.active {
  border-color: var(--accent);
}

.template-card:hover {
  transform: translateY(-2px);
}

.template-card video,
.preview-shell video,
.preview-shell .empty-block {
  width: 100%;
  aspect-ratio: 9 / 14;
  border-radius: var(--radius-sm);
  background: #000;
}

.template-card video,
.preview-shell video {
  object-fit: cover;
  display: block;
}

.source-badge {
  position: absolute;
  top: 14px;
  left: 14px;
  padding: 3px 7px;
  border-radius: var(--radius-sm);
  background: rgba(0, 0, 0, 0.58);
  color: #fff;
  font-size: 12px;
}

.template-card strong,
.template-card small {
  display: block;
  margin-top: 8px;
}

.template-card small {
  color: var(--text-secondary);
}

.selected-info {
  margin: 14px 0;
}

.selected-info h3 {
  margin: 0 0 6px;
}

.block-btn {
  width: 100%;
  margin-top: 12px;
}

.result-box {
  display: flex;
  flex-direction: column;
  gap: 12px;
  border-top: 1px solid var(--border-default);
  padding-top: 12px;
}

.result-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.result-video {
  width: 100%;
  max-height: 48vh;
  border-radius: var(--radius-sm);
  background: #000;
}

.empty-block {
  display: grid;
  place-items: center;
  color: var(--text-muted);
  border: 1px dashed var(--border-default);
}

@media (max-width: 1100px) {
  .template-layout {
    grid-template-columns: 1fr;
  }
}
</style>
