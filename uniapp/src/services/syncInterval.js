export const syncIntervalOptions = [
  { minutes: 5, label: '5 分钟' },
  { minutes: 10, label: '10 分钟' },
  { minutes: 15, label: '15 分钟' },
  { minutes: 30, label: '30 分钟' },
  { minutes: 60, label: '1 小时' },
  { minutes: 120, label: '2 小时' },
  { minutes: 360, label: '6 小时' },
  { minutes: 720, label: '12 小时' },
  { minutes: 1440, label: '每天' },
]

const intervalTargets = new Set(['grades', 'schedule', 'electricity', 'networkFee', 'bus'])

export function applySyncIntervalSelection(target, tapIndex, setPreference) {
  if (!intervalTargets.has(target) || !Number.isInteger(tapIndex) ||
      tapIndex < 0 || tapIndex >= syncIntervalOptions.length || typeof setPreference !== 'function') {
    return false
  }

  const minutes = syncIntervalOptions[tapIndex].minutes
  const prefix = target === 'grades' ? 'grade' : target
  const unit = minutes >= 1440 ? '天' : minutes >= 60 ? '小时' : '分钟'
  const value = minutes >= 1440 ? minutes / 1440 : minutes >= 60 ? minutes / 60 : minutes

  setPreference(`${prefix}IntervalValue`, value)
  setPreference(`${prefix}IntervalUnit`, unit)
  return true
}
