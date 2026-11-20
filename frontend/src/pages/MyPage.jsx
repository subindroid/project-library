import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { logout } from '../api/authApi'
import Popup from '../components/Popup'
import { useAuth } from '../context/AuthContext'
import { useToast } from '../context/ToastContext'

// S8 마이페이지 (11/20 1단계: 닉네임 + 로그아웃만. 프로필·즐겨찾기·메뉴·탈퇴는 S8 본편에서)
// R2(#57)부터 백엔드를 다시 켜도 로그인이 안 풀려서, 로그아웃 버튼을 먼저 둠 (#58 리뷰 3)
export default function MyPage() {
  const { me, setMe } = useAuth()
  const navigate = useNavigate()
  const showToast = useToast()
  const [popupOpen, setPopupOpen] = useState(false)
  const [loggingOut, setLoggingOut] = useState(false)

  // 앱이 "비회원"이 되고 홈으로. replace: 뒤로가기로 회원 전용 S8에 안 돌아오게 (퀴즈 1·2)
  const goHomeAsGuest = () => {
    setMe(null)
    navigate('/', { replace: true })
  }

  // 팝업 [로그아웃] (API-AUTH-06)
  const handleLogout = () => {
    setPopupOpen(false)
    setLoggingOut(true)
    logout()
      .then(goHomeAsGuest)
      .catch((err) => {
        // 서버에선 이미 로그아웃돼 있었음(세션 만료 등) → 화면도 맞춰 주면 끝
        if (err.code === 'LOGIN_REQUIRED') {
          goHomeAsGuest()
          return
        }
        // 그 밖(인터넷 끊김 등): 서버 세션이 살아 있으니 화면도 로그인 그대로 + 토스트 (퀴즈 3·4)
        showToast(err.message)
      })
      .finally(() => setLoggingOut(false))
  }

  return (
    <div className="flex min-h-[calc(100vh-3.5rem)] flex-col">
      {/* 하단 탭 첫 화면이라 ← 없음 (SB S8) */}
      <header className="flex h-14 items-center justify-center border-b border-[#EEEEEE]">
        <h1 className="text-base font-bold text-[#212121]">마이페이지</h1>
      </header>

      <div className="flex flex-1 flex-col p-4">
        <p className="text-lg text-[#212121]">
          <span className="font-bold">{me.nickname}</span>님
        </p>
        {/* TODO(S8 본편): 프로필 사진·배경색, 즐겨찾기 도서관 3곳, 내 서재 요약, 메뉴(내 정보 수정·알림 설정·공지), 탈퇴 */}

        {/* 맨 아래 작은 글자 버튼 (SB S8 '로그아웃 · 탈퇴' 줄 자리) */}
        <button
          type="button"
          onClick={() => setPopupOpen(true)}
          disabled={loggingOut}
          className="mt-auto self-start py-3 text-sm text-[#616161] underline disabled:opacity-40"
        >
          {loggingOut ? '로그아웃하는 중…' : '로그아웃'}
        </button>
      </div>

      {/* 문구표: "로그아웃할까요?" [취소] [로그아웃] → 홈 (비회원) */}
      <Popup
        open={popupOpen}
        message="로그아웃할까요?"
        cancelLabel="취소"
        confirmLabel="로그아웃"
        onCancel={() => setPopupOpen(false)}
        onConfirm={handleLogout}
      />
    </div>
  )
}
