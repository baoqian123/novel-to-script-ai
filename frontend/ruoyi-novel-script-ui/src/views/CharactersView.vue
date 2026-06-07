<template>
  <div class="fade-in">
    <!-- 角色关系图谱 -->
    <div class="card" v-if="store.characters.length >= 2">
      <div class="card-header">
        <h3>🕸️ 角色关系图谱</h3>
        <div style="display:flex;gap:8px;align-items:center">
          <span style="font-size:11px;color:#909399">连线粗细 = 互动频率</span>
          <el-button size="small" @click="initGraph">🔄 刷新</el-button>
        </div>
      </div>
      <div class="graph-container">
        <canvas ref="graphCanvas" :width="canvasW" :height="400" style="width:100%;height:400px"></canvas>
      </div>
    </div>

    <!-- 角色卡片 -->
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
        <div class="char-card" v-for="c in store.characters" :key="c.id" :class="c.roleType" @mouseenter="highlightNode(c.id)" @mouseleave="highlightNode(null)">
          <div class="char-name">
            <span class="char-dot" :style="{background: nodeColor(c.roleType)}"></span>
            {{ c.name }}
          </div>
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
            <div v-if="relations[c.id]" style="margin-top:4px;font-size:11px;color:#667eea">
              🔗 关联: {{ relations[c.id].join('、') }}
            </div>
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
import { ref, reactive, onMounted, nextTick, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useProjectStore } from '@/stores/project'
import { ElMessage } from 'element-plus'

const route = useRoute()
const store = useProjectStore()
const projectId = Number(route.params.id)

const graphCanvas = ref(null)
const canvasW = ref(900)
const relations = reactive({})

// 力导向图数据
let nodes = []
let edges = []
let animFrame = null

function nodeColor(type) {
  return type === 'protagonist' ? '#f56c6c' : type === 'antagonist' ? '#303133' : '#667eea'
}

async function handleExtract() {
  try {
    await store.extractCharacters(projectId)
    ElMessage.success('角色提取完成')
    await nextTick()
    initGraph()
  } catch (e) { ElMessage.error(e.message) }
}

onMounted(async () => {
  await store.fetchCharacters(projectId)
  await nextTick()
  initGraph()
})

watch(() => store.characters.length, async () => {
  await nextTick()
  initGraph()
})

function initGraph() {
  const chars = store.characters
  if (chars.length < 2) return
  if (animFrame) cancelAnimationFrame(animFrame)

  // 构建节点
  nodes = chars.map((c, i) => ({
    id: c.id,
    label: c.name,
    type: c.roleType || 'supporting',
    x: Math.random() * 800 + 50,
    y: Math.random() * 300 + 50,
    vx: 0, vy: 0
  }))

  // 基于角色描述共现构建边（简化：角色间如果有角色名互相出现在对方描述中则建立连线）
  edges = []
  for (let i = 0; i < chars.length; i++) {
    for (let j = i + 1; j < chars.length; j++) {
      let weight = 0
      // 检查角色 i 的描述中是否提到角色 j
      const ci = chars[i]
      const cj = chars[j]
      const ciText = (ci.appearance || '') + (ci.personality || '')
      const cjText = (cj.appearance || '') + (cj.personality || '')

      if (cj.name && ciText.includes(cj.name)) weight += 3
      if (ci.name && cjText.includes(ci.name)) weight += 3
      // 同一角色类型 +1
      if (ci.roleType === cj.roleType) weight += 1
      // 主角和反派必定高频互动
      if ((ci.roleType === 'protagonist' && cj.roleType === 'antagonist') ||
          (ci.roleType === 'antagonist' && cj.roleType === 'protagonist')) weight += 5

      if (weight > 0) {
        edges.push({ source: i, target: j, weight: Math.min(weight, 8) })
      }
    }
  }

  // 记录角色关联关系
  const relMap = {}
  edges.forEach(e => {
    const a = chars[e.source].name, b = chars[e.target].name
    if (!relMap[chars[e.source].id]) relMap[chars[e.source].id] = []
    if (!relMap[chars[e.target].id]) relMap[chars[e.target].id] = []
    if (!relMap[chars[e.source].id].includes(b)) relMap[chars[e.source].id].push(b)
    if (!relMap[chars[e.target].id].includes(a)) relMap[chars[e.target].id].push(a)
  })
  Object.keys(relMap).forEach(k => { relations[k] = relMap[k] })

  renderGraph()
}

