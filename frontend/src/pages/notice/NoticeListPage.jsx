import { useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { ChevronDown } from 'lucide-react'
import { getNotices } from '../../api/noticeApi'
import { useToast } from '../../context/ToastContext'
import EmptyState from '../../components/common/EmptyState'
import PageHeader from '../../components/common/PageHeader'
import Skeleton from '../../components/common/Skeleton'

// S16 공지사항 (SB v1.1, API-COMMON-05). 비회원도 봄
// 누르면 그 자리에서 펼침 (퀴즈 1). ?open=번호로 들어오면 그 공지가 펼쳐진 채로 (홈 공지 줄, 퀴즈 2)
const PAGE_SIZE = 20
const DAYS = ['일', '월', '화', '수', '목', '금', '토']

// "2026-11-20T10:00:00+09:00" → "2026.11.20 (목)" (요일은 화면에서 계산, 퀴즈 3)
function formatDate(iso) {
  const d = new Date(iso)
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}.${pad(d.getMonth() + 1)}.${pad(d.getDate())} (${DAYS[d.getDay()]})`
}

function ListSkeleton() {
  return (
    <div className="flex flex-col gap-4 p-4">
      {[0, 1, 2].map((n) => (
        <div key={n} className="flex flex-col gap-2 border-b border-[#EEEEEE] pb-4">
          <Skeleton className="h-4 w-2/3" />
          <Skeleton className="h-3 w-1/3" />
        </div>
      ))}
    </div>
  )
}

export default function NoticeListPage() {
  const navigate = useNavigate()
  const showToast = useToast()
  const [searchParams] = useSearchParams()

  const [openId, setOpenId] = useState(() => Number(searchParams.get('open')) || null)
  const [reloadKey, setReloadKey] = useState(0)
  const [result, setResult] = useState(null) // { key, items, page, totalCount, error }
  const [loadingMore, setLoadingMore] = useState(false)
  const loading = result?.key !== reloadKey

  useEffect(() => {
    let ignore = false
    getNotices({ page: 0, size: PAGE_SIZE })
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

  // [더 보기]: 다음 page를 뒤에 붙임 (퀴즈 4)
  const loadMore = () => {
    const key = result.key
    setLoadingMore(true)
    getNotices({ page: result.page + 1, size: PAGE_SIZE })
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

  // ① 뒤로: 앞 화면이 없으면(푸시로 바로 옴) 홈
  const goBack = () => (window.history.state?.idx > 0 ? navigate(-1) : navigate('/'))

  const renderContent = () => {
    if (loading) return <ListSkeleton />
    if (result.error) {
      return (
        <EmptyState message={result.error.message} actionLabel="다시 시도" onAction={() => setReloadKey((n) => n + 1)} />
      )
    }
    if (result.items.length === 0) return <EmptyState message="아직 공지사항이 없어요" />

    const hasMore = result.items.length < result.totalCount
    return (
      <div className="flex flex-col px-4">
        {/* ② 공지 목록 (최신순). 누르면 펼치고, 다시 누르면 접음 */}
        <ul>
          {result.items.map((notice) => {
            const open = openId === notice.id
            return (
              <li key={notice.id} className="border-b border-[#EEEEEE]">
                <button
                  type="button"
                  onClick={() => setOpenId(open ? null : notice.id)}
                  aria-expanded={open}
                  aria-controls={`notice-${notice.id}`}
                  className="flex w-full items-start gap-2 py-4 text-left"
                >
                  <div className="min-w-0 flex-1">
                    <p className="text-sm font-bold text-[#212121]">{notice.title}</p>
                    <p className="mt-1 text-xs text-[#9E9E9E]">{formatDate(notice.createdAt)}</p>
                  </div>
                  <ChevronDown
                    size={18}
                    aria-hidden="true"
                    className={`mt-0.5 shrink-0 text-[#9E9E9E] transition-transform ${open ? 'rotate-180' : ''}`}
                  />
                </button>
                {open && (
                  <p id={`notice-${notice.id}`} className="whitespace-pre-line pb-4 text-sm text-[#616161]">
                    {notice.content}
                  </p>
                )}
              </li>
            )
          })}
        </ul>
        {hasMore && (
          <button
            type="button"
            onClick={loadMore}
            disabled={loadingMore}
            className="my-4 rounded-lg border border-[#D9D9D9] py-3 text-sm text-[#616161] disabled:opacity-40"
          >
            {loadingMore ? '불러오는 중…' : `더 보기 (${result.items.length}/${result.totalCount})`}
          </button>
        )}
      </div>
    )
  }

  return (
    <div className="flex flex-col">
      <PageHeader title="공지사항" onBack={goBack} />
      {renderContent()}
    </div>
  )
}
