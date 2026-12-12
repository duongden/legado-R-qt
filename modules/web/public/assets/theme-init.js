// Apply the local palette before Vue or authentication starts (CSP-safe external script).
(() => {
  const colors = { eink: '#ffffff', light: '#f5f7f8', dark: '#13191e', oled: '#000000', paper: '#ece4d5', gray: '#dfe3e5' }
  let mode = 'system'
  try { mode = localStorage.getItem('legado_ui_theme_v1') || mode } catch {}
  try {
    const layout = localStorage.getItem('legado_ui_layout_v1')
    const accent = localStorage.getItem('legado_ui_accent_v1')
    document.documentElement.dataset.layout = ['standard', 'flat', 'compact'].includes(layout) ? layout : 'standard'
    document.documentElement.dataset.accent = ['theme', 'moss', 'ink', 'amber'].includes(accent) ? accent : 'theme'
  } catch {}
  if (!(mode in colors)) mode = matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light'
  document.documentElement.dataset.theme = mode
  document.documentElement.style.backgroundColor = colors[mode]
  document.documentElement.style.colorScheme = mode === 'dark' || mode === 'oled' ? 'dark' : 'light'
})()
