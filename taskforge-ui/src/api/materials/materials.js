import request from '@/utils/request'

/** POST /materials/list */
export function listMaterials(data) {
  return request.post('/materials/list', data)
}

/** GET /materials/{id} */
export function getMaterials(id) {
  return request.get(`/materials/${id}`)
}

/** POST /materials */
export function addMaterials(data) {
  return request.post('/materials', data)
}

/** PUT /materials */
export function updateMaterials(data) {
  return request.put('/materials', data)
}

/** DELETE /materials/{ids} */
export function delMaterials(ids) {
  return request.delete(`/materials/${ids}`)
}

/** GET /materials/export → blob */
export function exportMaterials(params) {
  return request.get('/materials/export', {
    params,
    responseType: 'blob',
  })
}

/** POST /materials/import  multipart file */
export function importMaterials(formData) {
  return request.post('/materials/import', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}

/** POST /materials/approvalSet */
export function saveApprovalSet(data) {
  return request.post('/materials/approvalSet', data)
}

/** GET /materials/approvalSet/{materialsId} */
export function getApprovalSet(materialsId) {
  return request.get(`/materials/approvalSet/${materialsId}`)
}

/** POST /materials/scrap/start */
export function startScrap(data) {
  return request.post('/materials/scrap/start', data)
}
