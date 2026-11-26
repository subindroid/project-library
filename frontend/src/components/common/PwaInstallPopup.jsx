import { useEffect, useState } from 'react'

// S1-1 PWA 설치 안내 팝업 (SB O-pwa)
// - 처음 방문 때 한 번. [다음에]나 설치를 끝내면 다시 안 뜸 (localStorage)
// - 이미 설치해서 앱으로 열었거나 PC면 안 뜸
// - 안드로이드 크롬: 브라우저가 "설치 가능" 신호(beforeinstallprompt)를 주면 [설치하기]
// - 아이폰 사파리: 그런 신호가 없어서 버튼 대신 "공유 → 홈 화면에 추가" 안내만 (퀴즈 1)
// ready = 스플래시가 걷혔나 (스플래시 위에 겹치지 않게)
const DISMISSED_KEY = 'pwaPromptDismissed'

function detect() {
  const ua = navigator.userAgent
  const ios = /iPhone|iPad|iPod/i.test(ua)
  const android = /Android/i.test(ua)
  const standalone =
    window.matchMedia('(display-mode: standalone)').matches || window.navigator.standalone === true
  let dismissed = false
  try {
    dismissed = localStorage.getItem(DISMISSED_KEY) === 'true'
  } catch {
    dismissed = false // 저장소를 못 쓰는 브라우저면 그냥 보여 줌
  }
  return { ios, android, skip: standalone || dismissed || !(ios || android) }
}

function remember() {
  try {
    localStorage.setItem(DISMISSED_KEY, 'true')
  } catch {
    // 저장 못 하면 다음 방문 때 또 뜸 (큰 문제 아님)
  }
}

export default function PwaInstallPopup({ ready }) {
  const [env] = useState(detect) // 앱 켤 때 한 번만 확인
  const [installEvent, setInstallEvent] = useState(null) // 안드로이드 설치 신호
  const [closed, setClosed] = useState(false)

  useEffect(() => {
    if (env.skip || !env.android) return
    const onPrompt = (e) => {
      e.preventDefault() // 크롬이 자기 배너를 바로 띄우지 않게 → 우리 팝업에서 띄움
      setInstallEvent(e)
    }
    const onInstalled = () => {
      remember()
      setClosed(true)
    }
    window.addEventListener('beforeinstallprompt', onPrompt)
    window.addEventListener('appinstalled', onInstalled)
    return () => {
      window.removeEventListener('beforeinstallprompt', onPrompt)
      window.removeEventListener('appinstalled', onInstalled)
    }
  }, [env])

  const open = ready && !closed && !env.skip && (env.ios || installEvent != null)
  if (!open) return null

  const close = () => {
    remember()
    setClosed(true)
  }

  const install = () => {
    installEvent.prompt() // 크롬 설치 창
    installEvent.userChoice.finally(close) // 설치하든 취소하든 팝업은 닫고 다시 안 띄움
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40">
      {/* 화면 읽기 프로그램이 "팝업"으로 알아듣게 (#PR 리뷰) */}
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="pwa-popup-title"
        className="flex w-[300px] flex-col gap-3 rounded-2xl border border-[#d9d9d9] bg-white px-4 py-[22px]"
      >
        <img src="/pwa/icon-192.png" alt="" className="mx-auto h-20 w-20 rounded-2xl" />
        <p id="pwa-popup-title" className="text-base font-bold text-[#212121]">
          홈 화면에 추가하면 앱처럼 쓸 수 있어요
        </p>
        {env.ios && (
          <p className="text-sm text-[#616161]">
            아래 공유 버튼 → 홈 화면에 추가
            <br />
            알림을 받으려면 설치가 필요해요 (iOS 16.4 이상)
          </p>
        )}
        {installEvent && (
          <button
            type="button"
            onClick={install}
            className="rounded-lg bg-[#212121] py-3 text-sm font-medium text-white"
          >
            설치하기
          </button>
        )}
        <button
          type="button"
          onClick={close}
          className="rounded-lg border border-[#d9d9d9] bg-white py-3 text-sm font-medium text-[#212121]"
        >
          {env.ios ? '확인' : '다음에'}
        </button>
      </div>
    </div>
  )
}
