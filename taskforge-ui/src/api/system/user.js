import request from '@/utils/request'

/** GET /system/user/list → R<Page<SysUser>>，Page 里常用 records / total */
export function listUser(params) {
  return request.get('/system/user/list', { params })
}

/** GET /system/user/{userId} */
export function getUser(userId) {
  return request.get(`/system/user/${userId}`)
}

/** POST /system/user */
export function addUser(data) {
  return request.post('/system/user', data)
}

/** PUT /system/user */
export function updateUser(data) {
  return request.put('/system/user', data)
}

/** DELETE /system/user/{userIds}  多个 id 用逗号拼接，如 1,2,3 */
export function delUser(userIds) {
  return request.delete(`/system/user/${userIds}`)
}

/** GET /system/user/export → blob（条件同列表） */
export function exportUser(params) {
  return request.get('/system/user/export', {
    params,
    responseType: 'blob',
  })
}

/** POST /system/user/import  multipart file */
export function importUser(formData) {
  return request.post('/system/user/import', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}

/** GET /system/user/authRole/allocatedList?roleId= */
export function allocatedUserList(params) {
  return request.get('/system/user/authRole/allocatedList', { params })
}

/** GET /system/user/authRole/unallocatedList?roleId= */
export function unallocatedUserList(params) {
  return request.get('/system/user/authRole/unallocatedList', { params })
}

/** PUT /system/user/authRole  body: { roleId, userIds } 增量绑定 */
export function authRole(data) {
  return request.put('/system/user/authRole', data)
}
