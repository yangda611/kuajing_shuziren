<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { gsap } from 'gsap'
import { materialApi } from '@/api/material'
import { avatarApi } from '@/api/avatar'
import type { AvatarClipVO, AvatarProfileVO, MaterialVO } from '@/types/api'

const props = defineProps<{
  voiceClipId: number
  traceId: string
}>()

const emit = defineEmits<{
  done: [params: { avatarClipId: number }]
}>()

const profiles = ref<AvatarProfileVO[]>([])
const selectedProfileId = ref<number | null>(null)
const generating = ref(false)
const clip = ref<AvatarClipVO | null>(null)
const loadingProfiles = ref(false)

const imageMaterials = ref<MaterialVO[]>([])
const loadingMaterials = ref(false)
const selectedImageMaterialId = ref<number | null>(null)
const uploadingImage = ref(false)
const creating = ref(false)
const createName = ref('')
const imageInputRef = ref<HTMLInputElement | null>(null)

const selectedImage = computed(() =>
  imageMaterials.value.find((item) => item.id === selectedImageMaterialId.value) ?? null
)

async function loadProfiles() {
  loadingProfiles.value = true
  try {
    const res = await avatarApi.getProfiles()
    profiles.value = res.data.data
    if (!selectedProfileId.value && profiles.value.length > 0) {
      selectedProfileId.value = profiles.value[0].id
    }
  } catch {
    ElMessage.warning('加载数字人列表失败')
  } finally {
    loadingProfiles.value = false
  }
}

async function loadMaterials() {
  loadingMaterials.value = true
  try {
    const res = await materialApi.list('IMAGE')
    imageMaterials.value = res.data.data
    if (!selectedImageMaterialId.value && imageMaterials.value.length > 0) {
      selectedImageMaterialId.value = imageMaterials.value[0].id
    }
  } catch {
    ElMessage.warning('加载图片素材失败')
  } finally {
    loadingMaterials.value = false
  }
}

function openImagePicker() {
  imageInputRef.value?.click()
}

async function handleImageChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return

  uploadingImage.value = true
  try {
    await materialApi.upload({ file, type: 'IMAGE' })
    ElMessage.success('图片素材已上传')
    await loadMaterials()
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '上传失败'
    ElMessage.error(msg)
  } finally {
    uploadingImage.value = false
    input.value = ''
  }
}

async function handleCreateProfile() {
  if (!selectedImageMaterialId.value) {
    ElMessage.warning('请先选择或上传图片素材')
    return
  }
  creating.value = true
  try {
    const res = await avatarApi.createProfile({
      sourceMaterialId: selectedImageMaterialId.value,
      name: createName.value.trim() || '数字人形象',
    })
    const profile = res.data.data
    await loadProfiles()
    selectedProfileId.value = profile.id
    ElMessage.success('数字人形象已创建')
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '创建失败'
    ElMessage.error(msg)
  } finally {
    creating.value = false
  }
}

async function handleGenerate() {
  if (!selectedProfileId.value) {
    ElMessage.warning('请选择数字人形象')
    return
  }
  generating.value = true
  try {
    const res = await avatarApi.generate(props.voiceClipId, selectedProfileId.value)
    clip.value = res.data.data
    ElMessage.success('数字人视频生成成功')
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '生成失败'
    ElMessage.error(msg)
  } finally {
    generating.value = false
  }
}

function handleNext() {
  if (clip.value) {
    emit('done', { avatarClipId: clip.value.id })
  }
}

