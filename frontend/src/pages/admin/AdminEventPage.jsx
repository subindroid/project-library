import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { Search } from 'lucide-react'
import { getAdminEvents, updateAdminEvent } from '../../api/adminApi'
import { useToast } from '../../context/ToastContext'
import Dropdown from '../../components/common/Dropdown'
import Popup from '../../components/common/Popup'
import EventEditPanel from '../../components/admin/EventEditPanel'

// A3 행사 관리 (관리자, API-ADM-12·13)
// 목록·검색(제목·장소, 기간, 연결 여부, 요금 빈칸, 숨김) · 숨김/다시 보이기 · 오른쪽 보정 칸(도서관 연결·제목·시간·요금·대상)
// SB의 [+ 행사 직접 등록]은 API 없어서 뺌
const SIZE = 20

const MATCH_OPTIONS = [
  { value: '', label: '연결: 전체' },
  { value: 'MATCHED', label: '연결됨' },
  { value: 'UNMATCHED', label: '미매칭' },
  { value: 'NOT_NEEDED', label: '도서관 아님' },
]
const FEE_OPTIONS = [
  { value: '', label: '요금: 전체' },
  { value: 'true', label: '요금 빈칸만' },
]
const HIDDEN_OPTIONS = [
  { value: '', label: '상태: 전체' },
  { value: 'false', label: '보임' },
  { value: 'true', label: '숨김' },
]

// "2026-12-05" → "12.05"
const shortDate = (d) => (d ? d.slice(5).replace('-', '.') : '-')
const period = (e) => (e.startDate === e.endDate ? shortDate(e.startDate) : `${shortDate(e.startDate)}~${shortDate(e.endDate)}`)

