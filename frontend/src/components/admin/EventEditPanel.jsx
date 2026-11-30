import { useState } from 'react'
import { X } from 'lucide-react'
import { getAdminLibraries, updateAdminEvent } from '../../api/adminApi'
import { useToast } from '../../context/ToastContext'

// A3 보정 칸 (ADM-13). 행사 한 줄(목록 응답)을 그대로 받음 (행사 상세 API는 따로 없음)
// 보낸 칸만 바뀜. 지우기는 null (퀴즈 1). 도서관·제목·시간·요금을 고치면 수집이 이 행사를 안 덮어씀(manualOverride)
const FREE_OPTIONS = [
  ['', '확인 필요'],
  ['true', '무료'],
  ['false', '유료'],
]
const TARGET_OPTIONS = [
  ['', '자동 (대상 원문으로)'],
  ['CHILD', '어린이'],
  ['ADULT', '성인'],
  ['BOTH', '둘 다'],
]
const TARGET_TEXT = { CHILD: '어린이', ADULT: '성인', BOTH: '둘 다' }
const FIELD_TEXT = { title: '제목', timeText: '시간', free: '요금', targetGroup: '대상', libraryId: '도서관' }

const inputClass = 'h-9 w-full rounded-md border border-[#D9D9D9] px-2 text-sm'
const labelClass = 'mt-3 block text-xs text-[#616161]'

// 행사 → 입력칸 값 (null은 '')
const toForm = (e) => ({
  title: e.title ?? '',
  timeText: e.timeText ?? '',
  free: e.free == null ? '' : String(e.free),
  targetGroup: e.targetGroup ?? '',
})

// 입력칸 '' → null, 'true'/'false' → 참/거짓
const freeValue = (v) => (v === '' ? null : v === 'true')

