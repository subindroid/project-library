import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import Popup from '../components/Popup'
import { useToast } from '../context/ToastContext'

// TODO(API): 5.4 도서관 조회 API 나오면 id로 받아오기. 지금은 가짜 데이터
// TODO(5.4, 수빈 리뷰): 전화 없으면 "정보 없음"(tel 링크 X) / 번호 두 개면 tel:엔 첫 번호만
// TODO(5.4, 수빈 리뷰): 휴관 중 "현재 휴관중" · 운영시간 못 읽음 "운영시간 확인 필요" + 원문 · 국립 3곳 안내 한 줄
// TODO(5.4, 수빈 리뷰): 정보 기준 문구를 source(출처)·updatedAt(갱신일)로 바꾸기
const library = {
  name: '역삼푸른솔도서관',
  type: '공공도서관',
  district: '강남구',
  address: '서울 강남구 테헤란로7길 21',
  phone: '02-000-0000',
  hours: '평일 09:00–22:00 / 주말 09:00–17:00',
  closedDays: '매월 둘째·넷째 월요일, 공휴일',
  homepage: 'https://www.example.com', // 빈칸('')이면 홈페이지 줄 숨김 (노출 정책)
  baseDate: '2026.10.27',
}

// TODO(로그인 5.5): 로그인 기능 생기면 진짜 로그인 상태로 바꾸기
const isLoggedIn = true

// TODO(API): 5.6 행사 목록 API 나오면 이 도서관 id로 받아오기
const events = [
  { id: 1, title: '그림책 읽어주는 토요일', date: '11.15 (토) 10:30', category: '어린이' },
  { id: 2, title: '작가와의 만남: 겨울 에세이', date: '11.20 (목) 19:00', category: '강연' },
  { id: 3, title: '필사 모임 「한 문장」', date: '11.27 (목) 18:30', category: '모임' },
  { id: 4, title: '겨울방학 독서교실', date: '12.06 (토) 14:00', category: '어린이' },
]

// 해제 팝업 "다시 묻지 않기"를 브라우저에 기억해 두는 이름
const SKIP_REMOVE_CONFIRM_KEY = 'skipFavoriteRemoveConfirm'

function InfoRow({ label, children }) {
  return (
    <div className="flex gap-3">
      <span className="w-16 shrink-0 text-[#616161]">{label}</span>
      <span className="text-[#212121]">{children}</span>
    </div>
  )
}

export default function LibraryDetailPage() {
  const { id } = useParams()
  const [favorite, setFavorite] = useState(false)
  const [loginPopupOpen, setLoginPopupOpen] = useState(false)
  const [removePopupOpen, setRemovePopupOpen] = useState(false)
  const navigate = useNavigate()
  const showToast = useToast()

  const visibleEvents = events.slice(0, 3)

  const handleStarClick = () => {
    if (!isLoggedIn) {
      // TODO(로그인 5.5): 로그인하고 돌아오면 즐겨찾기 자동 완료 (노출 정책)
      setLoginPopupOpen(true)
      return
    }
    if (favorite) {
      if (localStorage.getItem(SKIP_REMOVE_CONFIRM_KEY) === 'true') {
        handleRemove()
        return
      }
      setRemovePopupOpen(true)
      return
    }
    // TODO(API): 5.7 즐겨찾기 추가 API
    setFavorite(true)
    showToast('즐겨찾기에 추가했어요 · 새 행사가 생기면 알려 드릴게요')
  }

  const handleRemove = (dontAskAgain) => {
    if (dontAskAgain) {
      localStorage.setItem(SKIP_REMOVE_CONFIRM_KEY, 'true')
    }
    // TODO(API): 5.7 즐겨찾기 해제 API
    setFavorite(false)
    setRemovePopupOpen(false)
  }

  return (
    <div className="p-4">
      <div className="flex items-center justify-between">
        <h1 className="text-xl font-bold text-[#212121]">{library.name}</h1>
        <button
          type="button"
          onClick={handleStarClick}
          aria-label={favorite ? '즐겨찾기 해제' : '즐겨찾기 추가'}
          className={`h-11 w-11 text-2xl ${favorite ? 'text-[#F5B400]' : 'text-[#9E9E9E]'}`}
        >
          {favorite ? '★' : '☆'}
        </button>
      </div>
      <p className="mt-1 text-sm text-[#616161]">
        {library.type} · {library.district}
      </p>

      <div className="mt-4 flex flex-col gap-3 text-sm">
        <InfoRow label="주소">{library.address}</InfoRow>
        <InfoRow label="전화">
          <a href={`tel:${library.phone}`} className="underline">
            {library.phone}
          </a>
        </InfoRow>
        <InfoRow label="운영시간">{library.hours}</InfoRow>
        <InfoRow label="휴관일">{library.closedDays}</InfoRow>
        {library.homepage && (
          <InfoRow label="홈페이지">
            <a href={library.homepage} target="_blank" rel="noopener noreferrer" className="underline">
              바로가기 ↗
            </a>
          </InfoRow>
        )}
      </div>

      <p className="mt-4 text-xs text-[#9E9E9E]">
        정보 기준 {library.baseDate} (서울 열린데이터, 매주 월요일 갱신)
      </p>
      <p className="mt-1 text-xs text-[#9E9E9E]">도서관 번호: {id}</p>

      {/* TODO(지도 5.10): 카카오맵 도메인 정해지면 진짜 지도로 바꾸기 */}
      <div className="mt-4 flex h-40 items-center justify-center rounded-lg bg-[#EEEEEE] text-sm text-[#9E9E9E]">
        지도 준비 중
      </div>

      <div className="mt-6 flex items-center justify-between">
        <h2 className="text-base font-bold text-[#212121]">예정 행사</h2>
        {events.length > 3 && (
          // TODO(S4): 행사 목록에서 이 도서관만 걸러 보여 주기
          <Link to="/events" className="text-sm text-[#616161]">
            더보기 ›
          </Link>
        )}
      </div>
      {events.length === 0 ? (
        <p className="mt-3 text-sm text-[#9E9E9E]">예정된 행사가 없어요</p>
      ) : (
        <ul className="mt-3 flex flex-col gap-2">
          {visibleEvents.map((event) => (
            <li key={event.id}>
              <Link to={`/events/${event.id}`} className="block rounded-lg border border-[#E0E0E0] p-3">
                <p className="text-xs text-[#616161]">
                  {event.category} · {event.date}
                </p>
                <p className="mt-1 text-sm font-medium text-[#212121]">{event.title}</p>
              </Link>
            </li>
          ))}
        </ul>
      )}

      <Popup
        open={loginPopupOpen}
        icon="🔒"
        message={'즐겨찾기는 로그인하면 쓸 수 있어요\n로그인 화면으로 이동할까요?'}
        cancelLabel="다음에"
        confirmLabel="로그인하기"
        onCancel={() => setLoginPopupOpen(false)}
        onConfirm={() => navigate('/login')}
      />
      <Popup
        open={removePopupOpen}
        message="즐겨찾기를 해제할까요?"
        cancelLabel="취소"
        confirmLabel="해제"
        checkboxLabel="다시 묻지 않기"
        onCancel={() => setRemovePopupOpen(false)}
        onConfirm={handleRemove}
      />
    </div>
  )
}