onMounted(async () => {
  await Promise.all([loadProfiles(), loadMaterials()])
  gsap.from('.avatar-step-inner .module-card', {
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
  <div class="avatar-step-inner">
    <h2>第3步：图片与数字人</h2>

    <div class="module-grid">
      <section class="module-card">
        <div class="module-head">
          <div>
            <h3>图片素材</h3>
            <p>可直接上传或从已有素材中选择</p>
          </div>
          <el-button :loading="uploadingImage" plain @click="openImagePicker">上传图片</el-button>
          <input ref="imageInputRef" type="file" accept="image/*" hidden @change="handleImageChange" />
        </div>

        <div v-if="loadingMaterials" class="empty-block">加载中...</div>
        <div v-else-if="imageMaterials.length === 0" class="empty-block">暂无图片素材</div>
        <div v-else class="material-grid">
          <div
            v-for="item in imageMaterials"
            :key="item.id"
            class="material-item"
            :class="{ active: item.id === selectedImageMaterialId }"
            @click="selectedImageMaterialId = item.id"
          >
            <img :src="item.url" alt="material" />
            <div class="material-meta">
              <span>#{{ item.id }}</span>
              <span>{{ item.createTime }}</span>
            </div>
          </div>
        </div>
      </section>

      <section class="module-card">
        <div class="module-head">
          <div>
            <h3>创建数字人</h3>
            <p>基于选中的图片创建形象档案</p>
          </div>
        </div>

        <el-form label-position="top">
          <el-form-item label="形象名称">
            <el-input v-model="createName" placeholder="例如：品牌主理人" />
          </el-form-item>
        </el-form>

        <div class="selected-box">
          <span class="selected-label">已选图片</span>
          <strong>{{ selectedImage ? `#${selectedImage.id}` : '未选择' }}</strong>
        </div>

        <el-button type="primary" :loading="creating" @click="handleCreateProfile" class="block-btn">
          创建数字人
        </el-button>
      </section>
    </div>

    <section class="module-card">
      <div class="module-head">
        <div>
          <h3>数字人档案</h3>
          <p>创建完成后可用于后续视频生成</p>
        </div>
      </div>

      <el-form label-position="top" class="profile-form">
        <el-form-item label="选择数字人">
          <el-select v-model="selectedProfileId" placeholder="请选择数字人" :loading="loadingProfiles" style="width: 100%">
            <el-option
              v-for="p in profiles"
              :key="p.id"
              :label="p.name"
              :value="p.id"
            />
          </el-select>
        </el-form-item>
      </el-form>

      <el-button type="primary" :loading="generating" @click="handleGenerate" class="block-btn">
        生成数字人视频
      </el-button>

      <div v-if="clip" class="result-box">
        <el-descriptions :column="1" border>
          <el-descriptions-item label="状态">
            <el-tag :type="clip.status === 'SUCCESS' ? 'success' : 'warning'">{{ clip.status }}</el-tag>
          </el-descriptions-item>
        </el-descriptions>
        <div class="video-player">
          <video v-if="clip.videoUrl" :src="clip.videoUrl" controls />
        </div>
        <el-button type="primary" @click="handleNext">确认，进入下一步</el-button>
      </div>
    </section>
  </div>
</template>

<style scoped>
.avatar-step-inner {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.module-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.module-card {
  padding: 16px;
  border: 1px solid var(--border-default);
  border-radius: var(--radius-lg);
  background: rgba(255, 255, 255, 0.03);
}

.module-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.module-head h3 {
  margin: 0 0 4px;
}

.module-head p {
  margin: 0;
  color: var(--text-secondary);
  font-size: 12px;
}

.material-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(180px, 1fr));
  gap: 10px;
}

.material-item {
  padding: 10px;
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
  background: rgba(255, 255, 255, 0.03);
  text-align: left;
  color: inherit;
}

.material-item.active {
  border-color: var(--accent);
  background: rgba(78, 110, 242, 0.12);
}

.material-item img {
  width: 100%;
  aspect-ratio: 4 / 3;
  object-fit: cover;
  display: block;
  border-radius: var(--radius-sm);
}

.material-meta {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  margin-top: 8px;
  color: var(--text-secondary);
  font-size: 12px;
}

.empty-block,
.selected-box,
.result-box {
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
  background: rgba(255, 255, 255, 0.03);
  padding: 12px;
}

.empty-block {
  text-align: center;
  color: var(--text-muted);
}

.selected-box {
  display: flex;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
}

.selected-label {
  color: var(--text-secondary);
}

.block-btn {
  width: 100%;
}

.profile-form {
  margin-bottom: 12px;
}

.result-box {
  margin-top: 12px;
}

.video-player {
  margin: 14px 0;
}

.video-player video {
  width: 100%;
  max-height: 420px;
  background: #000;
}

@media (max-width: 1100px) {
  .module-grid {
    grid-template-columns: 1fr;
  }
}
</style>
