import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { runInNewContext } from 'node:vm'

const init = readFileSync(new URL('../public/assets/theme-init.js', import.meta.url), 'utf8')
const css = readFileSync(new URL('../src/assets/design-system.css', import.meta.url), 'utf8')
function boot(values, dark = false) {
  const html = { style: {}, dataset: {} }
  runInNewContext(init, {
    document: { documentElement: html },
    localStorage: { getItem: key => values[key] ?? null },
    matchMedia: () => ({ matches: dark }),
  })
  return html
}
test('applies layout and accent before Vue while preserving the chosen day/night mode', () => {
  assert.deepEqual(boot({ legado_ui_layout_v1:'compact', legado_ui_accent_v1:'amber', legado_ui_theme_v1:'paper' }).dataset,
    { layout:'compact', accent:'amber', theme:'paper' })
  assert.deepEqual(boot({ legado_ui_layout_v1:'stale', legado_ui_accent_v1:'stale' }, true).dataset,
    { layout:'standard', accent:'theme', theme:'dark' })
})
const light = hex => {
  const format = hex.length === 3 ? hex.split('').map(x=>x+x).join('') : hex
  return [0,2,4].map(i => parseInt(format.slice(i,i+2),16)/255)
    .map(v=>v<=.04045?v/12.92:((v+.055)/1.055)**2.4)
    .reduce((s,x,i)=>s+x*[.2126,.7152,.0722][i],0)
}
const ratio = (a,b) => (Math.max(light(a),light(b))+.05)/(Math.min(light(a),light(b))+.05)
test('accent presets have at least 4.5:1 contrast on the stock day/night palettes', () => {
  for (const [themes,presetIndex] of [[['light','paper','gray'],0],[['dark','oled'],1]]) {
    for (const id of ['moss','ink','amber']) {
      const matches = css.split('\n').filter(line=>line.includes(`data-accent='${id}'`))
      assert.equal(matches.length,2)
      const accent = matches[presetIndex].match(/--accent:#([\da-f]{6})/i)[1]
      for (const mode of themes) {
        const rule = css.split(`:root[data-theme='${mode}'] {`)[1].split('}')[0]
        for (const key of ['page','surface','reader']) {
          const bg = rule.match(new RegExp(`--${key}: #([\\da-f]+)`, 'i'))[1]
          assert.ok(ratio(accent,bg)>=4.5, `${mode} ${key} ${id}`)
        }
      }
    }
  }
})
