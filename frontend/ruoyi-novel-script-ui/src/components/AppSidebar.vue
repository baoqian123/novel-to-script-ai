<template>
  <aside class="sidebar">
    <div class="side-logo" @click="$router.push('/projects')">
      <div class="logo-icon">🎬</div>
      <div>
        <div class="logo-title">AI小说转剧本</div>
        <div class="logo-sub">仿 Toonflow 工作台</div>
      </div>
    </div>

    <nav class="side-nav">
      <router-link to="/projects" class="nav-item" active-class="active">
        <el-icon><Folder /></el-icon>
        <span>项目列表</span>
      </router-link>

      <template v-if="projectId">
        <div class="nav-divider"></div>

        <router-link :to="`/project/${projectId}/dashboard`" class="nav-item" active-class="active">
          <el-icon><DataAnalysis /></el-icon>
          <span>项目概览</span>
          <span class="dot" :class="stepClass"></span>
        </router-link>

        <router-link :to="`/project/${projectId}/chapters`" class="nav-item" active-class="active">
          <el-icon><Document /></el-icon>
          <span>章节管理</span>
          <span class="dot" :class="chaptersOk ? 'ok' : ''"></span>
        </router-link>

        <router-link :to="`/project/${projectId}/events`" class="nav-item" active-class="active">
          <el-icon><Connection /></el-icon>
          <span>事件图谱</span>
        </router-link>

        <router-link :to="`/project/${projectId}/characters`" class="nav-item" active-class="active">
          <el-icon><User /></el-icon>
          <span>角色卡片</span>
        </router-link>

        <router-link :to="`/project/${projectId}/script`" class="nav-item" active-class="active">
          <el-icon><Edit /></el-icon>
          <span>剧本编辑</span>
          <span class="dot" :class="scriptsOk ? 'ok' : ''"></span>
        </router-link>

        <router-link :to="`/project/${projectId}/stats`" class="nav-item" active-class="active">
          <el-icon><DataAnalysis /></el-icon>
          <span>统计看板</span>
        </router-link>

        <router-link :to="`/project/${projectId}/compare`" class="nav-item" active-class="active">
          <el-icon><View /></el-icon>
          <span>原文对比</span>
        </router-link>

        <router-link :to="`/project/${projectId}/export`" class="nav-item" active-class="active">
          <el-icon><Download /></el-icon>
          <span>导出剧本</span>
        </router-link>

        <router-link :to="`/project/${projectId}/print`" class="nav-item" active-class="active">
          <el-icon><Printer /></el-icon>
          <span>打印 PDF</span>
        </router-link>
      </template>
    </nav>

    <div class="side-footer">
      <span>ruoyi-ai v3.0</span>
      <span>LangChain4j</span>
    </div>
  </aside>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useProjectStore } from '@/stores/project'

const route = useRoute()
const store = useProjectStore()

const projectId = computed(() => route.params.id)
const chaptersOk = computed(() =>
  store.chapters.length > 0 && store.chapters.every(c => c.eventState === 1)
)
const scriptsOk = computed(() => store.scripts.length > 0)
const stepClass = computed(() => {
  if (store.scripts.length > 0) return 'ok'
  if (store.chapters.some(c => c.eventState === 1)) return 'warn'
  return ''
})
</script>

<style lang="scss" scoped>
.sidebar {
  width: 240px; background: #1e1f2a; display: flex; flex-direction: column;
  flex-shrink: 0; user-select: none; color: #9094a6; font-size: 13px;
}
.side-logo {
  padding: 20px; display: flex; align-items: center; gap: 10px;
  border-bottom: 1px solid rgba(255,255,255,.06); cursor: pointer;
  transition: background .2s;
  &:hover { background: rgba(255,255,255,.03); }
  .logo-icon {
    width: 40px; height: 40px; border-radius: 10px;
    background: linear-gradient(135deg, #667eea, #764ba2);
    display: flex; align-items: center; justify-content: center; font-size: 20px;
  }
  .logo-title { color: #fff; font-size: 15px; font-weight: 600; }
  .logo-sub { font-size: 11px; color: #666; margin-top: 1px; }
}
.side-nav { flex: 1; padding: 8px 0; overflow-y: auto; }
.nav-divider { height: 1px; background: rgba(255,255,255,.06); margin: 8px 16px; }
.nav-item {
  display: flex; align-items: center; gap: 10px;
  padding: 10px 20px; color: #9094a6; cursor: pointer;
  text-decoration: none; transition: all .15s;
  border-left: 3px solid transparent; margin: 1px 0;
  &:hover { color: #c0c4cc; background: rgba(255,255,255,.04); }
  &.active { color: #fff; background: rgba(102,126,234,.12); border-left-color: #667eea; }
  .dot {
    margin-left: auto; width: 7px; height: 7px; border-radius: 50%;
    &.ok { background: #67c23a; }
    &.warn { background: #e6a23c; }
  }
}
.side-footer {
  padding: 12px 20px; border-top: 1px solid rgba(255,255,255,.06);
  display: flex; justify-content: space-between;
  font-size: 11px; color: #555; opacity: .7;
}
</style>
