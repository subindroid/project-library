import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import PageHeader from '../components/PageHeader'
import Popup from '../components/Popup'
import { useToast } from '../context/ToastContext'
import { getStatusText, getTodayHours } from '../utils/libraryStatus'

// TODO(API): 5.4 도서관 상세 API-LIB-03 (GET /api/libraries/{id})로 바꾸기
// 가짜 데이터는 상세 API 진짜 응답(/api/libraries/1, 11/12 로컬)을 그대로 옮김 → 연결할 때 이 부분만 바꾸면 됨
const library1 = {
  id: 1,
  name: '서울특별시교육청서울시립어린이도서관',
  districtName: '종로구',
  address: '서울특별시 종로구 사직로9길 7',
  phone: '02-731-2300',
  homepageUrl: 'http://childlib.sen.go.kr',
  lat: 37.5760726,
  lng: 126.9683689,
  libraryType: 'PUBLIC',
  source: 'SEOUL',
  status: 'OPEN',
  openNow: true,
  notice: null,
  hoursParseOk: true,
  hours: [
    { day: 'MON', periods: [{ open: '09:00', close: '18:00' }] },
    { day: 'TUE', periods: [{ open: '09:00', close: '18:00' }] },
    { day: 'WED', periods: [{ open: '09:00', close: '18:00' }] },
    { day: 'THU', periods: [{ open: '09:00', close: '18:00' }] },
    { day: 'FRI', periods: [{ open: '09:00', close: '18:00' }] },
    { day: 'SAT', periods: [{ open: '09:00', close: '17:00' }] },
    { day: 'SUN', periods: [{ open: '09:00', close: '17:00' }] },
  ],
  hoursRaw: '평일 : 09:00~18:00, 주말 : 09:00~17:00',
  closedText: '1,3주 월요일 및 법정공휴일',
  updatedAt: '2026-11-12T13:38:50+09:00',
}

// 확인용: 국립중앙(1337) 진짜 응답. 긴 글자·운영시간 확인 필요·안내 한 줄 볼 때 아래 library를 이걸로 바꿔 보기
const library1337 = {
  id: 1337,
  name: '국립중앙도서관',
  districtName: '서초구',
  address: '서울특별시 서초구 반포대로 201',
  phone: '02-590-0513',
  homepageUrl: 'https://www.nl.go.kr',
  lat: 37.497687,
  lng: 127.002828,
  libraryType: 'NATIONAL',
  source: 'MANUAL',
  status: 'OPEN',
  openNow: null,
  notice: '관외대출 불가(관내 열람만). 만 16세 이상, 방문 당일 홈페이지에서 신청 후 일일이용증 발급',
  hoursParseOk: false,
  hours: [],
  hoursRaw: '매일 09:00~18:00 (수요일 21:00까지)',
  closedText: '매월 둘째·넷째 월요일 / 일요일을 제외한 관공서 공휴일',
  updatedAt: '2026-11-12T13:38:51+09:00',
}

const library = library1

// API 코드 → 화면 글자 (key로 값 찾기)
const LIBRARY_TYPE_LABEL = { PUBLIC: '공공도서관', SMALL: '작은도서관', NATIONAL: '국립도서관' }
// TODO(5.4): 출처별 갱신 주기 문구는 수빈과 확인 (#32 리뷰 2: updatedAt이 수집 날짜인지)
const SOURCE_LABEL = { SEOUL: '서울 열린데이터', D4L: '도서관 정보나루', MANUAL: '직접 입력' }
const TARGET_LABEL = { CHILD: '어린이', ADULT: '성인', BOTH: '누구나' }
const WEEKDAY_KO = ['일', '월', '화', '수', '목', '금', '토']

// TODO(로그인 5.5): 로그인 기능 생기면 진짜 로그인 상태로 바꾸기
const isLoggedIn = true

// TODO(위치): 기기 위치 + library.lat/lng로 계산. 위치 거부면 null → 거리 숨김 (SB S3 11/4)
const distanceKm = null

// TODO(API): 5.6 행사 연결. 칸 이름은 상세 API upcomingEvents 기준 + targetGroup·free는 #32 리뷰에서 추가 요청함
const events = [
  { id: 1, title: '그림책 읽어주는 토요일', startDate: '2026-11-15', timeText: '10:30', targetGroup: 'CHILD', free: true },
  { id: 2, title: '작가와의 만남: 겨울 에세이', startDate: '2026-11-20', timeText: '19:00', targetGroup: 'ADULT', free: true },
  { id: 3, title: '필사 모임 「한 문장」', startDate: '2026-11-27', timeText: '18:30', targetGroup: 'ADULT', free: false },
  { id: 4, title: '겨울방학 독서교실', startDate: '2026-12-06', timeText: '14:00', targetGroup: 'CHILD', free: true },
]

// 해제 팝업 "다시 묻지 않기"를 브라우저에 기억해 두는 이름
const SKIP_REMOVE_CONFIRM_KEY = 'skipFavoriteRemoveConfirm'

// "2026-11-15" → "11.15 (토)"
function formatEventDate(dateText) {
  const d = new Date(`${dateText}T00:00:00`)
  const mm = String(d.getMonth() + 1).padStart(2, '0')
  const dd = String(d.getDate()).padStart(2, '0')
  return `${mm}.${dd} (${WEEKDAY_KO[d.getDay()]})`
}

