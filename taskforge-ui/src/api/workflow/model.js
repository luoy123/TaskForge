import request from '@/utils/request'

/** GET /workflow/model/list */
export function listModel(params) {
  return request.get('/workflow/model/list', { params })
}

/** GET /workflow/model/{modelId} */
export function getModel(modelId) {
  return request.get(`/workflow/model/${modelId}`)
}

/** POST /workflow/model/save  body: { modelId?, modelName, category, description?, bpmnXml } */
export function saveModel(data) {
  return request.post('/workflow/model/save', data)
}

/** POST /workflow/model/deploy?modelId= */
export function deployModel(modelId) {
  return request.post('/workflow/model/deploy', null, { params: { modelId } })
}

/** GET /workflow/model/export/{modelId} → xml blob */
export function exportModel(modelId) {
  return request.get(`/workflow/model/export/${modelId}`, { responseType: 'blob' })
}

/** POST /workflow/model/import  multipart: file, category, modelName? */
export function importModel(formData) {
  return request.post('/workflow/model/import', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}

/** DELETE /workflow/model/{modelIds} */
export function delModel(modelIds) {
  return request.delete(`/workflow/model/${modelIds}`)
}
