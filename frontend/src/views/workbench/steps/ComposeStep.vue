<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { composeApi } from '@/api/compose'
import type { GenerateComposeParams } from '@/api/compose'
import type { ComposeWorkVO } from '@/types/api'
import { ElMessage } from 'element-plus'
import { gsap } from 'gsap'

const props = defineProps<{
  avatarClipId: number
  traceId: string
}>()

const emit = defineEmits<{
  done: [params: { composeWorkId: number }]
}>()

const generating = ref(false)
const work = ref<ComposeWorkVO | null>(null)

const form = reactive<GenerateComposeParams>({
  coverTitle: '',
  coverSubtitle: '',
  subtitleText: '',
  subtitleLanguage: 'zh',
  bgmMaterialId: 0,
  templateCode: 'default',
  smartClipEnabled: false,
})

const templates = [
  { value: 'default', label: '默认模板' },
  { value: 'tech', label: '科技感' },
  { value: 'warm', label: '温馨' },
  { value: 'fast', label: '快节奏' },
]

const bgmOptions = [
  { value: 0, label: '无BGM' },
  { value: 1, label: '轻快电子' },
  { value: 2, label: '大气磅礴' },
  { value: 3, label: '温馨治愈' },
]

async function handleGenerate() {
  generating.value = true
  try {
    const res = await composeApi.generate(props.avatarClipId, form)
    work.value = res.data.data
    ElMessage.success('成片合成成功')
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '合成失败'
    ElMessage.error(msg)
  } finally {
    generating.value = false
  }
}

function handleNext() {
  if (work.value) {
    emit('done', { composeWorkId: work.value.id })
  }
}

onMounted(() => {
  gsap.from('.compose-step-inner', {
    y: 16,
    opacity: 0,
    duration: 0.4,
    ease: 'power2.out',
    clearProps: 'transform,opacity',
  })
})
</script>

<template>
  <div class="compose-step-inner">
    <h2>第4步：成片合成</h2>

    <el-row :gutter="24">
      <el-col :span="12">
        <el-form-item label="封面标题">
          <el-input v-model="form.coverTitle" placeholder="视频标题" />
        </el-form-item>
      </el-col>
      <el-col :span="12">
        <el-form-item label="副标题">
          <el-input v-model="form.coverSubtitle" placeholder="副标题（可选）" />
        </el-form-item>
      </el-col>
    </el-row>

    <el-form-item label="字幕文本">
      <el-input
        v-model="form.subtitleText"
        type="textarea"
        :rows="4"
        placeholder="字幕内容（将覆盖在视频上）"
      />
    </el-form-item>

    <el-row :gutter="24">
      <el-col :span="12">
        <el-form-item label="字幕语言">
          <el-select v-model="form.subtitleLanguage" style="width: 100%">
            <el-option label="中文" value="zh" />
            <el-option label="English" value="en" />
            <el-option label="日本語" value="ja" />
            <el-option label="한국어" value="ko" />
          </el-select>
        </el-form-item>
      </el-col>
      <el-col :span="12">
        <el-form-item label="BGM">
          <el-select v-model="form.bgmMaterialId" style="width: 100%">
            <el-option
              v-for="bgm in bgmOptions"
              :key="bgm.value"
              :label="bgm.label"
              :value="bgm.value"
            />
          </el-select>
        </el-form-item>
      </el-col>
    </el-row>

    <el-row :gutter="24">
      <el-col :span="12">
        <el-form-item label="模板">
          <el-select v-model="form.templateCode" style="width: 100%">
            <el-option
              v-for="t in templates"
              :key="t.value"
              :label="t.label"
              :value="t.value"
            />
          </el-select>
        </el-form-item>
      </el-col>
      <el-col :span="12">
        <el-form-item label="智能剪辑">
          <el-switch v-model="form.smartClipEnabled" />
        </el-form-item>
      </el-col>
    </el-row>

    <el-button type="primary" :loading="generating" @click="handleGenerate" style="width: 100%">
      生成成片
    </el-button>

    <div v-if="work" style="margin-top: 24px">
      <el-divider />
      <h3>合成结果</h3>
      <el-descriptions :column="1" border style="margin-bottom: 16px">
        <el-descriptions-item label="状态">
          <el-tag :type="work.status === 'SUCCESS' ? 'success' : 'warning'">
            {{ work.status }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="封面标题">{{ work.coverTitle }}</el-descriptions-item>
        <el-descriptions-item label="模板">{{ work.templateCode }}</el-descriptions-item>
      </el-descriptions>
      <div style="margin-bottom: 16px">
        <video
          v-if="work.finalVideoUrl"
          :src="work.finalVideoUrl"
          controls
          style="width: 100%; max-height: 500px; background: #000"
        />
      </div>
      <el-space>
        <el-button type="primary" @click="handleNext">确认，进入发布</el-button>
        <el-button v-if="work.finalVideoUrl" type="success">
          <a :href="work.finalVideoUrl" download style="color: inherit; text-decoration: none">下载视频</a>
        </el-button>
      </el-space>
    </div>
  </div>
</template>
