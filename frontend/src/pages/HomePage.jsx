import { useEffect, useState } from 'react'
import { getHealth } from '../api/healthApi'

export default function HomePage() {
  const [status, setStatus] = useState('서버 확인 중...')

  useEffect(() => {
    getHealth()
      .then((data) => setStatus(`status: ${data.status}`))
      .catch((e) => setStatus(`서버 연결 안 됨: ${e.code} / ${e.message}`))  }, [])

  return (
    <div className="p-4">
      <h1 className="text-3xl font-bold text-blue-600">홈</h1>
      <p className="mt-2 text-gray-700">{status}</p>
    </div>
  )
}
