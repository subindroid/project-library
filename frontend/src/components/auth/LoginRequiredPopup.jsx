import { useLocation, useNavigate } from 'react-router-dom'
import Popup from '../common/Popup'
import { Lock } from 'lucide-react'

// 로그인 필요 팝업 (SB S6 ⑥~⑧, 문구표 LOGIN_REQUIRED)
// subject = 조사까지: "즐겨찾기는", "마이페이지는" (퀴즈 6)
// onLogin(선택) = [로그인하기]를 눌렀을 때만 (예: S3 "즐겨찾기 이어서" 메모 남기기)
// action(선택) = "○○ 수 있어요"의 동사. 기본 '쓸', 보기만 하는 곳은 '볼' (홈 리뷰, #71 리뷰)
export default function LoginRequiredPopup({ open, subject, action = '쓸', onClose, onLogin }) {
  const navigate = useNavigate()
  const location = useLocation()

  return (
    <Popup
      open={open}
icon={<Lock size={28} strokeWidth={1.6} aria-hidden="true" />}
      message={`${subject} 로그인하면 ${action} 수 있어요\n로그인 화면으로 이동할까요?`}
      cancelLabel="다음에"
      confirmLabel="로그인하기"
      onCancel={onClose}
      onConfirm={() => {
        onLogin?.()
        onClose()
        // 지금 주소를 from으로 → 로그인하고 여기로 돌아옴 (퀴즈 9)
        navigate('/login', { state: { from: location.pathname + location.search } })
      }}
    />
  )
}
