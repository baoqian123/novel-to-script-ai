<template>
  <div class="fade-in">
    <div class="card">
      <div class="card-header">
        <h3>📦 导出剧本</h3>
        <div style="display:flex;gap:8px">
          <el-button type="primary" @click="handleExportYaml">📦 导出全部 YAML</el-button>
          <el-button @click="handleExportText">📄 导出全部 TXT</el-button>
          <el-button type="success" @click="handleExportSrt">🎬 导出 SRT 字幕</el-button>
          <el-button type="warning" @click="$router.push(`/project/${projectId}/print`)">🖨️ 打印 PDF</el-button>
        </div>
      </div>

      <div v-if="!store.scripts.length" class="empty-state">
        <div class="icon">📦</div>
        <p>还没有生成剧本</p>
        <el-button type="primary" @click="$router.push(`/project/${projectId}/script`)" style="margin-top:12px">
          去生成剧本 →
        </el-button>
      </div>

      <el-row v-else :gutter="16">
        <el-col :span="8" v-for="ep in store.scripts" :key="ep.id" style="margin-bottom:16px">
          <el-card shadow="hover">
            <template #header>
              <div style="display:flex;justify-content:space-between;align-items:center">
                <span style="font-weight:600">{{ ep.scriptName }}</span>
                <el-tag size="small" :type="ep.status === 'published' ? 'success' : 'warning'">
                  {{ ep.status === 'published' ? '已发布' : ep.status === 'reviewed' ? '🔧 已修正' : '✅ 通过' }}
                </el-tag>
              </div>
            </template>
            <div class="ep-info">
              <div class="info-row"><span class="label">目标时长</span><span>{{ ep.durationTarget }} 秒</span></div>
              <div class="info-row"><span class="label">内容字数</span><span>{{ ep.content ? ep.content.length : 0 }} 字</span></div>
              <div class="info-row"><span class="label">创建时间</span><span>{{ ep.createTime }}</span></div>
            </div>
            <div style="margin-top:12px;display:flex;gap:8px">
              <el-button size="small" @click="handleCopyYaml(ep)">📋 复制 YAML</el-button>
              <el-button size="small" type="primary" @click="handleDownloadOne(ep)">⬇ 下载</el-button>
            </div>
          </el-card>
        </el-col>
      </el-row>
    </div>
  </div>
</template>

<script setup>
import { useRoute } from 'vue-router'
import { useProjectStore } from '@/stores/project'
import { scriptApi } from '@/api'
import { ElMessage } from 'element-plus'

const route = useRoute()
const store = useProjectStore()
const projectId = Number(route.params.id)

async function handleExportYaml() {
  try {
    const data = await scriptApi.exportYaml(projectId)
    download(JSON.stringify(data, null, 2), '剧本.yaml', 'application/x-yaml')
    ElMessage.success('YAML 导出成功')
  } catch (e) { ElMessage.error(e.message) }
}

async function handleExportText() {
  try {
    const text = await scriptApi.exportText(projectId)
    download(text, '剧本.txt', 'text/plain;charset=utf-8')
    ElMessage.success('TXT 导出成功')
  } catch (e) { ElMessage.error(e.message) }
}

async function handleExportSrt() {
  try {
    const srt = await scriptApi.exportSrt(projectId)
    if (!srt || srt.trim() === '') {
      ElMessage.warning('未提取到对白，无法生成字幕')
      return
    }
    download(srt, '字幕.srt', 'text/plain;charset=utf-8')
    ElMessage.success('SRT 字幕导出成功')
  } catch (e) { ElMessage.error(e.message) }
}

async function handleCopyYaml(ep) {
  const yaml = ep.contentYaml || '暂无 YAML 数据，请先保存剧本来生成 YAML'
  try {
    await navigator.clipboard.writeText(yaml)
    ElMessage.success('YAML 已复制到剪贴板')
  } catch {
    // fallback
    const ta = document.createElement('textarea')
    ta.value = yaml; document.body.appendChild(ta); ta.select()
    document.execCommand('copy'); document.body.removeChild(ta)
    ElMessage.success('已复制')
  }
}

function handleDownloadOne(ep) {
  const content = `# ${ep.scriptName}\n\n## 剧情梗概\n${ep.summary || ''}\n\n---\n\n${ep.content || ''}`
  download(content, `${ep.scriptName}.md`, 'text/markdown;charset=utf-8')
}

function download(content, filename, mime) {
  const blob = new Blob([content], { type: mime })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url; a.download = filename; a.click()
  URL.revokeObjectURL(url)
}
</script>

<style scoped>
.ep-info { font-size: 12px; }
.info-row { display: flex; justify-content: space-between; padding: 4px 0; color: #606266; }
.info-row .label { color: #909399; }
</style>
