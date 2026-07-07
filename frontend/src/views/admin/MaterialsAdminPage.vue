<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '@/api/admin'
import type { MaterialVO } from '@/types/api'
import { asArray } from '@/utils/apiShape'

const materials = ref<MaterialVO[]>([])
const selectedRows = ref<MaterialVO[]>([])
const loading = ref(false)
const uploading = ref(false)
const syncing = ref(false)
const replacing = ref(false)
const drawerVisible = ref(false)
const editing = ref<MaterialVO | null>(null)
const fileInputRef = ref<HTMLInputElement | null>(null)
const replaceInputRef = ref<HTMLInputElement | null>(null)

const filters = reactive({
  scope: '',
  type: '',
  category: '',
  ownerUserId: undefined as number | undefined,
  status: '',
})

const editForm = reactive({
  displayName: '',
  category: '',
  tags: '',
  status: 'ONLINE',
  sortOrder: 0,
  ownerUserId: undefined as number | undefined,
})

const syncForm = reactive({
  prefix: 'official/video/',
  category: '',
  tags: '',
})

async function loadMaterials() {
  loading.value = true
  try {
    const res = await adminApi.getMaterials(filters)
    materials.value = asArray<MaterialVO>(res.data.data)
    selectedRows.value = []
  } catch {
    ElMessage.error('素材加载失败')
  } finally {
    loading.value = false
  }
}

function openUpload() {
  fileInputRef.value?.click()
}

async function readVideoDuration(file: File): Promise<number> {
  const url = URL.createObjectURL(file)
  try {
    return await new Promise((resolve, reject) => {
      const video = document.createElement('video')
      video.preload = 'metadata'
      video.onloadedmetadata = () => resolve(Math.round(video.duration))
      video.onerror = () => reject(new Error('无法读取视频时长'))
      video.src = url
    })
  } finally {
    URL.revokeObjectURL(url)
  }
}

async function readMediaDuration(file: File, type?: string): Promise<number | undefined> {
  const url = URL.createObjectURL(file)
  try {
    return await new Promise((resolve, reject) => {
      const media = type === 'AUDIO' ? document.createElement('audio') : document.createElement('video')
      media.preload = 'metadata'
      media.onloadedmetadata = () => resolve(Math.round(media.duration))
      media.onerror = () => reject(new Error('无法读取素材时长'))
      media.src = url
    })
  } finally {
    URL.revokeObjectURL(url)
  }
}

async function handleUploadChange(event: Event) {
  const input = event.target as HTMLInputElement
  const files = Array.from(input.files || [])
  if (files.length === 0) return
  uploading.value = true
  try {
    for (const file of files) {
      const durationSeconds = await readVideoDuration(file)
      await adminApi.uploadOfficialMaterial({
        file,
        durationSeconds,
        category: filters.category || '未分类',
        displayName: file.name.replace(/\.[^.]+$/, ''),
      })
    }
    ElMessage.success('官方素材已上传')
    await loadMaterials()
  } catch (e: unknown) {
    ElMessage.error(e instanceof Error ? e.message : '上传失败')
  } finally {
    uploading.value = false
    input.value = ''
  }
}

async function syncOfficialFromR2() {
  syncing.value = true
  try {
    const res = await adminApi.syncOfficialMaterials({
      prefix: syncForm.prefix,
      category: syncForm.category || filters.category || '未分类',
      tags: syncForm.tags,
    })
    ElMessage.success(`已导入 ${asArray<MaterialVO>(res.data.data).length} 个草稿素材`)
    filters.scope = 'OFFICIAL'
    filters.status = 'DRAFT'
    await loadMaterials()
  } catch {
    ElMessage.error('同步 R2 素材失败')
  } finally {
    syncing.value = false
  }
}

function openEdit(row: MaterialVO) {
  editing.value = row
  editForm.displayName = row.displayName || ''
  editForm.category = row.category || ''
  editForm.tags = row.tags || ''
  editForm.status = row.status || 'ONLINE'
  editForm.sortOrder = row.sortOrder || 0
  editForm.ownerUserId = row.ownerUserId
  drawerVisible.value = true
}

