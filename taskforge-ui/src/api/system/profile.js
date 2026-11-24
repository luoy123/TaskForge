import request from '@/utils/request'

/** GET /system/user/profile */
export function getProfile() {
  return request.get('/system/user/profile')
}

/** PUT /system/user/profile */
export function updateProfile(data) {
  return request.put('/system/user/profile', data)
}

/** POST /system/user/profile/avatar  multipart field: avatarfile */
export function uploadAvatar(formData) {
  return request.post('/system/user/profile/avatar', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}
