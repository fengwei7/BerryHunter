import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

declare module 'vue-router' {
  interface RouteMeta {
    title?: string
    /** 无需登录即可访问 */
    public?: boolean
    /** 访问所需权限编码 */
    permission?: string
  }
}

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/auth/LoginView.vue'),
      meta: { title: '登录', public: true },
    },
    {
      path: '/register',
      name: 'register',
      component: () => import('@/views/auth/RegisterView.vue'),
      meta: { title: '注册', public: true },
    },
    {
      path: '/',
      component: () => import('@/layouts/AdminLayout.vue'),
      redirect: '/profile',
      children: [
        {
          path: 'user',
          name: 'user',
          component: () => import('@/views/user/UserListView.vue'),
          meta: { title: '用户管理', permission: 'user:view' },
        },
        {
          path: 'role',
          name: 'role',
          component: () => import('@/views/role/RoleListView.vue'),
          meta: { title: '角色管理', permission: 'role:view' },
        },
        {
          path: 'permission',
          name: 'permission',
          component: () => import('@/views/permission/PermissionListView.vue'),
          meta: { title: '权限管理', permission: 'permission:view' },
        },
        {
          path: 'chat',
          name: 'chat',
          component: () => import('@/views/chat/ChatView.vue'),
          meta: { title: '聊天' },
        },
        {
          path: 'file',
          name: 'file',
          component: () => import('@/views/file/FileView.vue'),
          meta: { title: '文件上传' },
        },
        {
          path: 'profile',
          name: 'profile',
          component: () => import('@/views/profile/ProfileView.vue'),
          meta: { title: '个人中心' },
        },
        {
          path: '403',
          name: 'forbidden',
          component: () => import('@/views/error/ForbiddenView.vue'),
          meta: { title: '无权限' },
        },
      ],
    },
    {
      path: '/:pathMatch(.*)*',
      name: 'not-found',
      component: () => import('@/views/error/NotFoundView.vue'),
      meta: { title: '页面不存在', public: true },
    },
  ],
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  document.title = to.meta.title ? `${to.meta.title} - Fullstack Admin` : 'Fullstack Admin'

  if (to.meta.public) {
    // 已登录用户访问登录/注册页时回到首页
    if (auth.isLoggedIn && (to.name === 'login' || to.name === 'register')) {
      return { path: '/' }
    }
    return true
  }

  if (!auth.isLoggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }

  // 有 token 但尚未加载用户信息（刷新页面场景）
  if (!auth.user) {
    try {
      await auth.loadInfo()
    } catch {
      auth.clearSession()
      return { name: 'login', query: { redirect: to.fullPath } }
    }
  }

  if (to.meta.permission && !auth.hasPermission(to.meta.permission)) {
    return { name: 'forbidden' }
  }

  return true
})

export default router