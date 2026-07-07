<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { gsap } from 'gsap'
import { contentApi } from '@/api/content'
import { materialApi } from '@/api/material'
import { voiceApi } from '@/api/voice'
import type { ContentDraftVO, MaterialVO, VoiceClipVO, VoiceProfileVO } from '@/types/api'
import { asArray } from '@/utils/apiShape'

const props = defineProps<{
  contentDraftId: number
  traceId: string
}>()

const emit = defineEmits<{
  done: [params: { voiceClipId: number }]
}>()

const profiles = ref<VoiceProfileVO[]>([])
const selectedProfileId = ref<number | null>(null)
const selectedLanguage = ref('zh')
const detectedSourceLanguage = ref('zh')
const currentDraft = ref<ContentDraftVO | null>(null)
const generating = ref(false)
const clip = ref<VoiceClipVO | null>(null)
const loadingProfiles = ref(false)

const audioMaterials = ref<MaterialVO[]>([])
const loadingMaterials = ref(false)
const selectedAudioMaterialId = ref<number | null>(null)
const uploadingAudio = ref(false)
const cloning = ref(false)
const cloneName = ref('')
const cloneLanguages = ref('zh')
const materialDialogVisible = ref(false)
const audioInputRef = ref<HTMLInputElement | null>(null)

const POLL_INTERVAL_MS = 1500
const MAX_POLL_ATTEMPTS = 80

const baseLanguageOptions = [
  { label: '中文', value: 'zh' },
  { label: 'English', value: 'en' },
  { label: '日本語', value: 'ja' },
  { label: '한국어', value: 'ko' },
  { label: 'Español', value: 'es' },
  { label: 'Français', value: 'fr' },
]

const dynamicLanguageLabels: Record<string, string> = {
  de: 'Deutsch',
  pt: 'Português',
  it: 'Italiano',
  ru: 'Русский',
  ar: 'العربية',
  th: 'ไทย',
  vi: 'Tiếng Việt',
  id: 'Bahasa Indonesia',
  ms: 'Bahasa Melayu',
}

const languageOptions = computed(() => {
  const options = [...baseLanguageOptions]
  const codes = new Set(options.map((item) => item.value))
  ;[detectedSourceLanguage.value, selectedLanguage.value].forEach((code) => {
    const normalized = normalizeLanguage(code)
    if (!codes.has(normalized)) {
      options.push({
        label: dynamicLanguageLabels[normalized] || `识别语言(${normalized})`,
        value: normalized,
      })
      codes.add(normalized)
    }
  })
  return options
})

const selectedAudio = computed(() =>
  audioMaterials.value.find((item) => item.id === selectedAudioMaterialId.value) ?? null
)

const selectedProfile = computed(() =>
  profiles.value.find((item) => item.id === selectedProfileId.value) ?? null
)

const canGenerate = computed(() => Boolean(selectedProfileId.value) && !generating.value)

function normalizeLanguage(language?: string | null) {
  if (!language) return 'zh'
  return language.trim().toLowerCase().split('-')[0] || 'zh'
}

function detectScriptLanguage(text?: string | null, fallback = 'zh') {
  if (!text?.trim()) return normalizeLanguage(fallback)

  const source = text.toLowerCase()
  let cjk = 0
  let kana = 0
  let hangul = 0
  let cyrillic = 0
  let arabic = 0
  let thai = 0

  for (const char of text) {
    const code = char.codePointAt(0) ?? 0
    if ((code >= 0x3040 && code <= 0x30ff) || (code >= 0x31f0 && code <= 0x31ff)) kana += 1
    else if (code >= 0xac00 && code <= 0xd7af) hangul += 1
    else if (code >= 0x4e00 && code <= 0x9fff) cjk += 1
    else if (code >= 0x0400 && code <= 0x04ff) cyrillic += 1
    else if (code >= 0x0600 && code <= 0x06ff) arabic += 1
    else if (code >= 0x0e00 && code <= 0x0e7f) thai += 1
  }

  if (kana > 0) return 'ja'
  if (hangul > 0) return 'ko'
  if (cjk > 0) return 'zh'
  if (cyrillic > 0) return 'ru'
  if (arabic > 0) return 'ar'
  if (thai > 0) return 'th'
  if (/[¿¡ñ]/.test(source) || /\b(que|para|con|una|los|las)\b/.test(source)) return 'es'
  if (/[çœ]/.test(source) || /\b(avec|pour|une|les|des|est)\b/.test(source)) return 'fr'
  if (/[ãõ]/.test(source) || /\b(você|uma|dos|das)\b/.test(source)) return 'pt'
  if (/\b(und|der|die|das|nicht|ist)\b/.test(source)) return 'de'
  if (/\b(il|lo|la|che|per|una|non)\b/.test(source)) return 'it'
  if (/\b(và|của|là|không|một)\b/.test(source)) return 'vi'
  if (/\b(yang|untuk|dengan|tidak|saya)\b/.test(source)) return 'id'
  return 'en'
}

