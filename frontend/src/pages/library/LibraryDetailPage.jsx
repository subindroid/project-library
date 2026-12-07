import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { addFavorite, removeFavorite } from '../../api/favoriteApi'
import { getEvents } from '../../api/eventApi'
import { getLibrary } from '../../api/libraryApi'
import EmptyState from '../../components/common/EmptyState'
import LibraryName from '../../components/library/LibraryName'
import PageHeader from '../../components/common/PageHeader'
import Popup from '../../components/common/Popup'
import LoginRequiredPopup from '../../components/auth/LoginRequiredPopup'
import { useAuth } from '../../context/AuthContext'
import Skeleton from '../../components/common/Skeleton'
import { useToast } from '../../context/ToastContext'
import { getStatusText, getTodayHours } from '../../utils/libraryStatus'
import { clearPendingFavorite, peekPendingFavorite, savePendingFavorite } from '../../utils/pendingFavorite'
import LibraryMap from '../../components/library/LibraryMap'
import { ExternalLink, MapPin, Star } from 'lucide-react'

// API 코드 → 화면 글자 (key로 값 찾기)
const LIBRARY_TYPE_LABEL = { PUBLIC: '공공도서관', SMALL: '작은도서관', NATIONAL: '국립도서관' }
// TODO(5.4): 출처별 갱신 주기 문구는 수빈과 확인 (#32 리뷰 2: updatedAt이 수집 날짜인지)
const SOURCE_LABEL = { SEOUL: '서울 열린데이터', D4L: '도서관 정보나루', MANUAL: '직접 입력' }
const TARGET_LABEL = { CHILD: '어린이', ADULT: '성인', BOTH: '누구나' }
const WEEKDAY_KO = ['일', '월', '화', '수', '목', '금', '토']
// TODO(위치): 기기 위치 + library.lat/lng로 계산. 위치 거부면 null → 거리 숨김 (SB S3 11/4)
const distanceKm = null

// 해제 팝업 "다시 묻지 않기"를 브라우저에 기억해 두는 이름
const SKIP_REMOVE_CONFIRM_KEY = 'skipFavoriteRemoveConfirm'

// 다시 시도해도 소용없는 오류 → [뒤로 가기] (없는 도서관, 숫자 아닌 id)
const BACK_CODES = ['LIBRARY_NOT_FOUND', 'INVALID_INPUT']

