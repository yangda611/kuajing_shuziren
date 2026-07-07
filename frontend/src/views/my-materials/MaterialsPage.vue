<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { gsap } from 'gsap'
import { materialApi } from '@/api/material'
import type { MaterialUsageVO, MaterialVO } from '@/types/api'
import { asArray } from '@/utils/apiShape'
import { cachedResource, invalidateResource } from '@/utils/resourceCache'
import { officialVideoMaterials } from '@/utils/routeWarmup'

const activeScope = ref<'OFFICIAL' | 'USER'>('OFFICIAL')
const materials = ref<MaterialVO[]>([])
const usage = ref<MaterialUsageVO | null>(null)
const loading = ref(false)
const uploading = ref(false)
const previewMaterial = ref<MaterialVO | null>(null)
const videoInputRef = ref<HTMLInputElement | null>(null)
const audioInputRef = ref<HTMLInputElement | null>(null)

const filters = reactive({
  type: 'VIDEO',
  category: '',
})

const materialTypeOptions = [
  { label: '视频', value: 'VIDEO' },
  { label: '音频', value: 'AUDIO' },
]
let loadVersion = 0

const categories = computed(() => {
  const values = new Set(materials.value.map((item) => item.category).filter(Boolean))
  return Array.from(values)
})

const scopeSummary = computed(() => {
  if (activeScope.value !== 'OFFICIAL') {
    return ''
  }
  return filters.type === 'AUDIO' ? `官方音频 ${materials.value.length}` : `官方视频 ${materials.value.length}`
})

const previewVisible = computed({
  get: () => Boolean(previewMaterial.value),
  set: (value: boolean) => {
    if (!value) previewMaterial.value = null
  },
})

const avatarQuotaFull = computed(() =>
  Boolean(usage.value && usage.value.avatarVideosUsed >= usage.value.avatarVideoLimit)
)

const audioQuotaFull = computed(() =>
  Boolean(usage.value && usage.value.audiosUsed >= usage.value.audioLimit)
)

async function loadMaterials() {
  const version = ++loadVersion
  loading.value = true
  try {
    const cacheKey = `material:list:${activeScope.value}:${filters.type}:${filters.category || ''}`
    const list = activeScope.value === 'OFFICIAL' && filters.type === 'VIDEO' && !filters.category
      ? await officialVideoMaterials()
      : await cachedResource(cacheKey, async () => {
          const listRes = await materialApi.list(filters.type || undefined, activeScope.value, filters.category || undefined)
          return asArray<MaterialVO>(listRes.data.data)
        }, activeScope.value === 'OFFICIAL' ? 2 * 60_000 : 30_000)
    if (version !== loadVersion) return
    materials.value = list
    if (activeScope.value === 'USER') {
      const usageRes = await materialApi.usage()
      usage.value = usageRes.data.data
    }
  } catch {
    ElMessage.error('素材加载失败')
  } finally {
    if (version === loadVersion) {
      loading.value = false
    }
  }
}

async function handleScopeChange() {
  filters.category = ''
  await loadMaterials()
}

function posterVideoUrl(item: MaterialVO) {
  if (!item.url || item.type !== 'VIDEO') return ''
  return item.url.includes('#') ? item.url : `${item.url}#t=0.6`
}

function seekPreviewFrame(event: Event) {
  const video = event.target as HTMLVideoElement
  if (Number.isFinite(video.duration) && video.duration > 1 && video.currentTime < 0.5) {
    video.currentTime = Math.min(0.6, video.duration - 0.1)
  }
}

function handlePreviewError() {
  ElMessage.error('视频加载失败，请刷新后重试')
}

function openVideoPicker() {
  if (avatarQuotaFull.value) {
    ElMessage.warning('数字人视频额度已用完，请联系管理员增加额度')
    return
  }
  videoInputRef.value?.click()
}

function openAudioPicker() {
  if (audioQuotaFull.value) {
    ElMessage.warning('音频额度已用完，请联系管理员增加额度')
    return
  }
  audioInputRef.value?.click()
}

async function readMediaDuration(file: File, kind: 'audio' | 'video'): Promise<number> {
  const url = URL.createObjectURL(file)
  try {
    return await new Promise((resolve, reject) => {
      const el = document.createElement(kind)
      el.preload = 'metadata'
      el.onloadedmetadata = () => resolve(Math.round(el.duration))
      el.onerror = () => reject(new Error('无法读取素材时长'))
      el.src = url
    })
  } finally {
    URL.revokeObjectURL(url)
  }
}

