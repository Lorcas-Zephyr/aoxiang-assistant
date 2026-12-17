import test from 'node:test'
import assert from 'node:assert/strict'
import { androidFields, fromAndroid, longSessionAction } from '../src/services/androidShell.js'

test('does not write read-only scheduler attempt times from uni-app state', () => {
  const state = fromAndroid({ signedIn: true, auto_last_grades: 10 })
  state.sync.grades = 20
  const values = androidFields(state)
  assert.equal(Object.hasOwn(values, 'auto_last_grades'), false)
})

test('unified authentication without a password is reflected as an active account', () => {
  const state = fromAndroid({ signedIn: true, webSessionReady: true })
  assert.equal(state.profile.signedIn, true)
  assert.equal(state.android.webSessionReady, true)
  assert.equal(longSessionAction(state.android), '建立长期会话')
})

test('Android session action reflects progress and confirmed status, including after web sign-in expires', () => {
  const label = data => longSessionAction(fromAndroid(data).android)
  assert.equal(label({ signedIn: false }), '建立长期会话')
  assert.equal(label({ longSessionBusy: true }), '正在建立…')
  assert.equal(label({ longSessionReady: true }), '刷新长期会话')
  assert.equal(label({ longSessionReady: true, longSessionBusy: true }), '正在刷新…')
  assert.equal(longSessionAction(undefined), '')
})
