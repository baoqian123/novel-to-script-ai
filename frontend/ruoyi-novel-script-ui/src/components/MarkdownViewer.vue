<template>
  <div class="md-viewer" v-html="rendered" />
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({ content: { type: String, default: '' } })

function renderMd(text) {
  if (!text) return ''
  let html = text
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    // 标题
    .replace(/^#### (.+)$/gm, '<h4>$1</h4>')
    .replace(/^### (.+)$/gm, '<h3>$1</h3>')
    .replace(/^## (.+)$/gm, '<h2>$1</h2>')
    .replace(/^# (.+)$/gm, '<h1>$1</h1>')
    // 分隔线
    .replace(/^---$/gm, '<hr>')
    // 粗体/斜体
    .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
    .replace(/\*(.+?)\*/g, '<em>$1</em>')
    // △ 场景描述
    .replace(/^△(.+)$/gm, '<p class="scene-desc">△$1</p>')
    // 角色台词
    .replace(/^([^<△#\-\s].+?)[：:](.+)$/gm, '<p class="dialogue"><span class="speaker">$1：</span>$2</p>')
    // 换行
    .replace(/\n\n/g, '<br><br>')
    .replace(/\n/g, '<br>')
  return html
}

const rendered = computed(() => renderMd(props.content))
</script>

<style scoped>
.md-viewer {
  line-height: 2; font-size: 14px; color: #303133;
  /* 固定中文字体，规避字符缺失导致方框乱码 */
  font-family: 'Source Han Sans SC', 'Noto Sans SC', 'Microsoft YaHei', 'PingFang SC', 'Hiragino Sans GB', 'WenQuanYi Micro Hei', sans-serif;
}
.md-viewer :deep(h1) { font-size: 20px; font-weight: 700; margin: 16px 0 8px; padding-bottom: 8px; border-bottom: 2px solid #667eea; }
.md-viewer :deep(h2) { font-size: 17px; font-weight: 600; margin: 14px 0 6px; color: #667eea; }
.md-viewer :deep(h3) { font-size: 15px; font-weight: 600; margin: 10px 0 4px; }
.md-viewer :deep(h4) { font-size: 14px; font-weight: 500; margin: 8px 0 2px; color: #909399; }
.md-viewer :deep(hr) { border: none; border-top: 1px dashed #dcdfe6; margin: 16px 0; }
.md-viewer :deep(.scene-desc) { color: #555; font-style: italic; padding: 4px 8px; background: #fafafa; border-left: 3px solid #c0c4cc; margin: 4px 0; }
.md-viewer :deep(.dialogue) { margin: 2px 0; padding-left: 8px; }
.md-viewer :deep(.speaker) { color: #667eea; font-weight: 600; }
.md-viewer :deep(strong) { color: #e6a23c; }
</style>
