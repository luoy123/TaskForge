import request from '@/utils/request'

/** GET /workflow/instance/my */
export function myInstanceList(params) {
  return request.get('/workflow/instance/my', { params })
}

/** GET /workflow/instance/detail/{procInsId} */
export function getInstanceDetail(procInsId) {
  return request.get(`/workflow/instance/detail/${procInsId}`)
}

/** POST /workflow/instance/cancel  body: { procInsId, comment? } */
export function cancelInstance(data) {
  return request.post('/workflow/instance/cancel', data)
}
