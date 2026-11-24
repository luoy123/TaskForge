import request from '@/utils/request'

/** POST /workflow/task/complete  body: { taskId, comment?, variables? } */
export function completeTask(data) {
  return request.post('/workflow/task/complete', data)
}

/** POST /workflow/task/reject  body: { taskId, comment? } */
export function rejectTask(data) {
  return request.post('/workflow/task/reject', data)
}

/** POST /workflow/task/claim  body: { taskId } */
export function claimTask(data) {
  return request.post('/workflow/task/claim', data)
}

/** POST /workflow/task/transfer  body: { taskId, userId, copyUserIds? } */
export function transferTask(data) {
  return request.post('/workflow/task/transfer', data)
}

/** POST /workflow/task/delegate  body: { taskId, userId, copyUserIds? } */
export function delegateTask(data) {
  return request.post('/workflow/task/delegate', data)
}

/** POST /workflow/task/copy  body: { taskId, copyUserIds } */
export function copyTask(data) {
  return request.post('/workflow/task/copy', data)
}

/** GET /workflow/task/claimList */
export function claimList() {
  return request.get('/workflow/task/claimList')
}

/** GET /workflow/task/copyList */
export function copyList(params) {
  return request.get('/workflow/task/copyList', { params })
}

/** POST /workflow/task/startTaskApprove  body: { taskId, approver } */
export function startTaskApprove(data) {
  return request.post('/workflow/task/startTaskApprove', data)
}

/** POST /workflow/task/startProjectApprove  body: { projectId, approver } */
export function startProjectApprove(data) {
  return request.post('/workflow/task/startProjectApprove', data)
}
