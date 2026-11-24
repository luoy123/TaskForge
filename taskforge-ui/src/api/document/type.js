import request from '@/utils/request'

/** GET /document/type/list */
export function listDocumentType(params) {
  return request.get('/document/type/list', { params })
}

/** POST /document/type */
export function addDocumentType(data) {
  return request.post('/document/type', data)
}

/** PUT /document/type */
export function updateDocumentType(data) {
  return request.put('/document/type', data)
}

/** DELETE /document/type/{id} */
export function delDocumentType(id) {
  return request.delete(`/document/type/${id}`)
}
