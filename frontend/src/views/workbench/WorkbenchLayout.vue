<script setup lang="ts">
import { ref, nextTick, onMounted } from 'vue'
import ContentStep from './steps/ContentStep.vue'
import VoiceStep from './steps/VoiceStep.vue'
import AvatarStep from './steps/AvatarStep.vue'
import ComposeStep from './steps/ComposeStep.vue'
import PublishStep from './steps/PublishStep.vue'
import { gsap } from 'gsap'

const activeStep = ref(0)

const traceId = ref('')
const contentDraftId = ref<number>(0)
const voiceClipId = ref<number>(0)
const avatarClipId = ref<number>(0)
const composeWorkId = ref<number>(0)

const steps = [
  { label: '内容解析', desc: 'AI 文案生成', number: '01' },
  { label: '配音生成', desc: 'TTS 智能配音', number: '02' },
  { label: '数字人',   desc: '虚拟主播驱动', number: '03' },
  { label: '成片合成', desc: '视频剪辑合成', number: '04' },
  { label: '一键发布', desc: '多平台分发', number: '05' },
]

function animateStepChange(direction: 'next' | 'prev', callback: () => void) {
  const container = document.querySelector('.step-content-wrap')
  if (!container) { callback(); return }

  const outX = direction === 'next' ? -30 : 30
  const inX = direction === 'next' ? 30 : -30

  gsap.to(container, {
    opacity: 0,
    x: outX,
    duration: 0.2,
    ease: 'power1.in',
    onComplete: () => {
      callback()
      nextTick(() => {
        gsap.fromTo(
          '.step-content-wrap',
          { opacity: 0, x: inX },
          { opacity: 1, x: 0, duration: 0.4, ease: 'power2.out', clearProps: 'transform,opacity' },
        )
      })
    },
  })
}

function goNext() {
  if (activeStep.value < 4) {
    animateStepChange('next', () => { activeStep.value++ })
  }
}

function goPrev(idx: number) {
  if (idx < activeStep.value) {
    animateStepChange('prev', () => { activeStep.value = idx })
  }
}

function handleContentDone(params: { traceId: string; contentDraftId: number }) {
  traceId.value = params.traceId
  contentDraftId.value = params.contentDraftId
  goNext()
}

function handleVoiceDone(params: { voiceClipId: number }) {
  voiceClipId.value = params.voiceClipId
  goNext()
}

function handleAvatarDone(params: { avatarClipId: number }) {
  avatarClipId.value = params.avatarClipId
  goNext()
}

function handleComposeDone(params: { composeWorkId: number }) {
  composeWorkId.value = params.composeWorkId
  goNext()
}

onMounted(() => {
  // Steps stagger
  gsap.from('.pipeline-step', {
    y: -16,
    opacity: 0,
    duration: 0.45,
    stagger: 0.08,
    ease: 'power2.out',
    delay: 0.15,
    clearProps: 'transform,opacity',
  })
  // Card fade in
  gsap.from('.step-content-area', {
    y: 20,
    opacity: 0,
    duration: 0.5,
    ease: 'power2.out',
    delay: 0.35,
    clearProps: 'transform,opacity',
  })
})
</script>

<template>
  <div class="workbench-layout-wrap">
    <!-- Page header -->
    <div class="workbench-header">
      <h1 class="workbench-title">工作台</h1>
      <p class="workbench-subtitle">短视频创作流水线</p>
    </div>

    <!-- Custom horizontal step indicator -->
    <div class="pipeline-steps">
      <div
        v-for="(step, idx) in steps"
        :key="idx"
        class="pipeline-step"
        :class="{
          'is-active': idx === activeStep,
          'is-done': idx < activeStep,
          'is-clickable': idx < activeStep,
          'is-upcoming': idx > activeStep,
        }"
        @click="goPrev(idx)"
      >
        <div class="step-circle-wrap">
          <div class="step-circle">
            <span v-if="idx < activeStep" class="step-check">
              <svg width="14" height="14" viewBox="0 0 14 14" fill="none">
                <path d="M2 7L5.5 10.5L12 3" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
              </svg>
            </span>
            <span v-else class="step-number">{{ step.number }}</span>
          </div>
          <div v-if="idx < steps.length - 1" class="step-connector">
            <div class="connector-track" />
            <div class="connector-progress" :class="{ filled: idx < activeStep }" />
          </div>
        </div>
        <div class="step-text">
          <span class="step-label">{{ step.label }}</span>
          <span class="step-desc">{{ step.desc }}</span>
        </div>
      </div>
    </div>

    <!-- Step content -->
    <div class="step-content-area">
      <div class="step-container step-content-wrap">
        <ContentStep  v-if="activeStep === 0" @done="handleContentDone" />
        <VoiceStep    v-if="activeStep === 1" :content-draft-id="contentDraftId" :trace-id="traceId" @done="handleVoiceDone" />
        <AvatarStep   v-if="activeStep === 2" :voice-clip-id="voiceClipId" :trace-id="traceId" @done="handleAvatarDone" />
        <ComposeStep  v-if="activeStep === 3" :avatar-clip-id="avatarClipId" :trace-id="traceId" @done="handleComposeDone" />
        <PublishStep  v-if="activeStep === 4" :compose-work-id="composeWorkId" :trace-id="traceId" />
      </div>
    </div>
  </div>
