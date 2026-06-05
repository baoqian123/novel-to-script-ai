<template>
  <div class="fade-in">
    <div class="card">
      <div class="card-header">
        <h3>📁 我的项目</h3>
        <el-button type="primary" @click="showCreate = true">
          <el-icon><Plus /></el-icon> 新建项目
        </el-button>
      </div>

      <div v-if="!store.projects.length" class="empty-state">
        <div class="icon">📭</div>
        <p>还没有项目，点击右上角创建第一个</p>
      </div>

      <el-table v-else :data="store.projects" stripe highlight-current-row
        @row-click="enterProject" style="cursor:pointer" v-loading="store.loading.projects">
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="name" label="项目名称" />
        <el-table-column prop="novelType" label="类型" width="80" />
        <el-table-column prop="artStyle" label="风格" width="120" />
        <el-table-column label="状态" width="130">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status==='script_generated'?'success':row.status==='event_extracted'?'warning':'info'">
              {{ row.status === 'script_generated' ? '剧本已生成' : row.status === 'event_extracted' ? '事件已提取' : '草稿' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="totalChapters" label="章节数" width="80" />
        <el-table-column prop="createTime" label="创建时间" width="170" />
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button size="small" @click.stop="enterProject(row)">进入</el-button>
            <el-button size="small" type="danger" @click.stop="handleDelete(row.id)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 新建项目对话框 -->
    <el-dialog v-model="showCreate" title="新建项目" width="500px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="项目名称"><el-input v-model="form.name" placeholder="如：剑来" /></el-form-item>
        <el-form-item label="小说类型">
          <el-select v-model="form.novelType">
            <el-option v-for="t in ['玄幻','都市','言情','悬疑','科幻','历史','武侠','轻小说']" :key="t" :label="t" :value="t" />
          </el-select>
        </el-form-item>
        <el-form-item label="目标风格"><el-input v-model="form.artStyle" placeholder="如：竖屏短剧 / 横屏网剧" /></el-form-item>
        <el-form-item label="简介"><el-input v-model="form.intro" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreate = false">取消</el-button>
        <el-button type="primary" @click="handleCreate">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useProjectStore } from '@/stores/project'
import { ElMessage, ElMessageBox } from 'element-plus'

const router = useRouter()
const store = useProjectStore()
const showCreate = ref(false)
const form = reactive({ name: '', novelType: '玄幻', artStyle: '竖屏短剧', intro: '' })

store.fetchProjects()

function enterProject(row) { router.push(`/project/${row.id}/dashboard`) }

async function handleCreate() {
  try {
    await store.createProject({ ...form })
    ElMessage.success('项目创建成功')
    showCreate.value = false
    form.name = ''; form.intro = ''
  } catch (e) { ElMessage.error(e.message) }
}

async function handleDelete(id) {
  try {
    await ElMessageBox.confirm('确认删除此项目？', '警告', { type: 'warning' })
    await store.deleteProject(id)
    ElMessage.success('已删除')
  } catch (e) { if (e !== 'cancel') ElMessage.error(e.message) }
}
</script>
