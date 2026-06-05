<template>
  <div class="fade-in compare-container">
    <div class="card" style="margin-bottom:12px">
      <div class="card-header">
        <h3>📖 原文 vs 剧本 对比</h3>
        <div style="display:flex;gap:8px;align-items:center">
          <span class="setting-label">剧本:</span>
          <el-select v-model="scriptId" size="small" style="width:200px" @change="loadScript">
            <el-option v-for="s in store.scripts" :key="s.id" :label="s.scriptName" :value="s.id"/>
          </el-select>
          <el-button size="small" @click="loadAll">加载对比</el-button>
        </div>
      </div>
    </div>

    <div class="split-view" v-if="currentScript">
      <div class="split-left">
        <div class="split-header">📖 原著章节 (共 {{ totalSourceChars }} 字)</div>
        <div class="split-body" v-html="sourceHtml"></div>
      </div>
      <div class="split-right">
        <div class="split-header">
          📝 {{ currentScript.scriptName || '剧本' }}
          <span v-if="currentScript.fixCount" style="color:#67c23a;margin-left:8px;font-size:12px">✅ 已修正{{ currentScript.fixCount }}处</span>
          <span style="font-size:11px;color:#909399;margin-left:auto">{{ currentScript.content ? currentScript.content.length : 0 }} 字</span>
        </div>
        <div class="split-body" v-html="scriptHtml"></div>
      </div>
    </div>
    <div v-else class="empty-state">
      <div class="icon">👈</div>
      <p>选择一集剧本，点击「加载对比」</p>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { useProjectStore } from '@/stores/project'
import { chapterApi } from '@/api'

const route = useRoute()
const store = useProjectStore()
const pid = Number(route.params.id)
const scriptId = ref(null)
const currentScript = ref(null)
const chapters = ref([])

const totalSourceChars = computed(() =>
  chapters.value.reduce((s, c) => s + (c.chapterContent ? c.chapterContent.length : 0), 0)
)

// 简单渲染 Markdown → HTML
function renderMd(text) {
  if (!text) return ''
  let html = text
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    .replace(/^### (.+)$/gm, '<h3>$1</h3>')
    .replace(/^## (.+)$/gm, '<h2>$1</h2>')
    .replace(/^# (.+)$/gm, '<h1>$1</h1>')
    .replace(/^---$/gm, '<hr>')
    .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
    .replace(/^△(.+)$/gm, '<p class="desc">△$1</p>')
    .replace(/^([^<△#\-\s].+?)[：:](.+)$/gm, '<p><b>$1：</b>$2</p>')
    .replace(/\n\n/g, '<br><br>')
    .replace(/\n/g, '<br>')
  return html
}

const sourceHtml = computed(() => {
  if (!chapters.value.length) return '<p style="color:#999">未加载原著，请点击「加载对比」</p>'
  return chapters.value.map(ch =>
    `<div class="ch-block"><h2>第${ch.chapterIndex}章 ${ch.chapterTitle || ''}</h2>` +
    renderMd(ch.chapterContent || '')
    + '</div>'
  ).join('<hr>')
})

const scriptHtml = computed(() => {
  if (!currentScript.value?.content) return '<p style="color:#999">暂无剧本内容</p>'
  return renderMd(currentScript.value.content)
})

async function loadScript() {
  currentScript.value = store.scripts.find(s => s.id === scriptId.value)
}

async function loadAll() {
  chapters.value = await chapterApi.list(pid)
  if (store.scripts.length && !scriptId.value) {
    scriptId.value = store.scripts[0].id
    loadScript()
  }
}

onMounted(async () => {
  await Promise.all([store.fetchChapters(pid), store.fetchScripts(pid)])
  loadAll()
})
</script>

<style scoped>
.compare-container { height: calc(100vh - 120px); display: flex; flex-direction: column; }
.split-view { display: flex; gap: 12px; flex: 1; overflow: hidden; }
.split-left, .split-right { flex: 1; background: #fff; border-radius: 12px; box-shadow: 0 2px 12px rgba(0,0,0,.06); display: flex; flex-direction: column; overflow: hidden; }
.split-header { padding: 12px 16px; font-weight: 600; border-bottom: 1px solid #ebeef5; background: #fafafa; display: flex; align-items: center; gap: 8px; }
.split-body { flex: 1; overflow-y: auto; padding: 16px; font-size: 13px; line-height: 2; }
.split-body :deep(h1) { font-size: 18px; color: #667eea; margin: 12px 0 8px; border-bottom: 2px solid #667eea; padding-bottom: 4px; }
.split-body :deep(h2) { font-size: 16px; color: #303133; margin: 10px 0 6px; }
.split-body :deep(h3) { font-size: 14px; margin: 6px 0; }
.split-body :deep(.desc) { color: #555; font-style: italic; padding: 2px 8px; background: #f9f9f9; border-left: 3px solid #c0c4cc; margin: 4px 0; }
.split-body :deep(b) { color: #667eea; }
.split-body :deep(hr) { border: none; border-top: 1px dashed #eee; margin: 12px 0; }
.split-body :deep(.ch-block) { margin-bottom: 20px; }
.split-body :deep(.ch-block h2) { color: #667eea; border-bottom: 1px solid #eee; padding-bottom: 6px; }
</style>
