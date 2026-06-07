<template>
  <div class="fade-in">
    <!-- 生成设置 -->
    <div class="card" style="margin-bottom:12px">
      <div class="card-header">
        <h3>✍️ 剧本生成</h3>
        <div class="gen-settings">
          <span class="setting-label">集数</span>
          <el-input-number v-model="episodeCount" :min="1" :max="20" size="small" />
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
            📝 批量生成
          </el-button>
          <el-button type="warning" @click="handleStreamGenerate" :loading="streaming">
            ⚡ 流式生成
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

    <!-- 流式生成实时预览 -->
    <div v-if="streaming || streamResult" class="card fade-in" style="margin-bottom:12px;background:#1e1e2e;color:#cdd6f4;max-height:300px;overflow-y:auto">
      <div class="card-header" style="color:#fff;border-color:#333">
        <h3>⚡ 流式生成 {{ streamEpisode }} <span v-if="streaming" style="color:#67c23a;font-size:12px">● 接收中...</span></h3>
        <el-button size="small" @click="streamResult='';streaming=false" v-if="!streaming && streamResult">关闭</el-button>
      </div>
      <pre style="white-space:pre-wrap;font-size:13px;line-height:1.8;padding:0;margin:0;font-family:'Microsoft YaHei','Source Han Sans SC','PingFang SC',sans-serif">{{ streamResult }}</pre>
    </div>

    <div v-if="!displayScripts.length && !generating" class="empty-state">
      <div class="icon">📝</div>
      <p>点击上方「生成剧本」开始 AI 自动编写</p>
      <p style="font-size:12px;color:#c0c4cc">需先完成事件提取 →</p>
    </div>

    <!-- 剧本编辑区 -->
    <div v-else class="script-layout">
      <!-- 左侧集数列表（去重 + 最新置顶） -->
      <div class="script-ep-list">
        <div class="ep-list-header">
          <span style="font-size:12px;color:#909399">📋 分集列表（最新置顶）</span>
          <span style="font-size:11px;color:#c0c4cc">{{ displayScripts.length }} 集</span>
        </div>
        <div
          v-for="ep in displayScripts"
          :key="ep.id"
          class="ep-item"
          :class="{ active: activeId === ep.id }"
          @click="selectEpisode(ep)"
        >
          <div class="ep-title">{{ ep.scriptName || ('第' + ep.episodeNum + '集') }}</div>
          <div class="ep-meta">
            {{ ep.durationTarget }}s · {{ ep.content ? ep.content.length : 0 }}字
            <span v-if="ep.fixCount > 0" style="color:#67c23a;margin-left:4px">✅ 已修正{{ ep.fixCount }}处</span>
          </div>
          <div class="ep-time" v-if="ep.createTime">{{ formatTime(ep.createTime) }}</div>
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
          <el-tag v-if="activeEpisode" size="small">{{ activeEpisode.scriptName || ('第'+activeEpisode.episodeNum+'集') }} · {{ activeEpisode.status === 'reviewed' ? '🔧 已修正' : activeEpisode.status === 'draft' ? '✅ 通过' : activeEpisode.status || '未知' }}</el-tag>
          <el-button size="small" type="warning" @click="handlePolish" :loading="polishing">✨ 润色</el-button>
          <el-button size="small" @click="handleOpenSnapshots">🕐 版本历史 ({{ snapshotCount }})</el-button>
          <el-button type="primary" size="small" @click="handleSave">💾 保存</el-button>
        </div>
        <div class="editor-body">
          <MarkdownViewer v-if="viewMode === 'md'" :content="activeEpisode?.content || ''" class="preview-md" />
          <div v-if="viewMode === 'yaml'" class="preview-yaml">{{ activeEpisode?.contentYaml || 'YAML 未生成，请先保存剧本' }}</div>
          <textarea v-if="viewMode === 'edit'" class="preview-textarea" v-model="editText"></textarea>
        </div>
      </div>
    </div>

    <!-- 版本快照对话框（完整功能） -->
    <el-dialog v-model="showSnapshots" title="版本历史" width="750px" @opened="loadSnapshots">
      <div v-if="snapshots.length === 0" style="text-align:center;padding:40px 20px;color:#909399">
        <div style="font-size:48px;margin-bottom:12px">📭</div>
        <p style="font-size:14px">暂无历史版本</p>
        <p style="font-size:12px;color:#c0c4cc;margin-top:4px">点击右上角「💾 保存」按钮即可自动生成版本快照</p>
      </div>
      <div v-else style="max-height:500px;overflow-y:auto">
        <div style="font-size:12px;color:#909399;margin-bottom:12px">
          共 {{ snapshots.length }} 条记录 · 上限20条 · 超出自动删除最早版本
        </div>
        <div
          v-for="(snap, i) in snapshots"
          :key="i"
          class="snapshot-item"
        >
          <div class="snapshot-header">
            <span class="snapshot-time">📅 {{ formatSnapTime(snap.time) }}</span>
            <el-tag size="small" :type="i === 0 ? 'success' : 'info'">{{ i === 0 ? '最新' : 'v' + (snapshots.length - i) }}</el-tag>
          </div>
          <div class="snapshot-preview">{{ getSnapPreview(snap.content) }}</div>
          <div class="snapshot-actions">
            <el-button size="small" type="primary" @click="handleRestore(i)">
              ⏪ 回退到此版本
            </el-button>
          </div>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, watch, onBeforeUnmount } from 'vue'
