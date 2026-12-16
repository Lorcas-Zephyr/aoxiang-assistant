import test from 'node:test'
import assert from 'node:assert/strict'
import { androidFields, fromAndroid } from '../src/services/androidShell.js'

test('does not write read-only scheduler attempt times from uni-app state', () => {
  const state = fromAndroid({ signedIn: true, auto_last_grades: 10 })
  state.sync.grades = 20
  const values = androidFields(state)
  assert.equal(Object.hasOwn(values, 'auto_last_grades'), false)
})

test('unified authentication without a password is reflected as an active account', () => {
  const state = fromAndroid({ signedIn: true, webSessionReady: true, canRefreshLongSession: false })
  assert.equal(state.profile.signedIn, true)
  assert.equal(state.android.webSessionReady, true)
  assert.equal(state.android.canRefreshLongSession, false)
})
