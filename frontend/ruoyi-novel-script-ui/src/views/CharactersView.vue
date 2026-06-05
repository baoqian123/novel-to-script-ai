<template>
  <div class="fade-in">
    <div class="card">
      <div class="card-header">
        <h3>👤 角色卡片</h3>
        <el-button type="primary" @click="handleExtract" :loading="store.loading.characters">
          🤖 AI 提取角色
        </el-button>
      </div>

      <div v-if="!store.characters.length" class="empty-state">
        <div class="icon">👥</div>
        <p>还没有角色信息，点击右上角让 AI 自动从章节中识别角色</p>
        <p style="font-size:12px;color:#c0c4cc;margin-top:4px">需要先完成事件提取才能提取角色</p>
      </div>

      <div v-else class="char-grid">
        <div class="char-card" v-for="c in store.characters" :key="c.id" :class="c.roleType">
          <div class="char-name">{{ c.name }}</div>
          <div class="char-type">
            <el-tag :type="c.roleType === 'protagonist' ? 'danger' : c.roleType === 'antagonist' ? '' : 'info'" size="small">
              {{ c.roleType === 'protagonist' ? '🌟 主角' : c.roleType === 'antagonist' ? '💀 反派' : '👤 配角' }}
            </el-tag>
            <span style="margin-left:6px;font-size:11px">
              {{ c.gender === 'male' ? '男' : c.gender === 'female' ? '女' : '?' }} · {{ c.ageDesc || '未知年龄' }}
            </span>
          </div>
          <div class="char-detail">
            <div><b>外貌：</b>{{ c.appearance || '暂无描述' }}</div>
            <div style="margin-top:4px"><b>性格：</b>{{ c.personality || '暂无描述' }}</div>
          </div>
          <div class="char-prompt" v-if="c.promptEn" :title="'AI 生图提示词'">
            🎨 {{ c.promptEn }}
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { useProjectStore } from '@/stores/project'
import { ElMessage } from 'element-plus'

const route = useRoute()
const store = useProjectStore()
const projectId = Number(route.params.id)

onMounted(() => store.fetchCharacters(projectId))

async function handleExtract() {
  try {
    await store.extractCharacters(projectId)
    ElMessage.success('角色提取完成')
  } catch (e) { ElMessage.error(e.message) }
}
</script>