async function saveEdit() {
  if (!editing.value) return
  try {
    await adminApi.updateMaterial(editing.value.id, { ...editForm })
    ElMessage.success('素材已更新')
    drawerVisible.value = false
    await loadMaterials()
  } catch {
    ElMessage.error('保存失败')
  }
}

async function batchDelete() {
  const ids = selectedRows.value.map((item) => item.id)
  if (ids.length === 0) return
  try {
    await ElMessageBox.confirm(`确定删除选中的 ${ids.length} 个素材吗？`, '批量删除', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning',
    })
    await adminApi.batchDeleteMaterials(ids)
    ElMessage.success('已删除')
    await loadMaterials()
  } catch (e: unknown) {
    if (e === 'cancel' || e === 'close') return
    ElMessage.error('删除失败')
  }
}

async function batchUpdateStatus(status: string) {
  const ids = selectedRows.value.map((item) => item.id)
  if (ids.length === 0) return
  try {
    await adminApi.batchUpdateMaterialStatus(ids, status)
    ElMessage.success('状态已更新')
    await loadMaterials()
  } catch {
    ElMessage.error('批量更新失败')
  }
}

function openReplaceFile() {
  replaceInputRef.value?.click()
}

async function handleReplaceChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!editing.value || !file) return
  replacing.value = true
  try {
    const durationSeconds = await readMediaDuration(file, editing.value.type)
    const res = await adminApi.replaceMaterialFile(editing.value.id, file, durationSeconds)
    editing.value = res.data.data
    ElMessage.success('文件已替换')
    await loadMaterials()
  } catch (e: unknown) {
    ElMessage.error(e instanceof Error ? e.message : '替换失败')
  } finally {
    replacing.value = false
    input.value = ''
  }
}

function formatSize(bytes?: number) {
  if (!bytes) return '-'
  return `${(bytes / 1024 / 1024).toFixed(1)}MB`
}

function previewLabel(row: MaterialVO) {
  return row.type === 'VIDEO' ? '视频' : '音频'
}

onMounted(loadMaterials)
</script>

