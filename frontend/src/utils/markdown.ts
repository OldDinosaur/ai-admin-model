import MarkdownIt from 'markdown-it'
import DOMPurify from 'dompurify'

const md = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true,
  typographer: true
})

// 自定义 fence 渲染：添加语言标签和可复制标记
md.renderer.rules.fence = function (tokens, idx) {
  const token = tokens[idx]
  const langName = token.info ? token.info.trim() : ''
  const code = token.content
  const escaped = md.utils.escapeHtml(code)

  // Mermaid 图表：渲染为 div.mermaid，由前端 mermaid.js 动态渲染
  if (langName === 'mermaid') {
    return `<div class="mermaid">${escaped}</div>`
  }

  // 语言标签 + 复制按钮容器
  const langLabel = langName
    ? `<div class="code-block__header"><span class="code-block__lang">${md.utils.escapeHtml(langName)}</span><span class="code-block__copy" data-code="${encodeURIComponent(code)}">复制</span></div>`
    : `<div class="code-block__header"><span class="code-block__lang">text</span><span class="code-block__copy" data-code="${encodeURIComponent(code)}">复制</span></div>`

  // 超过 30 行的代码块默认折叠
  const lineCount = code.split('\n').length
  const collapsible = lineCount > 30
  const collapseAttr = collapsible ? 'data-collapsible="true"' : ''
  const collapseStyle = collapsible ? 'style="max-height:400px;overflow-y:auto"' : ''

  return `<div class="code-block" ${collapseAttr}>${langLabel}<pre ${collapseStyle}><code class="language-${langName || 'text'}">${escaped}</code></pre></div>`
}

/**
 * 将 Markdown 文本渲染为安全的 HTML。
 * 使用 markdown-it 解析，DOMPurify 清洗 XSS，防止模型输出恶意脚本。
 */
export function renderMarkdown(content: string): string {
  if (!content) return ''
  const html = md.render(content)
  return DOMPurify.sanitize(html, {
    ADD_ATTR: ['data-code', 'data-collapsible'],
    ADD_TAGS: ['div'],
    // 允许 mermaid div 保留 class
    FORCE_ATTR: { 'div.mermaid': 'class' }
  })
}
