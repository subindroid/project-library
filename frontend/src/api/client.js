import axios from 'axios'

const client = axios.create({
  baseURL: '/api',
  timeout: 10000,
})

client.interceptors.response.use(
  (res) => res,
  (err) => {
    console.error('[API ERROR]', err.response?.status, err.config?.url)
    return Promise.reject(err)
  },
)

export default client
