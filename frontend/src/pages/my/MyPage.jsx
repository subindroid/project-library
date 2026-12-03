import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { ChevronRight } from 'lucide-react'
import { logout } from '../../api/authApi'
import { getFavorites } from '../../api/favoriteApi'
import FavoriteLibraryRow from '../../components/library/FavoriteLibraryRow'
import Popup from '../../components/common/Popup'
import ProfileAvatar from '../../components/common/ProfileAvatar'
import Skeleton from '../../components/common/Skeleton'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import useWithdraw from '../../hooks/useWithdraw'
import { isReauthFresh, saveReauthPassed, takeReauthPurpose } from '../../utils/reauthPurpose'
import useInstallPrompt from '../../hooks/useInstallPrompt'
import { isIOS, isStandalone, promptInstall } from '../../utils/installPrompt'
import Signboard from '../../components/common/Signboard'
import GiwaStrip from '../../components/common/GiwaStrip'

// API 코드 → 화면 글자
const PROVIDER_LABEL = { KAKAO: '카카오 로그인', LOCAL: '이메일 로그인' }
const GENDER_LABEL = { FEMALE: '여성', MALE: '남성' }
const AGE_LABEL = { TEENS: '10대', TWENTIES: '20대', THIRTIES: '30대', FORTIES: '40대', FIFTIES_PLUS: '50대 이상' }
const PREVIEW_COUNT = 3 // S8에 보이는 즐겨찾기 수. 넘으면 [전체 보기] (퀴즈 3)

const cardClass = 'rounded-xl border border-[#D9D9D9] bg-white p-4'
const menuClass = 'flex items-center justify-between border-b border-[#EEEEEE] py-4 text-sm text-[#212121]'

