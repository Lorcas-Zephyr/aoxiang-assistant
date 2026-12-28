// Run only in the university's own H5 window. Use its configured GET client,
// leaving authentication, redirects and credentials inside that window.
// Each poll reads the same in-flight job, never a new request.
(function idleQuery(request) {
  const {id, mode, params} = request
  const result = (phase, data) => JSON.stringify({id, phase, data})
  if (location.protocol === 'about:') return result('waiting')
  if (location.origin !== 'https://idle-classroom.nwpu.edu.cn' ||
      !location.pathname.startsWith('/h5/')) return result('login')
  const http = window.uni?.$u?.http
  if (!http?.interceptor?.request || !http.interceptor.response || !http.get) return result('waiting')
  if (window.__aoRoomJob?.id === id) return window.__aoRoomJob.output

  const job = {id, output:result('waiting')}
  window.__aoRoomJob = job
  const get = (name, query) => http.get(location.origin + '/api/idleclassroom/' + name, query)
  async function query() {
    if (mode === 'campus') return get('campus')
    if (mode === 'options') {
      const campus = encodeURIComponent(params.campus)
      const [building, week, unit, roomtype, seats] = await Promise.all([
        ...['building','week','unit','roomtype'].map(key => get(key + '/' + campus)),
        http.get(location.origin + '/api/base/dict/children/room_type')
      ])
      return {building, week, unit, roomtype, seats}
    }
    if (['classroom', 'table', 'detail'].includes(mode)) return get(mode, params)
    throw new Error('Unknown query')
  }
  query().then(data => {
    job.output = result('rooms', data)
  }).catch(error => {
    job.output = result([401,403].includes(error?.statusCode) ? 'expired' : 'failed')
  })
  return job.output
})
