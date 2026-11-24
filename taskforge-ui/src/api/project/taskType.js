import request from '@/utils/request'

/** GET /project/taskType/list */
export function listTaskType(params) {
  return request.get('/project/taskType/list', { params })
}

/** GET /project/taskType/listAll → 下拉 */
export function listAllTaskType() {
  return request.get('/project/taskType/listAll')
}

/** POST /project/taskType */
export function addTaskType(data) {
  return request.post('/project/taskType', data)
}

/** PUT /project/taskType */
export function updateTaskType(data) {
  return request.put('/project/taskType', data)
}

/** DELETE /project/taskType/{ids}  多个 id 逗号拼接 */
export function delTaskType(ids) {
  return request.delete(`/project/taskType/${ids}`)
}
