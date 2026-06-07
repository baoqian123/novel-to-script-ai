<template>
  <div class="fade-in compare-container">
    <div class="card" style="margin-bottom:12px">
      <div class="card-header">
        <h3>📖 原文 vs 剧本 智能对比</h3>
        <div style="display:flex;gap:8px;align-items:center">
          <span class="setting-label">剧本:</span>
          <el-select v-model="scriptId" size="small" style="width:200px" @change="loadScript">
            <el-option v-for="s in store.scripts" :key="s.id" :label="s.scriptName" :value="s.id"/>
          </el-select>
          <el-button size="small" @click="loadAll">全部展开</el-button>
          <el-tag size="small" type="info" style="margin-left:8px">
            🟢 保留 · 🟡 改写 · 🔴 删除 · 🔵 新增
          </el-tag>
        </div>
      </div>
    </div>

    <div class="split-view" v-if="currentScript">
      <div class="split-left">
        <div class="split-header">📖 原著章节</div>
        <div class="split-body" v-html="sourceHighlighted"></div>
      </div>
      <div class="split-right">
        <div class="split-header">
          📝 剧本
          <span style="color:#67c23a;margin-left:8px;font-size:12px" v-if="currentScript.fixCount">
            ✅ 已修正{{ currentScript.fixCount }}处
          </span>
          <span style="font-size:11px;color:#909399;margin-left:auto">
            {{ diffStats.matched }} 匹配 · {{ diffStats.modified }} 改写 · {{ diffStats.onlyScript }} 新增
          </span>
        </div>
        <div class="split-body" v-html="scriptHighlighted"></div>
      </div>
    </div>
    <div v-else class="empty-state"><div class="icon">👈</div><p>选择一集剧本开始对比</p></div>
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

// 简单 token 化（按句子/短语拆分）
function tokenize(text) {
  return text.split(/(?<=[。！？；\n.!?;])/g).filter(t => t.trim())
}

// 计算最长公共子序列（LCS）用于 diff
function computeDiff(sourceTokens, scriptTokens) {
  // 简化版：逐 token 匹配，标记 match/modified/onlyInScript
  const result = { matched: 0, modified: 0, onlyScript: 0 }
  const sourceSet = new Set(sourceTokens.map(t => t.trim().substring(0, 30)))
  const scriptSet = new Set(scriptTokens.map(t => t.trim().substring(0, 30)))

  // 交叉匹配
  for (const t of sourceTokens) {
    const key = t.trim().substring(0, 30)
    if (scriptSet.has(key)) result.matched++
    else result.modified++
  }
  for (const t of scriptTokens) {
    const key = t.trim().substring(0, 30)
    if (!sourceSet.has(key)) result.onlyScript++
  }
  return result
}

// 高亮源代码（标记被改写和删除的部分）
const sourceHighlighted = computed(() => {
  if (!currentScript.value || !chapters.value.length) return '<p style="color:#999">加载中...</p>'

  const sourceText = chapters.value.map(ch =>
    `第${ch.chapterIndex}章 ${ch.chapterTitle}\n${ch.chapterContent || ''}`
  ).join('\n\n')

  const sourceTokens = tokenize(sourceText)
  const scriptTokens = tokenize(currentScript.value.content || '')
  const scriptPrefixes = new Set(scriptTokens.map(t => t.trim().substring(0, 30)))

  let html = '<div style="font-size:13px;line-height:2">'
  for (const token of sourceTokens) {
    const key = token.trim().substring(0, 30)
    const escaped = token.replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;')
    if (scriptPrefixes.has(key)) {
      // 原文句子在剧本中被保留了 → 绿色背景
      html += `<span style="background:#e8f5e9;padding:1px 2px;border-radius:2px" title="✅ 保留">${escaped}</span>`
    } else if (token.trim().length > 5) {
      // 原文句子没出现在剧本中 → 可能被改写/删除 → 红色删除线
      html += `<span style="background:#ffebee;text-decoration:line-through;padding:1px 2px;border-radius:2px" title="🔴 改写/删除">${escaped}</span>`
    } else {
      html += escaped
    }
  }
  html += '</div>'
  return html
})

// 高亮剧本（标记匹配和新增）
const scriptHighlighted = computed(() => {
  if (!currentScript.value) return ''
  const content = currentScript.value.content || ''

  const sourceTokens = tokenize(chapters.value.map(ch =>
    `第${ch.chapterIndex}章 ${ch.chapterTitle}\n${ch.chapterContent || ''}`
  ).join('\n\n'))
  const sourcePrefixes = new Set(sourceTokens.map(t => t.trim().substring(0, 30)))
  const scriptTokens = tokenize(content)

  let html = '<div style="font-size:13px;line-height:2">'
  for (const token of scriptTokens) {
    const key = token.trim().substring(0, 30)
    const escaped = token.replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;')
    if (sourcePrefixes.has(key)) {
      // 剧本句子与原文匹配 → 绿色背景
      html += `<span style="background:#e8f5e9;padding:1px 2px;border-radius:2px" title="✅ 匹配原文">${escaped}</span>`
    } else if (token.trim().length > 5) {
      // AI 新增内容 → 蓝色高亮
      html += `<span style="background:#e3f2fd;padding:1px 2px;border-radius:2px" title="🔵 AI 新增">${escaped}</span>`
    } else {
      html += escaped
    }
  }
  html += '</div>'
  return html
})

const diffStats = computed(() => {
  if (!currentScript.value) return { matched: 0, modified: 0, onlyScript: 0 }
  const sourceText = chapters.value.map(ch =>
    ch.chapterContent || ''
  ).join('\n')
  return computeDiff(tokenize(sourceText), tokenize(currentScript.value.content || ''))
})

async function loadScript() {
  currentScript.value = store.scripts.find(s => s.id === scriptId.value)
}

async function loadAll() {
  chapters.value = await chapterApi.list(pid)
  if (store.scripts.length) { scriptId.value = store.scripts[0].id; loadScript() }
}

onMounted(async () => {
  await Promise.all([store.fetchChapters(pid), store.fetchScripts(pid)])
  loadAll()
})
</script>

<style scoped>
.compare-container { height: calc(100vh - 120px); }
.split-view { display: flex; gap: 12px; height: 100%; }
.split-left, .split-right { flex: 1; background: #fff; border-radius: 12px; box-shadow: 0 2px 12px rgba(0,0,0,.06); display: flex; flex-direction: column; overflow: hidden; }
.split-header { padding: 12px 16px; font-weight: 600; border-bottom: 1px solid #ebeef5; background: #fafafa; display: flex; align-items: center; gap: 8px; }
.split-body { flex: 1; overflow-y: auto; padding: 16px; font-size: 13px; line-height: 2; }
</style>