<template>
  <div class="admin-layout materials-admin-page">
    <div class="page-header">
      <div>
        <h1>素材管理</h1>
        <p>维护官方素材和用户素材，支持批量上传、分类、上下架和归属筛选。</p>
      </div>
      <div class="header-actions">
        <el-button type="primary" :loading="uploading" @click="openUpload">批量上传官方视频</el-button>
        <input ref="fileInputRef" type="file" accept="video/*" multiple hidden @change="handleUploadChange" />
      </div>
    </div>

    <section class="toolbar-panel">
      <el-select v-model="filters.scope" clearable placeholder="来源" style="width: 140px">
        <el-option label="官方" value="OFFICIAL" />
        <el-option label="用户" value="USER" />
      </el-select>
      <el-select v-model="filters.type" clearable placeholder="类型" style="width: 120px">
        <el-option label="视频" value="VIDEO" />
        <el-option label="音频" value="AUDIO" />
      </el-select>
      <el-input v-model="filters.category" placeholder="分类" clearable style="width: 160px" />
      <el-input-number v-model="filters.ownerUserId" placeholder="归属用户ID" :min="0" controls-position="right" />
      <el-select v-model="filters.status" clearable placeholder="状态" style="width: 130px">
        <el-option label="草稿" value="DRAFT" />
        <el-option label="上线" value="ONLINE" />
        <el-option label="下线" value="OFFLINE" />
      </el-select>
      <el-button type="primary" @click="loadMaterials">筛选</el-button>
      <el-button plain :disabled="selectedRows.length === 0" @click="batchUpdateStatus('ONLINE')">批量上线</el-button>
      <el-button plain :disabled="selectedRows.length === 0" @click="batchUpdateStatus('OFFLINE')">批量下线</el-button>
      <el-button type="danger" plain :disabled="selectedRows.length === 0" @click="batchDelete">批量删除</el-button>
    </section>

    <section class="sync-panel">
      <div class="sync-copy">
        <strong>同步 R2 官方素材</strong>
        <span>扫描指定前缀，把数据库中未登记的 mp4 导入为草稿，方便后续分类、命名和上线。</span>
      </div>
      <el-input v-model="syncForm.prefix" placeholder="R2 前缀，例如 official/video/" clearable style="width: 260px" />
      <el-input v-model="syncForm.category" placeholder="默认分类" clearable style="width: 160px" />
      <el-input v-model="syncForm.tags" placeholder="默认标签" clearable style="width: 160px" />
      <el-button :loading="syncing" @click="syncOfficialFromR2">同步 R2</el-button>
    </section>

    <section class="table-panel">
      <el-table
        v-loading="loading"
        :data="materials"
        border
        stripe
        @selection-change="(rows: MaterialVO[]) => selectedRows = rows"
      >
        <el-table-column type="selection" width="44" />
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column label="预览" width="92">
          <template #default="{ row }">
            <div class="table-preview">
              <img v-if="row.thumbnailUrl" :src="row.thumbnailUrl" alt="" loading="lazy" />
              <span v-else>{{ previewLabel(row) }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="displayName" label="名称" min-width="150" />
        <el-table-column prop="scope" label="来源" width="90" />
        <el-table-column prop="ownerUserId" label="归属" width="90" />
        <el-table-column prop="type" label="类型" width="90" />
        <el-table-column prop="category" label="分类" width="130" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ONLINE' ? 'success' : row.status === 'DRAFT' ? 'warning' : 'info'" size="small">
              {{ row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="信息" min-width="140">
          <template #default="{ row }">
            {{ row.durationSeconds || '-' }}s / {{ formatSize(row.sizeBytes) }}
          </template>
        </el-table-column>
        <el-table-column prop="storageKey" label="R2 Key" min-width="220" show-overflow-tooltip />
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button size="small" @click="openEdit(row)">编辑</el-button>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <el-drawer v-model="drawerVisible" title="编辑素材" size="420px">
      <el-form label-position="top">
        <el-form-item label="名称">
          <el-input v-model="editForm.displayName" />
        </el-form-item>
        <el-form-item label="分类">
          <el-input v-model="editForm.category" />
        </el-form-item>
        <el-form-item label="标签">
          <el-input v-model="editForm.tags" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="editForm.status" style="width: 100%">
            <el-option label="草稿" value="DRAFT" />
            <el-option label="上线" value="ONLINE" />
            <el-option label="下线" value="OFFLINE" />
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="editForm.sortOrder" :min="0" />
        </el-form-item>
        <el-form-item label="归属用户ID">
          <el-input-number v-model="editForm.ownerUserId" :min="0" />
        </el-form-item>
        <el-form-item label="替换文件">
          <el-button :loading="replacing" @click="openReplaceFile">替换并保留素材 ID</el-button>
          <input
            ref="replaceInputRef"
            type="file"
            :accept="editing?.type === 'AUDIO' ? 'audio/*' : 'video/*'"
            hidden
            @change="handleReplaceChange"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="drawerVisible = false">取消</el-button>
        <el-button type="primary" @click="saveEdit">保存</el-button>
      </template>
    </el-drawer>
  </div>
</template>

<style scoped>
.materials-admin-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
}

.page-header h1 {
  margin: 0;
}

.page-header p {
  margin: 8px 0 0;
  color: var(--text-secondary);
}

.toolbar-panel,
.sync-panel,
.table-panel {
  background: var(--bg-secondary);
  border: 1px solid var(--border-default);
  border-radius: var(--radius-md);
}

.toolbar-panel {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  padding: 14px;
}

.sync-panel {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  padding: 14px;
}

.sync-copy {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 260px;
  flex: 1;
}

.sync-copy span {
  color: var(--text-secondary);
  font-size: 13px;
}

.table-panel {
  padding: 10px;
}

.table-preview {
  width: 52px;
  height: 78px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: var(--radius-sm);
  overflow: hidden;
  color: var(--text-secondary);
  font-size: 12px;
  background:
    linear-gradient(180deg, rgba(40, 46, 58, 0.18), rgba(18, 23, 34, 0.94)),
    #121722;
}

.table-preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
</style>
