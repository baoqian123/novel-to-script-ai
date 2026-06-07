<template>
  <div class="fade-in">
    <div class="card">
      <div class="card-header">
        <h3>📖 章节管理</h3>
        <div class="action-group">
          <el-button @click="refresh">🔄 刷新</el-button>
          <el-button type="success" @click="handleExtract" :loading="store.loading.extracting">
            🔍 批量提取事件
          </el-button>
          <el-button type="primary" @click="showBatch = true">📥 批量导入</el-button>
          <el-button @click="showAdd = true">+ 添加章节</el-button>
        </div>
      </div>

      <!-- 进度条 -->
      <div class="progress-wrap" v-if="store.chapters.length">
        <div class="progress-info">
          <span>事件提取进度</span>
          <span>{{ store.extractedChapters.length }} / {{ store.chapters.length }}</span>
        </div>
        <div class="progress-bar">
          <div class="fill" :style="{ width: store.eventProgress + '%' }"></div>
        </div>
      </div>

      <div v-if="!store.chapters.length" class="empty-state">
        <div class="icon">📭</div>
        <p>还没有章节，点击右上角添加或批量导入</p>
      </div>

      <el-table v-else :data="store.chapters" max-height="480" stripe v-loading="store.loading.chapters">
        <el-table-column prop="chapterIndex" label="序号" width="65" />
        <el-table-column prop="chapterTitle" label="标题" width="200" />
        <el-table-column prop="charCount" label="字数" width="80" />
        <el-table-column label="事件状态" width="110">
          <template #default="{ row }">
            <el-tag :type="row.eventState === 1 ? 'success' : row.eventState === -1 ? 'danger' : 'info'" size="small">
              {{ row.eventState === 1 ? '✅ 已完成' : row.eventState === -1 ? '❌ 失败' : '⏳ 待提取' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="事件摘要" min-width="300">
          <template #default="{ row }">
            <span v-if="row.eventData" style="font-size:12px;color:#606266">{{ row.eventData }}</span>
            <span v-else class="text-muted">--</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80" fixed="right">
          <template #default="{ row }">
            <el-button size="small" @click="viewChapter(row)">查看</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 添加章节 -->
    <el-dialog v-model="showAdd" title="添加章节" width="750px">
      <el-form :model="addForm" label-width="80px">
        <el-form-item label="章节标题">
          <el-input v-model="addForm.title" placeholder="如：第一章 穿越重生" />
        </el-form-item>
        <el-form-item label="章节内容">
          <el-input v-model="addForm.content" type="textarea" :rows="16" placeholder="粘贴章节正文..." />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showAdd = false">取消</el-button>
        <el-button type="primary" @click="handleAddChapter">添加</el-button>
      </template>
    </el-dialog>

    <!-- 批量导入 -->
    <el-dialog v-model="showBatch" title="批量导入章节" width="750px">
      <el-alert
        title="格式说明：章节标题独占一行 + 正文换行 + === 分隔不同章节"
        type="info" :closable="false" style="margin-bottom:12px"
      />
      <el-input v-model="batchContent" type="textarea" :rows="16"
        placeholder="第一章 穿越&#10;&#10;正文内容第一段...&#10;正文内容第二段...&#10;&#10;===&#10;&#10;第二章 觉醒&#10;&#10;正文内容...&#10;&#10;==="
      />
      <template #footer>
        <el-button @click="showBatch = false">取消</el-button>
        <el-button type="primary" @click="handleBatchImport">导入</el-button>
      </template>
    </el-dialog>

    <!-- 章节详情（含角色锚点） -->
    <el-dialog v-model="showDetail" :title="viewingChapter?.chapterTitle" width="800px">
      <div v-if="charMentions.length" style="margin-bottom:8px;display:flex;gap:6px;flex-wrap:wrap">
        <span style="font-size:12px;color:#909399">👤 本章提及:</span>
        <el-tag v-for="c in charMentions" :key="c" size="small" type="info" @click="$router.push(`/project/${projectId}/characters`)" style="cursor:pointer">
          {{ c }}
        </el-tag>
      </div>
      <div style="max-height:500px;overflow-y:auto;font-size:14px;line-height:2;white-space:pre-wrap" v-html="highlightChars(viewingChapter?.chapterContent || '')"></div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useProjectStore } from '@/stores/project'
import { ElMessage } from 'element-plus'

const route = useRoute()
const router = useRouter()
const store = useProjectStore()
const projectId = Number(route.params.id)

const showAdd = ref(false)
const showBatch = ref(false)
const showDetail = ref(false)
const viewingChapter = ref(null)
const batchContent = ref('')
const addForm = reactive({ title: '', content: '' })

function refresh() { store.fetchChapters(projectId) }

async function handleAddChapter() {
  try {
    await store.importChapters(projectId, [{ title: addForm.title, content: addForm.content }])
    ElMessage.success('添加成功')
    showAdd.value = false
    addForm.title = ''; addForm.content = ''
  } catch (e) { ElMessage.error(e.message) }
}

async function handleBatchImport() {
  const blocks = batchContent.value.split(/={3,}/).filter(b => b.trim())
  const chapters = blocks.map(b => {
    const lines = b.trim().split('\n')
    const title = lines[0].trim()
    const content = lines.slice(1).join('\n').trim()
    return { title: title || '未命名', content }
  }).filter(c => c.content)

  if (!chapters.length) { ElMessage.warning('未解析到有效章节，请检查格式'); return }

  try {
    await store.importChapters(projectId, chapters)
    ElMessage.success(`成功导入 ${chapters.length} 章`)
    showBatch.value = false; batchContent.value = ''
  } catch (e) { ElMessage.error(e.message) }
}

const extractProgress = ref(0)
const extractProgressText = ref('')

async function handleExtract() {
  try {
    extractProgress.value = 5
    extractProgressText.value = '正在提交提取任务...'
    await store.extractEvents(projectId, null)
    // 轮询进度
    const poll = setInterval(async () => {
      const { progress, completed, total } = await store.fetchEventProgress(projectId)
      extractProgress.value = progress
      extractProgressText.value = `已提取 ${completed}/${total} 章`
      if (progress >= 100) { clearInterval(poll); extractProgressText.value = '提取完成！' }
    }, 2000)
  } catch (e) { ElMessage.error(e.message) }
}

async function viewChapter(ch) {
  viewingChapter.value = ch; showDetail.value = true
  if (!store.characters.length) await store.fetchCharacters(projectId)
}
const charMentions = computed(() => {
  if (!viewingChapter.value?.chapterContent || !store.characters.length) return []
  return store.characters.filter(c => viewingChapter.value.chapterContent.includes(c.name)).map(c => c.name)
})
function highlightChars(text) {
  let html = text.replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;')
  store.characters.forEach(c => {
    if (c.name && text.includes(c.name))
      html = html.replace(new RegExp(c.name, 'g'), `<mark style="background:#fff3cd;padding:0 2px;border-radius:2px">${c.name}</mark>`)
  })
  return html.replace(/\n/g, '<br>')
}
</script>

<style scoped>
.action-group { display: flex; gap: 8px; }
</style>
