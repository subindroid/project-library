import { useEffect, useState } from 'react'
import { Search } from 'lucide-react'
import { useSearchParams } from 'react-router-dom'
import { getAdminLibraries, updateAdminLibrary } from '../../api/adminApi'
import { getDistricts } from '../../api/districtApi'
import { useToast } from '../../context/ToastContext'
import Dropdown from '../../components/common/Dropdown'
import Popup from '../../components/common/Popup'
import LibraryEditPanel from '../../components/admin/LibraryEditPanel'
import LibraryCreatePanel from '../../components/admin/LibraryCreatePanel'
import CodeLinkTab from '../../components/admin/CodeLinkTab'

// A2 도서관 관리 (관리자)
// 1단계: 목록 · 검색(이름 · 구 · 종류 · 파싱 실패만) · 숨김 / 다시 보이기 (ADM-05 · ADM-08)
// 2단계 상세 수정 · 좌표 · 운영시간 · 도서관 추가 (#106), 코드 연결 확인 탭 (ADM-10·11, ?view=code-links)
const SIZE = 20

// 위쪽 탭. 코드 연결은 주소 ?view=code-links와 같이 움직임 (대시보드 링크, 퀴즈 6)
const TABS = [
  { value: 'libraries', label: '도서관 목록' },
  { value: 'code-links', label: '코드 연결 확인' },
]

const TYPE_OPTIONS = [
  { value: '', label: '종류: 전체' },
  { value: 'PUBLIC', label: '공공' },
  { value: 'SMALL', label: '작은' },
  { value: 'NATIONAL', label: '국립' },
]
const PARSE_OPTIONS = [
  { value: '', label: '운영시간: 전체' },
  { value: 'true', label: '파싱 실패만' },
]
const TYPE_TEXT = { PUBLIC: '공공', SMALL: '작은', NATIONAL: '국립' }
const SOURCE_TEXT = { SEOUL: '서울', D4L: '정보나루', MANUAL: '직접 등록' }

// 운영시간 칸: 관리자가 직접 넣었으면 그게 먼저, 아니면 해석 성공 여부
const hoursText = (library) => {
  if (library.hoursManual) return '수동 입력'
  return library.hoursParseOk ? '정상' : '파싱 실패'
}

