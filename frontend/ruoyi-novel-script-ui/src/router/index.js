import { createRouter, createWebHashHistory } from 'vue-router'

const routes = [
  {
    path: '/',
    redirect: '/projects'
  },
  {
    path: '/projects',
    name: 'Projects',
    component: () => import('@/views/ProjectsView.vue'),
    meta: { title: '项目列表' }
  },
  {
    path: '/project/:id',
    redirect: to => ({ name: 'Dashboard', params: { id: to.params.id } })
  },
  {
    path: '/project/:id/dashboard',
    name: 'Dashboard',
    component: () => import('@/views/DashboardView.vue'),
    meta: { title: '项目概览' }
  },
  {
    path: '/project/:id/chapters',
    name: 'Chapters',
    component: () => import('@/views/ChaptersView.vue'),
    meta: { title: '章节管理' }
  },
  {
    path: '/project/:id/events',
    name: 'Events',
    component: () => import('@/views/EventsView.vue'),
    meta: { title: '事件图谱' }
  },
  {
    path: '/project/:id/characters',
    name: 'Characters',
    component: () => import('@/views/CharactersView.vue'),
    meta: { title: '角色卡片' }
  },
  {
    path: '/project/:id/script',
    name: 'Script',
    component: () => import('@/views/ScriptView.vue'),
    meta: { title: '剧本编辑' }
  },
  {
    path: '/project/:id/export',
    name: 'Export',
    component: () => import('@/views/ExportView.vue'),
    meta: { title: '导出' }
  },
  {
    path: '/project/:id/print',
    name: 'Print',
    component: () => import('@/views/PrintView.vue'),
    meta: { title: '打印' }
  },
  {
    path: '/project/:id/compare',
    name: 'Compare',
    component: () => import('@/views/CompareView.vue'),
    meta: { title: '对比' }
  },
  {
    path: '/project/:id/stats',
    name: 'Stats',
    component: () => import('@/views/StatsView.vue'),
    meta: { title: '统计' }
  }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes
})

export default router
