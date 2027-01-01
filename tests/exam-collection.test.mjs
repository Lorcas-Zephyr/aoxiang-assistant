import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import { runInNewContext } from 'node:vm'

const source = await readFile(new URL('../src/model/portal-exams.js', import.meta.url), 'utf8')
const collect = runInNewContext('(' + source + ')', {
  DOMParser: class {
    parseFromString() { return {querySelector:()=>null,querySelectorAll:()=>[],body:{textContent:''}} }
  }
})
const record = {courseNameZh:'数学',examTime:'2027年1月4日（周一） 9:30:00至11:30:00',roomName:'教东',seatNo:35}

test('exam entry script supplies normalized times and seats when the detail endpoint fails', async () => {
  const paths = []
  const rows = await collect('fixture', async path => {
    paths.push(path)
    if (paths.length === 1) throw Error('HTTP 500')
    return '<script>var studentExamList = ' + JSON.stringify([record]) + ';</script>'
  })
  assert.equal(paths.length, 2)
  assert.equal(rows[0].date, '2027-01-04')
  assert.equal(rows[0].startTime, '09:30')
  assert.equal(rows[0].endTime, '11:30')
  assert.equal(rows[0].seat, '35')
  assert.equal(rows[0].location, '教东')
})

test('portrait fallback distinguishes explicit empty results from invalid or unrelated lists', async () => {
  const read = data => collect('fixture', async (_,json) => json ? data : '<html>login</html>')
  assert.equal((await read({data:{examInfos:[record]}}))[0].name, '数学')
  assert.equal(await read({errors:[], data:[{name:'无效',date:'2027-02-30',startTime:'08:00'}]}), null)
  assert.equal((await read([])).length, 0)
  assert.equal(await read({success:false, data:[record]}), null)
})
