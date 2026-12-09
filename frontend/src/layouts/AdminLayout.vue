<script setup lang="ts">
import { computed, h } from 'vue'
import type { Component } from 'vue'
import { RouterView, useRoute, useRouter } from 'vue-router'
import {
  NAvatar,
  NButton,
  NDropdown,
  NIcon,
  NLayout,
  NLayoutContent,
  NLayoutHeader,
  NLayoutSider,
  NMenu,
  NTag,
  useDialog,
  useMessage,
} from 'naive-ui'
import type { MenuOption } from 'naive-ui'
import {
  ChatbubbleOutline,
  CloudUploadOutline,
  KeyOutline,
  LogOutOutline,
  MenuOutline,
  MoonOutline,
  PeopleOutline,
  PersonCircleOutline,
  ShieldCheckmarkOutline,
  SunnyOutline,
} from '@vicons/ionicons5'
import { useAuthStore } from '@/stores/auth'
import { useUiStore } from '@/stores/ui'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const ui = useUiStore()
const dialog = useDialog()
const message = useMessage()

function renderIcon(icon: Component) {
  return () => h(NIcon, null, { default: () => h(icon) })
}

const menuOptions = computed<MenuOption[]>(() => {
  const options: MenuOption[] = []
  if (auth.hasPermission('user:view')) {
    options.push({ label: '用户管理', key: '/user', icon: renderIcon(PeopleOutline) })
  }
  if (auth.hasPermission('role:view')) {
    options.push({ label: '角色管理', key: '/role', icon: renderIcon(ShieldCheckmarkOutline) })
  }
  if (auth.hasPermission('permission:view')) {
    options.push({ label: '权限管理', key: '/permission', icon: renderIcon(KeyOutline) })
  }
  options.push({ label: '聊天', key: '/chat', icon: renderIcon(ChatbubbleOutline) })
  options.push({ label: '文件上传', key: '/file', icon: renderIcon(CloudUploadOutline) })
  options.push({ label: '个人中心', key: '/profile', icon: renderIcon(PersonCircleOutline) })
  return options
})

const activeKey = computed(() => route.path)

function handleMenuSelect(key: string) {
  router.push(key)
}

const userOptions = [
  { label: '个人中心', key: 'profile', icon: renderIcon(PersonCircleOutline) },
  { label: '退出登录', key: 'logout', icon: renderIcon(LogOutOutline) },
]

function handleUserAction(key: string) {
  if (key === 'profile') {
    router.push('/profile')
  } else if (key === 'logout') {
    dialog.warning({
      title: '退出登录',
      content: '确定要退出当前账号吗？',
      positiveText: '退出',
      negativeText: '取消',
      onPositiveClick: async () => {
        await auth.logout()
        message.success('已退出登录')
        router.push('/login')
      },
    })
  }
}

const displayName = computed(() => auth.user?.nickname || auth.user?.username || '未知用户')
</script>

<template>
  <n-layout has-sider style="height: 100vh">
    <n-layout-sider
      bordered
      collapse-mode="width"
      :collapsed-width="64"
      :width="220"
      :collapsed="ui.siderCollapsed"
      show-trigger="bar"
      @collapse="ui.siderCollapsed = true"
      @expand="ui.siderCollapsed = false"
    >
      <div class="logo">
        <n-icon size="26" color="#18a058"><ShieldCheckmarkOutline /></n-icon>
        <span v-if="!ui.siderCollapsed" class="logo-text">Fullstack Admin</span>
      </div>
      <n-menu
        :value="activeKey"
        :options="menuOptions"
        :collapsed="ui.siderCollapsed"
        :collapsed-width="64"
        :collapsed-icon-size="22"
        @update:value="handleMenuSelect"
      />
    </n-layout-sider>

    <n-layout>
      <n-layout-header bordered class="header">
        <div class="header-left">
          <n-button quaternary circle @click="ui.toggleSider()">
            <template #icon>
              <n-icon><MenuOutline /></n-icon>
            </template>
          </n-button>
          <span class="page-title">{{ route.meta.title }}</span>
        </div>
        <div class="header-right">
          <n-button quaternary circle @click="ui.toggleTheme()">
            <template #icon>
              <n-icon><MoonOutline v-if="!ui.dark" /><SunnyOutline v-else /></n-icon>
            </template>
          </n-button>
          <n-dropdown trigger="hover" :options="userOptions" @select="handleUserAction">
            <div class="user-chip">
              <n-avatar round size="small" :src="auth.user?.avatar || undefined">
                {{ displayName.slice(0, 1) }}
              </n-avatar>
              <span class="user-name">{{ displayName }}</span>
              <n-tag v-if="auth.isAdmin" size="small" type="success" :bordered="false">管理员</n-tag>
            </div>
          </n-dropdown>
        </div>
      </n-layout-header>
      <n-layout-content class="content" :native-scrollbar="false">
        <RouterView />
      </n-layout-content>
    </n-layout>
  </n-layout>
</template>

<style scoped>
.logo {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 56px;
  padding: 0 20px;
  overflow: hidden;
  white-space: nowrap;
}

.logo-text {
  font-size: 16px;
  font-weight: 600;
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 56px;
  padding: 0 16px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 8px;
}

.page-title {
  font-size: 15px;
  font-weight: 500;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 8px;
}

.user-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 10px;
  border-radius: 6px;
  cursor: pointer;
  transition: background-color 0.2s;
}

.user-chip:hover {
  background-color: rgba(128, 128, 128, 0.12);
}

.user-name {
  font-size: 14px;
}

.content {
  padding: 16px;
}
</style>