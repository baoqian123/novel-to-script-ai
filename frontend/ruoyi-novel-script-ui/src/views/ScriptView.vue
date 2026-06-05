<template>
  <div class="fade-in">
    <!-- 生成设置 -->
    <div class="card" style="margin-bottom:12px">
      <div class="card-header">
        <h3>✍️ 剧本生成</h3>
        <div class="gen-settings">
          <span class="setting-label">集数</span>
          <el-input-number v-model="episodeCount" :min="1" :max="5" size="small" />
          <span class="setting-label">时长(秒)</span>
          <el-input-number v-model="episodeDuration" :min="30" :max="300" :step="10" size="small" />
          <span class="setting-label">策略</span>
          <el-select v-model="strategy" size="small" style="width:130px">
            <el-option label="标准" value="default" />
            <el-option label="⚡ 紧凑快节奏" value="fast" />
            <el-option label="📖 原著还原" value="faithful" />
          </el-select>
          <span class="setting-label">风格</span>
          <el-input v-model="artStyle" size="small" style="width:100px" />
          <el-button type="primary" @click="handleGenerate" :loading="store.loading.generating">
            📝 生成剧本
          </el-button>
        </div>
      </div>
    </div>

    <!-- 生成进度 -->
    <div v-if="generating" class="card fade-in" style="margin-bottom:12px;background:linear-gradient(135deg,#f0f5ff,#e8f4fd)">
      <div style="display:flex;align-items:center;gap:12px;margin-bottom:8px">
        <span style="font-size:20px">🤖</span>
        <span style="font-weight:600;font-size:15px">AI 正在创作剧本...</span>
        <span style="font-size:12px;color:#909399;margin-left:auto">已耗时 {{ elapsed }}秒</span>
      </div>
      <div style="margin-bottom:6px">
        <div class="progress-bar-wrap">
          <div class="progress-fill" :style="{width: progressPct + '%'}"></div>
        </div>
      </div>
      <div style="font-size:12px;color:#909399">
        {{ progressText }}
        <span v-if="reviewCount > 0" style="color:#67c23a;margin-left:8px">✅ 已自动修正 {{ reviewCount }} 处</span>
      </div>
    </div>

    <div v-if="!store.scripts.length && !generating" class="empty-state">
      <div class="icon">📝</div>
      <p>点击上方「生成剧本」开始 AI 自动编写</p>
      <p style="font-size:12px;color:#c0c4cc">需先完成事件提取 →</p>
    </div>

    <!-- 剧本编辑区 -->
    <div v-else class="script-layout">
      <!-- 左侧集数列表 -->
      <div class="script-ep-list">
        <div
          v-for="ep in store.scripts"
          :key="ep.id"
          class="ep-item"
          :class="{ active: activeId === ep.id }"
          @click="selectEpisode(ep)"
        >
          <div class="ep-title">{{ ep.scriptName }}</div>
          <div class="ep-meta">{{ ep.durationTarget }}s · {{ ep.content ? ep.content.length : 0 }}字
            <span v-if="ep.fixCount > 0" style="color:#67c23a;margin-left:4px">✅ 已修正{{ ep.fixCount }}处</span>
          </div>
        </div>
      </div>
      <!-- 右侧编辑器 -->
      <div class="script-editor">
        <div class="editor-toolbar">
          <el-radio-group v-model="viewMode" size="small">
            <el-radio-button value="md">
              <el-icon><Reading /></el-icon> 剧本预览
            </el-radio-button>
            <el-radio-button value="yaml">
              <el-icon><Grid /></el-icon> YAML 结构
            </el-radio-button>
            <el-radio-button value="edit">
              <el-icon><Edit /></el-icon> 在线编辑
            </el-radio-button>
          </el-radio-group>
          <div style="flex:1"></div>
          <el-tag v-if="activeEpisode">{{ activeEpisode.scriptName }} · {{ activeEpisode.status }}</el-tag>
          <el-button type="primary" size="small" @click="handleSave" style="margin-left:8px">💾 保存</el-button>
        </div>
        <div class="editor-body">
          <MarkdownViewer v-if="viewMode === 'md'" :content="activeEpisode?.content || ''" class="preview-md" />
          <div v-if="viewMode === 'yaml'" class="preview-yaml">{{ activeEpisode?.contentYaml || 'YAML 未生成，请先保存剧本' }}</div>
          <textarea v-if="viewMode === 'edit'" class="preview-textarea" v-model="editText"></textarea>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch, onBeforeUnmount } from 'vue'
