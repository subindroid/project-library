import axios from 'axios'

const client = axios.create({
  baseURL: '/api',
  timeout: 10000,
})

client.interceptors.response.use(
  (res) => {
    const body = res.data
    // 서버 공통 상자 { success, data, error } 면 data만, 아니면(/api/health 같은 예전 모양) 그대로
    return body && typeof body === 'object' && 'success' in body ? body.data : body
  },
  (err) => {
    const body = err.response?.data
    // 서버가 오류 상자를 보냈으면 그 error, 없으면(서버 꺼짐·인터넷 끊김·시간 초과) 프론트 전용 NETWORK_ERROR
    const error = body?.error ?? {
      code: 'NETWORK_ERROR',
      message: '연결이 불안정해요. 다시 시도해 주세요.',
      detail: null,
    }
    console.error('[API ERROR]', err.response?.status, err.config?.url, error.code)
    return Promise.reject({ ...error, status: err.response?.status })
  },
)

export default client