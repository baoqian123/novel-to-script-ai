import axios from 'axios'

const http = axios.create({
  baseURL: '/api/novel-script',
  timeout: 300000,  // 剧本生成可能较慢
  headers: { 'Content-Type': 'application/json' }
})

// 响应拦截：统一解包 + 错误处理
http.interceptors.response.use(
  res => res.data,
  err => {
    const msg = err.response?.data?.msg || err.message || '请求失败'
    return Promise.reject(new Error(msg))
  }
)

// ===== 项目 API =====
export const projectApi = {
  list: () => http.get('/project/list'),
  get: (id) => http.get(`/project/${id}`),
  create: (data) => http.post('/project', data),
  update: (id, data) => http.put(`/project/${id}`, data),
  delete: (id) => http.delete(`/project/${id}`)
}

// ===== 章节 API =====
export const chapterApi = {
  list: (projectId) => http.get(`/novel/list/${projectId}`),
  importChapters: (projectId, chapters) => http.post('/novel/import', { projectId, chapters }),
  extractEvents: (projectId, chapterIds) => http.post('/novel/extract-events', { projectId, chapterIds }),
  eventProgress: (projectId) => http.get(`/novel/event-progress/${projectId}`),
  eventProgress: (projectId) => http.get(`/novel/event-progress/${projectId}`)
}

// ===== 角色 API =====
export const characterApi = {
  list: (projectId) => http.get(`/character/list/${projectId}`),
  extract: (projectId) => http.post('/script/extract-characters', { projectId })
}

// ===== 剧本 API =====
export const scriptApi = {
  list: (projectId) => http.get(`/script/list/${projectId}`),
  get: (id) => http.get(`/script/${id}`),
  generate: (projectId, episodeCount, config) => http.post('/script/generate', {
    projectId, episodeCount, config
  }),
  update: (id, content) => http.put(`/script/${id}`, { content }),
  exportYaml: (projectId) => http.get(`/script/export-yaml/${projectId}`),
  exportText: (projectId) => http.get(`/script/export-text/${projectId}`, { responseType: 'text' }),
  // 版本快照
  getSnapshots: (scriptId) => http.get(`/script/${scriptId}/snapshots`),
  rollbackSnapshot: (scriptId, index) => http.post(`/script/${scriptId}/rollback/${index}`),
  // 润色 + 字幕导出
  polish: (scriptId, instruction) => http.post(`/script/${scriptId}/polish`, { instruction }),
  exportSrt: (projectId) => http.get(`/script/export-srt/${projectId}`, { responseType: 'text' })
}

// ===== 工作流 API =====
export const workflowApi = {
  run: (projectId, episodeCount, config) => http.post('/workflow/run', { projectId, episodeCount, config })
}
