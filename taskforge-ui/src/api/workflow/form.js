import request from '@/utils/request'

/** GET /workflow/form/list */
export function listForm(params) {
  return request.get('/workflow/form/list', { params })
}

/** GET /workflow/form/{formId} */
export function getForm(formId) {
  return request.get(`/workflow/form/${formId}`)
}

/** POST /workflow/form */
export function addForm(data) {
  return request.post('/workflow/form', data)
}

/** PUT /workflow/form */
export function updateForm(data) {
  return request.put('/workflow/form', data)
}

/** DELETE /workflow/form/{formIds} */
export function delForm(formIds) {
  return request.delete(`/workflow/form/${formIds}`)
}
