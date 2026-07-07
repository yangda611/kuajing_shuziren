<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { adminApi } from '@/api/admin'
import type { AdminOrderVO } from '@/types/api'
import { ElMessage } from 'element-plus'
import { asArray, asNumber } from '@/utils/apiShape'

const orders = ref<AdminOrderVO[]>([])
const total = ref(0)
const loading = ref(false)

const form = reactive({
  page: 1,
  size: 20,
  status: '',
})

const statusOptions = [
  { value: '', label: '全部' },
  { value: 'PENDING', label: '待支付' },
  { value: 'PAID', label: '已支付' },
  { value: 'CANCELLED', label: '已取消' },
  { value: 'EXPIRED', label: '已过期' },
]

onMounted(async () => {
  await fetchOrders()
})

async function fetchOrders() {
  loading.value = true
  try {
    const res = await adminApi.getOrders(form.page, form.size, form.status || undefined)
    const page = res.data
    orders.value = asArray<AdminOrderVO>(page.data)
    total.value = asNumber(page.total)
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '加载失败'
    ElMessage.error(msg)
  } finally {
    loading.value = false
  }
}

function handleFilter() {
  form.page = 1
  fetchOrders()
}

function handlePageChange(page: number) {
  form.page = page
  fetchOrders()
}

function getStatusTag(status: string): 'info' | 'success' | 'danger' | 'warning' {
  switch (status) {
    case 'PAID': return 'success'
    case 'CANCELLED': return 'danger'
    case 'EXPIRED': return 'warning'
    default: return 'info'
  }
}

function getStatusText(status: string): string {
  switch (status) {
    case 'PENDING': return '待支付'
    case 'PAID': return '已支付'
    case 'CANCELLED': return '已取消'
    case 'EXPIRED': return '已过期'
    default: return status
  }
}
</script>

<template>
  <div class="admin-layout">
    <h1 style="margin-bottom: 24px">订单管理</h1>

    <div style="margin-bottom: 16px; display: flex; gap: 12px; align-items: center">
      <span>状态筛选：</span>
      <el-select v-model="form.status" style="width: 140px" @change="handleFilter">
        <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
      </el-select>
    </div>

    <el-table v-loading="loading" :data="orders" border stripe style="width: 100%">
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="orderNo" label="订单号" width="200" />
      <el-table-column prop="userId" label="用户ID" width="80" />
      <el-table-column prop="planCode" label="套餐" width="100" />
      <el-table-column prop="amount" label="金额" width="100" />
      <el-table-column label="时长" width="120">
        <template #default="{ row }">
          {{ row.paidMonths }}月 + 赠送{{ row.giftMonths }}月
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="getStatusTag(row.status)" size="small">{{ getStatusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="payChannel" label="支付方式" width="100" />
      <el-table-column prop="payTradeNo" label="交易号" width="200" />
      <el-table-column label="支付时间" width="160">
        <template #default="{ row }">{{ row.payTime || '-' }}</template>
      </el-table-column>
    </el-table>

    <div style="margin-top: 16px; text-align: right">
      <el-pagination
        v-model:current-page="form.page"
        :page-size="form.size"
        :total="total"
        layout="total, prev, pager, next"
        @current-change="handlePageChange"
      />
    </div>
  </div>
</template>
