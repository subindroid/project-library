import { useRef, useState } from 'react'
import { X } from 'lucide-react'
import { getAdminLibraries } from '../../api/adminApi'
import { KIND_TEXT, SOURCE_TEXT, kindOf } from '../../utils/codeLink'

// A2 코드 연결 확인 오른쪽 칸 (ADM-11). [지금 값 | 새 값] 나란히 (SB A2 11/5 v1.2, DATA-02 ②)
// 부르는 쪽이 key={줄 id}를 줌 → 다른 줄을 누르면 칸이 새로 만들어져서 [변경] 검색도 비워짐

// extDetail = JSON 글자 → 객체. 비었거나 깨졌으면 빈 객체 (퀴즈 5)
function parseDetail(text) {
  if (!text) return {}
  try {
    const value = JSON.parse(text)
    return value && typeof value === 'object' ? value : {}
  } catch {
    return {}
  }
}

const coordText = (lat, lng) => (lat != null && lng != null ? `${lat}, ${lng}` : '')
const dateText = (iso) => (iso ? iso.slice(0, 10).replaceAll('-', '.') : '-')

const btn = 'rounded-lg px-3 py-2 text-sm disabled:opacity-40'
const mainBtn = `${btn} bg-[#212121] text-white`
const subBtn = `${btn} border border-[#D9D9D9] text-[#212121]`
const dangerBtn = `${btn} border border-[#D32F2F] text-[#D32F2F]`

