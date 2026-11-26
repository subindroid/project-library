import { useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { ChevronRight, X } from 'lucide-react'
import { getNotice, getNotices } from '../../api/noticeApi'
import { useToast } from '../../context/ToastContext'
import EmptyState from '../../components/common/EmptyState'
import PageHeader from '../../components/common/PageHeader'
import Skeleton from '../../components/common/Skeleton'

// S16 공지사항 (SB v1.1, 목록·상세 API). 비회원도 봄
// 누르면 목록 위에 상세 창 (#PR 리뷰 2). ?open=번호로 들어오면 창을 바로 엶 (몇 페이지에 있든)
// 번호 = 전체 수 - 순서 (가장 오래된 공지가 1번, 리뷰 3). id는 숨긴 공지 때문에 건너뛸 수 있어서 안 씀
// NEW = 올라온 지 72시간 안 (리뷰 1)
const PAGE_SIZE = 20
const NEW_MS = 72 * 60 * 60 * 1000
const DAYS = ['일', '월', '화', '수', '목', '금', '토']

// "2026-11-20T10:00:00+09:00" → "2026.11.20 (목)" (요일은 화면에서 계산)
function formatDate(iso) {
  const d = new Date(iso)
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}.${pad(d.getMonth() + 1)}.${pad(d.getDate())} (${DAYS[d.getDay()]})`
}

function NewBadge() {
  return (
    <span className="shrink-0 rounded bg-[#D32F2F] px-1.5 py-0.5 text-[10px] font-bold leading-none text-white">
      NEW
    </span>
  )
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

// 상세 창: 열릴 때 상세 API로 내용 받음. 바깥·✕·Esc로 닫힘, 뒤 화면은 안 움직임
function NoticeDialog({ id, now, onClose }) {
  const [detail, setDetail] = useState(null) // { key, data, error }
  const loading = detail?.key !== id

  useEffect(() => {
    let ignore = false
    getNotice(id)
      .then((data) => {
        if (!ignore) setDetail({ key: id, data, error: null })
      })
      .catch((err) => {
        if (!ignore) setDetail({ key: id, data: null, error: err })
      })
    return () => {
      ignore = true
    }
  }, [id])

  useEffect(() => {
    const onKey = (e) => {
      if (e.key === 'Escape') onClose()
    }
    window.addEventListener('keydown', onKey)
    const before = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      window.removeEventListener('keydown', onKey)
      document.body.style.overflow = before
    }
  }, [onClose])

  const notice = detail?.data

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 px-4" onClick={onClose}>
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="notice-dialog-title"
        onClick={(e) => e.stopPropagation()}
        className="flex max-h-[80vh] w-full max-w-[360px] flex-col rounded-2xl bg-white"
      >
        <div className="flex items-start gap-2 border-b border-[#EEEEEE] px-4 py-4">
          <div className="min-w-0 flex-1">
            {loading ? (
              <div className="flex flex-col gap-2">
                <Skeleton className="h-4 w-2/3" />
                <Skeleton className="h-3 w-1/3" />
              </div>
            ) : (
              <>
                <h2 id="notice-dialog-title" className="flex items-center gap-1.5 text-base font-bold text-[#212121]">
                  <span>{notice?.title ?? '공지'}</span>
                  {notice && now - Date.parse(notice.createdAt) < NEW_MS && <NewBadge />}
                </h2>
                {notice && <p className="mt-1 text-xs text-[#9E9E9E]">{formatDate(notice.createdAt)}</p>}
              </>
            )}
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="닫기"
            className="-mr-1 flex h-8 w-8 shrink-0 items-center justify-center text-[#616161]"
          >
            <X size={20} aria-hidden="true" />
          </button>
        </div>
        <div className="overflow-y-auto px-4 py-4">
          {loading ? (
            <div className="flex flex-col gap-2">
              <Skeleton className="h-3 w-full" />
              <Skeleton className="h-3 w-5/6" />
            </div>
          ) : detail.error ? (
            <p className="text-sm text-[#616161]">{detail.error.message}</p>
          ) : (
            <p className="whitespace-pre-line text-sm text-[#212121]">{notice.content}</p>
          )}
        </div>
      </div>
    </div>
  )
}

export default function NoticeListPage() {
  const navigate = useNavigate()
  const showToast = useToast()
  const [searchParams, setSearchParams] = useSearchParams()

  const [openId, setOpenId] = useState(() => Number(searchParams.get('open')) || null)
  const [now] = useState(() => Date.now()) // NEW 계산 기준 (화면 열린 시각)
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

  // 창 닫기: 주소의 ?open=도 지움 (새로고침해도 다시 안 열리게)
  const closeDialog = () => {
    setOpenId(null)
    if (searchParams.has('open')) setSearchParams({}, { replace: true })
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
        <ul>
          {result.items.map((notice, i) => (
            <li key={notice.id} className="border-b border-[#EEEEEE]">
              <button
                type="button"
                onClick={() => setOpenId(notice.id)}
                className="flex w-full items-center gap-3 py-4 text-left"
              >
                <span className="w-6 shrink-0 text-center text-sm text-[#9E9E9E]">{result.totalCount - i}</span>
                <div className="min-w-0 flex-1">
                  <p className="flex items-center gap-1.5 text-sm font-bold text-[#212121]">
                    <span className="truncate">{notice.title}</span>
                    {now - Date.parse(notice.createdAt) < NEW_MS && <NewBadge />}
                  </p>
                  <p className="mt-1 text-xs text-[#9E9E9E]">{formatDate(notice.createdAt)}</p>
                </div>
                <ChevronRight size={18} aria-hidden="true" className="shrink-0 text-[#9E9E9E]" />
              </button>
            </li>
          ))}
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
      {openId != null && <NoticeDialog key={openId} id={openId} now={now} onClose={closeDialog} />}
    </div>
  )
}
