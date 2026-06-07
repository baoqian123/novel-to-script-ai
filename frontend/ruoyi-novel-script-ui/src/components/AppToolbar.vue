<template>
  <header class="toolbar">
    <div class="toolbar-left">
      <span class="breadcrumb">
        <router-link to="/projects">工作台</router-link>
        <template v-if="project">
          <span class="sep">/</span>
          <span class="project-name">{{ project.name }}</span>
          <span class="meta">· {{ project.novelType }} · {{ project.artStyle }}</span>
        </template>
      </span>
    </div>
    <div class="toolbar-center">
      <span v-if="project && shortcutHint" class="shortcut-hint">{{ shortcutHint }}</span>
    </div>
    <div class="toolbar-right">
      <!-- 暗色模式切换 -->
      <el-button size="small" circle @click="toggleDark" :title="isDark ? '切换亮色模式' : '切换暗色模式'">
        {{ isDark ? '☀️' : '🌙' }}
      </el-button>
      <el-tag v-if="project" size="small" :type="statusType">{{ statusText }}</el-tag>
      <el-select
        v-model="selectedId"
        placeholder="切换项目"
        size="small"
        style="width:220px;margin-left:12px"
        @change="switchProject"
        clearable
      >
        <el-option v-for="p in store.projects" :key="p.id" :label="p.name" :value="p.id" />
      </el-select>
    </div>
  </header>
</template>

<script setup>
import { computed, ref, watch, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useProjectStore } from '@/stores/project'

const route = useRoute()
const router = useRouter()
const store = useProjectStore()

const selectedId = ref(null)
const isDark = ref(false)

// 初始化暗色模式
onMounted(() => {
  const saved = localStorage.getItem('ruoyi-dark-mode')
  if (saved === 'true' || (saved === null && window.matchMedia('(prefers-color-scheme: dark)').matches)) {
    isDark.value = true
    document.body.classList.add('dark')
  }
})

function toggleDark() {
  isDark.value = !isDark.value
  document.body.classList.toggle('dark', isDark.value)
  localStorage.setItem('ruoyi-dark-mode', isDark.value ? 'true' : 'false')
}

// 快捷键提示（根据当前路由显示）
const shortcutHint = ref('')
function updateHint() {
  const path = route.path
  if (path.includes('/script')) shortcutHint.value = 'Ctrl+S 保存 | Ctrl+G 生成 | Ctrl+1/2/3 切换视图'
  else if (path.includes('/chapters')) shortcutHint.value = 'Ctrl+N 添加章节'
  else shortcutHint.value = ''
}
watch(() => route.path, updateHint, { immediate: true })

const project = computed(() => store.currentProject)
const statusText = computed(() => {
  const s = project.value?.status
  return s === 'script_generated' ? '剧本已生成' : s === 'event_extracted' ? '事件已提取' : '草稿'
})
const statusType = computed(() => {
  const s = project.value?.status
  return s === 'script_generated' ? 'success' : s === 'event_extracted' ? 'warning' : 'info'
})

watch(() => route.params.id, async (id) => {
  if (id) {
    selectedId.value = Number(id)
    await store.fetchProject(id)
    await Promise.all([store.fetchChapters(id), store.fetchScripts(id)])
  } else {
    store.currentProject = null
    store.chapters = []
    store.scripts = []
    selectedId.value = null
  }
}, { immediate: true })

function switchProject(id) {
  if (id) {
    router.push(`/project/${id}/dashboard`)
  } else {
    router.push('/projects')
  }
}
</script>

<style lang="scss" scoped>
.toolbar {
  height: 52px; background: #fff; display: flex; align-items: center;
  padding: 0 24px; border-bottom: 1px solid #e4e7ed; flex-shrink: 0;
}
.toolbar-left { display: flex; align-items: center; }
.breadcrumb {
  font-size: 13px; color: #909399;
  a { color: #909399; text-decoration: none; &:hover { color: #667eea; } }
  .sep { margin: 0 8px; color: #c0c4cc; }
  .project-name { color: #303133; font-weight: 600; font-size: 15px; }
  .meta { font-size: 12px; color: #909399; margin-left: 6px; }
}
.toolbar-center { flex: 1; text-align: center; }
.shortcut-hint {
  font-size: 11px; color: #c0c4cc; background: #f5f7fa;
  padding: 3px 12px; border-radius: 10px;
}
.toolbar-right { display: flex; align-items: center; gap: 8px; }
</style>
