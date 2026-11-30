import { useState } from 'react'
import { X } from 'lucide-react'
import { replaceLibraryHours } from '../../api/adminApi'
import { useToast } from '../../context/ToastContext'

// A2 운영시간 직접 입력 (ADM-09 PUT = 통째로 바꾸기, 퀴즈 1)
// 저장하면 hoursManual = true → 다음 서울 수집이 이 운영시간을 안 덮어씀
const DAYS = [
  ['MON', '월'],
  ['TUE', '화'],
  ['WED', '수'],
  ['THU', '목'],
  ['FRI', '금'],
  ['SAT', '토'],
  ['SUN', '일'],
]
const MAX_PERIODS = 3 // 하루 구간 (점심시간 등)

// "09:00" ~ "23:59", 하루 끝은 "24:00" (퀴즈 3)
const TIME_RULE = /^(([01]\d|2[0-3]):[0-5]\d|24:00)$/

const HOLIDAY_OPTIONS = [
  ['', '모름'],
  ['true', '쉼'],
  ['false', '안 쉼'],
]

// 서버 INVALID_INPUT detail.field → 안내
const FIELD_TEXT = {
  hours: '운영시간을 확인해 주세요 (여는 시각 < 닫는 시각, 구간 겹침 없이)',
  closedWeekdays: '휴관 요일이 운영 요일과 겹쳐요',
  closedNthRule: 'n번째 휴관은 2,4:MON처럼 적어 주세요',
}

const emptyPeriod = () => ({ open: '', close: '' })

// 서버 상세 → 요일별 입력 상태 { MON: { closed, periods: [{ open, close }] }, … }
function toDays(library) {
  const days = {}
  for (const [code] of DAYS) {
    const found = library.hours.find((h) => h.day === code)
    days[code] = {
      closed: library.closedWeekdays.includes(code),
      periods: found ? found.periods.map((p) => ({ ...p })) : [emptyPeriod()],
    }
  }
  return days
}

// 화면 → PUT body. 휴관 요일은 hours에 안 넣고 closedWeekdays에만 (퀴즈 2). 빈 구간은 뺌
function buildBody(days, holiday, nthRule) {
  const hours = []
  const closedWeekdays = []
  for (const [code, label] of DAYS) {
    const day = days[code]
    if (day.closed) {
      closedWeekdays.push(code)
      continue
    }
    const periods = day.periods
      .map((p) => ({ open: p.open.trim(), close: p.close.trim() }))
      .filter((p) => p.open || p.close)
    for (const p of periods) {
      if (!TIME_RULE.test(p.open) || !TIME_RULE.test(p.close)) {
        return { error: `${label}요일 시각은 09:00처럼 적어 주세요 (밤 12시는 24:00)` }
      }
    }
    if (periods.length > 0) hours.push({ day: code, periods })
  }
  return {
    body: {
      hours,
      closedWeekdays,
      closedOnHoliday: holiday === '' ? null : holiday === 'true',
      closedNthRule: nthRule.trim() || null,
    },
  }
}

const timeInputClass = 'h-8 w-16 rounded border border-[#D9D9D9] px-1 text-center text-xs disabled:bg-[#F5F5F5]'