function scriptTextOf(draft: ContentDraftVO | null) {
  return draft?.rewrittenText || draft?.rawText || ''
}

async function loadDraftContext() {
  if (!props.traceId) return
  try {
    const res = await contentApi.getByTraceId(props.traceId)
    currentDraft.value = res.data.data
    const detected = detectScriptLanguage(scriptTextOf(currentDraft.value), currentDraft.value.language)
    detectedSourceLanguage.value = detected
    selectedLanguage.value = detected
  } catch {
    ElMessage.warning('加载文案语言失败，已使用默认语言')
  }
}

async function loadProfiles() {
  loadingProfiles.value = true
  try {
    const res = await voiceApi.getProfiles()
    profiles.value = asArray<VoiceProfileVO>(res.data.data)
    if (!selectedProfileId.value && profiles.value.length > 0) {
      selectedProfileId.value = profiles.value[0].id
    }
  } catch {
    ElMessage.warning('加载音色列表失败')
  } finally {
    loadingProfiles.value = false
  }
}

async function loadMaterials() {
  loadingMaterials.value = true
  try {
    const res = await materialApi.list('AUDIO')
    audioMaterials.value = asArray<MaterialVO>(res.data.data)
    if (!selectedAudioMaterialId.value && audioMaterials.value.length > 0) {
      selectedAudioMaterialId.value = audioMaterials.value[0].id
    }
  } catch {
    ElMessage.warning('加载音频素材失败')
  } finally {
    loadingMaterials.value = false
  }
}

function openMaterialDialog() {
  materialDialogVisible.value = true
}

function openAudioPicker() {
  audioInputRef.value?.click()
}

async function readAudioDuration(file: File): Promise<number> {
  const url = URL.createObjectURL(file)
  try {
    return await new Promise((resolve, reject) => {
      const audio = document.createElement('audio')
      audio.preload = 'metadata'
      audio.onloadedmetadata = () => resolve(Math.round(audio.duration))
      audio.onerror = () => reject(new Error('无法读取音频时长'))
      audio.src = url
    })
  } finally {
    URL.revokeObjectURL(url)
  }
}

async function handleAudioChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return

  uploadingAudio.value = true
  try {
    if (file.size > 15 * 1024 * 1024) {
      throw new Error('音频文件不能大于 15MB')
    }
    const durationSeconds = await readAudioDuration(file)
    if (durationSeconds < 10 || durationSeconds > 60) {
      throw new Error('音频时长需在 10 秒到 60 秒之间')
    }
    await materialApi.upload({ file, type: 'AUDIO', durationSeconds })
    ElMessage.success('音频素材已上传')
    await loadMaterials()
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '上传失败'
    ElMessage.error(msg)
  } finally {
    uploadingAudio.value = false
    input.value = ''
  }
}

async function handleCloneVoice() {
  if (!selectedAudioMaterialId.value) {
    ElMessage.warning('请先选择或上传音频素材')
    return
  }
  cloning.value = true
  try {
    const res = await voiceApi.cloneProfile({
      sourceMaterialId: selectedAudioMaterialId.value,
      name: cloneName.value.trim() || '音色档案',
      supportedLanguages: cloneLanguages.value.trim() || 'zh',
    })
    const profile = res.data.data
    await loadProfiles()
    selectedProfileId.value = profile.id
    materialDialogVisible.value = false
    ElMessage.success('音色已保存，可用于配音生成')
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '保存失败'
    ElMessage.error(msg)
  } finally {
    cloning.value = false
  }
}

async function handleGenerate() {
  if (!selectedProfileId.value) {
    ElMessage.warning('请先选择音色')
    return
  }
  generating.value = true
  try {
    const res = await voiceApi.generate(props.contentDraftId, {
      voiceProfileId: selectedProfileId.value,
      language: selectedLanguage.value,
    })
    clip.value = await waitForVoiceClip(res.data.data.id)
    if (clip.value.status === 'FAILED') {
      ElMessage.error('配音生成失败，请检查音频素材或 Dify 工作流配置')
      return
    }
    if (clip.value.audioUrl) {
      ElMessage.success('配音生成成功')
    } else {
      ElMessage.warning('配音任务已创建，请稍后刷新')
    }
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '生成失败'
    ElMessage.error(msg)
  } finally {
    generating.value = false
  }
}

