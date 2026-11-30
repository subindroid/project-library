import { useState } from 'react'
import { X } from 'lucide-react'
import { createAdminLibrary, geocodeAddress } from '../../api/adminApi'
import { useToast } from '../../context/ToastContext'

// A2 도서관 직접 등록 (ADM-07 → 201, source = MANUAL: 서울 수집이 안 건드림)
// 필수: 이름 · 종류 · 구 · 주소 (퀴즈 1). 운영시간은 등록 뒤 상세 칸에서 (퀴즈 2)
const TYPE_OPTIONS = [
  ['PUBLIC', '공공'],
  ['SMALL', '작은'],
  ['NATIONAL', '국립'],
]

const FIELD_TEXT = {
  name: '이름',
  libraryType: '종류',
  districtCode: '구',
  address: '주소',
  phone: '전화',
  homepageUrl: '홈페이지',
  notice: '안내',
  lat: '좌표',
  lng: '좌표',
}

const inputClass = 'h-9 w-full rounded-md border border-[#D9D9D9] px-2 text-sm'
const labelClass = 'mt-3 block text-xs text-[#616161]'

const EMPTY = {
  name: '',
  libraryType: 'SMALL',
  districtCode: '',
  address: '',
  phone: '',
  homepageUrl: '',
  notice: '',
  lat: '',
  lng: '',
}

// 화면 → POST body. 빈 선택 칸은 안 보냄, 좌표는 둘 다 있을 때만
function buildBody(form) {
  const name = form.name.trim()
  const address = form.address.trim()
  if (!name || !form.districtCode || !address) return { error: '이름 · 구 · 주소는 꼭 넣어 주세요' }

  const body = { name, libraryType: form.libraryType, districtCode: form.districtCode, address }
  for (const field of ['phone', 'homepageUrl', 'notice']) {
    const value = form[field].trim()
    if (value) body[field] = value
  }
  if (form.lat.trim() || form.lng.trim()) {
    const lat = Number(form.lat)
    const lng = Number(form.lng)
    if (!form.lat.trim() || !form.lng.trim() || Number.isNaN(lat) || Number.isNaN(lng)) {
      return { error: '좌표는 위도·경도를 둘 다 숫자로 넣어 주세요 (없으면 둘 다 비우기)' }
    }
    body.lat = lat
    body.lng = lng
  }
  return { body }
}

export default function LibraryCreatePanel({ districts, onClose, onCreated }) {
  const showToast = useToast()
  const [form, setForm] = useState(EMPTY)
  const [saving, setSaving] = useState(false)
  const [geo, setGeo] = useState({ loading: false, items: null })

  const set = (field) => (e) => setForm((prev) => ({ ...prev, [field]: e.target.value }))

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

  const pickCandidate = (c) => {
    setForm((prev) => ({ ...prev, lat: String(c.lat), lng: String(c.lng) }))
    setGeo({ loading: false, items: null })
  }

  const handleCreate = () => {
    const { body, error } = buildBody(form)
    if (error) {
      showToast(error)
      return
    }
    setSaving(true)
    createAdminLibrary(body)
      .then((created) => {
        showToast(`${created.name}을(를) 등록했어요. 운영시간을 넣어 주세요`)
        onCreated(created) // 부르는 쪽이 목록 새로고침 + 상세 칸 열기 (퀴즈 3)
      })
      .catch((err) => {
        const field = err.detail?.field
        if (err.code === 'INVALID_INPUT' && field) showToast(`${FIELD_TEXT[field] ?? field} 값을 확인해 주세요`)
        else showToast(err.message)
        setSaving(false) // 성공하면 칸이 닫혀서 안 바꿈
      })
  }

  return (
    <aside className="w-96 shrink-0 rounded-xl border border-[#E0E0E0] bg-white p-5">
      <div className="flex items-center gap-2">
        <h2 className="flex-1 text-base font-bold">도서관 추가</h2>
        <button type="button" onClick={onClose} aria-label="닫기" className="text-[#616161]">
          <X size={18} aria-hidden="true" />
        </button>
      </div>
      <p className="mt-1 text-xs text-[#9E9E9E]">직접 등록한 도서관은 서울 수집이 바꾸지 않아요</p>

      <label className={labelClass}>
        이름 *
        <input value={form.name} onChange={set('name')} maxLength={100} className={inputClass} />
      </label>
      <div className="flex gap-2">
        <label className={`${labelClass} flex-1`}>
          종류 *
          <select value={form.libraryType} onChange={set('libraryType')} className={inputClass}>
            {TYPE_OPTIONS.map(([value, text]) => (
              <option key={value} value={value}>
                {text}
              </option>
            ))}
          </select>
        </label>
        <label className={`${labelClass} flex-1`}>
          구 *
          <select value={form.districtCode} onChange={set('districtCode')} className={inputClass}>
            <option value="">구 고르기</option>
            {districts.map((d) => (
              <option key={d.code} value={d.code}>
                {d.name}
              </option>
            ))}
          </select>
        </label>
      </div>
      <label className={labelClass}>
        주소 *
        <input value={form.address} onChange={set('address')} maxLength={200} className={inputClass} />
      </label>
      <label className={labelClass}>
        전화
        <input value={form.phone} onChange={set('phone')} maxLength={50} className={inputClass} />
      </label>
      <label className={labelClass}>
        홈페이지
        <input value={form.homepageUrl} onChange={set('homepageUrl')} maxLength={300} className={inputClass} />
      </label>
      <label className={labelClass}>
        안내 한 줄
        <input value={form.notice} onChange={set('notice')} maxLength={200} className={inputClass} />
      </label>

      <p className={labelClass}>좌표 (없으면 지도에만 안 나와요)</p>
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

      <button
        type="button"
        onClick={handleCreate}
        disabled={saving}
        className="mt-5 h-10 w-full rounded-lg bg-[#212121] text-sm text-white disabled:bg-[#BDBDBD]"
      >
        {saving ? '등록하는 중…' : '등록'}
      </button>
    </aside>
  )
}