// "2026-11-12T13:38:50+09:00" → "2026.11.12"
function formatDate(dateTimeText) {
  return dateTimeText.slice(0, 10).replaceAll('-', '.')
}

// 정보 박스 한 줄: 왼쪽 이름, 오른쪽 값 (SB ⑤⑥)
function InfoRow({ label, children }) {
  return (
    <div className="flex justify-between gap-4 border-b border-[#EEEEEE] py-3 last:border-b-0">
      <span className="shrink-0 text-[#616161]">{label}</span>
      <span className="min-w-0 break-keep text-right text-[#212121]">{children}</span>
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
  const statusText = getStatusText({
    status: library.status,
    openNow: library.openNow,
    todayHours: getTodayHours(library.hours),
  })
  // 번호가 여러 개("02-475-9948, 070-…")면 tel:엔 첫 번호만 (수빈 리뷰)
  const firstPhone = library.phone?.split(',')[0].trim()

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
    <div>
      {/* ① */}
      <PageHeader title="도서관 상세" />

      <div className="p-4">
        {/* ② 지도 (이 도서관 마커 1개, 보기만) */}
        {/* TODO(지도 5.10): 카카오맵 도메인 정해지면 진짜 지도로 바꾸기 (library.lat, library.lng) */}
        <div className="flex h-36 items-center justify-center rounded-lg bg-[#EEEEEE] text-sm text-[#9E9E9E]">
          지도 준비 중
        </div>

        {/* ③ 이름 + ④ 즐겨찾기 */}
        <div className="mt-4 flex items-center justify-between gap-2">
          <h2 className="text-xl font-bold text-[#212121]">{library.name}</h2>
          <button
            type="button"
            onClick={handleStarClick}
            aria-label={favorite ? '즐겨찾기 해제' : '즐겨찾기 추가'}
            className={`h-11 w-11 shrink-0 text-2xl ${favorite ? 'text-[#F5B400]' : 'text-[#9E9E9E]'}`}
          >
            {favorite ? '★' : '☆'}
          </button>
        </div>
        <p className="text-sm text-[#616161]">
          {LIBRARY_TYPE_LABEL[library.libraryType]} · {library.districtName}
        </p>

        {/* ⑤ 거리 · 운영 상태 (위치 없으면 거리 숨김) */}
        <p className="mt-1 text-sm font-medium text-[#212121]">
          {distanceKm !== null && `📍 ${distanceKm}km · `}
          {statusText}
        </p>

        {/* 국립 3곳 안내 한 줄 (있을 때만) */}
        {library.notice && (
          <p className="mt-2 rounded-lg bg-[#F5F5F5] px-3 py-2 text-xs text-[#616161]">{library.notice}</p>
        )}

        {/* ⑤⑥ 정보 박스 */}
        <div className="mt-4 rounded-lg border border-[#E0E0E0] px-3 text-sm">
          <InfoRow label="주소">{library.address}</InfoRow>
          <InfoRow label="전화">
            {firstPhone ? (
              <a href={`tel:${firstPhone}`} className="underline">
                {library.phone}
              </a>
            ) : (
              '정보 없음'
            )}
          </InfoRow>
          {/* 표시는 원문(hoursRaw), 계산은 hours */}
          <InfoRow label="운영시간">{library.hoursRaw || '정보 없음'}</InfoRow>
          <InfoRow label="휴관일">{library.closedText || '정보 없음'}</InfoRow>
          {library.homepageUrl && (
            <InfoRow label="홈페이지">
              <a href={library.homepageUrl} target="_blank" rel="noopener noreferrer" className="underline">
                바로가기 ↗
              </a>
            </InfoRow>
          )}
        </div>

        <p className="mt-2 text-xs text-[#9E9E9E]">
          정보 기준 {formatDate(library.updatedAt)} ({SOURCE_LABEL[library.source]})
        </p>

        {/* ⑦ 예정 행사 */}
        <h2 className="mt-6 text-base font-bold text-[#212121]">예정 행사</h2>
        {events.length === 0 ? (
          <p className="mt-3 text-sm text-[#9E9E9E]">예정된 행사가 없어요</p>
        ) : (
          <>
            <ul className="mt-1">
              {visibleEvents.map((event) => (
                <li key={event.id} className="border-b border-[#EEEEEE]">
                  <Link to={`/events/${event.id}`} className="block py-3">
                    <p className="text-sm font-medium text-[#212121]">{event.title}</p>
                    <p className="mt-1 text-xs text-[#616161]">
                      {formatEventDate(event.startDate)} {event.timeText} · {TARGET_LABEL[event.targetGroup]} ·{' '}
                      {event.free ? '무료' : '유료'}
                    </p>
                  </Link>
                </li>
              ))}
            </ul>
            {events.length > 3 && (
              // 행사 목록(S4)에서 이 도서관 것만 (API: /api/events?libraryId={id})
              <Link to={`/events?libraryId=${id}`} className="mt-3 inline-block text-sm text-[#616161]">
                이 도서관 행사 더보기 ›
              </Link>
            )}
          </>
        )}
      </div>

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
