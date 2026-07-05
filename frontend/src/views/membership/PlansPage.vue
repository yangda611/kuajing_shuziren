<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useMembershipStore } from '@/store/membership'
import { ElMessage } from 'element-plus'
import { gsap } from 'gsap'

const membershipStore = useMembershipStore()
const loading = ref(false)
const buying = ref('')

onMounted(async () => {
  loading.value = true
  try {
    await Promise.all([
      membershipStore.fetchPlans(),
      membershipStore.fetchMyMembership(),
    ])
  } catch {
    ElMessage.warning('加载套餐失败')
  } finally {
    loading.value = false
  }
  gsap.from('.page-enter', {
    y: 24,
    opacity: 0,
    duration: 0.5,
    stagger: 0.1,
    ease: 'power2.out',
    clearProps: 'transform,opacity',
  })
  gsap.from('.plan-card', {
    y: 30,
    opacity: 0,
    duration: 0.5,
    stagger: 0.1,
    ease: 'power2.out',
    delay: 0.3,
    clearProps: 'transform,opacity',
  })
})

async function handleBuy(planCode: string) {
  buying.value = planCode
  try {
    const order = await membershipStore.createOrder(planCode)
    ElMessage.success(`订单已创建: ${order.orderNo}`)
    await membershipStore.fetchMyMembership()
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '创建订单失败'
    ElMessage.error(msg)
  } finally {
    buying.value = ''
  }
}

const membership = membershipStore.currentMembership
</script>

<template>
  <div class="page-container plans-page">
    <!-- Header -->
    <div class="page-enter">
      <h1 class="page-title">会员中心</h1>
      <p class="page-subtitle">选择适合您的会员套餐</p>
    </div>

    <!-- Current membership banner -->
    <div v-if="membership?.active" class="membership-banner page-enter">
      <div class="banner-content">
        <div class="banner-icon">
          <el-icon size="20"><StarFilled /></el-icon>
        </div>
        <div class="banner-text">
          <span class="banner-title">您已是会员</span>
          <span class="banner-detail">到期时间: {{ new Date(membership.expireTime).toLocaleDateString('zh-CN') }}</span>
        </div>
      </div>
    </div>

    <!-- Promotion banner -->
    <div v-if="!membership?.active" class="promo-banner page-enter">
      <div class="promo-content">
        <span class="promo-badge">限时</span>
        <span>买一年送一年，新用户专享优惠</span>
      </div>
    </div>

    <!-- Plans grid -->
    <div v-loading="loading" class="plans-grid">
      <div
        v-for="plan in membershipStore.plans"
        :key="plan.code"
        class="plan-card"
      >
        <div class="plan-card-header">
          <h2 class="plan-name">{{ plan.name }}</h2>
          <p class="plan-duration">{{ plan.durationMonths }} 个月</p>
        </div>

        <div class="plan-card-body">
          <div class="plan-price-wrap">
            <span class="plan-currency">¥</span>
            <span class="plan-price">{{ plan.price }}</span>
          </div>

          <ul class="plan-features">
            <li class="plan-feature">
              <el-icon class="feature-check"><Check /></el-icon>
              全流程 AI 文案生成
            </li>
            <li class="plan-feature">
              <el-icon class="feature-check"><Check /></el-icon>
              多音色 TTS 配音
            </li>
            <li class="plan-feature">
              <el-icon class="feature-check"><Check /></el-icon>
              数字人视频驱动
            </li>
            <li class="plan-feature">
              <el-icon class="feature-check"><Check /></el-icon>
              多平台一键发布
            </li>
          </ul>
        </div>

        <div class="plan-card-footer">
          <el-button
            type="primary"
            size="large"
            class="buy-btn"
            :loading="buying === plan.code"
            :disabled="membership?.active"
            @click="handleBuy(plan.code)"
          >
            {{ membership?.active ? '已开通' : '立即购买' }}
          </el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<style lang="scss" scoped>
@use '@/styles/theme' as *;

.plans-page {
  padding: var(--spacing-xl) var(--spacing-2xl);
  max-width: 1200px;
}

.page-title {
  font-size: var(--font-size-xl);
  font-weight: 700;
  color: var(--text-primary);
  margin: 0 0 4px;
}

.page-subtitle {
  color: var(--text-secondary);
  font-size: var(--font-size-sm);
  margin: 0 0 var(--spacing-xl);
}

/* Membership banner */
.membership-banner {
  margin-bottom: var(--spacing-xl);
  padding: 16px 20px;
  background: rgba(0, 200, 150, 0.08);
  border: 1px solid rgba(0, 200, 150, 0.2);
  border-radius: var(--radius-md);
}

.banner-content {
  display: flex;
  align-items: center;
  gap: 12px;
}

.banner-icon {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background: rgba(0, 200, 150, 0.12);
  border: 1px solid rgba(0, 200, 150, 0.2);
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--success);
}

.banner-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.banner-title {
  font-size: var(--font-size-base);
  font-weight: 600;
  color: var(--success);
}

.banner-detail {
  font-size: var(--font-size-sm);
  color: var(--text-secondary);
}

/* Promo banner */
.promo-banner {
  margin-bottom: var(--spacing-xl);
  padding: 14px 20px;
  background: rgba(78, 110, 242, 0.06);
  border: 1px solid rgba(78, 110, 242, 0.15);
  border-radius: var(--radius-md);
}

.promo-content {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: var(--font-size-sm);
  color: var(--text-secondary);
}

.promo-badge {
  font-size: 11px;
  font-weight: 700;
  color: var(--accent);
  background: var(--accent-dim);
  border: 1px solid rgba(78, 110, 242, 0.25);
  padding: 2px 8px;
  border-radius: var(--radius-sm);
  letter-spacing: 0.5px;
}

/* Plans grid */
.plans-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: var(--spacing-xl);
}

.plan-card {
  background: var(--bg-surface);
  border: 1px solid var(--border-default);
  border-radius: var(--radius-lg);
  overflow: hidden;
  transition: border-color var(--transition-base), box-shadow var(--transition-base), transform var(--transition-base);
  display: flex;
  flex-direction: column;

  &:hover {
    border-color: var(--border-hover);
    box-shadow: var(--shadow-lg);
    transform: translateY(-3px);
  }
}

.plan-card-header {
  padding: 24px 24px 0;
  text-align: center;
}

.plan-name {
  font-size: var(--font-size-lg);
  font-weight: 700;
  color: var(--text-primary);
  margin: 0 0 4px;
}

.plan-duration {
  font-size: var(--font-size-sm);
  color: var(--text-muted);
  margin: 0;
}

.plan-card-body {
  padding: 24px;
  flex: 1;
}

.plan-price-wrap {
  text-align: center;
  margin-bottom: 24px;
}

.plan-currency {
  font-size: var(--font-size-lg);
  font-weight: 600;
  color: var(--accent);
  vertical-align: top;
  margin-right: 2px;
}

.plan-price {
  font-size: 42px;
  font-weight: 700;
  color: var(--accent);
  line-height: 1;
  font-family: var(--font-mono);
}

.plan-features {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.plan-feature {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: var(--font-size-sm);
  color: var(--text-secondary);
}

.feature-check {
  color: var(--success);
  flex-shrink: 0;
}

.plan-card-footer {
  padding: 16px 24px 24px;
  border-top: 1px solid var(--border-default);
}

.buy-btn {
  width: 100% !important;
  height: 44px !important;
  font-size: var(--font-size-base) !important;
  font-weight: 600 !important;
  border-radius: var(--radius-sm) !important;
}
</style>
