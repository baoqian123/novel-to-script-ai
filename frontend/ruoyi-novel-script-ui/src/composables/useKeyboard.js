import { onMounted, onBeforeUnmount } from 'vue'

/**
 * 全局键盘快捷键 composable
 * 用法: useKeyboard({ 'Ctrl+s': () => save(), 'Escape': () => close() })
 */
export function useKeyboard(shortcuts = {}) {
  function handler(e) {
    // 在输入框内时不触发快捷键（除非是 Escape）
    const tag = e.target.tagName
    const isInput = tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT' || e.target.isContentEditable
    if (isInput && e.key !== 'Escape') return

    const key = [
      e.ctrlKey || e.metaKey ? 'Ctrl' : '',
      e.altKey ? 'Alt' : '',
      e.shiftKey ? 'Shift' : '',
      e.key.length === 1 ? e.key.toLowerCase() : e.key
    ].filter(Boolean).join('+')

    const fn = shortcuts[key]
    if (fn) {
      e.preventDefault()
      fn(e)
    }
  }

  onMounted(() => window.addEventListener('keydown', handler))
  onBeforeUnmount(() => window.removeEventListener('keydown', handler))
}

/**
 * 全局快捷键（跨页面生效），注册到 App.vue
 */
export const GLOBAL_SHORTCUTS = Symbol('global_shortcuts')
