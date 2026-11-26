import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Plus, Star } from 'lucide-react'
import { deleteReadingLog, getMyReadingLogs } from '../../api/readingLogApi'
import { useToast } from '../../context/ToastContext'
import BookCover from '../../components/common/BookCover'
import EmptyState from '../../components/common/EmptyState'
import PageHeader from '../../components/common/PageHeader'
import Popup from '../../components/common/Popup'
import Skeleton from '../../components/common/Skeleton'

// S13 내 서재 (SB v1.1, API-LOG-01 · LOG-04). 회원만 (router의 RequireMember)
// ③ 취향 요약 카드(AI-03, 선택)는 이번엔 뺌
const PAGE_SIZE = 20

// 별 5개 중 rating개 채움
function Stars({ rating }) {
  return (
    <span className="flex" aria-label={`별점 ${rating}점`}>
      {[1, 2, 3, 4, 5].map((n) => (
        <Star
          key={n}
          size={14}
          aria-hidden="true"
          className={n <= rating ? 'fill-[#212121] text-[#212121]' : 'text-[#D9D9D9]'}
        />
      ))}
    </span>
  )
}

function ListSkeleton() {
  return (
    <div className="flex flex-col gap-3 p-4">
      {[0, 1, 2].map((n) => (
        <div key={n} className="flex gap-3 rounded-xl border border-[#EEEEEE] p-3">
          <Skeleton className="h-24 w-16" />
          <div className="flex flex-1 flex-col gap-2">
            <Skeleton className="h-4 w-2/3" />
            <Skeleton className="h-3 w-1/2" />
            <Skeleton className="h-3 w-1/3" />
          </div>
        </div>
      ))}
    </div>
  )
}

export default function ReadingLogPage() {
  const navigate = useNavigate()
  const showToast = useToast()

  const [reloadKey, setReloadKey] = useState(0)
  const [result, setResult] = useState(null) // { key, items, page, totalCount, error }
  const [loadingMore, setLoadingMore] = useState(false)
  const [target, setTarget] = useState(null) // [삭제] 팝업에 띄울 기록
  const [deletingId, setDeletingId] = useState(null)

  const loading = result?.key !== reloadKey

  // 처음(page 0)부터 받기. 삭제한 뒤에도 reloadKey를 올려서 처음부터 다시 받음 (퀴즈 3)
  useEffect(() => {
    let ignore = false
    getMyReadingLogs({ page: 0, size: PAGE_SIZE })
      .then((data) => {
        if (!ignore) {
          setResult({ key: reloadKey, items: data.items, page: data.page, totalCount: data.totalCount, error: null })
        }
      })
      .catch((err) => {
        if (!ignore) setResult({ key: reloadKey, items: [], page: 0, totalCount: 0, error: err })
      })
    return () => {
      ignore = true
    }
  }, [reloadKey])

  // [더 보기]: 다음 page를 뒤에 붙임. 받는 사이에 다시 불러왔으면(이름표가 다르면) 버림
  const loadMore = () => {
    const key = result.key
    setLoadingMore(true)
    getMyReadingLogs({ page: result.page + 1, size: PAGE_SIZE })
      .then((data) => {
        setResult((prev) =>
          prev.key === key
            ? { ...prev, items: [...prev.items, ...data.items], page: data.page, totalCount: data.totalCount }
            : prev,
        )
      })
      .catch((err) => showToast(err.message))
      .finally(() => setLoadingMore(false))
  }

  // [삭제] → LOG-04 (별점·리뷰·내 서재 기록 통째로, 퀴즈 2)
  const handleDelete = () => {
    const log = target
    setTarget(null)
    setDeletingId(log.id)
    deleteReadingLog(log.id)
      .then(() => {
        showToast('내 서재에서 뺐어요')
        setReloadKey((n) => n + 1)
      })
      .catch((err) => showToast(err.message))
      .finally(() => setDeletingId(null))
  }

  const renderContent = () => {
    if (loading) return <ListSkeleton />
    if (result.error) {
      return (
        <EmptyState message={result.error.message} actionLabel="다시 시도" onAction={() => setReloadKey((n) => n + 1)} />
      )
    }
    if (result.items.length === 0) {
      return (
        <EmptyState
          message="아직 기록한 책이 없어요"
          actionLabel="인기 도서 보기"
          onAction={() => navigate('/books/popular')}
        />
      )
    }

    const hasMore = result.items.length < result.totalCount
    return (
      <div className="flex flex-col gap-3 p-4">
        <p className="text-sm text-[#616161]">읽은 책 {result.totalCount}권</p>
        <ul className="flex flex-col gap-3">
          {result.items.map((log) => (
            <li key={log.id} className="flex gap-3 rounded-xl border border-[#D9D9D9] bg-white p-3">
              {/* ⑤ 표지·제목 → S12 */}
              <Link to={`/books/${log.isbn13}`} className="shrink-0">
                <BookCover src={log.coverUrl} width={64} />
              </Link>
              <div className="flex min-w-0 flex-1 flex-col">
                <Link to={`/books/${log.isbn13}`} className="line-clamp-2 text-sm font-bold text-[#212121]">
                  {log.title ?? '정보 없음'}
                </Link>
                <p className="mt-0.5 truncate text-xs text-[#9E9E9E]">
                  {[log.author, log.publisher].filter(Boolean).join(' · ')}
                </p>
                <div className="mt-1">
                  <Stars rating={log.rating} />
                </div>
                {/* ④ 리뷰 (길면 2줄) / 없으면 [리뷰 쓰기] */}
                {log.review ? (
                  <p className="mt-1 line-clamp-2 text-xs text-[#616161]">{log.review}</p>
                ) : (
                  <Link to={`/books/${log.isbn13}/log`} className="mt-1 text-xs font-medium text-[#212121]">
                    리뷰 쓰기 ›
                  </Link>
                )}
                <div className="mt-2 flex gap-3 text-xs text-[#9E9E9E]">
                  <Link to={`/books/${log.isbn13}/log`}>수정</Link>
                  <button
                    type="button"
                    onClick={() => setTarget(log)}
                    disabled={deletingId === log.id}
                    className="disabled:opacity-40"
                  >
                    {deletingId === log.id ? '빼는 중…' : '삭제'}
                  </button>
                </div>
              </div>
            </li>
          ))}
        </ul>
        {hasMore && (
          <button
            type="button"
            onClick={loadMore}
            disabled={loadingMore}
            className="rounded-lg border border-[#D9D9D9] py-3 text-sm text-[#616161] disabled:opacity-40"
          >
            {loadingMore ? '불러오는 중…' : `더 보기 (${result.items.length}/${result.totalCount})`}
          </button>
        )}
      </div>
    )
  }

  return (
    <div className="flex flex-col">
      {/* ① ← 뒤로 / ② [+ 추가]: S14 책 검색이 아직 없어서 S11 인기 도서로 (SB 메모, 퀴즈 4) */}
      <div className="relative">
        <PageHeader title="내 서재" />
        <Link
          to="/books/popular"
          className="absolute top-0 right-2 flex h-14 items-center gap-0.5 px-2 text-sm text-[#616161]"
        >
          <Plus size={16} aria-hidden="true" /> 추가
        </Link>
      </div>

      {renderContent()}

      <Popup
        open={target != null}
        message={'내 서재에서 뺄까요?\n별점과 리뷰도 같이 지워져요'}
        cancelLabel="취소"
        confirmLabel="삭제"
        onCancel={() => setTarget(null)}
        onConfirm={handleDelete}
      />
    </div>
  )
}