// 추가 성공 토스트 (직접 누를 때 · 로그인 뒤 이어서 할 때 같은 문구)
const ADD_TOAST = '즐겨찾기에 추가했어요 · 새 행사가 생기면 알려 드릴게요'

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

  // [더보기]: S4 기본 칩(행사·진행 중)엔 0건일 수 있어서(상세는 행사·프로그램, 진행 중·예정을 섞어 보여 줌)
  // 네 칸 수만 세어 보고(size 0) 처음으로 있는 칸을 켜서 엶. 세다가 실패하면 그냥 기본 칩으로 (12/7 QA, 수빈 ☆6)
  const [openingEvents, setOpeningEvents] = useState(false) // 세는 중엔 [더보기] 막음 (두 번 눌러 두 번 이동 방지, 12/7 수빈 리뷰)
  const openMoreEvents = () => {
    if (openingEvents) return
    setOpeningEvents(true)
    const combos = [
      { kind: 'EVENT', status: 'ONGOING' },
      { kind: 'EVENT', status: 'UPCOMING' },
      { kind: 'PROGRAM', status: 'ONGOING' },
      { kind: 'PROGRAM', status: 'UPCOMING' },
    ]
    Promise.all(combos.map((c) => getEvents({ ...c, libraryId: id, size: 0 }).then((d) => d.totalCount)))
      .then((counts) => combos[counts.findIndex((n) => n > 0)] ?? combos[0])
      .catch(() => combos[0])
      .then(({ kind, status }) => {
        const query = new URLSearchParams({ libraryId: id })
        if (kind !== 'EVENT') query.set('kind', kind)
        if (status !== 'ONGOING') query.set('status', status)
        navigate(`/events?${query}`)
      })
      .finally(() => setOpeningEvents(false))
  }
  const showToast = useToast()
  const { me, setMe } = useAuth()
  // 즐겨찾기 요청 중 (답이 올 때까지 별 버튼 막기)
  const [saving, setSaving] = useState(false)

  // 화면이 뜰 때 + id나 reloadKey가 바뀔 때 서버에 물어봄
  useEffect(() => {
    // 답이 오기 전에 다른 도서관으로 넘어가면, 늦게 온 옛날 답은 버림
    let ignore = false
    getLibrary(id)
      .then((data) => {
        if (ignore) return
        setLibrary(data)
        setFavorite(data.favorite) // 로그인 + 즐겨찾기면 true, 비로그인은 늘 false (5.7)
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

  // 즐겨찾기 요청이 실패했을 때: 로그인이 풀렸으면(401) 로그인 팝업, 아니면 서버 문구 토스트
  // 별은 안 바꿈 → 원래 모양 그대로
  const handleFavoriteError = (err) => {
    if (err.code === 'LOGIN_REQUIRED') {
      setMe(null) // 앱 전체에 "로그인 풀림" (상단 "○○님" → "로그인")
      setLoginPopupOpen(true)
      return
    }
    showToast(err.message)
  }

  // ☆ → ★ (API-FAV-02). 별은 서버 답(data.favorite)으로 바꿈
  const handleAdd = () => {
    setSaving(true)
    addFavorite(id)
      .then((data) => {
        setFavorite(data.favorite)
        showToast(ADD_TOAST) // 성공했을 때만
      })
      .catch(handleFavoriteError)
      .finally(() => setSaving(false))
  }

  // ★ → ☆ (API-FAV-03). 팝업 [해제] 또는 '다시 묻지 않기'면 바로
  const handleRemove = (dontAskAgain) => {
    if (dontAskAgain) {
      localStorage.setItem(SKIP_REMOVE_CONFIRM_KEY, 'true')
    }
    setRemovePopupOpen(false)
    setSaving(true)
    removeFavorite(id)
      .then((data) => setFavorite(data.favorite))
      .catch(handleFavoriteError)
      .finally(() => setSaving(false))
  }

  const handleStarClick = () => {
    if (me === undefined || saving) return // 로그인 확인 중·요청 중엔 무시
    if (me === null) {
      setLoginPopupOpen(true) // [로그인하기]를 누르면 그때 "이어서" 메모 (아래 LoginRequiredPopup onLogin)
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
    handleAdd()
  }

  // 비회원 ☆ → 로그인 → 돌아왔을 때 즐겨찾기 이어서 (SB 노출 정책)
  // 메모는 한 번 보면 바로 지움 (다른 도서관이면 오래된 메모라 그냥 버림)
  useEffect(() => {
    if (!me || !library) return
    const pendingId = peekPendingFavorite()
    if (pendingId == null) return
    clearPendingFavorite()
    if (pendingId !== String(library.id) || library.favorite) return
    // ignore를 안 씀: 개발 모드(StrictMode)는 effect를 두 번 돌려서, 첫 번째 답을 버리면 별이 안 바뀜
    // (메모를 위에서 지워서 두 번째엔 요청 자체가 안 나감)
    addFavorite(library.id)
      .then((data) => {
        setFavorite(data.favorite)
        showToast(ADD_TOAST)
      })
      .catch((err) => showToast(err.message))
  }, [me, library, showToast])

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
        {/* 12/3 승은: 행사 포스터·책 표지와 같은 나무 액자 */}
        <div style={{ borderStyle: 'solid', borderWidth: 10, borderImage: 'url(/home/home-frame.webp) 10 / 10px stretch' }}>
          <LibraryMap lat={library.lat} lng={library.lng} />
        </div>

        {/* ③ 이름 + ④ 즐겨찾기 */}
        <div className="mt-4 flex items-center justify-between gap-2">
          {/* break-keep: 표시한 자리에서만 줄바꿈 / wrap-anywhere: 그래도 넘치면 아무 데서나 */}
          {/* 12/3 승은 그림: 도서관 = 책으로 들어가는 문 */}
          <div className="flex min-w-0 items-center gap-2">
            <img src="/brand/library-gate.webp" alt="" className="h-12 w-12 shrink-0" />
            <h2 className="min-w-0 break-keep text-xl font-bold text-[#212121] wrap-anywhere">
              <LibraryName name={library.name} />
            </h2>
          </div>
          <button
            type="button"
            onClick={handleStarClick}
            disabled={saving}
            aria-label={favorite ? '즐겨찾기 해제' : '즐겨찾기 추가'}
            className="flex h-11 w-11 shrink-0 items-center justify-center disabled:opacity-50"
          >
            {/* 즐겨찾기면 노랗게 채운 별, 아니면 회색 빈 별 */}
            <Star
              size={26}
              aria-hidden="true"
              className={favorite ? 'fill-[#F5B400] text-[#F5B400]' : 'text-[#9E9E9E]'}
            />
          </button>
        </div>
        <p className="text-sm text-[#616161]">
          {LIBRARY_TYPE_LABEL[library.libraryType]} · {library.districtName}
        </p>

        {/* ⑤ 거리 · 운영 상태 (위치 없으면 거리 숨김) */}
        <p className="mt-1 text-sm font-medium text-[#212121]">
          {distanceKm !== null && (
            <>
              <MapPin size={14} className="inline align-[-2px]" aria-hidden="true" /> {distanceKm}km ·{' '}
            </>
          )}
          {statusText}
        </p>

        {/* 국립 3곳 안내 한 줄 (있을 때만) */}
        {library.notice && (
          <p className="mt-2 rounded-lg bg-tint px-3 py-2 text-xs text-[#616161]">{library.notice}</p>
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
              <a
                href={library.homepageUrl}
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex items-center gap-0.5 underline"
              >
                바로가기 <ExternalLink size={12} aria-hidden="true" />
              </a>
            </InfoRow>
          )}
        </div>

        {library.updatedAt && (
          <p className="mt-2 text-xs text-[#9E9E9E]">
            정보 기준 {formatDate(library.updatedAt)} ({SOURCE_LABEL[library.source]})
          </p>
        )}

        {/* ⑦ 예정 행사: 서버가 안 끝난 행사 시작일 순 최대 3개 + 전체 수 upcomingEventCount (#68) */}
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
            {library.upcomingEventCount > 3 && (
              // 행사 목록(S4)에서 이 도서관 것만 (API: /api/events?libraryId={id})
              <button
                type="button"
                onClick={openMoreEvents}
                disabled={openingEvents}
                className="mt-3 inline-block text-sm text-[#616161] disabled:opacity-40"
              >
                {openingEvents ? '불러오는 중…' : '이 도서관 행사 더보기 ›'}
              </button>
            )}
          </>
        )}
      </div>

      <LoginRequiredPopup
        open={loginPopupOpen}
        subject="즐겨찾기는"
        onClose={() => setLoginPopupOpen(false)}
        onLogin={() => savePendingFavorite(id)}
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