// S8 마이페이지 (SB v1.2). 회원만 (router의 RequireMember가 막음)
export default function MyPage() {
  const { me, setMe, refresh } = useAuth()

  // 마이페이지를 열 때마다 /api/me 다시 받기 → 방금 남긴 별점이 '읽은 책 · 평균 별점'에 반영 (#83 수빈 부탁, 퀴즈 1)
  useEffect(() => {
    refresh()
  }, [refresh])
  const navigate = useNavigate()
  const showToast = useToast()

  const [popupOpen, setPopupOpen] = useState(false)
  const [withdrawPopupOpen, setWithdrawPopupOpen] = useState(false)
  // [앱으로 설치하기]: 앱으로 열었으면 메뉴 자체를 안 보여 줌 (퀴즈 3)
  const [standalone] = useState(isStandalone)
  const installEvent = useInstallPrompt()
  const [installGuideOpen, setInstallGuideOpen] = useState(false)
  // 신호가 있으면(안드로이드 크롬) 바로 설치 창, 없으면 방법 안내 팝업
  const handleInstall = () => {
    if (installEvent) promptInstall()
    else setInstallGuideOpen(true)
  }
  const [searchParams, setSearchParams] = useSearchParams()
  const withdrawNow = useWithdraw()
  const reauthHandled = useRef(false) // 개발 모드에서 effect가 두 번 돌아도 한 번만 처리

  // 카카오 본인 확인에서 돌아옴 (/me?reauth=ok | fail): 나가기 전에 적어 둔 목적으로 이어서 (퀴즈 2)
  useEffect(() => {
    const result = searchParams.get('reauth')
    if (!result || reauthHandled.current) return
    reauthHandled.current = true
    const purpose = takeReauthPurpose()
    setSearchParams({}, { replace: true }) // 주소에서 ?reauth= 지움 (새로고침해도 다시 안 함)
    if (result !== 'ok') {
      showToast('본인 확인을 하지 못했어요. 다시 시도해 주세요')
    } else if (purpose === 'withdraw') {
      withdrawNow().catch((err) => showToast(err.message))
    } else if (purpose === 'edit') {
      saveReauthPassed(me.id) // 카카오로 확인 통과
      navigate('/me/edit')
    }
  }, [searchParams, setSearchParams, showToast, withdrawNow, navigate, me.id])

  const [loggingOut, setLoggingOut] = useState(false)

  // ⑤ 즐겨찾기 (API-FAV-01). 서버 순서 = 최근에 누른 것부터 (퀴즈 2)
  const [favReloadKey, setFavReloadKey] = useState(0)
  const [favResult, setFavResult] = useState(null) // { key, items, error }
  const favLoading = favResult?.key !== favReloadKey

  useEffect(() => {
    let ignore = false
    getFavorites()
      .then((items) => {
        if (!ignore) setFavResult({ key: favReloadKey, items, error: null })
      })
      .catch((err) => {
        if (!ignore) setFavResult({ key: favReloadKey, items: [], error: err })
      })
    return () => {
      ignore = true
    }
  }, [favReloadKey])

  const goHomeAsGuest = () => {
    setMe(null)
    navigate('/', { replace: true })
  }

  // ⑫ 로그아웃 팝업 [로그아웃] (API-AUTH-06)
  const handleLogout = () => {
    setPopupOpen(false)
    setLoggingOut(true)
    logout()
      .then(goHomeAsGuest)
      .catch((err) => {
        if (err.code === 'LOGIN_REQUIRED') {
          goHomeAsGuest()
          return
        }
        showToast(err.message)
      })
      .finally(() => setLoggingOut(false))
  }
    // 숨김 도서관 [해제] 성공 → 목록에서 그 줄만 빼기 (다시 안 불러도 됨)
  const removeFromList = (libraryId) => {
    setFavResult((prev) => ({ ...prev, items: prev.items.filter((l) => l.libraryId !== libraryId) }))
  }
  
  // ⑤⑥⑦ 즐겨찾기 자리: 로딩 → 오류 → 0곳 → 앞 3곳
  const renderFavorites = () => {
    if (favLoading) {
      return (
        <div className="mt-2 flex flex-col gap-3 py-2">
          <Skeleton className="h-4 w-2/3" />
          <Skeleton className="h-4 w-1/2" />
        </div>
      )
    }
    if (favResult.error) {
      return (
        <p className="mt-2 text-sm text-[#616161]">
          {favResult.error.message}{' '}
          <button type="button" onClick={() => setFavReloadKey((n) => n + 1)} className="underline">
            다시 시도
          </button>
        </p>
      )
    }
    if (favResult.items.length === 0) {
      return (
        <Link to="/libraries" className="mt-2 block py-2 text-sm text-[#616161]">
          즐겨찾기한 도서관이 없어요 · 도서관 찾기 ›
        </Link>
      )
    }
    return (
      <ul className="mt-1">
        {favResult.items.slice(0, PREVIEW_COUNT).map((library) => (
          <FavoriteLibraryRow key={library.libraryId} library={library} onRemoved={removeFromList} />
        ))}
      </ul>
    )
  }

  const favCount = favLoading || favResult.error ? null : favResult.items.length
  const reading = me.library // { readingCount, ratingAverage } (LOG 기록으로 서버가 셈, #83)

  return (
    <div className="flex flex-col">
      {/* 하단 탭 첫 화면이라 ← 없음. ① 오른쪽 위 [로그아웃] (SB S8, 퀴즈 1) */}
      <header className="relative flex h-14 items-center justify-center border-b border-[#EEEEEE]">
        <GiwaStrip size={56} className="absolute inset-x-0 top-1/2 -translate-y-1/2" />
        <Signboard>마이페이지</Signboard>
        <button
          type="button"
          onClick={() => setPopupOpen(true)}
          disabled={loggingOut}
          className="absolute right-3 py-2 text-sm text-[#FFF8EE] drop-shadow-[0_1px_1px_rgba(0,0,0,0.5)] disabled:opacity-40"
        >
          {loggingOut ? '로그아웃하는 중…' : '로그아웃'}
        </button>
      </header>

      <div className="flex flex-col gap-6 p-4 pb-8">
        {/* ② 프로필 + 닉네임 + 로그인 방법 */}
        <div className="flex items-center gap-3">
          <ProfileAvatar profile={me.profile} size={56} />
          <div className="min-w-0">
            <p className="truncate text-lg font-bold text-[#212121]">{me.nickname}</p>
            <p className="text-xs text-[#9E9E9E]">{PROVIDER_LABEL[me.provider]}</p>
          </div>
        </div>

        {/* ③ 내 정보 + ④ [수정] (본인 확인 API 전이라 토스트) */}
        <div className={cardClass}>
          <div className="flex justify-between text-sm">
            <span className="font-medium text-[#212121]">내 정보</span>
            <span className="text-[#616161]">
              {GENDER_LABEL[me.gender]} · {AGE_LABEL[me.ageGroup]}
            </span>
          </div>
          <button
            type="button"
            onClick={() => navigate(isReauthFresh(me.id) ? '/me/edit' : '/me/verify?for=edit')}
            className="mt-3 h-10 w-full rounded-lg border border-[#D9D9D9] text-sm text-[#212121]"
          >
            수정
          </button>
        </div>

        {/* ⑤ 즐겨찾기 n곳 + ⑥ [전체 보기] (4곳 이상일 때만) */}
        <section>
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-bold text-[#212121]">
              즐겨찾기 도서관{favCount != null && ` ${favCount}곳`}
            </h2>
            {favCount != null && favCount > PREVIEW_COUNT && (
              <Link to="/me/favorites" className="text-sm text-[#616161]">
                전체 보기 ›
              </Link>
            )}
          </div>
          {renderFavorites()}
        </section>

        {/* ⑧ 내 서재 카드 → S13 */}
        {/* 12/3 승은 그림 (832×200, 오른쪽 책장). 왼쪽 빈 칸에 글씨 */}
        <Link
          to="/me/reading-logs"
          className="flex aspect-[832/200] items-center rounded-[3px] border border-[#B9A88F] bg-[#FFFDF8] bg-[url('/brand/my-shelf.webp')] bg-cover bg-right px-4"
        >
          <div>
            <p className="font-['Gowun_Batang'] text-base font-bold text-[#4A3424]">내 서재 ›</p>
            <p className="mt-1 font-['Gowun_Dodum'] text-xs text-[#8B6B4A]">
              {reading.readingCount === 0
                ? '아직 기록한 책이 없어요'
                : `읽은 책 ${reading.readingCount}권${reading.ratingAverage != null ? ` · 평균 별점 ★${reading.ratingAverage.toFixed(1)}` : ''}`}
            </p>
          </div>
        </Link>

        {/* ⑨ 알림 설정 · ⑩ 공지사항 */}
        <nav>
          <Link to="/me/notifications" className={menuClass}>
            알림 설정 <ChevronRight size={18} className="text-[#9E9E9E]" aria-hidden="true" />
          </Link>
          <Link to="/notices" className={menuClass}>
            공지사항 <ChevronRight size={18} className="text-[#9E9E9E]" aria-hidden="true" />
          </Link>
          {!standalone && (
            <button type="button" onClick={handleInstall} className={`${menuClass} w-full text-left`}>
              앱으로 설치하기 <ChevronRight size={18} className="text-[#9E9E9E]" aria-hidden="true" />
            </button>
          )}
          {/* 관리자만 보이는 입구 (관리자 화면은 PC용) */}
          {me?.role === 'ADMIN' && (
            <Link to="/admin" className={menuClass}>
              관리자 페이지 <ChevronRight size={18} className="text-[#9E9E9E]" aria-hidden="true" />
            </Link>
          )}
        </nav>
        
        {/* ⑪ 회원 탈퇴 (작은 회색 글씨, 탈퇴 API ME-03 전이라 토스트) */}
        <button
          type="button"
          onClick={() => setWithdrawPopupOpen(true)}
          className="mt-16 self-start py-2 text-xs text-[#9E9E9E] underline"
        >
          {/* mt-16: 실수로 안 눌리게 메뉴에서 멀리 (12/2 피드백) */}
          회원 탈퇴
        </button>
      </div>

      {/* ⑫ 로그아웃 팝업 (문구표) */}
      <Popup
        open={popupOpen}
        message="로그아웃할까요?"
        cancelLabel="취소"
        confirmLabel="로그아웃"
        onCancel={() => setPopupOpen(false)}
        onConfirm={handleLogout}
      />
      
      {/* 탈퇴 팝업 → S8-3 본인 확인 */}
      <Popup
        open={withdrawPopupOpen}
        message={"회원 탈퇴할까요?\n즐겨찾기와 알림 설정은 지워지고\n남긴 별점·리뷰는 '탈퇴한 회원'으로 남아요"}
        cancelLabel="취소"
        confirmLabel="탈퇴"
        onCancel={() => setWithdrawPopupOpen(false)}
        onConfirm={() => {
          setWithdrawPopupOpen(false)
          navigate('/me/verify?for=withdraw')
        }}
      />
      
      {/* 설치 신호가 없을 때: 브라우저마다 설치 방법 안내 */}
      <Popup
        open={installGuideOpen}
        message={
          isIOS()
            ? '아래 공유 버튼 → 홈 화면에 추가를 눌러 주세요\n알림을 받으려면 설치가 필요해요 (iOS 16.4 이상)'
            : '브라우저 메뉴(⋮)에서 "앱 설치" 또는 "홈 화면에 추가"를 눌러 주세요'
        }
        cancelLabel={null}
        confirmLabel="확인"
        onConfirm={() => setInstallGuideOpen(false)}
      />
    </div>
  )
}