import { useRoute } from 'vue-router'
import { useProjectStore } from '@/stores/project'
import { scriptApi } from '@/api'
import MarkdownViewer from '@/components/MarkdownViewer.vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useKeyboard } from '@/composables/useKeyboard'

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

// 使用去重后的分集列表
const displayScripts = computed(() => store.dedupedScripts)

// 进度条状态
const generating = ref(false)
const progressPct = ref(0)
const progressText = ref('准备中...')
const elapsed = ref(0)
const reviewCount = ref(0)
let progressTimer = null
let elapsedTimer = null

// 版本快照
const showSnapshots = ref(false)
const snapshots = ref([])

// 当前选中集数的快照数量（显示在按钮上）
const snapshotCount = computed(() => {
  if (!activeId.value) return 0
  const cache = store.snapshotsCache[activeId.value]
  return cache ? cache.length : 0
})

// SSE 流式状态
const streaming = ref(false)
const streamResult = ref('')
const streamEpisode = ref('')
let currentEp = 1

// 润色状态
const polishing = ref(false)

// 格式化时间
function formatTime(t) {
  if (!t) return ''
  return t.substring(0, 16).replace('T', ' ')
}

function formatSnapTime(t) {
  if (!t) return '未知时间'
  // 后端返回格式: "2026-06-06T14:30:25.123" → "2026-06-06 14:30"
  return t.substring(0, 16).replace('T', ' ')
}

function getSnapPreview(content) {
  if (!content) return '(空内容)'
  return content.length > 120 ? content.substring(0, 120).replace(/\n/g, ' ') + '...' : content.replace(/\n/g, ' ')
}

const activeEpisode = computed(() => {
  if (!Array.isArray(store.scripts)) return null
  return store.scripts.find(s => s.id === activeId.value)
})

function selectEpisode(ep) {
  activeId.value = ep.id
  editText.value = ep.content || ''
  viewMode.value = 'md'
}

// ===== 版本历史 =====
async function handleOpenSnapshots() {
  if (!activeEpisode.value) {
    ElMessage.warning('请先选择一个分集')
    return
  }
  showSnapshots.value = true
  await loadSnapshots()
}

async function loadSnapshots() {
  if (!activeEpisode.value) return
  snapshots.value = await store.fetchSnapshots(activeEpisode.value.id)
}

async function handleRestore(idx) {
  if (!activeEpisode.value) return
  try {
    await ElMessageBox.confirm(
      '确定要回退到此历史版本吗？当前内容将被替换。',
      '确认回退',
      { confirmButtonText: '确定回退', cancelButtonText: '取消', type: 'warning' }
    )
    const result = await store.rollbackSnapshot(activeEpisode.value.id, idx)
    // 更新当前编辑区内容
    editText.value = result.content
    // 更新本地 scripts 列表中的 content
    const localIdx = store.scripts.findIndex(s => s.id === activeEpisode.value.id)
    if (localIdx >= 0) {
      store.scripts[localIdx].content = result.content
      store.scripts[localIdx].contentYaml = result.contentYaml
    }
    // 刷新快照列表
    await loadSnapshots()
    ElMessage.success('已回退到所选版本')
  } catch (e) {
    if (e !== 'cancel') ElMessage.error(e.message || '回退失败')
  }
}

