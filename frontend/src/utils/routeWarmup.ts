import { materialApi } from '@/api/material'
import { membershipApi } from '@/api/membership'
import { adminApi } from '@/api/admin'
import type { ApiResult, MaterialVO, MembershipVO, PlanVO } from '@/types/api'
import { asArray } from '@/utils/apiShape'
import { cachedResource, runWhenIdle } from '@/utils/resourceCache'

const routeLoaders: Record<string, () => Promise<unknown>> = {
  '/workbench': () => import('@/views/workbench/WorkbenchLayout.vue'),
  '/my-materials': () => import('@/views/my-materials/MaterialsPage.vue'),
  '/task-center': () => import('@/views/task-center/TaskCenter.vue'),
  '/membership/plans': () => import('@/views/membership/PlansPage.vue'),
  '/admin/dashboard': () => import('@/views/admin/DashboardPage.vue'),
  '/admin/users': () => import('@/views/admin/UsersPage.vue'),
  '/admin/materials': () => import('@/views/admin/MaterialsAdminPage.vue'),
  '/admin/tasks': () => import('@/views/admin/TasksAdminPage.vue'),
  '/admin/orders': () => import('@/views/admin/OrdersPage.vue'),
  '/admin/promotions': () => import('@/views/admin/PromotionsPage.vue'),
}

export function officialVideoMaterials() {
  return cachedResource('material:list:OFFICIAL:VIDEO:', async () => {
    const res = await materialApi.list('VIDEO', 'OFFICIAL')
    return asArray<MaterialVO>(res.data.data)
  }, 2 * 60_000)
}

export function membershipPlans() {
  return cachedResource('membership:plans', async () => {
    const res = await membershipApi.getPlans()
    return asArray<PlanVO>(res.data.data)
  }, 5 * 60_000)
}

export function currentMembership() {
  return cachedResource('membership:me', async () => {
    const res = await membershipApi.getMyMembership() as { data: ApiResult<MembershipVO | null> }
    return res.data.data ?? null
  }, 45_000)
}

export function warmRoute(path: string, isAdmin = false) {
  const loader = routeLoaders[path]
  loader?.()

  if (!localStorage.getItem('token')) return
  if (path === '/my-materials') {
    void officialVideoMaterials()
  } else if (path === '/membership/plans') {
    void membershipPlans()
    void currentMembership()
  } else if (path === '/admin/dashboard' && isAdmin) {
    void cachedResource('admin:dashboard', async () => (await adminApi.getDashboard()).data.data, 30_000)
  }
}

export function warmLikelyRoutes(currentPath: string, isAdmin = false) {
  runWhenIdle(() => {
    const baseRoutes = ['/workbench', '/my-materials', '/membership/plans']
    for (const path of baseRoutes) {
      if (path !== currentPath) warmRoute(path, isAdmin)
    }
    if (isAdmin) {
      warmRoute('/admin/dashboard', true)
      warmRoute('/admin/materials', true)
      warmRoute('/admin/tasks', true)
    }
  })
}
