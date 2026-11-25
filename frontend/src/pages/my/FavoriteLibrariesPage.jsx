import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { getFavorites } from '../../api/favoriteApi'
import EmptyState from '../../components/common/EmptyState'
import FavoriteLibraryRow from '../../components/library/FavoriteLibraryRow'
import PageHeader from '../../components/common/PageHeader'
import Skeleton from '../../components/common/Skeleton'

// S8-4 즐겨찾기 도서관 전체 (S8 [전체 보기], 4곳 이상일 때). 해제는 S3에서만 (SB)
export default function FavoriteLibrariesPage() {
  const navigate = useNavigate()
  const [reloadKey, setReloadKey] = useState(0)
  const [result, setResult] = useState(null) // { key, items, error }
  const loading = result?.key !== reloadKey

  useEffect(() => {
    let ignore = false
    getFavorites()
      .then((items) => {
        if (!ignore) setResult({ key: reloadKey, items, error: null })
      })
      .catch((err) => {
        if (!ignore) setResult({ key: reloadKey, items: [], error: err })
      })
    return () => {
      ignore = true
    }
  }, [reloadKey])

    const removeFromList = (libraryId) => {
    setResult((prev) => ({ ...prev, items: prev.items.filter((l) => l.libraryId !== libraryId) }))
  }
  
  const renderList = () => {
    if (loading) {
      return (
        <ul>
          {[0, 1, 2, 3].map((n) => (
            <li key={n} className="border-b border-[#EEEEEE] py-3">
              <Skeleton className="h-4 w-2/3" />
              <Skeleton className="mt-2 h-3 w-1/2" />
            </li>
          ))}
        </ul>
      )
    }
    if (result.error) {
      return (
        <EmptyState message={result.error.message} actionLabel="다시 시도" onAction={() => setReloadKey((n) => n + 1)} />
      )
    }
    if (result.items.length === 0) {
      return (
        <EmptyState message="즐겨찾기한 도서관이 없어요" actionLabel="도서관 찾기" onAction={() => navigate('/libraries')} />
      )
    }
    return (
      <>
        <p className="text-sm font-medium text-[#212121]">{result.items.length}곳 · 해제는 도서관 상세에서</p>
        <ul className="mt-2">
          {result.items.map((library) => (
            <FavoriteLibraryRow key={library.libraryId} library={library} onRemoved={removeFromList} />
          ))}
        </ul>
      </>
    )
  }

  return (
    <div className="flex flex-col">
      <PageHeader title="즐겨찾기 도서관" />
      <div className="p-4">{renderList()}</div>
    </div>
  )
}
