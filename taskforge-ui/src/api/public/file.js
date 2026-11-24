import request from '@/utils/request'

/** POST /public/file/list */
export function listPublicFile(data) {
  return request.post('/public/file/list', data || {})
}

/** POST /public/file/mkdir */
export function mkdirPublicFile(data) {
  return request.post('/public/file/mkdir', data)
}

/** POST /public/file/upload multipart */
export function uploadPublicFile(formData) {
  return request.post('/public/file/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}

/** POST /public/file/rename */
export function renamePublicFile(data) {
  return request.post('/public/file/rename', data)
}

/** POST /public/file/delete */
export function deletePublicFile(data) {
  return request.post('/public/file/delete', data)
}

/** GET /public/file/download?id= → blob */
export function downloadPublicFile(id) {
  return request.get('/public/file/download', {
    params: { id },
    responseType: 'blob',
  })
}
