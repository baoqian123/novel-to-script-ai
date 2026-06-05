<template>
  <div class="fade-in">
    <div class="stat-row">
      <div class="stat-card primary"><div class="value">{{ stats.chapterCount || 0 }}</div><div class="label">章节总数</div></div>
      <div class="stat-card success"><div class="value">{{ stats.eventExtracted || 0 }}</div><div class="label">事件已提取</div></div>
      <div class="stat-card warning"><div class="value">{{ stats.characterCount || 0 }}</div><div class="label">角色总数</div></div>
      <div class="stat-card primary"><div class="value">{{ stats.scriptCount || 0 }}</div><div class="label">剧本集数</div></div>
    </div>

    <div class="card">
      <div class="card-header"><h3>📊 字数量化</h3></div>
      <div class="stat-row">
        <div class="stat-card"><div class="value" style="color:#303133">{{ (stats.totalSourceWords || 0).toLocaleString() }}</div><div class="label">原著总字数</div></div>
        <div class="stat-card primary"><div class="value">{{ (stats.totalScriptWords || 0).toLocaleString() }}</div><div class="label">AI 生成总字数</div></div>
        <div class="stat-card success"><div class="value">{{ stats.totalFixes || 0 }}</div><div class="label">AI 自动修正次数</div></div>
        <div class="stat-card warning"><div class="value">{{ stats.scriptCount ? Math.round(stats.totalScriptWords / stats.scriptCount).toLocaleString() : 0 }}</div><div class="label">平均每集字数</div></div>
      </div>
    </div>

    <div class="card">
      <div class="card-header"><h3>📈 每集字数分布</h3></div>
      <div v-if="stats.epChart?.length" class="bar-chart">
        <div class="bar-item" v-for="ep in stats.epChart" :key="ep.name">
          <div class="bar-label">{{ ep.name }}</div>
          <div class="bar-track">
            <div class="bar-fill" :style="{width: (ep.words / maxWords * 100) + '%'}">
              <span class="bar-val">{{ ep.words.toLocaleString() }}字</span>
            </div>
          </div>
          <span v-if="ep.fixes > 0" class="bar-fix">🔧×{{ ep.fixes }}</span>
        </div>
      </div>
      <div v-else class="empty-state"><p>暂无数据</p></div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const pid = Number(route.params.id)
const stats = ref({})

const maxWords = computed(() => {
  if (!stats.value.epChart?.length) return 1
  return Math.max(...stats.value.epChart.map(e => e.words), 1)
})

onMounted(async () => {
  try {
    const res = await fetch(`/api/novel-script/stats/${pid}`)
    stats.value = await res.json()
  } catch (e) {}
})
</script>

<style scoped>
.bar-chart { padding: 12px 0; }
.bar-item { display: flex; align-items: center; gap: 12px; margin: 8px 0; }
.bar-label { width: 100px; font-size: 13px; text-align: right; flex-shrink: 0; }
.bar-track { flex: 1; height: 28px; background: #f0f2f5; border-radius: 6px; overflow: hidden; }
.bar-fill { height: 100%; background: linear-gradient(90deg, #667eea, #764ba2); border-radius: 6px; display: flex; align-items: center; padding-left: 8px; min-width: 60px; transition: width .5s; }
.bar-val { color: #fff; font-size: 11px; white-space: nowrap; }
.bar-fix { font-size: 12px; color: #67c23a; width: 60px; }
</style>