</template>

<style lang="scss" scoped>
@use '@/styles/theme' as *;

.workbench-layout-wrap {
  padding: 32px 36px;
  min-height: 100%;
  background: var(--bg-primary);
  color: var(--text-primary);
  max-width: 1220px;
}

/* Header */
.workbench-header {
  margin-bottom: 32px;
}

.workbench-title {
  font-size: var(--font-size-xl);
  font-weight: 700;
  color: var(--text-primary);
  margin: 0 0 6px;
  letter-spacing: 0.5px;
}

.workbench-subtitle {
  font-size: var(--font-size-sm);
  color: var(--text-secondary);
  margin: 0;
}

/* ===== Pipeline step indicator ===== */
.pipeline-steps {
  display: flex;
  align-items: flex-start;
  gap: 0;
  margin-bottom: 28px;
  overflow-x: auto;
  padding-bottom: 8px;

  &::-webkit-scrollbar { height: 2px; }
  &::-webkit-scrollbar-track { background: transparent; }
  &::-webkit-scrollbar-thumb { background: var(--border-default); border-radius: 2px; }
}

.pipeline-step {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  flex: 1;
  min-width: 90px;
  cursor: default;
  transition: all var(--transition-base);

  &.is-clickable {
    cursor: pointer;

    &:hover .step-circle {
      border-color: rgba(0, 200, 150, 0.6);
      box-shadow: 0 0 10px rgba(0, 200, 150, 0.3);
    }
  }
}

.step-circle-wrap {
  display: flex;
  align-items: center;
  width: 100%;
  position: relative;
}

.step-circle {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  border: 2px solid var(--border-default);
  background: var(--bg-primary);
  color: var(--text-muted);
  transition: all var(--transition-base);
  position: relative;
  z-index: 2;
  margin: 0 auto;

  .is-done & {
    border-color: var(--success);
    background: rgba(0, 200, 150, 0.1);
    color: var(--success);
  }

  .is-active & {
    border-color: var(--accent);
    background: var(--accent-dim);
    color: var(--accent);
    box-shadow: 0 0 18px rgba(78, 110, 242, 0.45);
    animation: pulse-ring 2.5s ease-in-out infinite;
  }
}

.step-number {
  font-size: 13px;
  font-weight: 700;
  font-family: var(--font-mono);
  letter-spacing: 0;
}

.step-check {
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--success);
}

.step-connector {
  flex: 1;
  height: 2px;
  position: relative;
  margin: 0;
}

.connector-track {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 100%;
  background: var(--border-default);
  border-radius: 1px;
}

.connector-progress {
  position: absolute;
  top: 0;
  left: 0;
  height: 100%;
  background: var(--success);
  width: 100%;
  transform: scaleX(0);
  transform-origin: left;
  transition: transform 0.5s ease;
  border-radius: 1px;
  box-shadow: 0 0 6px rgba(0, 200, 150, 0.4);

  &.filled {
    transform: scaleX(1);
  }
}

.step-text {
  text-align: center;
}

.step-label {
  display: block;
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--text-muted);
  white-space: nowrap;
  transition: color var(--transition-fast);

  .is-active & {
    color: var(--text-primary);
  }

  .is-done & {
    color: var(--success);
  }
}

.step-desc {
  display: block;
  font-size: 11px;
  color: var(--text-muted);
  white-space: nowrap;
  opacity: 0.6;
  margin-top: 2px;
}

/* ===== Step content card ===== */
.step-content-area {
  display: flex;
  justify-content: center;
}

.step-container {
  width: 100%;
  background: linear-gradient(135deg, rgba(26, 29, 40, 0.95), rgba(20, 23, 32, 0.95));
  border: 1px solid var(--border-default);
  border-radius: var(--radius-lg);
  padding: 32px;
  backdrop-filter: blur(12px);
  box-shadow: var(--shadow-md);
  transition: border-color var(--transition-base), box-shadow var(--transition-base);

  &:hover {
    border-color: var(--border-hover);
    box-shadow: var(--shadow-lg);
  }

  // Step heading inside
  :deep(h2) {
    font-size: var(--font-size-lg);
    font-weight: 700;
    color: var(--text-primary);
    margin: 0 0 24px;
    padding-bottom: 16px;
    border-bottom: 1px solid var(--border-default);
  }

  :deep(h3) {
    font-size: var(--font-size-md);
    font-weight: 700;
    color: var(--text-primary);
    margin: 0 0 16px;
  }

  :deep(.el-button--primary) {
    background: var(--accent) !important;
    border-color: var(--accent) !important;
    border-radius: var(--radius-sm) !important;
  }

  :deep(.el-divider) {
    border-color: var(--border-default) !important;
  }
}

@media (max-width: 768px) {
  .workbench-layout-wrap {
    padding: 16px;
  }

  .pipeline-steps {
    margin-bottom: 20px;
  }

  .step-text {
    display: none;
  }

  .step-container {
    padding: 20px 16px;
  }
}
</style>
