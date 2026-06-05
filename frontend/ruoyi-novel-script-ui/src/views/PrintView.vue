<template>
  <div class="print-page">
    <!-- 封面 -->
    <div class="cover">
      <div class="cover-bg"></div>
      <div class="cover-content">
        <h1>{{ project?.name || '未命名' }}</h1>
        <p class="subtitle">{{ project?.novelType }} · {{ project?.artStyle }}</p>
        <div class="cover-meta">
          <p>共 {{ scripts.length }} 集 · 总时长约 {{ totalDuration }} 秒</p>
          <p>AI 辅助创作 · {{ date }}</p>
        </div>
      </div>
    </div>

    <!-- 角色表 -->
    <div class="section page-break">
      <h2>角色表</h2>
      <table class="char-table">
        <thead><tr><th>角色</th><th>性别</th><th>类型</th><th>外貌特征</th></tr></thead>
        <tbody>
          <tr v-for="c in characters" :key="c.id">
            <td class="char-name">{{ c.name }}</td>
            <td>{{ c.gender === 'male' ? '男' : c.gender === 'female' ? '女' : '?' }}</td>
            <td>{{ c.roleType === 'protagonist' ? '主角' : c.roleType === 'antagonist' ? '反派' : '配角' }}</td>
            <td>{{ c.appearance || '-' }}</td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- 分集剧本 -->
    <div v-for="ep in scripts" :key="ep.id" class="section page-break">
      <h2>{{ ep.scriptName }}</h2>
      <p class="ep-meta">目标时长 {{ ep.durationTarget }}秒 · AI 修正 {{ ep.fixCount || 0 }} 处</p>
      <div class="ep-summary">{{ ep.summary }}</div>
      <hr>
      <div class="script-body" v-html="renderMd(ep.content || '')"></div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'

const props = defineProps({ project: Object, scripts: Array, characters: Array })

const date = new Date().toLocaleDateString('zh-CN')

const totalDuration = computed(() => props.scripts.reduce((s, ep) => s + (ep.durationTarget || 0), 0))

function renderMd(text) {
  if (!text) return ''
  return text
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    .replace(/^#### (.+)$/gm, '<h4>$1</h4>')
    .replace(/^### (.+)$/gm, '<h3>$1</h3>')
    .replace(/^## (.+)$/gm, '<h2>$1</h2>')
    .replace(/^# (.+)$/gm, '<h1>$1</h1>')
    .replace(/^---$/gm, '<hr>')
    .replace(/^△(.+)$/gm, '<p class="desc">△$1</p>')
    .replace(/^([^<△#\-\s].+?)[：:](.+)$/gm, '<p><b>$1：</b>$2</p>')
    .replace(/\n\n/g, '<br><br>').replace(/\n/g, '<br>')
}

onMounted(() => setTimeout(() => window.print(), 500))
</script>

<style>
.print-page { max-width: 800px; margin: 0 auto; font-size: 14px; line-height: 2; color: #333; }
.cover { position: relative; height: 100vh; display: flex; align-items: center; justify-content: center; text-align: center; }
.cover-content h1 { font-size: 42px; margin: 0; }
.cover-content .subtitle { font-size: 18px; color: #667eea; margin: 12px 0; }
.cover-meta { font-size: 14px; color: #999; margin-top: 40px; }
.section { padding: 20px 0; }
.section h2 { font-size: 22px; border-bottom: 3px solid #667eea; padding-bottom: 8px; }
.ep-meta { color: #999; font-size: 12px; }
.ep-summary { color: #666; font-style: italic; margin: 8px 0; background: #f9f9f9; padding: 12px; border-left: 3px solid #ddd; }
.script-body h1 { font-size: 20px; border-bottom: 2px solid #667eea; }
.script-body h2 { font-size: 17px; color: #667eea; }
.script-body .desc { color: #555; font-style: italic; padding-left: 16px; border-left: 2px solid #ccc; }
.script-body b { color: #667eea; }
.char-table { width: 100%; border-collapse: collapse; margin: 12px 0; }
.char-table th, .char-table td { border: 1px solid #ddd; padding: 8px; text-align: left; }
.char-table th { background: #667eea; color: #fff; }
.char-name { font-weight: 700; }
.page-break { page-break-before: always; }
hr { border: none; border-top: 1px dashed #ddd; margin: 12px 0; }
@media print {
  body { background: #fff; }
  .page-break { page-break-before: always; }
}
</style>
