import test from 'node:test'
import assert from 'node:assert/strict'
import { applySyncIntervalSelection, syncIntervalOptions } from '../src/services/syncInterval.js'

test('canceling auto-sync interval selection preserves existing preferences', () => {
  const preferences = { gradeIntervalValue: 30, gradeIntervalUnit: '分钟' }
  const writes = []
  const setPreference = (key, value) => {
    writes.push([key, value])
    preferences[key] = value
  }

  assert.equal(applySyncIntervalSelection('grades', -1, setPreference), false)
  assert.deepEqual(preferences, { gradeIntervalValue: 30, gradeIntervalUnit: '分钟' })
  assert.deepEqual(writes, [])
})

test('auto-sync interval selections retain supported values and units', () => {
  const writes = []
  const setPreference = (key, value) => writes.push([key, value])

  assert.equal(applySyncIntervalSelection('grades', 2, setPreference), true)
  assert.deepEqual(writes, [['gradeIntervalValue', 15], ['gradeIntervalUnit', '分钟']])
  writes.length = 0
  assert.equal(applySyncIntervalSelection('schedule', syncIntervalOptions.length - 1, setPreference), true)
  assert.deepEqual(writes, [['scheduleIntervalValue', 1], ['scheduleIntervalUnit', '天']])
})
