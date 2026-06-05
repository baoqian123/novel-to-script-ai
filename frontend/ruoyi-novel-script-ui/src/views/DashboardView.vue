<template>
  <div class="fade-in" v-loading="!store.currentProject">
    <template v-if="store.currentProject">
      <!-- 统计卡片 -->
      <div class="stat-row">
        <div class="stat-card primary">
          <div class="value">{{ store.currentProject.totalChapters || 0 }}</div>
          <div class="label">章节总数</div>
        </div>
        <div class="stat-card success">
          <div class="value">{{ store.chapters.filter(c => c.eventState === 1).length }}</div>
          <div class="label">事件已提取</div>
        </div>
        <div class="stat-card warning">
          <div class="value">{{ store.characters.length }}</div>
          <div class="label">已识别角色</div>
        </div>
        <div class="stat-card" :class="store.scripts.length ? 'primary' : ''">
          <div class="value">{{ store.scripts.length }}</div>
          <div class="label">剧本集数</div>
        </div>
      </div>

      <!-- 项目信息 -->
      <div class="card">
        <div class="card-header">
          <h3>📋 项目信息</h3>
          <el-button size="small" @click="showEdit = true">编辑</el-button>
        </div>
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="项目名称">{{ store.currentProject.name }}</el-descriptions-item>
          <el-descriptions-item label="小说类型">{{ store.currentProject.novelType }}</el-descriptions-item>
          <el-descriptions-item label="目标风格">{{ store.currentProject.artStyle }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="store.currentProject.status==='script_generated'?'success':'warning'" size="small">
              {{ store.currentProject.status === 'script_generated' ? '剧本已生成' : store.currentProject.status === 'event_extracted' ? '事件已提取' : '草稿' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ store.currentProject.createTime }}</el-descriptions-item>
          <el-descriptions-item label="更新时间">{{ store.currentProject.updateTime }}</el-descriptions-item>
          <el-descriptions-item label="简介" :span="2">{{ store.currentProject.intro || '暂无简介' }}</el-descriptions-item>
        </el-descriptions>
      </div>

      <!-- 工作流指引 -->
      <div class="card">
        <div class="card-header"><h3>🚀 改编工作流</h3></div>
        <el-steps :active="store.workflowStep" align-center finish-status="success">
          <el-step title="导入章节" description="粘贴小说原文" />
          <el-step title="提取事件" description="AI 分析每章事件" />
          <el-step title="识别角色" description="提取角色信息卡" />
          <el-step title="生成剧本" description="AI 自动编写" />
        </el-steps>
        <div style="text-align:center;margin-top:24px;display:flex;gap:12px;justify-content:center">
          <el-button type="primary" size="large" @click="$router.push(`/project/${$route.params.id}/chapters`)">
            开始工作 →
          </el-button>
          <el-button type="success" size="large" @click="handleWorkflow" :loading="running">
            🚀 一键全流程
          </el-button>
        </div>
      </div>
    </template>

    <el-dialog v-model="showEdit" title="编辑项目" width="500px">
      <el-form :model="editForm" label-width="80px">
        <el-form-item label="项目名称"><el-input v-model="editForm.name" /></el-form-item>
        <el-form-item label="目标风格"><el-input v-model="editForm.artStyle" /></el-form-item>
        <el-form-item label="简介"><el-input v-model="editForm.intro" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showEdit = false">取消</el-button>
        <el-button type="primary" @click="handleUpdate">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useProjectStore } from '@/stores/project'
import { projectApi, workflowApi } from '@/api'
import { ElMessage } from 'element-plus'

const router = useRouter()
const store = useProjectStore()
const showEdit = ref(false)
const running = ref(false)
const editForm = reactive({ name: '', artStyle: '', intro: '' })

// 初始化编辑表单
const p = store.currentProject
if (p) Object.assign(editForm, { name: p.name, artStyle: p.artStyle, intro: p.intro })

async function handleWorkflow() {
  running.value = true
  try {
    await workflowApi.run(store.currentProject.id, 3, {
      totalEpisodes: 3, episodeDuration: 120, artStyle: '竖屏短剧', strategy: 'default'
    })
    ElMessage.success('全流程完成！已自动生成3集剧本')
    await Promise.all([store.fetchScripts(store.currentProject.id), store.fetchProject(store.currentProject.id)])
    router.push(`/project/${store.currentProject.id}/script`)
  } catch (e) { ElMessage.error(e.message) }
  running.value = false
}

async function handleUpdate() {
  try {
    await projectApi.update(store.currentProject.id, editForm)
    ElMessage.success('已更新')
    showEdit.value = false
    await store.fetchProject(store.currentProject.id)
  } catch (e) { ElMessage.error(e.message) }
}
</script>
