import { defineStore } from 'pinia'
import { projectApi, chapterApi, scriptApi, characterApi } from '@/api'

export const useProjectStore = defineStore('project', {
  state: () => ({
    projects: [],
    currentProject: null,
    chapters: [],
    characters: [],
    scripts: [],
    // 版本快照缓存: { [scriptId]: [{time, content}, ...] }
    snapshotsCache: {},
    loading: {
      projects: false,
      chapters: false,
      characters: false,
      scripts: false,
      extracting: false,
      generating: false
    }
  }),

  getters: {
    // 事件提取进度
    eventProgress(state) {
      const total = state.chapters.length
      if (!total) return 0
      const done = state.chapters.filter(c => c.eventState === 1).length
      return Math.round(done / total * 100)
    },
    extractedChapters(state) {
      return state.chapters.filter(c => c.eventState === 1)
    },
    // 工作流步骤
    workflowStep(state) {
      if (state.scripts.length > 0) return 4
      if (state.chapters.some(c => c.eventState === 1)) return 2
      if (state.chapters.length > 0) return 1
      return 0
    },
    /**
     * 去重 + 排序后的分集列表
     * 规则：同 episodeNum 只保留最新一条（createTime 最大），整体按 createTime 倒序
     */
    dedupedScripts(state) {
      if (!Array.isArray(state.scripts)) return []
      const seen = new Map()
      // 先按 createTime 倒序排列，确保最新在前
      const sorted = [...state.scripts].sort((a, b) => {
        const ta = a.createTime ? new Date(a.createTime).getTime() : 0
        const tb = b.createTime ? new Date(b.createTime).getTime() : 0
        return tb - ta // 倒序：最新在前
      })
      // 遍历去重：同 episodeNum 只保留首次出现的（即最新的）
      return sorted.filter(s => {
        const ep = s.episodeNum
        if (seen.has(ep)) return false
        seen.set(ep, true)
        return true
      })
    }
  },

  actions: {
    // 项目
    async fetchProjects() {
      this.loading.projects = true
      try { this.projects = await projectApi.list() }
      finally { this.loading.projects = false }
    },
    async fetchProject(id) {
      this.currentProject = await projectApi.get(id)
    },
    async createProject(data) {
      await projectApi.create(data)
      await this.fetchProjects()
    },
    async deleteProject(id) {
      await projectApi.delete(id)
      if (this.currentProject?.id === id) this.currentProject = null
      await this.fetchProjects()
    },

    // 章节
    async fetchChapters(projectId) {
      this.loading.chapters = true
      try { this.chapters = await chapterApi.list(projectId) }
      finally { this.loading.chapters = false }
    },
    async importChapters(projectId, chapters) {
      await chapterApi.importChapters(projectId, chapters)
      await this.fetchChapters(projectId)
      await this.fetchProject(projectId)
    },
    async fetchEventProgress(projectId) { return await chapterApi.eventProgress(projectId) },
    async extractEvents(projectId, chapterIds) {
      this.loading.extracting = true
      try {
        await chapterApi.extractEvents(projectId, chapterIds)
        // 轮询进度
        let retry = 0
        while (retry < 60) {
          await new Promise(r => setTimeout(r, 2000))
          await this.fetchChapters(projectId)
          // 用 getter 检查进度（Pinia 中 this.xxx 访问 getter）
          if (this.eventProgress >= 100) break
          retry++
        }
        await this.fetchProject(projectId)
      } finally { this.loading.extracting = false }
    },

    // 角色
    async fetchCharacters(projectId) {
      this.loading.characters = true
      try { this.characters = await characterApi.list(projectId) }
      finally { this.loading.characters = false }
    },
    async extractCharacters(projectId) {
      this.loading.characters = true
      try {
        await characterApi.extract(projectId)
        await this.fetchCharacters(projectId)
      }
      finally { this.loading.characters = false }
    },

    // 剧本
    async fetchScripts(projectId) {
      this.loading.scripts = true
      try {
        const result = await scriptApi.list(projectId)
        this.scripts = Array.isArray(result) ? result : []
      } catch { this.scripts = [] }
      finally { this.loading.scripts = false }
    },
    async generateScript(projectId, episodeCount, config) {
      this.loading.generating = true
      try {
        const result = await scriptApi.generate(projectId, episodeCount, config)
        this.scripts = Array.isArray(result) ? result : (this.scripts || [])
        await this.fetchProject(projectId)
      } catch { /* scripts保持原值 */ }
      finally { this.loading.generating = false }
    },
    async updateScript(id, content) {
      const result = await scriptApi.update(id, content)
      const idx = this.scripts.findIndex(s => s.id === id)
      if (idx >= 0) {
        this.scripts[idx].content = content
        this.scripts[idx].contentYaml = result.contentYaml
        this.scripts[idx].status = result.status
      }
      // 保存后刷新快照缓存
      await this.fetchSnapshots(id)
    },

    // 版本快照
    async fetchSnapshots(scriptId) {
      try {
        const snaps = await scriptApi.getSnapshots(scriptId)
        this.snapshotsCache[scriptId] = snaps || []
        return this.snapshotsCache[scriptId]
      } catch {
        this.snapshotsCache[scriptId] = []
        return []
      }
    },
    async rollbackSnapshot(scriptId, index) {
      const result = await scriptApi.rollbackSnapshot(scriptId, index)
      const idx = this.scripts.findIndex(s => s.id === scriptId)
      if (idx >= 0) {
        this.scripts[idx].content = result.content
        this.scripts[idx].contentYaml = result.contentYaml
        this.scripts[idx].status = result.status
      }
      await this.fetchSnapshots(scriptId)
      return result
    }
  }
})