import { useRoute } from 'vue-router'
import { useProjectStore } from '@/stores/project'
import { scriptApi } from '@/api'
import MarkdownViewer from '@/components/MarkdownViewer.vue'
import { ElMessage } from 'element-plus'

const route = useRoute()
const store = useProjectStore()
const projectId = Number(route.params.id)

const episodeCount = ref(3)
const episodeDuration = ref(120)
const strategy = ref('default')
const artStyle = ref('竖屏短剧')
const activeId = ref(null)
const viewMode = ref('md')
const editText = ref('')

// 进度条状态
const generating = ref(false)
const progressPct = ref(0)
const progressText = ref('准备中...')
const elapsed = ref(0)
const reviewCount = ref(0)
let progressTimer = null
let elapsedTimer = null

const activeEpisode = computed(() => store.scripts.find(s => s.id === activeId.value))

function selectEpisode(ep) {
  activeId.value = ep.id
  editText.value = ep.content || ''
  viewMode.value = 'md'
}

function startProgress(targetCount) {
  generating.value = true
  progressPct.value = 0
  progressText.value = '正在生成故事骨架...'
  elapsed.value = 0
  reviewCount.value = 0

  // 每秒更新耗时
  elapsedTimer = setInterval(() => { elapsed.value++ }, 1000)

  // 每 1.5 秒轮询脚本列表，更新真实进度
  progressTimer = setInterval(async () => {
    try {
      const scripts = await scriptApi.list(projectId)
      const done = scripts.length
      progressPct.value = Math.round(done / targetCount * 100)
      if (done > 0) {
        progressText.value = `正在生成第 ${Math.min(done + 1, targetCount)}/${targetCount} 集...`
        // 统计已修正数
        reviewCount.value = scripts.reduce((sum, s) => sum + (s.fixCount || 0), 0)
      }
      if (done >= targetCount) {
        progressPct.value = 100
        progressText.value = '全部完成！'
        setTimeout(clearProgress, 2000)
      }
    } catch (e) { /* 忽略轮询错误 */ }
  }, 1500)
}

function clearProgress() {
  clearInterval(progressTimer)
  clearInterval(elapsedTimer)
  progressTimer = null
  elapsedTimer = null
  generating.value = false
}

onBeforeUnmount(() => clearProgress())

async function handleGenerate() {
  const targetCount = episodeCount.value
  startProgress(targetCount)
  try {
    await store.generateScript(projectId, targetCount, {
      totalEpisodes: targetCount,
      episodeDuration: episodeDuration.value,
      artStyle: artStyle.value,
      strategy: strategy.value
    })
    if (store.scripts.length) {
      activeId.value = store.scripts[0].id
      editText.value = store.scripts[0].content || ''
    }
    progressPct.value = 100
    progressText.value = '全部完成！'
    ElMessage.success(`剧本生成完成！共 ${store.scripts.length} 集`)
  } catch (e) { ElMessage.error(e.message) }
  setTimeout(clearProgress, 2500)
}

async function handleSave() {
  if (!activeEpisode.value) return
  const content = viewMode.value === 'edit' ? editText.value : activeEpisode.value.content
  try {
    await store.updateScript(activeEpisode.value.id, content)
    ElMessage.success('保存成功')
  } catch (e) { ElMessage.error(e.message) }
}
</script>

<style scoped>
.gen-settings { display: flex; align-items: center; gap: 8px; }
.setting-label { font-size: 12px; color: #909399; }
.ep-title { font-weight: 500; }
.ep-meta { font-size: 11px; color: #909399; margin-top: 2px; }
.progress-bar-wrap {
  height: 8px; background: #e4e7ed; border-radius: 4px; overflow: hidden;
}
.progress-fill {
  height: 100%; border-radius: 4px;
  background: linear-gradient(90deg, #667eea, #764ba2);
  transition: width 0.5s ease;
  min-width: 2%;
}
</style>