function sleep(ms: number) {
  return new Promise((resolve) => window.setTimeout(resolve, ms))
}

async function waitForVoiceClip(clipId: number) {
  for (let i = 0; i < MAX_POLL_ATTEMPTS; i += 1) {
    const res = await voiceApi.getClipsByTraceId(props.traceId)
    const current = asArray<VoiceClipVO>(res.data.data).find((item) => item.id === clipId)
    if (current) {
      clip.value = current
      if (current.status === 'SUCCESS' || current.status === 'FAILED') {
        return current
      }
    }
    await sleep(POLL_INTERVAL_MS)
  }
  const latest = await voiceApi.getClipsByTraceId(props.traceId)
  return asArray<VoiceClipVO>(latest.data.data).find((item) => item.id === clipId) ?? clip.value!
}

function handleNext() {
  if (clip.value?.status !== 'SUCCESS') {
    ElMessage.warning('配音成功后才能进入下一步')
    return
  }
  emit('done', { voiceClipId: clip.value.id })
}

onMounted(async () => {
  await Promise.all([loadProfiles(), loadMaterials(), loadDraftContext()])
  gsap.from('.voice-step-inner .voice-panel', {
    y: 14,
    opacity: 0,
    duration: 0.4,
    stagger: 0.08,
    ease: 'power2.out',
    clearProps: 'transform,opacity',
  })
})
</script>

