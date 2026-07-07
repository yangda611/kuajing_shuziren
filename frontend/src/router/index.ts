import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'
import { useAuthStore } from '@/store/auth'

const routes: RouteRecordRaw[] = [
  {
    path: '/',
    redirect: () => {
      const token = localStorage.getItem('token')
      return token ? '/workbench' : '/login'
    },
  },
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/Login.vue'),
    meta: { public: true },
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('@/views/Register.vue'),
    meta: { public: true },
  },
  {
    path: '/',
    component: () => import('@/views/MainLayout.vue'),
    children: [
      {
        path: 'workbench',
        name: 'Workbench',
        component: () => import('@/views/workbench/WorkbenchLayout.vue'),
      },
      {
        path: 'my-materials',
        name: 'MyMaterials',
        component: () => import('@/views/my-materials/MaterialsPage.vue'),
      },
      {
        path: 'my-works',
        redirect: '/my-materials',
      },
      {
        path: 'task-center',
        name: 'TaskCenter',
        component: () => import('@/views/task-center/TaskCenter.vue'),
      },
      {
        path: 'membership/plans',
        name: 'MembershipPlans',
        component: () => import('@/views/membership/PlansPage.vue'),
      },
      {
        path: 'admin/dashboard',
        name: 'AdminDashboard',
        component: () => import('@/views/admin/DashboardPage.vue'),
        meta: { requiresAdmin: true },
      },
      {
        path: 'admin/users',
        name: 'AdminUsers',
        component: () => import('@/views/admin/UsersPage.vue'),
        meta: { requiresAdmin: true },
      },
      {
        path: 'admin/materials',
        name: 'AdminMaterials',
        component: () => import('@/views/admin/MaterialsAdminPage.vue'),
        meta: { requiresAdmin: true },
      },
      {
        path: 'admin/tasks',
        name: 'AdminTasks',
        component: () => import('@/views/admin/TasksAdminPage.vue'),
        meta: { requiresAdmin: true },
      },
      {
        path: 'admin/orders',
        name: 'AdminOrders',
        component: () => import('@/views/admin/OrdersPage.vue'),
        meta: { requiresAdmin: true },
      },
      {
        path: 'admin/promotions',
        name: 'AdminPromotions',
        component: () => import('@/views/admin/PromotionsPage.vue'),
        meta: { requiresAdmin: true },
      },
    ],
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach(async (to, _from, next) => {
  const token = localStorage.getItem('token')
  // Public routes always accessible
  if (to.meta.public) {
    next()
    return
  }
  // Protected routes require token
  if (!token) {
    next('/login')
    return
  }
  if (to.meta.requiresAdmin) {
    const authStore = useAuthStore()
    if (!authStore.user) {
      await authStore.fetchMe()
    }
    if (!authStore.isAdmin) {
      next('/workbench')
      return
    }
  }
  next()
})

export default router