// ===== 流式生成（标准 SSE 解析：单实例TextDecoder + stream模式） =====
async function handleStreamGenerate() {
  streaming.value = true; streamResult.value = ''; currentEp = 1
  streamEpisode.value = '共' + episodeCount.value + '集，正在生成...'
  const config = {
    totalEpisodes: episodeCount.value, episodeDuration: episodeDuration.value,
    artStyle: artStyle.value, strategy: strategy.value
  }
  for (let ep = 1; ep <= episodeCount.value; ep++) {
    if (!streaming.value) break
    streamEpisode.value = '第' + ep + '/' + episodeCount.value + '集...'
    try {
      const res = await fetch('http://localhost:6039/api/novel-script/script/generate-stream', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ projectId, episodeNum: ep, totalEpisodes: episodeCount.value, config })
      })
      if (!res.ok) { streamResult.value += '\n❌ HTTP ' + res.status; break }

      const reader = res.body.getReader()
      // 整个流只创建一次 TextDecoder — 不在循环里反复 new
      const decoder = new TextDecoder('utf-8')
      let buffer = ''

      while (true) {
        const { done, value } = await reader.read()
        if (done) {
          // 流结束，flush 解码器内部缓冲的残留字节
          buffer += decoder.decode()
          break
        }
        // 解码当前 chunk，保留不完整多字节字符在解码器内部缓冲
        buffer += decoder.decode(value, { stream: true })

        // 按 \n\n 拆分完整 SSE 事件，不完整事件留在 buffer
        const events = buffer.split('\n\n')
        buffer = events.pop() || ''

        for (const event of events) {
          if (!event.trim()) continue
          // 提取 event: 和 data: 字段
          let eventType = ''
          let eventData = ''
          for (const line of event.split('\n')) {
            if (line.startsWith('event:')) eventType = line.substring(6)
            else if (line.startsWith('data:')) {
              // SSE 标准: "data: " 有一个空格，去掉 "data:" 及可选空格
              const val = line.substring(5)
              eventData += (eventData ? '\n' : '') + (val.startsWith(' ') ? val.substring(1) : val)
            }
          }
          // 直接追加，不做任何过滤/清洗/正则替换
          if (eventType === 'start') {
            streamEpisode.value = eventData
          } else if (eventType === 'chunk') {
            streamResult.value += eventData
          } else if (eventType === 'done') {
            streamResult.value += '\n\n✅ 第' + ep + '集完成'
            currentEp++
          } else if (eventType === 'error') {
            streamResult.value += '\n❌ ' + eventData
          }
        }
      }
      // 流结束后处理 buffer 中剩余事件
      if (buffer.trim()) {
        for (const line of buffer.split('\n')) {
          if (line.startsWith('data:')) {
            const val = line.substring(5)
            streamResult.value += (val.startsWith(' ') ? val.substring(1) : val)
          }
        }
      }
    } catch(e) { streamResult.value += '\n❌ 中断: ' + e.message; break }
  }
  streamResult.value += '\n\n--- 全部完成 ---'
  await store.fetchScripts(projectId)
  streaming.value = false
}

