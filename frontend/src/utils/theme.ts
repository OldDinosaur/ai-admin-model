/** 主题色工具：根据主色生成 Element Plus 所需的明/暗阶梯，并写入 CSS 变量。 */

function mix(color: string, mixColor: string, weight: number): string {
  const c1 = hexToRgb(color)
  const c2 = hexToRgb(mixColor)
  const r = Math.round(c1.r * (1 - weight) + c2.r * weight)
  const g = Math.round(c1.g * (1 - weight) + c2.g * weight)
  const b = Math.round(c1.b * (1 - weight) + c2.b * weight)
  return rgbToHex(r, g, b)
}

function hexToRgb(hex: string) {
  let h = hex.replace('#', '')
  if (h.length === 3) {
    h = h.split('').map((x) => x + x).join('')
  }
  const num = parseInt(h, 16)
  return { r: (num >> 16) & 255, g: (num >> 8) & 255, b: num & 255 }
}

function rgbToHex(r: number, g: number, b: number): string {
  const toHex = (n: number) => n.toString(16).padStart(2, '0')
  return `#${toHex(r)}${toHex(g)}${toHex(b)}`
}

/**
 * 应用主色：设置 --el-color-primary 及其 light-3/5/7/8/9 与 dark-2 派生色。
 * 与 Element Plus 官方混色规则一致（浅色混白、深色混黑）。
 */
export function applyPrimaryColor(primary: string, dark = false) {
  const el = document.documentElement
  el.style.setProperty('--el-color-primary', primary)
  const mixBase = dark ? '#141414' : '#ffffff'
  for (const level of [3, 5, 7, 8, 9]) {
    el.style.setProperty(`--el-color-primary-light-${level}`, mix(primary, mixBase, level * 0.1))
  }
  el.style.setProperty('--el-color-primary-dark-2', mix(primary, dark ? '#ffffff' : '#000000', 0.2))
}

/** 切换暗黑模式：Element Plus 约定为 html.dark 类。 */
export function applyDark(dark: boolean) {
  const el = document.documentElement
  if (dark) {
    el.classList.add('dark')
    el.setAttribute('data-theme', 'dark')
  } else {
    el.classList.remove('dark')
    el.setAttribute('data-theme', 'light')
  }
}
