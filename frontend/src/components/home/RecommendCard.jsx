import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import Popup from '../Popup'

// S1 홈 추천 카드. 회원은 S9 추천으로, 비회원은 로그인 필요 팝업(O-login)
export default function RecommendCard({ isLoggedIn }) {
  const [popupOpen, setPopupOpen] = useState(false)
  const navigate = useNavigate()

  const handleClick = () => {
    if (isLoggedIn) {
      navigate('/recommend')
    } else {
      setPopupOpen(true)
    }
  }

  return (
    <>
      <button
        type="button"
        onClick={handleClick}
        className="flex flex-col gap-1 rounded-xl border border-[#d9d9d9] bg-white px-4 py-4 text-left"
      >
        <span className="text-base font-bold text-[#212121]">내 취향에 맞는 책, 갈 수 있는 도서관에서</span>
        <span className="text-sm text-[#616161]">질문 4개로 추천 받기 →</span>
      </button>
      <Popup
        open={popupOpen}
        icon="🔒"
        message={'추천은 로그인하면 쓸 수 있어요\n로그인 화면으로 이동할까요?'}
        cancelLabel="다음에"
        confirmLabel="로그인하기"
        onCancel={() => setPopupOpen(false)}
        onConfirm={() => navigate('/login')}
      />
    </>
  )
}