async function uploadFile(file: File, type: 'VIDEO' | 'AUDIO') {
  uploading.value = true
  try {
    const durationSeconds = await readMediaDuration(file, type === 'VIDEO' ? 'video' : 'audio')
    if (type === 'VIDEO' && durationSeconds > 20) throw new Error('视频不能超过20秒')
    if (type === 'AUDIO' && (durationSeconds < 10 || durationSeconds > 60)) throw new Error('音频需在10-60秒之间')
    await materialApi.upload({
      file,
      type,
      durationSeconds,
      category: type === 'VIDEO' ? '自定义数字人' : '声音克隆',
      displayName: file.name.replace(/\.[^.]+$/, ''),
    })
    ElMessage.success('素材已上传')
    activeScope.value = 'USER'
    filters.type = type
    invalidateResource('material:list:USER')
    usage.value = null
    await loadMaterials()
  } catch (e: unknown) {
    ElMessage.error(e instanceof Error ? e.message : '上传失败')
  } finally {
    uploading.value = false
  }
}

async function handleVideoChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (file) await uploadFile(file, 'VIDEO')
  input.value = ''
}

async function handleAudioChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (file) await uploadFile(file, 'AUDIO')
  input.value = ''
}

async function deleteMaterial(item: MaterialVO) {
  try {
    await ElMessageBox.confirm(`确定删除「${item.displayName || `#${item.id}`}」吗？`, '删除素材', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning',
    })
    await materialApi.delete(item.id)
    ElMessage.success('已删除')
    invalidateResource('material:list:USER')
    usage.value = null
    await loadMaterials()
  } catch (e: unknown) {
    if (e === 'cancel' || e === 'close') return
    ElMessage.error('删除失败')
  }
}

function formatSize(bytes?: number) {
  if (!bytes) return '-'
  return `${(bytes / 1024 / 1024).toFixed(1)}MB`
}

onMounted(async () => {
  await loadMaterials()
  gsap.from('.material-center .asset-card', {
    y: 18,
    opacity: 0,
    duration: 0.4,
    stagger: 0.04,
    ease: 'power2.out',
    clearProps: 'transform,opacity',
  })
})
</script>

<template>
  <div class="page-container material-center">
    <header class="page-header">
      <div>
        <h1 class="page-title">素材中心</h1>
        <p class="page-subtitle">统一管理官方数字人模板、我的数字人视频和声音克隆音频。</p>
      </div>
      <div class="quota-strip" v-if="activeScope === 'OFFICIAL'">
        <span>{{ scopeSummary }}</span>
      </div>
      <div class="quota-strip" v-else-if="usage">
        <span>数字人 {{ usage.avatarVideosUsed }}/{{ usage.avatarVideoLimit }}</span>
        <span>音频 {{ usage.audiosUsed }}/{{ usage.audioLimit }}</span>
        <span>1980 会员默认 1 个数字人、3 个音频；加额请联系管理员</span>
      </div>
    </header>

    <section class="toolbar-panel">
      <el-tabs v-model="activeScope" class="scope-tabs" @tab-change="handleScopeChange">
        <el-tab-pane label="官方素材" name="OFFICIAL" />
        <el-tab-pane label="我的素材" name="USER" />
      </el-tabs>
      <div class="filters">
        <el-segmented v-model="filters.type" :options="materialTypeOptions" @change="loadMaterials" />
        <el-select v-model="filters.category" clearable placeholder="分类" style="width: 180px" @change="loadMaterials">
          <el-option v-for="item in categories" :key="item" :label="item" :value="item" />
        </el-select>
        <template v-if="activeScope === 'USER'">
          <el-button type="primary" :loading="uploading" :disabled="avatarQuotaFull" @click="openVideoPicker">上传视频</el-button>
          <el-button :loading="uploading" :disabled="audioQuotaFull" @click="openAudioPicker">上传音频</el-button>
          <input ref="videoInputRef" type="file" accept="video/*" hidden @change="handleVideoChange" />
          <input ref="audioInputRef" type="file" accept="audio/*" hidden @change="handleAudioChange" />
        </template>
      </div>
    </section>

    <section v-loading="loading" class="asset-grid">
      <div v-if="materials.length === 0" class="empty-block">暂无素材</div>
      <article v-for="item in materials" :key="item.id" class="asset-card">
        <button type="button" class="asset-preview" @click="previewMaterial = item">
          <img v-if="item.thumbnailUrl" :src="item.thumbnailUrl" alt="" loading="lazy" />
          <video
            v-else-if="item.type === 'VIDEO' && item.url"
            :key="`${item.id}-${item.url}`"
            :src="posterVideoUrl(item)"
            muted
            playsinline
            preload="metadata"
            class="asset-video"
            @loadedmetadata="seekPreviewFrame"
          />
          <div v-else class="asset-cover">
            <span>{{ item.type === 'VIDEO' ? '视频模板' : '音频素材' }}</span>
            <strong>{{ item.displayName || `素材 #${item.id}` }}</strong>
          </div>
          <span class="play-mark">{{ item.type === 'VIDEO' ? '预览' : '试听' }}</span>
        </button>
        <div class="asset-body">
          <div class="asset-title-row">
            <strong>{{ item.displayName || `素材 #${item.id}` }}</strong>
            <el-tag size="small" :type="item.scope === 'OFFICIAL' ? 'success' : 'info'">
              {{ item.scope === 'OFFICIAL' ? '官方' : '我的' }}
            </el-tag>
          </div>
          <div class="asset-meta">
            <span>{{ item.category || '未分类' }}</span>
            <span>{{ item.durationSeconds || '-' }}s</span>
            <span>{{ formatSize(item.sizeBytes) }}</span>
          </div>
          <el-button
            v-if="item.scope === 'USER'"
            size="small"
            type="danger"
            plain
            @click="deleteMaterial(item)"
          >
            删除
          </el-button>
        </div>
      </article>
    </section>

    <el-dialog v-model="previewVisible" width="420px" :title="previewMaterial?.displayName || '素材预览'">
      <video
        v-if="previewMaterial?.type === 'VIDEO'"
        :key="`${previewMaterial.id}-${previewMaterial.url}`"
        :src="previewMaterial.url"
        controls
        autoplay
        playsinline
        preload="metadata"
        class="dialog-video"
        @error="handlePreviewError"
      />
      <audio v-else-if="previewMaterial" :src="previewMaterial.url" controls class="dialog-audio" />
    </el-dialog>
  </div>
