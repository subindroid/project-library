import { useEffect, useState } from 'react'
import { X } from 'lucide-react'
import { geocodeAddress, getAdminLibrary, updateAdminLibrary } from '../../api/adminApi'
import { useToast } from '../../context/ToastContext'
import LibraryHoursEditor from './LibraryHoursEditor'

// A2 상세 칸 (ADM-06 보기 · ADM-08 수정 · ADM-18 좌표 찾기)
// 부르는 쪽이 key={도서관 id}를 줌 → 다른 도서관을 누르면 칸이 새로 만들어지고, 늦게 온 앞 도서관 응답은 버림 (퀴즈 4)
const SOURCE_TEXT = { SEOUL: '서울', D4L: '정보나루', MANUAL: '직접 등록' }

// INVALID_INPUT detail.field → 화면 이름
const FIELD_TEXT = {
  name: '이름',
  address: '주소',
  phone: '전화',
  homepageUrl: '홈페이지',
  notice: '안내',
  lat: '좌표',
  lng: '좌표',
}

const inputClass = 'h-9 w-full rounded-md border border-[#D9D9D9] px-2 text-sm'
const labelClass = 'mt-3 block text-xs text-[#616161]'

// 서버 상세 → 입력칸 값 (null은 빈칸, 좌표는 글자로)
const toForm = (d) => ({
  name: d.name ?? '',
  address: d.address ?? '',
  phone: d.phone ?? '',
  homepageUrl: d.homepageUrl ?? '',
  notice: d.notice ?? '',
  lat: d.lat != null ? String(d.lat) : '',
  lng: d.lng != null ? String(d.lng) : '',
})

// 바뀐 칸만 모으기 (퀴즈 2). 지운 칸은 '' (퀴즈 1). 문제가 있으면 error
function buildBody(form, original) {
  const before = toForm(original)
  const body = {}

  for (const field of ['name', 'address']) {
    const value = form[field].trim()
    if (value === before[field]) continue
    if (!value) return { error: `${FIELD_TEXT[field]}을(를) 입력해 주세요` } // 이름·주소는 못 지움
    body[field] = value
  }
  for (const field of ['phone', 'homepageUrl', 'notice']) {
    const value = form[field].trim()
    if (value !== before[field]) body[field] = value // '' = 지우기
  }

  // 좌표는 둘 중 하나라도 바뀌면 둘 다 보냄 (서버 규칙)
  if (form.lat.trim() !== before.lat || form.lng.trim() !== before.lng) {
    const lat = Number(form.lat)
    const lng = Number(form.lng)
    if (!form.lat.trim() || !form.lng.trim() || Number.isNaN(lat) || Number.isNaN(lng)) {
      return { error: '좌표는 위도·경도를 둘 다 숫자로 넣어 주세요' }
    }
    body.lat = lat
    body.lng = lng
  }
  return { body }
}

