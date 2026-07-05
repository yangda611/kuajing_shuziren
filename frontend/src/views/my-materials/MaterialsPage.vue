<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { gsap } from 'gsap'
import { materialApi } from '@/api/material'
import type { MaterialVO } from '@/types/api'

const audioMaterials = ref<MaterialVO[]>([])
const imageMaterials = ref<MaterialVO[]>([])
const uploadingAudio = ref(false)
const uploadingImage = ref(false)
const audioInputRef = ref<HTMLInputElement | null>(null)
const imageInputRef = ref<HTMLInputElement | null>(null)

async function loadMaterials() {
  const [audioRes, imageRes] = await Promise.all([
    materialApi.list('AUDIO'),
    materialApi.list('IMAGE'),
  ])
  audioMaterials.value = audioRes.data.data
  imageMaterials.value = imageRes.data.data
}

function openAudioPicker() {
  audioInputRef.value?.click()
}

function openImagePicker() {
  imageInputRef.value?.click()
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

async function uploadMaterial(file: File, type: 'AUDIO' | 'IMAGE') {
  if (type === 'AUDIO') {
    uploadingAudio.value = true
  } else {
    uploadingImage.value = true
  }
  try {
    const durationSeconds = type === 'AUDIO' ? await readAudioDuration(file) : undefined
    if (type === 'AUDIO' && file.size > 15 * 1024 * 1024) {
      throw new Error('音频文件不能大于15MB')
    }
    if (type === 'AUDIO' && (!durationSeconds || durationSeconds < 10 || durationSeconds > 60)) {
      throw new Error('音频时长需在10秒到60秒之间')
    }
    await materialApi.upload({ file, type, durationSeconds })
    ElMessage.success('素材已上传')
    await loadMaterials()
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '上传失败'
    ElMessage.error(msg)
  } finally {
    uploadingAudio.value = false
    uploadingImage.value = false
  }
}

async function handleAudioChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  await uploadMaterial(file, 'AUDIO')
  input.value = ''
}

async function handleImageChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  await uploadMaterial(file, 'IMAGE')
  input.value = ''
}

onMounted(async () => {
  await loadMaterials()
  gsap.from('.materials-page .module-card', {
    y: 18,
    opacity: 0,
    duration: 0.45,
    stagger: 0.08,
    ease: 'power2.out',
    clearProps: 'transform,opacity',
  })
})
</script>

<template>
  <div class="page-container materials-page">
    <div class="page-header">
      <h1 class="page-title">我的素材</h1>
      <p class="page-subtitle">图片、音频统一管理，后续可直接在工作流里调用。</p>
    </div>

    <div class="module-grid">
      <section class="module-card">
        <div class="module-head">
          <div>
            <h2>音频素材</h2>
            <p>{{ audioMaterials.length }} 个</p>
          </div>
          <el-button type="primary" plain :loading="uploadingAudio" @click="openAudioPicker">上传音频</el-button>
          <input ref="audioInputRef" type="file" accept="audio/*" hidden @change="handleAudioChange" />
        </div>

        <div v-if="audioMaterials.length === 0" class="empty-block">暂无音频</div>
        <div v-else class="material-grid">
          <div v-for="item in audioMaterials" :key="item.id" class="material-item">
            <audio :src="item.url" controls />
            <div class="material-meta">
              <span>#{{ item.id }}</span>
              <span>{{ item.durationSeconds || '-' }}s</span>
            </div>
          </div>
        </div>
      </section>

      <section class="module-card">
        <div class="module-head">
          <div>
            <h2>图片素材</h2>
            <p>{{ imageMaterials.length }} 个</p>
          </div>
          <el-button type="primary" plain :loading="uploadingImage" @click="openImagePicker">上传图片</el-button>
          <input ref="imageInputRef" type="file" accept="image/*" hidden @change="handleImageChange" />
        </div>

        <div v-if="imageMaterials.length === 0" class="empty-block">暂无图片</div>
        <div v-else class="material-grid material-grid-image">
          <div v-for="item in imageMaterials" :key="item.id" class="material-item">
            <img :src="item.url" alt="material" />
            <div class="material-meta">
              <span>#{{ item.id }}</span>
              <span>{{ item.createTime }}</span>
            </div>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.materials-page {
  padding: 32px 36px;
  max-width: 1280px;
}

.page-header {
  margin-bottom: 24px;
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

.module-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.module-card {
  padding: 18px;
  border: 1px solid var(--border-default);
  border-radius: var(--radius-lg);
  background: linear-gradient(180deg, rgba(26, 29, 40, 0.96), rgba(20, 23, 32, 0.98));
}

.module-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
}

.module-head h2 {
  margin: 0 0 4px;
  font-size: var(--font-size-md);
}

.module-head p {
  margin: 0;
  color: var(--text-secondary);
  font-size: 12px;
}

.material-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
  gap: 12px;
}

.material-item {
  padding: 12px;
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
  background: rgba(255, 255, 255, 0.03);
}

.material-item audio,
.material-item img {
  width: 100%;
  display: block;
  border-radius: var(--radius-sm);
}

.material-item img {
  aspect-ratio: 4 / 3;
  object-fit: cover;
}

.material-meta {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  margin-top: 8px;
  color: var(--text-secondary);
  font-size: 12px;
}

.empty-block {
  padding: 32px 0;
  text-align: center;
  color: var(--text-muted);
  border: 1px dashed var(--border-default);
  border-radius: var(--radius-md);
}

@media (max-width: 1100px) {
  .module-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 768px) {
  .materials-page {
    padding: 18px;
  }
}
</style>