<template>
  <div class="voice-step-inner">
    <header class="voice-header">
      <div>
        <h2>第2步：音频与音色</h2>
        <p>选择已保存的音色，或者从音频素材中克隆一个新音色。</p>
      </div>
      <el-button type="primary" @click="openMaterialDialog">管理音频素材与音色</el-button>
    </header>

    <section class="voice-panel">
      <div class="panel-head">
        <div>
          <h3>配音生成</h3>
          <p>TTS 合成就是音色克隆调用，这里只保留当前模型支持的参数。</p>
        </div>
        <span class="profile-pill">
          {{ selectedProfile ? selectedProfile.name : '未选择音色' }}
        </span>
      </div>

      <el-form label-position="top" class="profile-form">
        <el-form-item label="选择音色">
          <el-select
            v-model="selectedProfileId"
            :teleported="false"
            placeholder="请选择音色"
            :loading="loadingProfiles"
            style="width: 100%"
          >
            <el-option
              v-for="p in profiles"
              :key="p.id"
              :label="`${p.name} (${p.supportedLanguages})`"
              :value="p.id"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="合成语言">
          <el-select v-model="selectedLanguage" :teleported="false" style="width: 100%">
            <el-option v-for="item in languageOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
      </el-form>

      <div v-if="generating" class="thinking-card">
        <div class="thinking-dot" />
        <div>
          <strong>Thinking...</strong>
          <p>正在调用音色克隆工作流生成配音。</p>
        </div>
      </div>

      <el-button type="primary" :loading="generating" :disabled="!canGenerate" @click="handleGenerate" class="block-btn">
        {{ generating ? '生成中...' : '生成配音' }}
      </el-button>

      <div v-if="clip" class="result-box">
        <el-descriptions :column="1" border>
          <el-descriptions-item label="状态">
            <el-tag :type="clip.status === 'SUCCESS' ? 'success' : clip.status === 'FAILED' ? 'danger' : 'warning'">
              {{ clip.status }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="语言">{{ clip.language || selectedLanguage }}</el-descriptions-item>
        </el-descriptions>

        <div class="audio-player">
          <audio v-if="clip.audioUrl" :src="clip.audioUrl" controls />
          <div v-else class="empty-block">
            {{ clip.status === 'FAILED' ? '生成失败，请检查后台日志或 Dify 工作流配置。' : '等待音频文件返回。' }}
          </div>
        </div>

        <el-button type="primary" :disabled="clip.status !== 'SUCCESS'" @click="handleNext">
          确认，进入下一步
        </el-button>
      </div>
    </section>

    <el-dialog
      v-model="materialDialogVisible"
      title="音频素材与音色克隆"
      width="min(860px, calc(100vw - 32px))"
      top="3vh"
      class="material-dialog"
      append-to-body
      destroy-on-close
    >
      <div class="dialog-grid">
        <section class="dialog-panel">
          <div class="panel-head compact">
            <div>
              <h3>音频素材</h3>
              <p>音频 10-60 秒，文件不超过 15MB。</p>
            </div>
            <el-button :loading="uploadingAudio" @click="openAudioPicker">上传音频</el-button>
            <input ref="audioInputRef" type="file" accept="audio/*" hidden @change="handleAudioChange" />
          </div>

          <div v-if="loadingMaterials" class="empty-block">加载中...</div>
          <div v-else-if="audioMaterials.length === 0" class="empty-block">暂无音频素材</div>
          <div v-else class="material-list">
            <button
              v-for="item in audioMaterials"
              :key="item.id"
              type="button"
              class="material-item"
              :class="{ active: item.id === selectedAudioMaterialId }"
              @click="selectedAudioMaterialId = item.id"
            >
              <audio :src="item.url" controls />
              <span>#{{ item.id }}</span>
              <strong>{{ item.durationSeconds || '-' }}s</strong>
            </button>
          </div>
        </section>

        <section class="dialog-panel">
          <div class="panel-head compact">
            <div>
              <h3>保存音色</h3>
              <p>选择一段音频样本后保存为可复用音色。</p>
            </div>
          </div>

          <el-form label-position="top">
            <el-form-item label="音色名称">
              <el-input v-model="cloneName" placeholder="例如：品牌主理人" />
            </el-form-item>
            <el-form-item label="支持语言">
              <el-input v-model="cloneLanguages" placeholder="zh,en" />
            </el-form-item>
          </el-form>

          <div class="selected-box">
            <span>已选音频</span>
            <strong>{{ selectedAudio ? `#${selectedAudio.id} · ${selectedAudio.durationSeconds || '-'}s` : '未选择' }}</strong>
          </div>

          <el-button type="primary" :loading="cloning" class="block-btn" @click="handleCloneVoice">
            保存音色
          </el-button>
        </section>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.voice-step-inner {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.voice-header,
.voice-panel,
.dialog-panel {
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
  background: rgba(26, 29, 40, 0.88);
}

.voice-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 18px;
}

.voice-header h2,
.panel-head h3 {
  margin: 0 0 4px;
}

.voice-header p,
.panel-head p {
  margin: 0;
  color: var(--text-secondary);
  font-size: 13px;
}

.voice-panel {
  padding: 18px;
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.panel-head.compact {
  align-items: flex-start;
}

.profile-pill {
  flex: 0 0 auto;
  max-width: 260px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  padding: 6px 10px;
  border: 1px solid rgba(78, 110, 242, 0.32);
  border-radius: var(--radius-sm);
  color: var(--accent-light);
  background: rgba(78, 110, 242, 0.12);
  font-size: 12px;
}

.profile-form {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 220px;
  gap: 14px;
  margin-bottom: 12px;
}

.block-btn {
  width: 100%;
}

.thinking-card,
.empty-block,
.selected-box,
.result-box {
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
  background: rgba(13, 15, 20, 0.48);
  padding: 12px;
}

.thinking-card {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.thinking-card strong {
  display: block;
  margin-bottom: 2px;
}

.thinking-card p {
  margin: 0;
  color: var(--text-secondary);
  font-size: 12px;
}

.thinking-dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: var(--accent);
  box-shadow: 0 0 0 8px rgba(78, 110, 242, 0.12);
  animation: pulse 1.2s ease-in-out infinite;
}

.result-box {
  margin-top: 12px;
}

.audio-player {
  margin: 14px 0;
}

.audio-player audio {
  width: 100%;
}

.empty-block {
  text-align: center;
  color: var(--text-muted);
}

.dialog-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(260px, 0.85fr);
  gap: 14px;
}

:global(.material-dialog .el-dialog__body) {
  max-height: calc(90vh - 128px);
  overflow: auto;
}

.dialog-panel {
  padding: 14px;
}

.material-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  max-height: 360px;
  overflow: auto;
  padding-right: 4px;
}

.material-item {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto auto;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 10px;
  border: 1px solid var(--border-default);
  border-radius: var(--radius-sm);
  background: rgba(255, 255, 255, 0.03);
  color: var(--text-primary);
  cursor: pointer;
}

.material-item.active {
  border-color: var(--accent);
  background: rgba(78, 110, 242, 0.14);
}

.material-item audio {
  width: 100%;
  min-width: 180px;
}

.material-item span {
  color: var(--text-secondary);
  font-size: 12px;
}

.selected-box {
  display: flex;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
}

.selected-box span {
  color: var(--text-secondary);
}

@keyframes pulse {
  0%,
  100% {
    opacity: 0.55;
    transform: scale(0.9);
  }
  50% {
    opacity: 1;
    transform: scale(1.1);
  }
}

@media (max-width: 1100px) {
  .voice-header,
  .panel-head,
  .profile-form,
  .dialog-grid {
    grid-template-columns: 1fr;
  }

  .voice-header,
  .panel-head {
    align-items: stretch;
    flex-direction: column;
  }
}
</style>
