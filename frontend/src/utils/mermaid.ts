import mermaid from 'mermaid'

let initialized = false

function initMermaid() {
  if (initialized) return
  mermaid.initialize({
    startOnLoad: false,
    theme: 'default',
    securityLevel: 'loose',
    suppressErrors: true,
    flowchart: { useMaxWidth: true, htmlLabels: true },
    sequence: { useMaxWidth: true },
    gantt: { useMaxWidth: true },
  })
  initialized = true
}

let renderCounter = 0

/**
 * 在指定容器中查找所有 div.mermaid 元素并渲染为 SVG 图表。
 * 采用增量渲染：每个 mermaid div 被赋予唯一 id 后调用 mermaid.render()。
 */
export function renderMermaidBlocks(container: HTMLElement): void {
  const mermaidBlocks = container.querySelectorAll('.mermaid:not([data-mermaid-rendered])')
  if (mermaidBlocks.length === 0) return

  initMermaid()

  mermaidBlocks.forEach(async (block) => {
    const el = block as HTMLElement
    el.setAttribute('data-mermaid-rendered', 'true')
    const code = el.textContent || ''
    if (!code.trim()) return

    const id = `mermaid-${++renderCounter}`
    try {
      const { svg } = await mermaid.render(id, code)
      el.innerHTML = svg
    } catch (err: any) {
      // 渲染失败时保留原始 mermaid 代码，添加错误标记
      el.innerHTML = `<div style="color: var(--el-color-danger); font-size: 12px;">Mermaid 渲染失败: ${err?.message || '未知错误'}</div>`
    }
  })
}
