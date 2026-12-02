import { useEffect, useState } from 'react'
import { Smartphone } from 'lucide-react'
import { updateMe } from '../../api/authApi'
import { getPushPublicKey } from '../../api/pushApi'
import { getPushStatus, isPushSupported, turnOffPush, turnOnPush } from '../../utils/webPush'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import PageHeader from '../../components/common/PageHeader'

// S15 알림 설정 (SB v1.1, API-ME-01 · ME-02). 회원만 (router의 RequireMember)
// 스위치를 누르면 즉시 그 칸만 저장 (퀴즈 1). 알림 칸은 본인 확인 필요 없음 (퀴즈 2)
// 화면은 먼저 바꿔 보여 주고, 실패하면 되돌림 (퀴즈 3). 성공하면 응답을 setMe (퀴즈 4)
// 7.9 '이 기기로 받을지'는 [알림 받기] 따로 (PUSH-01~03, 수빈 md). 스위치는 '무엇을 받을지'만
// 스위치를 다 꺼도 구독은 남김 (공지는 끌 수 없어서) → 지우는 건 위 박스의 [알림 끄기]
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

// 이 기기 알림 상태별 안내 (CHECKING · OFF는 버튼과 같이)
const PUSH_TEXT = {
  CHECKING: '알림 상태를 확인하는 중이에요',
  OFF: '이 기기로 알림을 받으려면 켜 주세요',
  ON: '이 기기에서 알림을 받고 있어요',
  DENIED: '브라우저(휴대폰) 설정에서 알림을 허용해 주세요', // 문구표 '알림 권한 거부·차단' + PC에서도 맞게
  SERVER_OFF: '지금은 알림을 쓸 수 없어요',
  UNSUPPORTED: '이 브라우저에서는 알림을 받을 수 없어요',
}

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
        on ? 'bg-primary' : 'bg-[#D9D9D9]'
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

  // 7.9 이 기기 알림: status = CHECKING | OFF | ON | DENIED | SERVER_OFF | UNSUPPORTED
  const [push, setPush] = useState({ status: 'CHECKING', publicKey: null })
  const [pushBusy, setPushBusy] = useState(false)

  // 들어올 때 기기 상태 + 서버 공개키를 미리 받아 둠 (클릭하자마자 권한을 묻기 위해)
  useEffect(() => {
    let alive = true
    Promise.all([getPushStatus(), isPushSupported() ? getPushPublicKey() : null])
      .then(([status, key]) => {
        if (!alive) return
        if (status === 'UNSUPPORTED') setPush({ status, publicKey: null })
        else if (!key?.enabled) setPush({ status: 'SERVER_OFF', publicKey: null })
        else setPush({ status, publicKey: key.publicKey })
      })
      .catch((err) => {
        if (!alive) return
        setPush({ status: 'SERVER_OFF', publicKey: null })
        showToast(err.message)
      })
    return () => {
      alive = false
    }
  }, [showToast])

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

  // [알림 받기] (꼭 클릭 안에서 바로, 7.9 퀴즈 1)
  const handlePushOn = () => {
    setPushBusy(true)
    turnOnPush(push.publicKey)
      .then((status) => setPush((prev) => ({ ...prev, status })))
      .catch((err) => showToast(err.code ? err.message : '알림을 켜지 못했어요. 다시 시도해 주세요.'))
      .finally(() => setPushBusy(false))
  }

  // [알림 끄기] (PUSH-03 + 브라우저 구독 끊기, NOTI-03 ④). 박스 안 버튼 (12/2)
  const handlePushOff = () => {
    setPushBusy(true)
    turnOffPush()
      .then(() => {
        setPush((prev) => ({ ...prev, status: 'OFF' }))
        showToast('이 기기에서 알림을 껐어요')
      })
      .catch((err) => showToast(err.code ? err.message : '알림을 끄지 못했어요. 다시 시도해 주세요.'))
      .finally(() => setPushBusy(false))
  }

  // 차단(DENIED)이면 브라우저가 다시 묻지 않아서 버튼은 숨기고 안내 문구만
  // 설정에서 다시 허용하면 다음에 들어올 때 OFF가 돼서 버튼이 다시 보임
  const canTurnOn = push.status === 'OFF'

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

        {/* 7.9 이 기기 알림 받기 (PUSH-01·02) */}
        <div className="mt-4 flex items-center gap-3 rounded-xl border border-[#EEEEEE] px-4 py-3">
          <p className="min-w-0 flex-1 text-sm text-[#616161]" aria-live="polite">
            {PUSH_TEXT[push.status]}
          </p>
          {canTurnOn && (
            <button
              type="button"
              onClick={handlePushOn}
              disabled={pushBusy}
              className="shrink-0 rounded-lg bg-primary px-3 py-2 text-sm font-medium text-white disabled:opacity-50"
            >
              알림 받기
            </button>
          )}
          {/* 끄기도 같은 박스 안, 켜기와 같은 자리 (12/2 피드백). 받고 있을 때만 (PUSH-03) */}
          {push.status === 'ON' && (
            <button
              type="button"
              onClick={handlePushOff}
              disabled={pushBusy}
              className="shrink-0 rounded-[3px] border border-[#B9A88F] bg-[#FFFDF8] px-3 py-2 font-['Gowun_Batang'] text-sm text-[#4A3424] disabled:opacity-50"
            >
              알림 끄기
            </button>
          )}
        </div>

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

        {/* #111: 관심 도서관마다 한 통 + 같은 날 인기 도서도 갈 수 있어서 '하루 한 번'은 뺌 (12/1) */}
        <p className="mt-4 text-xs text-[#9E9E9E]">밤 9시~아침 9시에는 알림을 보내지 않아요.</p>
      </div>
    </div>
  )
}