export default function LibraryEditPanel({ libraryId, onClose, onSaved }) {
  const showToast = useToast()
  const [retry, setRetry] = useState(0)
  const [result, setResult] = useState({ key: null, data: null, failed: false })
  const [form, setForm] = useState(null)
  const [saving, setSaving] = useState(false)
  const [geo, setGeo] = useState({ loading: false, items: null }) // 좌표 후보

  const requestKey = `${libraryId}|${retry}`
  const loading = result.key !== requestKey

  useEffect(() => {
    let ignore = false
    getAdminLibrary(libraryId)
      .then((data) => {
        if (ignore) return
        setResult({ key: requestKey, data, failed: false })
        setForm(toForm(data))
      })
      .catch(() => {
        if (!ignore) setResult({ key: requestKey, data: null, failed: true })
      })
    return () => {
      ignore = true // 칸이 사라지면(다른 도서관 누름) 늦게 온 답 버림
    }
  }, [libraryId, requestKey])

  const library = result.data
  const set = (field) => (e) => setForm((prev) => ({ ...prev, [field]: e.target.value }))
  const { body, error } = form && library ? buildBody(form, library) : { body: {} }
  const dirty = body != null && Object.keys(body).length > 0

  // [주소로 좌표 찾기]: 입력칸 주소로 후보 받기 (저장은 안 함)
  const handleGeocode = () => {
    const address = form.address.trim()
    if (!address) return
    setGeo({ loading: true, items: null })
    geocodeAddress(address)
      .then((items) => setGeo({ loading: false, items }))
      .catch((err) => {
        setGeo({ loading: false, items: null })
        showToast(err.message)
      })
  }

  // 후보 고르기 → 좌표 칸 채움 (서울 밖은 버튼이 막혀 있음, 퀴즈 3)
  const pickCandidate = (c) => {
    setForm((prev) => ({ ...prev, lat: String(c.lat), lng: String(c.lng) }))
    setGeo({ loading: false, items: null })
  }

    // 운영시간 저장 뒤: 상세 값만 바꿈 (위 입력칸은 안 건드림 → 고치던 이름 등이 안 날아감) + 표 줄도
  const handleHoursSaved = (updated) => {
    setResult((prev) => ({ ...prev, data: updated }))
    onSaved(updated)
  }

  const handleSave = () => {
    if (error) {
      showToast(error)
      return
    }
    setSaving(true)
    updateAdminLibrary(libraryId, body)
      .then((updated) => {
        setResult((prev) => ({ ...prev, data: updated }))
        setForm(toForm(updated))
        onSaved(updated) // 표의 그 줄도 바꿈
        showToast('저장했어요')
      })
      .catch((err) => {
        const field = err.detail?.field
        if (err.code === 'INVALID_INPUT' && field) showToast(`${FIELD_TEXT[field] ?? field} 값을 확인해 주세요`)
        else showToast(err.message)
      })
      .finally(() => setSaving(false))
  }

  return (
    <aside className="w-96 shrink-0 rounded-xl border border-[#E0E0E0] bg-white p-5">
      <div className="flex items-center gap-2">
        <h2 className="min-w-0 flex-1 truncate text-base font-bold">상세 · {library?.name ?? '…'}</h2>
        <button type="button" onClick={onClose} aria-label="닫기" className="text-[#616161]">
          <X size={18} aria-hidden="true" />
        </button>
      </div>

      {result.failed && !loading && (
        <div className="flex flex-col items-center gap-3 py-12 text-sm text-[#616161]">
          <p>상세를 불러오지 못했어요.</p>
          <button
            type="button"
            onClick={() => setRetry((n) => n + 1)}
            className="rounded-lg border border-[#D9D9D9] px-4 py-2"
          >
            다시 시도
          </button>
        </div>
      )}
      {loading && <p className="py-12 text-center text-sm text-[#9E9E9E]">불러오는 중…</p>}

      {!loading && library && form && (
        <>
          <p className="mt-2 text-xs text-[#9E9E9E]">
            출처 {SOURCE_TEXT[library.source] ?? library.source} · {library.districtName} ·{' '}
            {library.active ? '보임' : '숨김'}
          </p>

          <label className={labelClass}>
            이름
            <input value={form.name} onChange={set('name')} maxLength={100} className={inputClass} />
          </label>
          <label className={labelClass}>
            주소
            <input value={form.address} onChange={set('address')} maxLength={200} className={inputClass} />
          </label>
          <label className={labelClass}>
            전화 (비우면 지워요)
            <input value={form.phone} onChange={set('phone')} maxLength={50} className={inputClass} />
          </label>
          <label className={labelClass}>
            홈페이지 (비우면 지워요)
            <input value={form.homepageUrl} onChange={set('homepageUrl')} maxLength={300} className={inputClass} />
          </label>
          <label className={labelClass}>
            안내 한 줄 (비우면 지워요)
            <input value={form.notice} onChange={set('notice')} maxLength={200} className={inputClass} />
          </label>

          {/* 좌표: 직접 넣거나 주소로 찾기 */}
          <p className={labelClass}>좌표 (위도, 경도 · 서울 안만)</p>
          <div className="mt-1 flex gap-2">
            <input value={form.lat} onChange={set('lat')} placeholder="위도" aria-label="위도" className={inputClass} />
            <input value={form.lng} onChange={set('lng')} placeholder="경도" aria-label="경도" className={inputClass} />
          </div>
          <button
            type="button"
            onClick={handleGeocode}
            disabled={geo.loading || !form.address.trim()}
            className="mt-2 rounded-md border border-[#D9D9D9] px-3 py-1 text-xs disabled:opacity-40"
          >
            {geo.loading ? '찾는 중…' : '주소로 좌표 찾기'}
          </button>
          {geo.items && (
            <ul className="mt-2 flex flex-col gap-1 rounded-md bg-[#FAFAFA] p-2 text-xs">
              {geo.items.length === 0 && <li className="text-[#9E9E9E]">찾은 주소가 없어요. 주소를 고쳐서 다시 찾아 보세요</li>}
              {geo.items.map((c) => (
                <li key={`${c.lat},${c.lng}`}>
                  <button
                    type="button"
                    onClick={() => pickCandidate(c)}
                    disabled={!c.inSeoul}
                    className="w-full text-left hover:underline disabled:text-[#BDBDBD] disabled:no-underline"
                  >
                    {c.roadAddress ?? c.address} ({c.lat}, {c.lng}){!c.inSeoul && ' · 서울 밖'}
                  </button>
                </li>
              ))}
            </ul>
          )}

          {/* 운영시간 원문 (보기만, 3단계에서 직접 입력) */}
          <p className={labelClass}>운영시간 원문</p>
          <p className="mt-1 text-xs break-all whitespace-pre-line text-[#424242]">{library.hoursRaw || '-'}</p>
          
          <LibraryHoursEditor library={library} onSaved={handleHoursSaved} />

          <button
            type="button"
            onClick={handleSave}
            disabled={!dirty || saving}
            className="mt-5 h-10 w-full rounded-lg bg-[#212121] text-sm text-white disabled:bg-[#BDBDBD]"
          >
            {saving ? '저장하는 중…' : '기본 정보 저장'}
          </button>
        </>
      )}
    </aside>
  )
}
