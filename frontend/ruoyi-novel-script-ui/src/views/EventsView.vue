<template>
  <div class="fade-in">
    <div class="card">
      <div class="card-header">
        <h3>🔗 章节事件图谱</h3>
        <el-button @click="store.fetchChapters(projectId)">🔄 刷新</el-button>
      </div>

      <div v-if="!store.extractedChapters.length" class="empty-state">
        <div class="icon">🔍</div>
        <p>还没有提取事件</p>
        <el-button type="primary" @click="$router.push(`/project/${projectId}/chapters`)" style="margin-top:12px">
          去章节管理 → 提取事件
        </el-button>
      </div>

      <el-timeline v-else>
        <el-timeline-item
          v-for="ch in store.extractedChapters"
          :key="ch.id"
          :timestamp="'第' + ch.chapterIndex + '章 · ' + ch.chapterTitle"
          placement="top"
          color="#667eea"
        >
          <el-card shadow="hover" class="event-card">
            <p class="event-line">{{ ch.eventData }}</p>
          </el-card>
        </el-timeline-item>
      </el-timeline>
    </div>
  </div>
</template>

<script setup>
import { useRoute } from 'vue-router'
import { useProjectStore } from '@/stores/project'
import { computed } from 'vue'

const route = useRoute()
const store = useProjectStore()
const projectId = Number(route.params.id)
</script>

<style scoped>
.event-card { margin-bottom: 4px; }
.event-line { font-size: 13px; line-height: 1.8; color: #606266; }
</style>
