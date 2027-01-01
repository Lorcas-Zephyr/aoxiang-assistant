import { readFileSync, writeFileSync, mkdirSync, copyFileSync } from 'node:fs'
import { join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import JSON5 from 'json5'
import { buildSync } from 'esbuild'

const project = fileURLToPath(new URL('../', import.meta.url))
const definition = {
  name: 'CampusFormAbility', type: 'form', srcEntry: './ets/aoforms/CampusFormAbility.ets',
  metadata: [{ name: 'ohos.extension.form', resource: '$profile:ao_forms' }],
}
const variants = [
  ['Overview', '校园概览', ['2*4']], ['Schedule', '今日课表', ['2*2','2*4']],
  ['TwoDays', '今明课表', ['2*4']], ['Gpa', '平均绩点', ['2*2']],
  ['Electricity', '剩余电量', ['2*2']], ['Combined', '绩点与电量', ['1*2','2*4']],
]

export function registerHarmony(root) {
  const main = join(root, 'entry/src/main')
  const file = join(main, 'module.json5')
  const config = JSON5.parse(readFileSync(file, 'utf8'))
  const mod = config.module
  const ability = mod?.mainElement || mod?.abilities?.[0]?.name
  if (!ability || !mod.abilities?.some(a => a.name === ability)) throw new Error('未找到 entry 主入口')
  mod.extensionAbilities ??= []
  mod.requestPermissions ??= []
  if (!mod.requestPermissions.some(item => item.name === 'ohos.permission.INTERNET')) {
    mod.requestPermissions.push({ name:'ohos.permission.INTERNET' })
  }
  const old = mod.extensionAbilities.find(a => a.name === definition.name)
  if (old && old.srcEntry !== definition.srcEntry) throw new Error('已存在同名卡片扩展')
  const hasOtherForm = mod.extensionAbilities.some(a => a.type === 'form' && a !== old)
  if (!old) mod.extensionAbilities.push(definition)
  else Object.assign(old, definition)
  const forms = variants.map(([name, displayName, dimensions]) => ({
    name, displayName, src: './ets/aoforms/CampusCard.ets', uiSyntax: 'arkts',
    isDefault: name === 'Overview' && !hasOtherForm, defaultDimension: dimensions[0], supportDimensions: dimensions,
    updateEnabled: true, scheduledUpdateTime: '00:01',
  }))
  const dir = join(main, 'ets/aoforms')
  const resources = join(main, 'resources/base/profile')
  mkdirSync(dir, { recursive: true })
  mkdirSync(resources, { recursive: true })
  const source = readFileSync(join(project, 'harmony/CampusCard.ets'), 'utf8')
  writeFileSync(join(dir, 'CampusCard.ets'), source.replace("'__MAIN_ABILITY__'", () => JSON.stringify(ability)))
  copyFileSync(join(project, 'harmony/CampusFormAbility.ets'), join(dir, 'CampusFormAbility.ets'))
  for (const file of ['CardPortal.ets','cardData.d.ts']) copyFileSync(join(project,'harmony',file), join(dir,file))
  const portalSource = name => readFileSync(join(project,'../src/model',name + '.js'),'utf8')
  const script = name => JSON.stringify(portalSource(name))
  buildSync({
    entryPoints:[join(project, 'harmony/cardData.js')], outfile:join(dir,'cardData.js'),
    bundle:true, format:'esm', target:'es2020', charset:'utf8',
    define:{ GRADES_SOURCE:script('portal-grades-page'), SCHEDULE_SOURCE:JSON.stringify(
      portalSource('portal-schedule-page').replace('__collectCampusExams__', () => portalSource('portal-exams'))),
      BALANCE_SOURCE:script('campus-balance-page') },
  })
  copyFileSync(join(project, 'src/uni_modules/ao-campus/utssdk/app-harmony/cards.ets'), join(dir, 'cards.ets'))
  writeFileSync(join(resources, 'ao_forms.json'), JSON.stringify({ forms }, null, 2) + '\n')
  writeFileSync(file, JSON.stringify(config, null, 2) + '\n')
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  if (!process.argv[2]) throw new Error('用法: npm run register:harmony -- <鸿蒙原生工程目录>')
  registerHarmony(resolve(process.argv[2]))
}