// ===== 批量生成 =====
function startProgress(targetCount) {
  generating.value = true
  progressPct.value = 0
  progressText.value = '正在生成故事骨架...'
  elapsed.value = 0
  reviewCount.value = 0

  elapsedTimer = setInterval(() => { elapsed.value++ }, 1000)

  progressTimer = setInterval(async () => {
    try {
      const scripts = await scriptApi.list(projectId)
      const done = scripts.length
      progressPct.value = Math.round(done / targetCount * 100)
      if (done > 0) {
        progressText.value = `正在生成第 ${Math.min(done + 1, targetCount)}/${targetCount} 集...`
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
    if (displayScripts.value.length) {
      activeId.value = displayScripts.value[0].id
      editText.value = displayScripts.value[0].content || ''
    }
    progressPct.value = 100
    progressText.value = '全部完成！'
    ElMessage.success(`剧本生成完成！共 ${displayScripts.value.length} 集`)
  } catch (e) { ElMessage.error(e.message) }
  setTimeout(clearProgress, 2500)
}

// ===== 保存（自动生成版本快照） =====
async function handleSave() {
  if (!activeEpisode.value) return
  const content = viewMode.value === 'edit' ? editText.value : activeEpisode.value.content
  try {
    await store.updateScript(activeEpisode.value.id, content)
    // 刷新当前快照数量显示
    await loadSnapshots()
    ElMessage.success('保存成功（版本快照已自动生成）')
  } catch (e) { ElMessage.error(e.message) }
}

// ===== ✨ AI 智能润色 =====
async function handlePolish() {
  if (!activeEpisode.value) return

  let instruction = '优化措辞，增强对白张力，保持剧情结构不变'
  try {
    const { value } = await ElMessageBox.prompt(
      '请输入润色要求：',
      'AI 智能润色',
      { confirmButtonText: '开始润色', cancelButtonText: '取消',
        inputValue: instruction,
        inputPlaceholder: '如：让台词更有江湖气息、缩短场景描述...' }
    )
    if (value) instruction = value
  } catch { return } // 用户取消

  polishing.value = true
  try {
    const res = await fetch(`/api/novel-script/script/${activeEpisode.value.id}/polish`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ instruction })
    })
    if (!res.ok) throw new Error(await res.text() || '润色失败')
    const polished = await res.json()

    // 更新本地数据
    const idx = store.scripts.findIndex(s => s.id === activeEpisode.value.id)
    if (idx >= 0) {
      store.scripts[idx].content = polished.content
      store.scripts[idx].contentYaml = polished.contentYaml
      store.scripts[idx].status = polished.status
    }
    editText.value = polished.content
    await store.fetchSnapshots(activeEpisode.value.id)
    ElMessage.success('润色完成！可在版本历史中回退')
  } catch (e) {
    ElMessage.error(e.message || '润色失败')
  }
  polishing.value = false
}

// ===== ⌨️ 键盘快捷键 =====
useKeyboard({
  'Ctrl+s': () => handleSave(),
  'Ctrl+g': () => handleGenerate(),
  'Ctrl+1': () => { viewMode.value = 'md' },
  'Ctrl+2': () => { viewMode.value = 'yaml' },
  'Ctrl+3': () => { viewMode.value = 'edit' },
  'Escape': () => { if (showSnapshots.value) showSnapshots.value = false },
})
</script>

<style scoped>
.gen-settings { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.setting-label { font-size: 12px; color: #909399; }

/* 分集列表 */
.ep-list-header {
  display: flex; justify-content: space-between; align-items: center;
  padding: 6px 12px 10px; border-bottom: 1px solid #eee; margin-bottom: 4px;
}
.ep-title { font-weight: 500; }
.ep-meta { font-size: 11px; color: #909399; margin-top: 2px; }
.ep-time { font-size: 10px; color: #c0c4cc; margin-top: 2px; }

/* 进度条 */
.progress-bar-wrap {
  height: 8px; background: #e4e7ed; border-radius: 4px; overflow: hidden;
}
.progress-fill {
  height: 100%; border-radius: 4px;
  background: linear-gradient(90deg, #667eea, #764ba2);
  transition: width 0.5s ease;
  min-width: 2%;
}

/* 版本快照 */
.snapshot-item {
  padding: 12px; margin-bottom: 8px;
  border: 1px solid #ebeef5; border-radius: 8px;
  background: #fafafa; transition: all .15s;
}
.snapshot-item:hover { border-color: #667eea; background: #f5f7ff; }
.snapshot-header {
  display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px;
}
.snapshot-time { font-size: 13px; font-weight: 500; color: #303133; }
.snapshot-preview {
  font-size: 12px; color: #909399; line-height: 1.6;
  max-height: 40px; overflow: hidden; margin-bottom: 8px;
  font-family: 'Microsoft YaHei', 'Source Han Sans SC', 'PingFang SC', sans-serif;
}
.snapshot-actions { display: flex; justify-content: flex-end; }
</style>