export default function AdminLibraryPage() {
  const showToast = useToast()

  const [districts, setDistricts] = useState([])
  const [draft, setDraft] = useState('') // 검색창에 치는 중인 글자
  // 대시보드 "파싱 실패 n"에서 오면 ?parseFail=true → 그 필터 켠 채로 시작
  const [searchParams, setSearchParams] = useSearchParams()
  const view = searchParams.get('view') === 'code-links' ? 'code-links' : 'libraries'
  const [query, setQuery] = useState(() => ({
    keyword: '',
    districtCode: '',
    type: '',
    parseFail: searchParams.get('parseFail') === 'true' ? 'true' : '',
    page: 0,
  }))
  const [retry, setRetry] = useState(0)
  const [result, setResult] = useState({ key: null, data: null, failed: false })
  const [target, setTarget] = useState(null) // 숨김 / 다시 보이기 팝업에 띄울 도서관
  const [saving, setSaving] = useState(false)
  const [editingId, setEditingId] = useState(null) // 상세 칸에 연 도서관 id
  const [creating, setCreating] = useState(false) // 도서관 추가 칸 열림 (상세 칸과 같은 자리, 하나만)

  // 이름표: 조건이 바뀌면 이름표도 바뀜 → 결과 이름표와 다르면 "불러오는 중" (A4와 같은 방법)
  const requestKey = `${query.keyword}|${query.districtCode}|${query.type}|${query.parseFail}|${query.page}|${retry}`
  const loading = result.key !== requestKey

  // 구 목록 (드롭다운용). 실패하면 '구: 전체'만 보임
  useEffect(() => {
    getDistricts()
      .then(setDistricts)
      .catch(() => {})
  }, [])

  useEffect(() => {
    let ignore = false
    getAdminLibraries({
      keyword: query.keyword || undefined, // 빈 칸이면 아예 안 보냄
      districtCode: query.districtCode || undefined,
      type: query.type || undefined,
      parseFail: query.parseFail || undefined,
            active: query.parseFail ? true : undefined, // 파싱 실패는 보이는 도서관만 (대시보드 숫자와 같은 기준)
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

  const districtOptions = [
    { value: '', label: '구: 전체' },
    ...districts.map((d) => ({ value: d.code, label: d.name })),
  ]

  const handleSearch = (e) => {
    e.preventDefault()
    setQuery((q) => ({ ...q, keyword: draft.trim(), page: 0 }))
  }

  // 조건이 바뀌면 늘 첫 쪽부터 (퀴즈 4)
  const changeFilter = (field) => (value) => setQuery((q) => ({ ...q, [field]: value, page: 0 }))
  const goPage = (page) => setQuery((q) => ({ ...q, page }))

    // 바뀐 도서관(서버 응답)으로 표의 그 줄만 바꿔 끼움 (숨김 · 상세 저장 둘 다 씀)
  const applyUpdated = (updated) =>
    setResult((prev) => ({
      ...prev,
      data: { ...prev.data, items: prev.data.items.map((l) => (l.id === updated.id ? { ...l, ...updated } : l)) },
    }))
  
    
  // 등록 성공: 추가 칸 닫고 → 목록 새로 → 새 도서관 상세 칸 열기 (운영시간 넣으라고, 퀴즈 3)
  const handleCreated = (created) => {
    setCreating(false)
    setEditingId(created.id)
    setRetry((n) => n + 1)
  }

  // 숨김 / 다시 보이기: 지우지 않고 active만 바꿈 (즐겨찾기 지킴, 퀴즈 2)
  const handleConfirm = () => {
    const library = target
    const nextActive = !library.active
    setTarget(null)
    setSaving(true)
    updateAdminLibrary(library.id, { active: nextActive })
      .then((updated) => {
        applyUpdated(updated) // 응답은 상세 모양이지만 목록 칸이 다 들어 있음
        showToast(nextActive ? `${updated.name}을(를) 다시 보이게 했어요` : `${updated.name}을(를) 숨겼어요`)
      })
      .catch((err) => showToast(err.message))
      .finally(() => setSaving(false))
  }

  return (
    <div className="flex flex-col gap-5">
      <h1 className="text-2xl font-bold">도서관 관리</h1>

      {/* 탭: 누르면 주소만 바꿈 (도서관 목록 = ?view 없음) */}
      <div className="flex gap-1 border-b border-[#E0E0E0]" role="tablist">
        {TABS.map((tab) => (
          <button
            key={tab.value}
            type="button"
            role="tab"
            aria-selected={view === tab.value}
            onClick={() => setSearchParams(tab.value === 'code-links' ? { view: 'code-links' } : {})}
            className={`-mb-px border-b-2 px-4 py-2 text-sm ${
              view === tab.value ? 'border-[#212121] font-bold text-[#212121]' : 'border-transparent text-[#9E9E9E]'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {view === 'code-links' && <CodeLinkTab />}
      {view === 'libraries' && (
      <div className="flex items-start gap-5">
      <section className="min-w-0 flex-1 rounded-xl border border-[#E0E0E0] bg-white p-5">
        {/* 검색 · 필터 (드롭다운은 고르면 바로) */}
        <div className="mb-4 flex flex-wrap items-center gap-2">
          <form onSubmit={handleSearch} className="flex w-72 items-center gap-2">
            <div className="relative flex-1">
              <input
                type="search"
                value={draft}
                onChange={(e) => setDraft(e.target.value)}
                maxLength={100}
                placeholder="이름 검색"
                aria-label="도서관 이름 검색"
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
            <Dropdown label="구" value={query.districtCode} options={districtOptions} onChange={changeFilter('districtCode')} />
          </div>
          <div className="w-32">
            <Dropdown label="종류" value={query.type} options={TYPE_OPTIONS} onChange={changeFilter('type')} />
          </div>
          <div className="w-36">
            <Dropdown label="운영시간" value={query.parseFail} options={PARSE_OPTIONS} onChange={changeFilter('parseFail')} />
          </div>
          <button
            type="button"
            onClick={() => {
              setEditingId(null)
              setCreating(true)
            }}
            className="ml-auto h-10 rounded-lg border border-[#212121] px-4 text-sm"
          >
            + 도서관 추가
          </button>
        </div>

        {result.failed && !loading ? (
          <div className="flex flex-col items-center gap-3 py-12 text-sm text-[#616161]">
            <p>도서관 목록을 불러오지 못했어요.</p>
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
            <p className="mb-2 text-xs text-[#9E9E9E]">총 {totalCount.toLocaleString()}곳</p>
            <table className="w-full table-fixed text-left text-sm">
              <thead className="border-y border-[#E0E0E0] bg-[#FAFAFA] text-xs text-[#616161]">
                <tr>
                  <th className="w-[30%] px-3 py-2 font-medium">이름</th>
                  <th className="px-3 py-2 font-medium">구</th>
                  <th className="px-3 py-2 font-medium">종류</th>
                  <th className="px-3 py-2 font-medium">출처</th>
                  <th className="px-3 py-2 font-medium">운영시간</th>
                  <th className="px-3 py-2 font-medium">상태</th>
                  <th className="px-3 py-2 font-medium" />
                </tr>
              </thead>
              <tbody>
                {items.map((library) => (
                  <tr
                    key={library.id}
                    className={`border-b border-[#F0F0F0] ${library.active ? '' : 'text-[#9E9E9E]'} ${
                      editingId === library.id ? 'bg-[#F5F5F5]' : ''
                    }`}
                  >
                    <td className="truncate px-3 py-3" title={library.name}>
                      {library.name}
                    </td>
                    <td className="px-3 py-3">{library.districtName}</td>
                    <td className="px-3 py-3">{TYPE_TEXT[library.libraryType] ?? library.libraryType}</td>
                    <td className="px-3 py-3">{SOURCE_TEXT[library.source] ?? library.source}</td>
                    <td
                      className={`px-3 py-3 ${!library.hoursManual && !library.hoursParseOk ? 'text-[#D32F2F]' : ''}`}
                    >
                      {hoursText(library)}
                    </td>
                    <td className="px-3 py-3">{library.active ? '보임' : '숨김'}</td>
                    <td className="px-3 py-3 text-right">
                      <button
                        type="button"
                        onClick={() => {
                          setCreating(false)
                          setEditingId(library.id)
                        }}
                        className="mr-1 rounded-md border border-[#D9D9D9] px-3 py-1 text-xs text-[#212121]"
                      >
                        수정
                      </button>
                      <button
                        type="button"
                        onClick={() => setTarget(library)}
                        disabled={saving}
                        className="rounded-md border border-[#D9D9D9] px-3 py-1 text-xs text-[#212121] disabled:opacity-40"
                      >
                        {library.active ? '숨김' : '다시 보이기'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {!loading && items.length === 0 && (
              <p className="py-12 text-center text-sm text-[#9E9E9E]">조건에 맞는 도서관이 없어요</p>
            )}

            {/* 쪽 넘기기 */}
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

      {creating ? (
        <LibraryCreatePanel districts={districts} onClose={() => setCreating(false)} onCreated={handleCreated} />
      ) : (
        editingId != null && (
          <LibraryEditPanel
            key={editingId}
            libraryId={editingId}
            onClose={() => setEditingId(null)}
            onSaved={applyUpdated}
          />
        )
      )}
      </div>
      )}
      
      {/* 숨김 문구는 SB A2 그대로 */}
      <Popup
        open={target != null}
        message={
          target?.active
            ? '이 도서관을 숨길까요?\n검색·지도에서 빠지고, 즐겨찾기는 지워지지 않아요'
            : '이 도서관을 다시 보이게 할까요?\n검색·지도에 다시 나와요'
        }
        confirmLabel={target?.active ? '숨김' : '다시 보이기'}
        onCancel={() => setTarget(null)}
        onConfirm={handleConfirm}
      />
    </div>
  )
}
