import request from '@/utils/request'

/** POST /document/data/list */
export function listDocumentData(data) {
  return request.post('/document/data/list', data)
}

/** GET /document/data/{id} */
export function getDocumentData(id) {
  return request.get(`/document/data/${id}`)
}

/** POST /document/data */
export function addDocumentData(data) {
  return request.post('/document/data', data)
}

/** PUT /document/data */
export function updateDocumentData(data) {
  return request.put('/document/data', data)
}

/** DELETE /document/data/{ids} */
export function delDocumentData(ids) {
  return request.delete(`/document/data/${ids}`)
}
