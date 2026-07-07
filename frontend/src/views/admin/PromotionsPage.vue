<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { adminApi } from '@/api/admin'
import type { PromotionVO } from '@/types/api'
import { ElMessage } from 'element-plus'
import { asArray } from '@/utils/apiShape'

const promotions = ref<PromotionVO[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const submitting = ref(false)

const form = reactive({
  code: '',
  applicablePlanCode: '',
  giftMonths: 1,
  validFrom: '',
  validTo: '',
  maxUsesPerUser: 1,
})

onMounted(async () => {
  await fetchPromotions()
})

async function fetchPromotions() {
  loading.value = true
  try {
    const res = await adminApi.getPromotions()
    promotions.value = asArray<PromotionVO>(res.data.data)
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '加载失败'
    ElMessage.error(msg)
  } finally {
    loading.value = false
  }
}

async function handleCreate() {
  submitting.value = true
  try {
    await adminApi.createPromotion({
      code: form.code,
      applicablePlanCode: form.applicablePlanCode,
      giftMonths: form.giftMonths,
      validFrom: form.validFrom,
      validTo: form.validTo,
      maxUsesPerUser: form.maxUsesPerUser,
    })
    ElMessage.success('营销活动创建成功')
    dialogVisible.value = false
    clearForm()
    await fetchPromotions()
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '创建失败'
    ElMessage.error(msg)
  } finally {
    submitting.value = false
  }
}

async function handleDisable(code: string) {
  try {
    await adminApi.disablePromotion(code)
    ElMessage.success('已禁用')
    await fetchPromotions()
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '操作失败'
    ElMessage.error(msg)
  }
}

function clearForm() {
  form.code = ''
  form.applicablePlanCode = ''
  form.giftMonths = 1
  form.validFrom = ''
  form.validTo = ''
  form.maxUsesPerUser = 1
}
</script>

<template>
  <div class="admin-layout">
    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 24px">
      <h1>营销活动管理</h1>
      <el-button type="primary" @click="dialogVisible = true">创建活动</el-button>
    </div>

    <el-table v-loading="loading" :data="promotions" border stripe style="width: 100%">
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="code" label="活动编码" width="150" />
      <el-table-column prop="applicablePlanCode" label="适用套餐" width="120" />
      <el-table-column prop="giftMonths" label="赠送月数" width="100" />
      <el-table-column label="有效期" width="200">
        <template #default="{ row }">
          {{ new Date(row.validFrom).toLocaleDateString('zh-CN') }} ~ {{ new Date(row.validTo).toLocaleDateString('zh-CN') }}
        </template>
      </el-table-column>
      <el-table-column prop="maxUsesPerUser" label="每人限用" width="100" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.enabled ? 'success' : 'danger'" size="small">
            {{ row.enabled ? '启用' : '禁用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="100">
        <template #default="{ row }">
          <el-button
            v-if="row.enabled"
            size="small"
            type="danger"
            @click="handleDisable(row.code)"
          >
            禁用
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- Create promotion dialog -->
    <el-dialog v-model="dialogVisible" title="创建营销活动" width="500px">
      <el-form :model="form" label-width="120px">
        <el-form-item label="活动编码" required>
          <el-input v-model="form.code" placeholder="例如: BUY1GET1" />
        </el-form-item>
        <el-form-item label="适用套餐编码" required>
          <el-input v-model="form.applicablePlanCode" placeholder="例如: PRO_MONTHLY" />
        </el-form-item>
        <el-form-item label="赠送月数" required>
          <el-input-number v-model="form.giftMonths" :min="1" :max="120" />
        </el-form-item>
        <el-form-item label="开始时间" required>
          <el-date-picker
            v-model="form.validFrom"
            type="datetime"
            placeholder="选择开始时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="结束时间" required>
          <el-date-picker
            v-model="form.validTo"
            type="datetime"
            placeholder="选择结束时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="每人限用次数">
          <el-input-number v-model="form.maxUsesPerUser" :min="1" :max="100" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleCreate">确定创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>