export default function AdminEventPage() {
  const showToast = useToast()

  // 대시보드 "미매칭 행사 n" · "요금 빈칸 n"에서 오면 주소의 조건으로 시작 (퀴즈 2)
  const [searchParams] = useSearchParams()
  const [draft, setDraft] = useState('')
  const [query, setQuery] = useState(() => ({
    keyword: '',
    matchStatus: searchParams.get('matchStatus') ?? '',
    feeUnknown: searchParams.get('feeUnknown') === 'true' ? 'true' : '',
    hidden: searchParams.get('hidden') ?? '',
    from: searchParams.get('from') ?? '',
    to: '',
    page: 0,
  }))
  const [retry, setRetry] = useState(0)
  const [result, setResult] = useState({ key: null, data: null, failed: false })
  const [target, setTarget] = useState(null) // 숨김 팝업에 띄울 행사
  const [saving, setSaving] = useState(false)
  const [editing, setEditing] = useState(null) // 보정 칸에 연 행사 (한 줄 그대로)

  const requestKey = `${query.keyword}|${query.matchStatus}|${query.feeUnknown}|${query.hidden}|${query.from}|${query.to}|${query.page}|${retry}`
  const loading = result.key !== requestKey

  useEffect(() => {
    let ignore = false
    getAdminEvents({
      keyword: query.keyword || undefined,
      matchStatus: query.matchStatus || undefined,
      feeUnknown: query.feeUnknown || undefined,
      hidden: query.hidden || undefined,
      from: query.from || undefined,
      to: query.to || undefined,
      page: query.page,
      size: SIZE,
    })
      .then((data) => {
        if (!ignore) setResult({ key: requestKey, data, failed: false })
      })
      .catch(() => {
        if (!ignore) setResult((prev) => ({ key: requestKey, data: prev.data, failed: true }))
      })
    return () => {
      ignore = true
    }
  }, [query, requestKey])

  const items = result.data?.items ?? []
  const totalCount = result.data?.totalCount ?? 0
  const totalPages = Math.max(1, Math.ceil(totalCount / SIZE))
  const hasNext = (query.page + 1) * SIZE < totalCount

  const handleSearch = (e) => {
    e.preventDefault()
    setQuery((q) => ({ ...q, keyword: draft.trim(), page: 0 }))
  }
  const changeFilter = (field) => (value) => setQuery((q) => ({ ...q, [field]: value, page: 0 }))
  const goPage = (page) => setQuery((q) => ({ ...q, page }))

  // 바뀐 행사로 표의 그 줄만 바꿔 끼움 (숨김 · 보정 둘 다)
  const applyUpdated = (updated) => {
    setResult((prev) => ({
      ...prev,
      data: { ...prev.data, items: prev.data.items.map((e) => (e.id === updated.id ? updated : e)) },
    }))
    setEditing((prev) => (prev?.id === updated.id ? updated : prev))
  }

  const handleConfirm = () => {
    const event = target
    setTarget(null)
    setSaving(true)
    updateAdminEvent(event.id, { hidden: !event.hidden })
      .then((updated) => {
        applyUpdated(updated)
        showToast(updated.hidden ? '행사를 숨겼어요' : '행사를 다시 보이게 했어요')
      })
      .catch((err) => showToast(err.message))
      .finally(() => setSaving(false))
  }

  // 연결 도서관 칸 글자
  const libraryCell = (e) => {
    if (e.matchStatus === 'MATCHED') return e.libraryName ?? '연결됨'
    if (e.matchStatus === 'UNMATCHED') return <span className="text-[#D32F2F]">미매칭</span>
    return <span className="text-[#9E9E9E]">도서관 아님</span>
  }
  // 요금 칸 글자 (null = 확인 필요)
  const feeCell = (e) => {
    if (e.free === true) return '무료'
    if (e.free === false) return '유료'
    return <span className="text-[#D32F2F]">확인 필요</span>
  }

  return (
    <div className="flex flex-col gap-5">
      <h1 className="text-2xl font-bold">행사 관리</h1>

      <div className="flex items-start gap-5">
        <section className="min-w-0 flex-1 rounded-xl border border-[#E0E0E0] bg-white p-5">
          {/* 검색 · 필터 */}
          <div className="mb-4 flex flex-wrap items-center gap-2">
            <form onSubmit={handleSearch} className="flex w-64 items-center gap-2">
              <div className="relative flex-1">
                <input
                  type="search"
                  value={draft}
                  onChange={(e) => setDraft(e.target.value)}
                  maxLength={50}
                  placeholder="제목 · 장소 검색"
                  aria-label="행사 검색"
                  className="h-10 w-full rounded-lg border border-[#D9D9D9] pr-3 pl-9 text-sm"
                />
                <Search
                  size={16}
                  className="pointer-events-none absolute top-1/2 left-3 -translate-y-1/2 text-[#9E9E9E]"
                  aria-hidden="true"
                />
              </div>
              <button type="submit" className="h-10 rounded-lg bg-[#212121] px-4 text-sm text-white">
                검색
              </button>
            </form>
            <div className="w-32">
              <Dropdown label="연결" value={query.matchStatus} options={MATCH_OPTIONS} onChange={changeFilter('matchStatus')} />
            </div>
            <div className="w-32">
              <Dropdown label="요금" value={query.feeUnknown} options={FEE_OPTIONS} onChange={changeFilter('feeUnknown')} />
            </div>
            <div className="w-28">
              <Dropdown label="상태" value={query.hidden} options={HIDDEN_OPTIONS} onChange={changeFilter('hidden')} />
            </div>
            {/* 기간: 이 기간과 겹치는 행사 */}
            <label className="flex items-center gap-1 text-xs text-[#616161]">
              <input
                type="date"
                value={query.from}
                onChange={(e) => changeFilter('from')(e.target.value)}
                aria-label="기간 시작"
                className="h-10 rounded-lg border border-[#D9D9D9] px-2 text-sm"
              />
              ~
              <input
                type="date"
                value={query.to}
                onChange={(e) => changeFilter('to')(e.target.value)}
                aria-label="기간 끝"
                className="h-10 rounded-lg border border-[#D9D9D9] px-2 text-sm"
              />
            </label>
          </div>

          {result.failed && !loading ? (
            <div className="flex flex-col items-center gap-3 py-12 text-sm text-[#616161]">
              <p>행사 목록을 불러오지 못했어요.</p>
              <button
                type="button"
                onClick={() => setRetry((n) => n + 1)}
                className="rounded-lg border border-[#D9D9D9] px-4 py-2"
              >
                다시 시도
              </button>
            </div>
          ) : (
            <div className={loading ? 'opacity-50' : ''} aria-busy={loading}>
              <p className="mb-2 text-xs text-[#9E9E9E]">총 {totalCount.toLocaleString()}건 · 시작일 늦은 순</p>
              <table className="w-full table-fixed text-left text-sm">
                <thead className="border-y border-[#E0E0E0] bg-[#FAFAFA] text-xs text-[#616161]">
                  <tr>
                    <th className="w-[28%] px-3 py-2 font-medium">행사</th>
                    <th className="px-3 py-2 font-medium">기간</th>
                    <th className="w-[20%] px-3 py-2 font-medium">장소</th>
                    <th className="px-3 py-2 font-medium">연결 도서관</th>
                    <th className="px-3 py-2 font-medium">요금</th>
                    <th className="px-3 py-2 font-medium">상태</th>
                    <th className="w-36 px-3 py-2 font-medium" />
                  </tr>
                </thead>
                <tbody>
                  {items.map((e) => (
                    <tr
                      key={e.id}
                      className={`border-b border-[#F0F0F0] ${e.hidden ? 'text-[#9E9E9E]' : ''} ${
                        editing?.id === e.id ? 'bg-[#F5F5F5]' : ''
                      }`}
                    >
                      <td className="truncate px-3 py-3" title={e.title}>
                        {e.title}
                      </td>
                      <td className="px-3 py-3">{period(e)}</td>
                      <td className="truncate px-3 py-3" title={e.placeRaw}>
                        {e.placeRaw ?? '-'}
                      </td>
                      <td className="truncate px-3 py-3">{libraryCell(e)}</td>
                      <td className="px-3 py-3">{feeCell(e)}</td>
                      <td className="px-3 py-3">{e.hidden ? '숨김' : '보임'}</td>
                      <td className="px-3 py-3 text-right">
                        <button
                          type="button"
                          onClick={() => setEditing(e)}
                          className="mr-1 rounded-md border border-[#D9D9D9] px-3 py-1 text-xs text-[#212121]"
                        >
                          수정
                        </button>
                        <button
                          type="button"
                          onClick={() => setTarget(e)}
                          disabled={saving}
                          className="rounded-md border border-[#D9D9D9] px-3 py-1 text-xs text-[#212121] disabled:opacity-40"
                        >
                          {e.hidden ? '다시 보이기' : '숨김'}
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
              {!loading && items.length === 0 && (
                <p className="py-12 text-center text-sm text-[#9E9E9E]">조건에 맞는 행사가 없어요</p>
              )}

              {totalCount > SIZE && (
                <div className="mt-4 flex items-center justify-center gap-3 text-sm">
                  <button
                    type="button"
                    onClick={() => goPage(query.page - 1)}
                    disabled={query.page === 0 || loading}
                    className="rounded-md border border-[#D9D9D9] px-3 py-1 disabled:opacity-40"
                  >
                    이전
                  </button>
                  <span className="text-[#616161]">
                    {query.page + 1} / {totalPages}
                  </span>
                  <button
                    type="button"
                    onClick={() => goPage(query.page + 1)}
                    disabled={!hasNext || loading}
                    className="rounded-md border border-[#D9D9D9] px-3 py-1 disabled:opacity-40"
                  >
                    다음
                  </button>
                </div>
              )}
            </div>
          )}
        </section>

        {editing && (
          <EventEditPanel key={editing.id} event={editing} onClose={() => setEditing(null)} onSaved={applyUpdated} />
        )}
      </div>

      <Popup
        open={target != null}
        message={
          target?.hidden
            ? '이 행사를 다시 보이게 할까요?\n앱 행사 목록에 다시 나와요'
            : '이 행사를 숨길까요?\n앱 행사 목록·상세에서 빠져요'
        }
        confirmLabel={target?.hidden ? '다시 보이기' : '숨김'}
        onCancel={() => setTarget(null)}
        onConfirm={handleConfirm}
      />
    </div>
  )
}
