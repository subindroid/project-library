import { useState } from 'react'
import { Smartphone } from 'lucide-react'
import { updateMe } from '../../api/authApi'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import PageHeader from '../../components/common/PageHeader'

// S15 알림 설정 (SB v1.1, API-ME-01 · ME-02). 회원만 (router의 RequireMember)
// 스위치를 누르면 즉시 그 칸만 저장 (퀴즈 1). 알림 칸은 본인 확인 필요 없음 (퀴즈 2)
// 화면은 먼저 바꿔 보여 주고, 실패하면 되돌림 (퀴즈 3). 성공하면 응답을 setMe (퀴즈 4)
// 실제 알림 권한 묻기 · 푸시 구독은 7.5 Web Push 때
const ITEMS = [
  {
    key: 'eventEnabled', // /api/me push 칸
    field: 'pushEventEnabled', // ME-02 보낼 칸
    title: '관심 도서관 새 행사',
    desc: '즐겨찾기한 도서관에 새 행사가 생기면 알려 드려요',
  },
  {
    key: 'popularEnabled',
    field: 'pushPopularEnabled',
    title: '월 1회 내 또래 인기 도서',
    desc: '매달 내 성별·연령대에서 많이 읽은 책을 알려 드려요',
  },
  {
    key: 'reviewEnabled',
    field: 'pushReviewEnabled',
    title: '리뷰 남기기 알림',
    desc: '별점만 준 책은 3일 뒤 한 번 알려 드려요',
  },
]

// 켜짐/꺼짐 스위치. 화면 읽기 프로그램엔 "스위치, 켜짐"으로 읽힘
function Switch({ on, disabled, onClick, label }) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={on}
      aria-label={label}
      disabled={disabled}
      onClick={onClick}
      className={`relative h-7 w-12 shrink-0 rounded-full transition-colors disabled:opacity-50 ${
        on ? 'bg-[#212121]' : 'bg-[#D9D9D9]'
      }`}
    >
      <span
        className={`absolute top-1 h-5 w-5 rounded-full bg-white transition-all ${on ? 'left-6' : 'left-1'}`}
        aria-hidden="true"
      />
    </button>
  )
}

// 앱(홈 화면)으로 열었나 · 아이폰인가 (앱 켤 때 한 번만 봄)
function detectDevice() {
  const standalone =
    window.matchMedia('(display-mode: standalone)').matches || window.navigator.standalone === true
  const ios = /iPhone|iPad|iPod/i.test(navigator.userAgent)
  return { standalone, ios }
}

export default function NotificationSettingPage() {
  const { me, setMe } = useAuth()
  const showToast = useToast()
  const [device] = useState(detectDevice)

  // 지금 값 (서버 me.push). 누르면 화면부터 바꿈
  const [values, setValues] = useState(() => ({
    eventEnabled: me.push?.eventEnabled ?? false,
    popularEnabled: me.push?.popularEnabled ?? false,
    reviewEnabled: me.push?.reviewEnabled ?? false,
  }))
  const [savingKey, setSavingKey] = useState(null) // 보내는 중인 스위치 (연타 막기)

  const toggle = (item) => {
    const before = values[item.key]
    const next = !before
    setValues((prev) => ({ ...prev, [item.key]: next })) // 먼저 바꿔 보여 줌
    setSavingKey(item.key)
    updateMe({ [item.field]: next }) // 그 칸만 (퀴즈 1)
      .then((newMe) => setMe(newMe)) // 다른 화면도 같은 값 (퀴즈 4)
      .catch((err) => {
        setValues((prev) => ({ ...prev, [item.key]: before })) // 실패하면 되돌림 (퀴즈 3)
        showToast(err.message)
      })
      .finally(() => setSavingKey(null))
  }

  return (
    <div className="flex flex-col">
      <PageHeader title="알림 설정" />

      <div className="flex flex-col px-4 pb-6">
        {/* ② 설치 안내 (이미 앱으로 열었으면 숨김) */}
        {!device.standalone && (
          <div className="mt-4 flex items-start gap-2 rounded-xl bg-tint px-4 py-3 text-sm text-[#616161]">
            <Smartphone size={18} className="mt-0.5 shrink-0" aria-hidden="true" />
            <p>
              {device.ios
                ? '알림을 받으려면 홈 화면에 추가해 주세요. 공유 → 홈 화면에 추가 (iOS 16.4 이상)'
                : '앱으로 설치하면 알림을 더 편하게 받을 수 있어요'}
            </p>
          </div>
        )}

        {/* ③④⑤ 켜기·끄기 */}
        <ul className="mt-2">
          {ITEMS.map((item) => (
            <li key={item.key} className="flex items-center gap-3 border-b border-[#EEEEEE] py-4">
              <div className="min-w-0 flex-1">
                <p className="text-sm font-medium text-[#212121]">{item.title}</p>
                <p className="mt-0.5 text-xs text-[#9E9E9E]">{item.desc}</p>
              </div>
              <Switch
                on={values[item.key]}
                disabled={savingKey === item.key}
                onClick={() => toggle(item)}
                label={item.title}
              />
            </li>
          ))}

          {/* ⑥ 공지사항: 끌 수 없음 (회색 고정) */}
          <li className="flex items-center gap-3 border-b border-[#EEEEEE] py-4">
            <div className="min-w-0 flex-1">
              <p className="text-sm font-medium text-[#9E9E9E]">공지사항</p>
              <p className="mt-0.5 text-xs text-[#BDBDBD]">끌 수 없어요</p>
            </div>
            <Switch on disabled label="공지사항 (끌 수 없음)" />
          </li>
        </ul>

        <p className="mt-4 text-xs text-[#9E9E9E]">
          알림은 하루에 한 번까지만 보내고, 밤 9시~아침 9시에는 보내지 않아요.
        </p>
      </div>
    </div>
  )
}
