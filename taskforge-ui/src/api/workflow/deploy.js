import request from '@/utils/request'

/** GET /workflow/deploy/list */
export function listDeploy(params) {
  return request.get('/workflow/deploy/list', { params })
}

/** GET /workflow/deploy/bpmnXml?definitionId= */
export function getDeployBpmnXml(definitionId) {
  return request.get('/workflow/deploy/bpmnXml', { params: { definitionId } })
}

/** PUT /workflow/deploy/changeState?definitionId=&state=active|suspended */
export function changeDeployState(definitionId, state) {
  return request.put('/workflow/deploy/changeState', null, {
    params: { definitionId, state },
  })
}

/** DELETE /workflow/deploy/{deployIds} */
export function delDeploy(deployIds) {
  return request.delete(`/workflow/deploy/${deployIds}`)
}
