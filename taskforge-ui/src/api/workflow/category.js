import request from '@/utils/request'

/** GET /workflow/category/list */
export function listCategory(params) {
  return request.get('/workflow/category/list', { params })
}

/** GET /workflow/category/listAll */
export function listCategoryAll() {
  return request.get('/workflow/category/listAll')
}

/** GET /workflow/category/{categoryId} */
export function getCategory(categoryId) {
  return request.get(`/workflow/category/${categoryId}`)
}

/** POST /workflow/category */
export function addCategory(data) {
  return request.post('/workflow/category', data)
}

/** PUT /workflow/category */
export function updateCategory(data) {
  return request.put('/workflow/category', data)
}

/** DELETE /workflow/category/{categoryIds} */
export function delCategory(categoryIds) {
  return request.delete(`/workflow/category/${categoryIds}`)
}