function renderGraph() {
  const canvas = graphCanvas.value
  if (!canvas) return
  const ctx = canvas.getContext('2d')
  canvasW.value = canvas.parentElement?.clientWidth || 900

  // 力导向模拟
  const centerX = canvasW.value / 2
  const centerY = 200
  const repulsion = 3000
  const attraction = 0.005
  const damping = 0.9

  function simulate() {
    // 排斥力
    for (let i = 0; i < nodes.length; i++) {
      for (let j = i + 1; j < nodes.length; j++) {
        const dx = nodes[i].x - nodes[j].x
        const dy = nodes[i].y - nodes[j].y
        const dist = Math.max(Math.sqrt(dx * dx + dy * dy), 10)
        const force = repulsion / (dist * dist)
        const fx = dx / dist * force
        const fy = dy / dist * force
        nodes[i].vx += fx; nodes[i].vy += fy
        nodes[j].vx -= fx; nodes[j].vy -= fy
      }
    }

    // 吸引力（边）
    for (const edge of edges) {
      const s = nodes[edge.source], t = nodes[edge.target]
      const dx = t.x - s.x, dy = t.y - s.y
      const dist = Math.max(Math.sqrt(dx * dx + dy * dy), 1)
      const force = dist * attraction * edge.weight
      const fx = dx / dist * force, fy = dy / dist * force
      s.vx += fx; s.vy += fy
      t.vx -= fx; t.vy -= fy
    }

    // 中心引力
    for (const n of nodes) {
      n.vx += (centerX - n.x) * 0.001
      n.vy += (centerY - n.y) * 0.001
      n.vx *= damping; n.vy *= damping
      n.x += n.vx; n.y += n.vy
      // 边界约束
      n.x = Math.max(30, Math.min(canvasW.value - 30, n.x))
      n.y = Math.max(20, Math.min(380, n.y))
    }
  }

  function draw() {
    ctx.clearRect(0, 0, canvasW.value, 400)
    // 边
    for (const edge of edges) {
      const s = nodes[edge.source], t = nodes[edge.target]
      ctx.beginPath()
      ctx.moveTo(s.x, s.y)
      ctx.lineTo(t.x, t.y)
      ctx.strokeStyle = `rgba(102, 126, 234, ${0.15 + edge.weight * 0.08})`
      ctx.lineWidth = edge.weight * 0.8
      ctx.stroke()
    }
    // 节点
    for (const n of nodes) {
      ctx.beginPath()
      ctx.arc(n.x, n.y, 14 + (n.type === 'protagonist' || n.type === 'antagonist' ? 4 : 0), 0, Math.PI * 2)
      ctx.fillStyle = nodeColor(n.type)
      ctx.fill()
      ctx.strokeStyle = '#fff'
      ctx.lineWidth = 2
      ctx.stroke()
      // 标签
      ctx.font = '12px "Microsoft YaHei","PingFang SC",sans-serif'
      ctx.fillStyle = '#303133'
      ctx.textAlign = 'center'
      ctx.fillText(n.label, n.x, n.y - 22)
    }
  }

  // 运行模拟
  let iterations = 0
  function tick() {
    simulate()
    draw()
    iterations++
    if (iterations < 200) {
      animFrame = requestAnimationFrame(tick)
    }
  }
  tick()
}

function highlightNode(charId) {
  // 卡片 hover 时高亮图中对应节点（简化实现：重新绘制高亮）
  const canvas = graphCanvas.value
  if (!canvas || !nodes.length) return
  // 不做复杂重绘，关系已在卡片上以文字显示
}
</script>

<style scoped>
.graph-container {
  background: #fafbfc; border-radius: 8px; overflow: hidden;
  border: 1px solid #ebeef5;
}
.char-dot {
  display: inline-block; width: 8px; height: 8px; border-radius: 50%; margin-right: 4px;
}
</style>
