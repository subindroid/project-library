import client from './client'

// COMMON-02 서울 구 목록 [{ code: '0011', name: '마포구' }, ...]
export const getDistricts = () => client.get('/districts')
