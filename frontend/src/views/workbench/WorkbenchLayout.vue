<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { gsap } from 'gsap'
import ContentStep from './steps/ContentStep.vue'
import VoiceStep from './steps/VoiceStep.vue'
import AvatarStep from './steps/AvatarStep.vue'

const activeStep = ref(0)
const traceId = ref('')
const contentDraftId = ref<number>(0)
const voiceClipId = ref<number>(0)

const steps = [
  { label: '内容解析', desc: 'AI 文案生成', number: '01' },
  { label: '配音生成', desc: 'TTS 智能配音', number: '02' },
  { label: '数字人合成', desc: '模板视频驱动', number: '03' },
]

const pipelineProgress = computed(() => {
  if (steps.length <= 1) return '0'
  return String(activeStep.value / (steps.length - 1))
})

function animateStepChange(direction: 'next' | 'prev', callback: () => void) {
  const container = document.querySelector<HTMLElement>('.step-content-wrap')
  if (!container) {
    callback()
    return
  }

  const outX = direction === 'next' ? -30 : 30
  const inX = direction === 'next' ? 30 : -30

  gsap.to(container, {
    opacity: 0,
    x: outX,
    duration: 0.18,
    ease: 'power1.in',
    onComplete: () => {
      callback()
      nextTick(() => {
        const nextContainer = document.querySelector<HTMLElement>('.step-content-wrap')
        if (!nextContainer) return
        gsap.fromTo(
          nextContainer,
          { opacity: 0, x: inX },
          { opacity: 1, x: 0, duration: 0.34, ease: 'power2.out', clearProps: 'transform,opacity' },
        )
      })
    },
  })
}

function goNext() {
  if (activeStep.value < steps.length - 1) {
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

function handleAvatarDone(_params: { avatarClipId: number }) {
  // 数字人合成是后台长任务，结果统一沉淀到任务中心。
}

onMounted(() => {
  gsap.from('.pipeline-step', {
    y: -12,
    opacity: 0,
    duration: 0.42,
    stagger: 0.08,
    ease: 'power2.out',
    delay: 0.12,
    clearProps: 'transform,opacity',
  })
  gsap.from('.step-content-area', {
    y: 20,
    opacity: 0,
    duration: 0.5,
    ease: 'power2.out',
    delay: 0.28,
    clearProps: 'transform,opacity',
  })
})
</script>

<template>
  <div class="workbench-layout-wrap">
    <div class="workbench-header">
      <h1 class="workbench-title">工作台</h1>
      <p class="workbench-subtitle">从文案到配音，再到数字人视频生成</p>
    </div>

    <div class="pipeline-steps" :style="{ '--pipeline-progress': pipelineProgress }">
      <button
        v-for="(step, idx) in steps"
        :key="step.number"
        type="button"
        class="pipeline-step"
        :class="{
          'is-active': idx === activeStep,
          'is-done': idx < activeStep,
          'is-clickable': idx < activeStep,
          'is-upcoming': idx > activeStep,
        }"
        @click="goPrev(idx)"
      >
        <span class="step-circle">
          <span v-if="idx < activeStep" class="step-check">
            <svg width="14" height="14" viewBox="0 0 14 14" fill="none">
              <path d="M2 7L5.5 10.5L12 3" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
            </svg>
          </span>
          <span v-else class="step-number">{{ step.number }}</span>
        </span>
        <span class="step-text">
          <span class="step-label">{{ step.label }}</span>
          <span class="step-desc">{{ step.desc }}</span>
        </span>
      </button>
    </div>

    <div class="step-content-area">
      <div class="step-container step-content-wrap">
        <ContentStep v-if="activeStep === 0" @done="handleContentDone" />
        <VoiceStep v-if="activeStep === 1" :content-draft-id="contentDraftId" :trace-id="traceId" @done="handleVoiceDone" />
        <AvatarStep v-if="activeStep === 2" :voice-clip-id="voiceClipId" :trace-id="traceId" @done="handleAvatarDone" />
      </div>
    </div>
  </div>
</template>

<style lang="scss" scoped>
@use '@/styles/theme' as *;

.workbench-layout-wrap {
  width: min(100%, 1220px);
  padding: 32px 36px;
  min-height: 100%;
  background: var(--bg-primary);
  color: var(--text-primary);
}

.workbench-header {
  margin-bottom: 30px;
}

.workbench-title {
  font-size: var(--font-size-xl);
  font-weight: 700;
  color: var(--text-primary);
  margin: 0 0 6px;
}

.workbench-subtitle {
  font-size: var(--font-size-sm);
  color: var(--text-secondary);
  margin: 0;
}

.pipeline-steps {
  --node-size: 40px;
  --edge-offset: calc(100% / 6);
  position: relative;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  align-items: start;
  gap: 0;
  margin-bottom: 30px;
  padding: 0 0 8px;
  isolation: isolate;

  &::before,
  &::after {
    content: '';
    position: absolute;
    top: calc(var(--node-size) / 2);
    left: var(--edge-offset);
    height: 2px;
    border-radius: 999px;
    transform: translateY(-50%);
    pointer-events: none;
  }

  &::before {
    right: var(--edge-offset);
    background: var(--border-default);
    z-index: 0;
  }

  &::after {
    right: var(--edge-offset);
    background: var(--success);
    box-shadow: 0 0 8px rgba(0, 200, 150, 0.36);
    z-index: 1;
    transform: translateY(-50%) scaleX(var(--pipeline-progress, 0));
    transform-origin: left center;
    transition: transform 0.36s ease;
  }
}

.pipeline-step {
  position: relative;
  z-index: 2;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  min-width: 0;
  padding: 0 10px;
  color: var(--text-muted);
  background: transparent;
  border: 0;
  cursor: default;
  appearance: none;
  transition: color var(--transition-base), transform var(--transition-base);

  &.is-clickable {
    cursor: pointer;

    &:hover {
      transform: translateY(-1px);
    }

    &:hover .step-circle {
      border-color: rgba(0, 200, 150, 0.6);
      box-shadow: 0 0 10px rgba(0, 200, 150, 0.3);
    }
  }
}

.step-circle {
  width: var(--node-size);
  height: var(--node-size);
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 2px solid var(--border-default);
  background: var(--bg-primary);
  color: var(--text-muted);
  transition: all var(--transition-base);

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
}

.step-check {
  display: flex;
  align-items: center;
  justify-content: center;
}

.step-text {
  display: block;
  width: 100%;
  text-align: center;
}

.step-label {
  display: block;
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--text-muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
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
  overflow: hidden;
  text-overflow: ellipsis;
  opacity: 0.65;
  margin-top: 2px;
}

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
    --node-size: 36px;
  }

  .step-desc {
    display: none;
  }

  .step-container {
    padding: 20px 16px;
  }
}
</style>