export default function LibraryHoursEditor({ library, onSaved }) {
  const showToast = useToast()
  const [days, setDays] = useState(() => toDays(library))
  const [holiday, setHoliday] = useState(library.closedOnHoliday == null ? '' : String(library.closedOnHoliday))
  const [nthRule, setNthRule] = useState(library.closedNthRule ?? '')
  const [saving, setSaving] = useState(false)

  const updateDay = (code, changes) => setDays((prev) => ({ ...prev, [code]: { ...prev[code], ...changes } }))

  const setPeriod = (code, index, field, value) =>
    updateDay(code, {
      periods: days[code].periods.map((p, i) => (i === index ? { ...p, [field]: value } : p)),
    })

  const addPeriod = (code) => updateDay(code, { periods: [...days[code].periods, emptyPeriod()] })

  const removePeriod = (code, index) =>
    updateDay(code, { periods: days[code].periods.filter((_, i) => i !== index) })

  const handleSave = () => {
    const { body, error } = buildBody(days, holiday, nthRule)
    if (error) {
      showToast(error)
      return
    }
    setSaving(true)
    replaceLibraryHours(library.id, body)
      .then((updated) => {
        onSaved(updated)
        showToast('운영시간을 저장했어요')
      })
      .catch((err) => {
        const field = err.detail?.field
        if (err.code === 'INVALID_INPUT' && FIELD_TEXT[field]) showToast(FIELD_TEXT[field])
        else showToast(err.message)
      })
      .finally(() => setSaving(false))
  }

  return (
    <div className="mt-4 border-t border-[#EEEEEE] pt-4">
      <p className="text-xs font-medium text-[#212121]">운영시간 직접 입력</p>
      <p className="mt-0.5 text-xs text-[#9E9E9E]">
        {library.hoursManual ? '지금 직접 넣은 운영시간이에요.' : '저장하면'} 다음 수집 때 덮어쓰지 않아요
      </p>

      <ul className="mt-2 flex flex-col gap-1.5">
        {DAYS.map(([code, label]) => {
          const day = days[code]
          return (
            <li key={code} className="flex items-start gap-2 text-xs">
              <span className="w-4 pt-2">{label}</span>
              <label className="flex items-center gap-1 pt-2">
                <input
                  type="checkbox"
                  checked={day.closed}
                  onChange={(e) => updateDay(code, { closed: e.target.checked })}
                />
                휴관
              </label>
              <div className="flex flex-1 flex-col gap-1">
                {day.periods.map((p, i) => (
                  <div key={i} className="flex items-center gap-1">
                    <input
                      value={p.open}
                      onChange={(e) => setPeriod(code, i, 'open', e.target.value)}
                      disabled={day.closed}
                      placeholder="09:00"
                      aria-label={`${label}요일 여는 시각`}
                      className={timeInputClass}
                    />
                    ~
                    <input
                      value={p.close}
                      onChange={(e) => setPeriod(code, i, 'close', e.target.value)}
                      disabled={day.closed}
                      placeholder="18:00"
                      aria-label={`${label}요일 닫는 시각`}
                      className={timeInputClass}
                    />
                    {day.periods.length > 1 && (
                      <button
                        type="button"
                        onClick={() => removePeriod(code, i)}
                        disabled={day.closed}
                        aria-label="이 구간 지우기"
                        className="text-[#9E9E9E] disabled:opacity-40"
                      >
                        <X size={14} aria-hidden="true" />
                      </button>
                    )}
                    {i === day.periods.length - 1 && day.periods.length < MAX_PERIODS && (
                      <button
                        type="button"
                        onClick={() => addPeriod(code)}
                        disabled={day.closed}
                        className="text-[#1565C0] disabled:opacity-40"
                      >
                        + 구간
                      </button>
                    )}
                  </div>
                ))}
              </div>
            </li>
          )
        })}
      </ul>

      <div className="mt-3 flex items-center gap-2 text-xs">
        <span>공휴일</span>
        <select
          value={holiday}
          onChange={(e) => setHoliday(e.target.value)}
          className="h-8 rounded border border-[#D9D9D9] px-1"
        >
          {HOLIDAY_OPTIONS.map(([value, text]) => (
            <option key={value} value={value}>
              {text}
            </option>
          ))}
        </select>
        <span className="ml-2">n번째 휴관</span>
        <input
          value={nthRule}
          onChange={(e) => setNthRule(e.target.value)}
          placeholder="2,4:MON"
          aria-label="매월 n번째 휴관 규칙"
          className="h-8 w-24 rounded border border-[#D9D9D9] px-1"
        />
      </div>
      <p className="mt-1 text-xs text-[#9E9E9E]">빈 요일은 운영 정보 없음으로 저장돼요</p>

      <button
        type="button"
        onClick={handleSave}
        disabled={saving}
        className="mt-3 h-9 w-full rounded-lg border border-[#212121] text-sm text-[#212121] disabled:opacity-40"
      >
        {saving ? '저장하는 중…' : '운영시간 저장'}
      </button>
    </div>
  )
}
