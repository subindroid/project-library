import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { getLibrary } from '../api/libraryApi'
import EmptyState from '../components/EmptyState'
import LibraryName from '../components/LibraryName'
import PageHeader from '../components/PageHeader'
import Popup from '../components/Popup'
import Skeleton from '../components/Skeleton'
import { useToast } from '../context/ToastContext'
import { getStatusText, getTodayHours } from '../utils/libraryStatus'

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

// 해제 팝업 "다시 묻지 않기"를 브라우저에 기억해 두는 이름
const SKIP_REMOVE_CONFIRM_KEY = 'skipFavoriteRemoveConfirm'

// 다시 시도해도 소용없는 오류 → [뒤로 가기] (없는 도서관, 숫자 아닌 id)
const BACK_CODES = ['LIBRARY_NOT_FOUND', 'INVALID_INPUT']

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

// 행사 한 줄 아래 글자: "11.15 (토) 10:30 · 어린이 · 무료" (값 있는 것만)
// TODO(API 5.6): targetGroup·free는 서버에 아직 없음 (#32 리뷰에서 추가 요청함)
function formatEventInfo(event) {
  const parts = [event.timeText ? `${formatEventDate(event.startDate)} ${event.timeText}` : formatEventDate(event.startDate)]
  if (event.targetGroup) parts.push(TARGET_LABEL[event.targetGroup])
  if (event.free != null) parts.push(event.free ? '무료' : '유료')
  return parts.join(' · ')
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
  // 서버에서 받아 온 도서관 (처음엔 없음 → 받으면 채워짐)
  const [library, setLibrary] = useState(null)
  // 실패했을 때 { code, message } (없으면 null)
  const [error, setError] = useState(null)
  // [다시 시도]를 누를 때마다 1씩 올려서 useEffect를 한 번 더 돌림
  const [reloadKey, setReloadKey] = useState(0)
  const [favorite, setFavorite] = useState(false)
  const [loginPopupOpen, setLoginPopupOpen] = useState(false)
  const [removePopupOpen, setRemovePopupOpen] = useState(false)
  const navigate = useNavigate()
  const showToast = useToast()

  // 화면이 뜰 때 + id나 reloadKey가 바뀔 때 서버에 물어봄
  useEffect(() => {
    // 답이 오기 전에 다른 도서관으로 넘어가면, 늦게 온 옛날 답은 버림
    let ignore = false
    getLibrary(id)
      .then((data) => {
        if (ignore) return
        setLibrary(data)
        setFavorite(data.favorite) // TODO(API 5.7): 지금 서버는 항상 false
      })
      .catch((err) => {
        if (!ignore) setError(err)
      })
    return () => {
      ignore = true
    }
  }, [id, reloadKey])

  const handleRetry = () => {
    setError(null)
    setReloadKey((key) => key + 1)
  }

  const handleRemove = (dontAskAgain) => {
    if (dontAskAgain) {
      localStorage.setItem(SKIP_REMOVE_CONFIRM_KEY, 'true')
    }
    // TODO(API): 5.7 즐겨찾기 해제 API
    setFavorite(false)
    setRemovePopupOpen(false)
  }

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

  // ── 위에서 먼저 거르기: 오류 → 로딩 → (여기 아래는 library가 꼭 있음) ──

  // 오류 (문구표: 없는 도서관 → 서버 문구 + 뒤로 가기 / 그 밖 → 서버 문구 + 다시 시도)
  if (error) {
    return (
      <div>
        <PageHeader title="도서관 상세" />
        {BACK_CODES.includes(error.code) ? (
          <EmptyState message={error.message} actionLabel="뒤로 가기" onAction={() => navigate(-1)} />
        ) : (
          <EmptyState message={error.message} actionLabel="다시 시도" onAction={handleRetry} />
        )}
      </div>
    )
  }

  // 로딩 중: 글자 대신 회색 상자 (아래 화면 모양대로)
  // TODO: 문구표는 "0.5초 넘으면" 스켈레톤. 지금은 바로 보여 줌
  if (!library || String(library.id) !== id) {
    return (
      <div>
        <PageHeader title="도서관 상세" />
        <div className="p-4">
          <Skeleton className="h-36 w-full" />
          <Skeleton className="mt-4 h-6 w-2/3" />
          <Skeleton className="mt-2 h-4 w-1/3" />
          <Skeleton className="mt-4 h-40 w-full" />
        </div>
      </div>
    )
  }

  const events = library.upcomingEvents ?? []
  const visibleEvents = events.slice(0, 3)
  const statusText = getStatusText({
    status: library.status,
    openNow: library.openNow,
    todayHours: getTodayHours(library.hours),
  })
  // 번호가 여러 개("02-475-9948, 070-…")면 tel:엔 첫 번호만 (수빈 리뷰)
  const firstPhone = library.phone?.split(',')[0].trim()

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
          {/* break-keep: 표시한 자리에서만 줄바꿈 / wrap-anywhere: 그래도 넘치면 아무 데서나 */}
          <h2 className="min-w-0 break-keep text-xl font-bold text-[#212121] wrap-anywhere">
            <LibraryName name={library.name} />
          </h2>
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
          <InfoRow label="주소">{library.address || '정보 없음'}</InfoRow>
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

        {library.updatedAt && (
          <p className="mt-2 text-xs text-[#9E9E9E]">
            정보 기준 {formatDate(library.updatedAt)} ({SOURCE_LABEL[library.source]})
          </p>
        )}

        {/* ⑦ 예정 행사 (TODO(API 5.6): 지금 서버는 항상 [] → "예정된 행사가 없어요") */}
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
                    <p className="mt-1 text-xs text-[#616161]">{formatEventInfo(event)}</p>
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