export default function EventEditPanel({ event, onClose, onSaved }) {
  const showToast = useToast()
  const [base, setBase] = useState(event) // 마지막으로 저장된 행사 (바뀐 칸 비교 기준)
  const [form, setForm] = useState(() => toForm(event))
  // 도서관 고르기: undefined = 안 바꿈 / { id, name } = 이 도서관에 연결 / null = 연결 풀기
  const [library, setLibrary] = useState(undefined)
  const [libKeyword, setLibKeyword] = useState('')
  const [libResults, setLibResults] = useState(null)
  const [searching, setSearching] = useState(false)
  const [saving, setSaving] = useState(false)

  const set = (field) => (e) => setForm((prev) => ({ ...prev, [field]: e.target.value }))

  // 바뀐 칸만 모으기
  const body = {}
  let error = null
  const title = form.title.trim()
  if (title !== base.title) {
    if (title) body.title = title
    else error = '제목은 비울 수 없어요' // 서버도 막음
  }
  const timeText = form.timeText.trim()
  if (timeText !== (base.timeText ?? '')) body.timeText = timeText || null
  if (freeValue(form.free) !== base.free) body.free = freeValue(form.free)
  if ((form.targetGroup || null) !== base.targetGroup) body.targetGroup = form.targetGroup || null
  if (library !== undefined) body.libraryId = library?.id ?? null
  const dirty = Object.keys(body).length > 0

  // 도서관 이름으로 찾기 (보이는 도서관만, 5곳)
  const searchLibrary = () => {
    const keyword = libKeyword.trim()
    if (!keyword) return
    setSearching(true)
    getAdminLibraries({ keyword, active: true, size: 5 })
      .then((data) => setLibResults(data.items))
      .catch((err) => showToast(err.message))
      .finally(() => setSearching(false))
  }

  const handleSave = () => {
    if (error) {
      showToast(error)
      return
    }
    setSaving(true)
    updateAdminEvent(base.id, body)
      .then((updated) => {
        setBase(updated)
        setForm(toForm(updated))
        setLibrary(undefined)
        setLibResults(null)
        onSaved(updated) // 표의 그 줄도
        showToast('저장했어요')
      })
      .catch((err) => {
        const field = err.detail?.field
        if (err.code === 'INVALID_INPUT' && field) showToast(`${FIELD_TEXT[field] ?? field} 값을 확인해 주세요`)
        else showToast(err.message) // 숨긴·없는 도서관이면 LIBRARY_NOT_FOUND 문구
      })
      .finally(() => setSaving(false))
  }

  // 지금(저장 전) 보여 줄 연결 도서관
  const shownLibrary =
    library === undefined
      ? base.libraryName ?? (base.matchStatus === 'NOT_NEEDED' ? '도서관 아님' : '미매칭')
      : library
        ? `${library.name} (저장하면 연결)`
        : '연결 풀기 (저장하면 미매칭)'

  return (
    <aside className="w-96 shrink-0 rounded-xl border border-[#E0E0E0] bg-white p-5">
      <div className="flex items-center gap-2">
        <h2 className="min-w-0 flex-1 truncate text-base font-bold">보정 · {base.title}</h2>
        <button type="button" onClick={onClose} aria-label="닫기" className="text-[#616161]">
          <X size={18} aria-hidden="true" />
        </button>
      </div>

      {/* 원문 (보기만) */}
      <div className="mt-2 flex flex-col gap-0.5 text-xs text-[#9E9E9E]">
        <p>장소 원문: {base.placeRaw ?? '-'}</p>
        <p>
          기간: {base.startDate} ~ {base.endDate}
        </p>
        <p>
          대상 원문: {base.target ?? '-'} → 지금 {TARGET_TEXT[base.effectiveTargetGroup] ?? '-'}
        </p>
        <p>요금 원문: {base.feeRaw ?? '-'}</p>
        {base.manualOverride && <p className="text-[#B26A00]">직접 고친 행사라 다음 수집이 덮어쓰지 않아요</p>}
      </div>

      {/* 도서관 연결 */}
      <p className={labelClass}>연결 도서관</p>
      <p className="mt-1 text-sm">{shownLibrary}</p>
      <div className="mt-2 flex gap-2">
        <input
          value={libKeyword}
          onChange={(e) => setLibKeyword(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'Enter') searchLibrary()
          }}
          placeholder="도서관 이름으로 찾기"
          aria-label="연결할 도서관 찾기"
          className={inputClass}
        />
        <button
          type="button"
          onClick={searchLibrary}
          disabled={searching || !libKeyword.trim()}
          className="shrink-0 rounded-md border border-[#D9D9D9] px-3 text-xs disabled:opacity-40"
        >
          {searching ? '찾는 중…' : '찾기'}
        </button>
      </div>
      {libResults && (
        <ul className="mt-2 flex flex-col gap-1 rounded-md bg-[#FAFAFA] p-2 text-xs">
          {libResults.length === 0 && <li className="text-[#9E9E9E]">찾은 도서관이 없어요</li>}
          {libResults.map((l) => (
            <li key={l.id}>
              <button
                type="button"
                onClick={() => {
                  setLibrary({ id: l.id, name: l.name })
                  setLibResults(null)
                }}
                className="w-full text-left hover:underline"
              >
                {l.name} · {l.districtName}
              </button>
            </li>
          ))}
        </ul>
      )}
      {base.libraryId != null && (
        <button
          type="button"
          onClick={() => setLibrary(null)}
          className="mt-2 text-xs text-[#D32F2F] underline"
        >
          연결 풀기
        </button>
      )}

      {/* 보정 */}
      <label className={labelClass}>
        제목
        <input value={form.title} onChange={set('title')} maxLength={300} className={inputClass} />
      </label>
      <label className={labelClass}>
        시간 (비우면 지워요, 예: 14:00~15:00)
        <input value={form.timeText} onChange={set('timeText')} maxLength={200} className={inputClass} />
      </label>
      <div className="flex gap-2">
        <label className={`${labelClass} flex-1`}>
          요금
          <select value={form.free} onChange={set('free')} className={inputClass}>
            {FREE_OPTIONS.map(([value, text]) => (
              <option key={value} value={value}>
                {text}
              </option>
            ))}
          </select>
        </label>
        <label className={`${labelClass} flex-1`}>
          대상
          <select value={form.targetGroup} onChange={set('targetGroup')} className={inputClass}>
            {TARGET_OPTIONS.map(([value, text]) => (
              <option key={value} value={value}>
                {text}
              </option>
            ))}
          </select>
        </label>
      </div>

      <button
        type="button"
        onClick={handleSave}
        disabled={!dirty || saving}
        className="mt-5 h-10 w-full rounded-lg bg-[#212121] text-sm text-white disabled:bg-[#BDBDBD]"
      >
        {saving ? '저장하는 중…' : '저장'}
      </button>
    </aside>
  )
}
