// MODE is already wrapped in quotes in both native templates. Substitute once:
// a literal in a value must never be interpreted as another placeholder.
export function collectorSource(template, target, allowNavigation, busNo = '', needsProfile = false, harmony = false) {
  const values = {
    MODE: target, ALLOW_NAV: !!allowNavigation, BUS_NO: String(busNo), AXXT_TOKEN: '', NEEDS_PROFILE: !!needsProfile,
    USERNAME: '', PASSWORD: '', SMS_CODE: '', CAN_AUTOFILL: false,
    CAN_FILL_SMS: false, AUTH_EXITED: false, HEADLESS: false, HARMONY: harmony,
  }
  return template.replace(/"__MODE__"|__([A-Z_]+)__/g, (token, key) => {
    if (!key) return JSON.stringify(target)
    if (!(key in values)) throw new Error(`未知模板字段 ${token}`)
    return JSON.stringify(values[key])
  })
}