export default function CodeLinkPanel({ link, busy, onClose, onAction }) {
  const kind = kindOf(link)
  const detail = parseDetail(link.extDetail)
  const lib = link.library // 붙은 도서관 (새 코드면 null일 수 있음)

  // [다른 도서관 고르기]: 이름으로 찾아서 고르기 (ADM-05, 퀴즈 3)
  const [changeOpen, setChangeOpen] = useState(false)
  const [draft, setDraft] = useState('')
  const [search, setSearch] = useState({ status: 'idle', items: [] }) // idle | loading | done | failed
  const searchSeq = useRef(0) // 빨리 두 번 찾으면 늦게 온 앞 답은 버림

  const rows = [
    { label: '이름', now: lib?.name, next: link.extName },
    { label: '주소', now: lib?.address, next: link.extAddress },
    { label: '전화', now: lib?.phone, next: detail.phone },
    { label: '홈페이지', now: lib?.homepageUrl, next: detail.homepage },
    { label: '좌표', now: coordText(lib?.lat, lib?.lng), next: coordText(link.extLat, link.extLng) },
  ]

  // 줄 종류별 안내 한 줄
  let note = ''
  if (kind === 'NEW') {
    if (lib) note = '이 도서관과 같은 곳인지 확인하고 연결해 주세요'
    else if (link.source === 'SEOUL') note = '서울 데이터에 새로 생긴 도서관이에요. 등록하면 새 값으로 도서관을 만들어요'
    else note = '연결할 우리 도서관을 골라 주세요' // 정보나루·국립은 새로 못 만듦 (퀴즈 2)
  } else if (kind === 'CHANGED') {
    note = '승인하면 새 값으로 바꿔요 (좌표는 서울 안일 때만, 운영시간은 그대로)'
  } else if (kind === 'MISSING') {
    note = `외부 데이터에서 이 코드가 사라졌어요 · 마지막으로 본 날 ${dateText(link.lastSeenAt)}`
  }

  const handleSearch = (e) => {
    e.preventDefault()
    const keyword = draft.trim()
    if (!keyword) return
    const seq = ++searchSeq.current
    setSearch({ status: 'loading', items: [] })
    getAdminLibraries({ keyword, page: 0, size: 5 })
      .then((data) => {
        if (seq === searchSeq.current) setSearch({ status: 'done', items: data.items })
      })
      .catch(() => {
        if (seq === searchSeq.current) setSearch({ status: 'failed', items: [] })
      })
  }

  return (
    <aside className="w-96 shrink-0 rounded-xl border border-[#E0E0E0] bg-white p-5">
      <div className="flex items-center gap-2">
        <h2 className="min-w-0 flex-1 truncate text-base font-bold">
          {KIND_TEXT[kind] ?? '코드 연결'} · {SOURCE_TEXT[link.source] ?? link.source} {link.sourceCode}
        </h2>
        <button
          type="button"
          onClick={onClose}
          aria-label="닫기"
          className="rounded-md p-1 text-[#616161] hover:bg-[#F5F5F5]"
        >
          <X size={18} aria-hidden="true" />
        </button>
      </div>
      {note && <p className="mt-2 text-xs text-[#616161]">{note}</p>}

      {/* 지금 값 | 새 값 (다른 칸은 굵게) */}
      <table className="mt-4 w-full table-fixed text-left text-xs">
        <thead className="text-[#9E9E9E]">
          <tr>
            <th className="w-16 py-1 font-normal" />
            <th className="py-1 font-normal">지금 값</th>
            <th className="py-1 font-normal">새 값 (수집)</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => {
            const changed = lib != null && (row.now ?? '') !== (row.next ?? '')
            return (
              <tr key={row.label} className="border-t border-[#F0F0F0] align-top">
                <th scope="row" className="py-2 pr-2 font-normal text-[#616161]">
                  {row.label}
                </th>
                <td className="break-all py-2 pr-2 text-[#616161]">{lib ? row.now || '-' : '(없음)'}</td>
                <td className={`break-all py-2 ${changed ? 'font-bold text-[#212121]' : 'text-[#616161]'}`}>
                  {row.next || '-'}
                </td>
              </tr>
            )
          })}
        </tbody>
      </table>

      {/* 줄 종류별 버튼 (SB A2 ⑤) */}
      <div className="mt-5 flex flex-wrap gap-2">
        {kind === 'NEW' && (
          <>
            {(lib || link.source === 'SEOUL') && (
              <button type="button" className={mainBtn} disabled={busy} onClick={() => onAction({ action: 'CONFIRM' })}>
                {lib ? '이 도서관에 연결' : '새 도서관으로 등록'}
              </button>
            )}
            <button type="button" className={subBtn} disabled={busy} onClick={() => setChangeOpen((open) => !open)}>
              다른 도서관 고르기
            </button>
            <button type="button" className={dangerBtn} disabled={busy} onClick={() => onAction({ action: 'REJECT' })}>
              무시
            </button>
          </>
        )}
        {kind === 'CHANGED' && (
          <>
            <button type="button" className={mainBtn} disabled={busy} onClick={() => onAction({ action: 'APPLY' })}>
              승인 (새 값으로)
            </button>
            <button
              type="button"
              className={subBtn}
              disabled={busy}
              onClick={() => onAction({ action: 'ACKNOWLEDGE' })}
            >
              거절 (지금 값 유지)
            </button>
            <button type="button" className={dangerBtn} disabled={busy} onClick={() => onAction({ action: 'REJECT' })}>
              해제
            </button>
          </>
        )}
        {kind === 'MISSING' && (
          <>
            <button
              type="button"
              className={mainBtn}
              disabled={busy}
              onClick={() => onAction({ action: 'ACKNOWLEDGE' })}
            >
              확인 (연결 유지)
            </button>
            <button type="button" className={dangerBtn} disabled={busy} onClick={() => onAction({ action: 'REJECT' })}>
              해제
            </button>
          </>
        )}
      </div>

      {/* [다른 도서관 고르기] → 이름으로 찾아서 누르면 CHANGE */}
      {changeOpen && (
        <div className="mt-4 rounded-lg border border-[#E0E0E0] p-3">
          <form onSubmit={handleSearch} className="flex gap-2">
            <input
              type="search"
              value={draft}
              onChange={(e) => setDraft(e.target.value)}
              maxLength={100}
              placeholder="우리 도서관 이름"
              aria-label="연결할 도서관 이름"
              className="h-9 min-w-0 flex-1 rounded-md border border-[#D9D9D9] px-2 text-sm"
            />
            <button type="submit" className="h-9 rounded-md bg-[#212121] px-3 text-sm text-white">
              찾기
            </button>
          </form>
          {search.status === 'loading' && <p className="mt-2 text-xs text-[#9E9E9E]">찾는 중…</p>}
          {search.status === 'failed' && <p className="mt-2 text-xs text-[#D32F2F]">도서관을 불러오지 못했어요</p>}
          {search.status === 'done' && search.items.length === 0 && (
            <p className="mt-2 text-xs text-[#9E9E9E]">이름이 맞는 도서관이 없어요</p>
          )}
          <ul className="mt-2">
            {search.items.map((library) => (
              <li key={library.id}>
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => onAction({ action: 'CHANGE', libraryId: library.id })}
                  className="flex w-full items-center gap-2 rounded-md px-2 py-2 text-left text-sm hover:bg-[#F5F5F5] disabled:opacity-40"
                >
                  <span className="min-w-0 flex-1 truncate">{library.name}</span>
                  <span className="shrink-0 text-xs text-[#9E9E9E]">
                    {library.districtName}
                    {library.active ? '' : ' · 숨김'}
                  </span>
                </button>
              </li>
            ))}
          </ul>
        </div>
      )}
    </aside>
  )
}