</template>

<style scoped>
.material-center {
  padding: 32px 36px;
  max-width: 1320px;
}

.page-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 20px;
}

.page-title {
  margin: 0 0 6px;
  font-size: var(--font-size-xl);
  font-weight: 700;
}

.page-subtitle {
  margin: 0;
  color: var(--text-secondary);
}

.quota-strip {
  display: flex;
  gap: 10px;
  color: var(--text-secondary);
  font-size: 13px;
}

.quota-strip span,
.toolbar-panel {
  border: 1px solid var(--border-default);
  background: rgba(255, 255, 255, 0.03);
  border-radius: var(--radius-md);
}

.quota-strip span {
  padding: 8px 10px;
}

.toolbar-panel {
  padding: 14px;
  margin-bottom: 16px;
}

.filters {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.asset-grid {
  min-height: 260px;
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
  gap: 14px;
}

.asset-card {
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
  background: rgba(255, 255, 255, 0.035);
  overflow: hidden;
}

.asset-preview {
  position: relative;
  width: 100%;
  aspect-ratio: 9 / 14;
  padding: 0;
  border: 0;
  background: #090b10;
  cursor: pointer;
}

.asset-preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.asset-video {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  background:
    linear-gradient(180deg, rgba(24, 28, 38, 0.25), rgba(9, 11, 16, 0.9)),
    #121722;
}

.asset-cover {
  width: 100%;
  height: 100%;
  padding: 18px;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  align-items: flex-start;
  gap: 8px;
  text-align: left;
  color: var(--text-primary);
  background:
    linear-gradient(180deg, rgba(40, 46, 58, 0.18), rgba(18, 23, 34, 0.94)),
    linear-gradient(135deg, rgba(64, 158, 255, 0.14), rgba(103, 194, 58, 0.1)),
    #121722;
}

.asset-cover span {
  padding: 4px 8px;
  border: 1px solid rgba(64, 158, 255, 0.28);
  border-radius: var(--radius-sm);
  color: #8fc7ff;
  font-size: 12px;
}

.asset-cover strong {
  width: 100%;
  font-size: 16px;
  line-height: 1.35;
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.play-mark {
  position: absolute;
  right: 10px;
  bottom: 10px;
  padding: 4px 8px;
  border-radius: var(--radius-sm);
  background: rgba(0, 0, 0, 0.58);
  color: #fff;
  font-size: 12px;
}

.asset-body {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 12px;
}

.asset-title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.asset-title-row strong {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.asset-meta {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  color: var(--text-secondary);
  font-size: 12px;
}

.empty-block {
  grid-column: 1 / -1;
  padding: 52px 0;
  text-align: center;
  color: var(--text-muted);
  border: 1px dashed var(--border-default);
  border-radius: var(--radius-md);
}

.dialog-video {
  width: 100%;
  max-height: 70vh;
  background: #000;
}

.dialog-audio {
  width: 100%;
}

@media (max-width: 768px) {
  .material-center {
    padding: 18px;
  }

  .page-header {
    align-items: stretch;
    flex-direction: column;
  }
}
</style>
