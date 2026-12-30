import test from 'node:test'
import assert from 'node:assert/strict'
import { examsForList } from '../src/services/scheduleMath.js'

test('exams move behind all upcoming dates at the end time, most recently finished first', () => {
  const yesterday = { date: '2026-11-23', startTime: '16:00', endTime: '18:00' }
  const morning = { date: '2026-11-24', startTime: '8:00', endTime: '9:30' }
  const ongoing = { date: '2026-11-24', startTime: '9:00', endTime: '11:00:00' }
  const afternoon = { date: '2026-11-24', startTime: '14:00', endTime: '16:00' }
  const tomorrow = { date: '2026-11-25', startTime: '08:00', endTime: '10:00' }
  const exams = Object.freeze([yesterday, tomorrow, morning, afternoon, ongoing])
  assert.deepEqual(examsForList(exams, new Date('2026-11-24T10:59:59')),
    [ongoing, afternoon, tomorrow, morning, yesterday])
  assert.deepEqual(examsForList(exams, new Date('2026-11-24T11:00:00')),
    [afternoon, tomorrow, ongoing, morning, yesterday])
})

test('an exam without an end time remains current until the date changes', () => {
  const today = { date: '2026-11-24', startTime: '10:00' }
  const tomorrow = { date: '2026-11-25', startTime: '08:00', endTime: '10:00' }
  assert.deepEqual(examsForList([tomorrow, today], new Date('2026-11-24T23:59:00')), [today, tomorrow])
  assert.deepEqual(examsForList([today, tomorrow], new Date('2026-11-25T00:00:00')), [tomorrow, today])
})
