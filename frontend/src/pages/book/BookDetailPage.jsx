import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'
import { Check, Star } from 'lucide-react'
import { getBook } from '../../api/bookApi'
import { deleteMyReview } from '../../api/readingLogApi'
import BookCover from '../../components/common/BookCover'
import ImageZoom from '../../components/common/ImageZoom'
import { ZoomIn } from 'lucide-react'
import EmptyState from '../../components/common/EmptyState'
import ExpandableText from '../../components/common/ExpandableText'
import HorongiAsk from '../../components/common/HorongiAsk'
import HoldingSheet from '../../components/book/HoldingSheet'
import LoginRequiredPopup from '../../components/auth/LoginRequiredPopup'
import PageHeader from '../../components/common/PageHeader'
import Popup from '../../components/common/Popup'
import ReviewItem from '../../components/book/ReviewItem'
import Skeleton from '../../components/common/Skeleton'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import ReviewBanner from '../../components/common/ReviewBanner'

const NO_INFO = '정보 없음'
// 다시 시도해도 소용없는 오류 → [뒤로 가기] (S5와 같은 방식, 퀴즈 7)
const BACK_CODES = ['BOOK_NOT_FOUND', 'INVALID_INPUT']
// 카카오 표지는 작은 썸네일(…/thumb/R120x174…?fname=원본주소). 크게 볼 땐 원본 주소를 꺼내 씀 (11/25)
// 못 꺼내면 받은 주소 그대로
function largeCover(url) {
  try {
    const original = new URL(url).searchParams.get('fname')
    return original || url
  } catch {
    return url
  }
}

// 주제 이름 정리: "문학 > 한국문학 > 소설" 그대로, 빈 칸은 빼고. 남는 게 없으면 null → 칩 숨김
// (정보나루에 분류 이름이 비어 " > "만 오는 책이 있음, 11/25)
function cleanKdcName(name) {
  const parts = (name ?? '')
    .split('>')
    .map((part) => part.trim())
    .filter(Boolean)
  return parts.length > 0 ? parts.join(' > ') : null
}

const LATEST_SIZE = 3

// 로딩 중 자리
function DetailSkeleton() {
  return (
    <div className="flex flex-col gap-4 p-4">
      <div className="flex gap-4">
        <Skeleton className="h-[145px] w-[100px]" />
        <div className="flex flex-1 flex-col gap-2">
          <Skeleton className="h-6 w-2/3" />
          <Skeleton className="h-4 w-1/3" />
        </div>
      </div>
      <Skeleton className="h-12 w-full" />
      <Skeleton className="h-24 w-full" />
    </div>
  )
}

// S12 책 상세 (SB v1.1, API-BOOK-03). 1단계: 상세 + 리뷰 3개 + 내 리뷰 삭제 (소장 S12-2는 2단계)
export default function BookDetailPage() {
  const { isbn } = useParams()
  const navigate = useNavigate()
  const location = useLocation()
  const { me } = useAuth()
  const showToast = useToast()

  // 추천 결과(S10-2) [책 자세히]만 state로 이유를 줌. 다른 길로 오거나 새로고침하면 없음 → 칸 숨김 (퀴즈 1)
  const reason = location.state?.reason

  const [reloadKey, setReloadKey] = useState(0)
  const [result, setResult] = useState(null) // { key, book, error }
  const [loginPopupOpen, setLoginPopupOpen] = useState(false)
  const [deletePopupOpen, setDeletePopupOpen] = useState(false)
  const [deleting, setDeleting] = useState(false)
  const [coverZoomed, setCoverZoomed] = useState(false) // 표지 크게 보는 중
    // 소장 시트: mounted = 한 번이라도 열었나 (처음 열 때 부품을 붙여서 그때 한 번 부름), open = 지금 보이나
  const [holdingMounted, setHoldingMounted] = useState(false)
  const [holdingOpen, setHoldingOpen] = useState(false)

  // 회원·비회원이 바뀌면 다시 받음 (서버가 회원에게만 내 기록·리뷰를 줌). me 확인 중(undefined)이면 기다림
  const who = me === undefined ? null : me ? `member-${me.id}` : 'guest'
  const requestKey = `${isbn}|${who}|${reloadKey}`
  const loading = who === null || result?.key !== requestKey

  useEffect(() => {
    if (who === null) return
    let ignore = false
    getBook(isbn)
      .then((data) => {
        if (!ignore) setResult({ key: requestKey, book: data, error: null })
      })
      .catch((err) => {
        if (!ignore) setResult({ key: requestKey, book: null, error: err })
      })
    return () => {
      ignore = true
    }
  }, [requestKey, isbn, who])

  // 주소를 바로 열어서 앞 화면이 없으면 홈으로 (React Router가 history.state.idx에 몇 번째 화면인지 적어 둠)
  const goBack = () => (window.history.state?.idx > 0 ? navigate(-1) : navigate('/'))

  // [읽었어요]: 비회원 → 로그인 필요 팝업 / 회원 → S13-1이 아직 없어서 토스트 (퀴즈 2)
  const handleRead = () => {
    if (!me) {
      setLoginPopupOpen(true)
      return
    }
    navigate(`/books/${isbn}/log`) // S13-1 (기록이 있으면 수정 화면으로 열림)
  }

  // 내 리뷰 삭제 (API-LOG-03 review: null). 성공하면 화면에서만 고침 (다시 안 불러도 됨)
  const handleDeleteReview = () => {
    setDeletePopupOpen(false)
    const logId = result.book.myReadingLog.id
    setDeleting(true)
    deleteMyReview(logId)
      .then(() => {
        setResult((prev) => ({
          ...prev,
          book: {
            ...prev.book,
            reviewCount: prev.book.reviewCount - 1,
            myReadingLog: { ...prev.book.myReadingLog, review: null }, // 별점·내 서재는 그대로 (퀴즈 5)
            latestReviews: prev.book.latestReviews.filter((r) => r.id !== logId),
          },
        }))
      })
      .catch((err) => showToast(err.message))
      .finally(() => setDeleting(false))
  }

  // 서로의 책 이야기 (퀴즈 3·8)
  const renderReviews = (book) => {
    const header = (
      <div className="flex flex-col gap-1">
        <ReviewBanner as="h3" framed />
        {book.ratingAverage != null && (
          <span className="flex items-center justify-end gap-1 text-sm text-[#4A3424]">
            <Star size={14} aria-hidden="true" className="fill-[#C9A43A] text-[#C9A43A]" />
            {book.ratingAverage.toFixed(1)}
            <span className="text-[#8B6B4A]">· 리뷰 {book.reviewCount}개</span>
          </span>
        )}
      </div>
    )

    // 비회원: 평균·수만 + 로그인 안내 (리뷰 글은 안 보임)
    if (!me) {
      return (
        <section>
          {header}
          <div className="mt-3 flex flex-col items-center gap-2 rounded-xl bg-tint px-4 py-5 text-center">
            <p className="text-sm text-[#616161]">
              {book.reviewCount === 0
                ? '아직 리뷰가 없어요. 로그인하고 첫 리뷰를 남겨 보세요'
                : '로그인하면 서로의 책 이야기를 볼 수 있어요'}
            </p>
            <button
              type="button"
              onClick={() => navigate('/login', { state: { from: location.pathname } })}
              className="rounded-lg border border-[#D9D9D9] bg-white px-4 py-2 text-sm font-medium text-[#212121]"
            >
              로그인
            </button>
          </div>
        </section>
      )
    }

    // 회원: 내 리뷰(글이 있을 때만) 맨 위 + 다른 사람 최신 리뷰 (내 리뷰는 겹치지 않게 뺌)
    const myLog = book.myReadingLog
    const mine = myLog?.review ? myLog : null
    const others = book.latestReviews.filter((r) => r.id !== myLog?.id).slice(0, LATEST_SIZE)
    const shownCount = (mine ? 1 : 0) + others.length

    return (
      <section>
        {header}
        {shownCount === 0 ? (
          // 첫 리뷰 독려 (11/25). 별점만 남긴 사람은 같은 화면이 수정으로 열림
          <div className="mt-3 flex flex-col items-center gap-2 rounded-xl bg-tint px-4 py-5 text-center">
            <p className="text-sm text-[#616161]">아직 리뷰가 없어요. 이 책의 첫 리뷰를 남겨 보세요</p>
            <button
              type="button"
              onClick={() => navigate(`/books/${isbn}/log`)}
              className="rounded-lg border border-[#D9D9D9] bg-white px-4 py-2 text-sm font-medium text-[#212121]"
            >
              {myLog ? '리뷰 쓰기' : '첫 리뷰 남기기'}
            </button>
          </div>
        ) : (
          <ul className="mt-2 flex flex-col">
            {mine && (
              <ReviewItem
                review={{ ...mine, authorProfile: me.profile }}
                mine
                onEdit={() => navigate(`/books/${isbn}/log`)}
                onDelete={() => setDeletePopupOpen(true)}
                deleting={deleting}
              />
            )}
            {others.map((r) => (
              <ReviewItem key={r.id} review={r} />
            ))}
          </ul>
        )}
        {/* 보여 준 것보다 리뷰가 더 있으면 S12-3 (3단계에서 만듦) */}
        {book.reviewCount > shownCount && (
          <Link to={`/books/${isbn}/reviews`} className="mt-2 block text-right text-sm text-[#616161]">
            전체 보기 ›
          </Link>
        )}
      </section>
    )
  }

  const renderContent = () => {
    if (loading) return <DetailSkeleton />
    if (result.error) {
      return BACK_CODES.includes(result.error.code) ? (
        <EmptyState message={result.error.message} actionLabel="뒤로 가기" onAction={goBack} />
      ) : (
        <EmptyState message={result.error.message} actionLabel="다시 시도" onAction={() => setReloadKey((n) => n + 1)} />
      )
    }

    const book = result.book
    const myLog = me ? book.myReadingLog : null
    const subInfo = [book.publisher, book.pubYear].filter(Boolean).join(' · ')

    return (
      <div className="flex flex-col gap-6 p-4">
        {/* ① 전시된 책 (8.8, 12/3): 옅은 한지 띠 위 가운데에 큰 액자 표지 + 제목·저자 */}
        <div className="-mx-4 -mt-4 flex flex-col items-center gap-3 border-b border-[#E5DCCD] bg-[#F4EEE3] px-4 pt-7 pb-6 text-center">
          {/* 표지가 있으면 누르면 크게 (S5 포스터와 같은 부품) */}
          {book.coverUrl ? (
            <button
              type="button"
              onClick={() => setCoverZoomed(true)}
              aria-label={`『${book.title}』 표지 크게 보기`}
              className="relative shrink-0 drop-shadow-[0_10px_16px_rgba(42,30,22,0.25)]"
            >
              <BookCover src={book.coverUrl} width={150} framed />
              {/* 돋보기: 액자 테두리에 안 걸치게 안쪽으로 (12/1) */}
              <span className="absolute right-3 bottom-3 flex h-7 w-7 items-center justify-center rounded-full bg-[#4A3424]/70 text-[#FFF8EE]">
                <ZoomIn size={15} aria-hidden="true" />
              </span>
            </button>
          ) : (
            <BookCover src={book.coverUrl} width={150} framed />
          )}
          {coverZoomed && (
            <ImageZoom
              src={largeCover(book.coverUrl)}
              fallbackSrc={book.coverUrl}
              alt={`『${book.title}』 표지`}
              onClose={() => setCoverZoomed(false)}
            />
          )}
          <h2 className="mt-1 font-['Gowun_Batang'] text-[22px] leading-snug font-bold break-keep text-[#2A1E16]">
            {book.title ?? NO_INFO}
          </h2>
          <div className="flex flex-col gap-0.5 font-['Gowun_Dodum']">
            <p className="text-sm text-[#5C4A3A]">{book.author ?? NO_INFO}</p>
            <p className="text-xs text-[#8B6B4A]">{subInfo || NO_INFO}</p>
          </div>
          {/* 주제 이름표 (KDC 이름, 10/29 결정). 없으면 숨김 */}
          {cleanKdcName(book.kdcName) && (
            <span className="rounded-[2px] border border-[#B9A88F] bg-[#FFFDF8] px-2 py-0.5 font-['Gowun_Dodum'] text-xs text-[#8B6B4A]">
              {cleanKdcName(book.kdcName)}
            </span>
          )}
        </div>

        {/* ② 호롱이의 추천 이유: 추천 결과에서 왔을 때만. 호롱이가 말풍선으로 (추천 질문과 같은 부품) */}
        {reason && (
          <HorongiAsk say label="호롱이의 추천 이유">
            {reason}
          </HorongiAsk>
        )}

        {/* ③ 버튼 두 개. 이미 기록한 책이면 테두리 버튼 "✓ 내 서재에 있어요 · ★n" (문구표) */}
        <div className="flex gap-2">
          {myLog ? (
            <button
              type="button"
              onClick={handleRead}
              className="flex h-12 flex-1 items-center justify-center gap-1 rounded-lg border border-[#212121] bg-white text-sm font-bold text-[#212121]"
            >
              <Check size={16} aria-hidden="true" /> 내 서재에 있어요 · ★{myLog.rating}
            </button>
          ) : (
            <button
              type="button"
              onClick={handleRead}
              className="h-12 flex-1 rounded-lg bg-primary text-sm font-bold text-white"
            >
              읽었어요
            </button>
          )}
          <button
            type="button"
            onClick={() => {
              setHoldingMounted(true)
              setHoldingOpen(true)
            }}
            className="h-12 flex-1 rounded-lg border border-[#D9D9D9] bg-white text-sm font-bold text-[#212121]"
          >
            소장 도서관 보기
          </button>
        </div>

        {/* ④ 책 소개: 서버가 정보나루 → 카카오 순으로 채워 줌, 둘 다 없으면 '정보 없음' (퀴즈 4) */}
        {book.description ? (
          <ExpandableText title="책 소개" text={book.description} />
        ) : (
          <section>
            <h3 className="text-base font-bold text-[#212121]">책 소개</h3>
            <p className="mt-2 text-sm text-[#9E9E9E]">{NO_INFO}</p>
          </section>
        )}

        {/* ⑤ 서로의 책 이야기 */}
        {renderReviews(book)}
      </div>
    )
  }

  return (
    <div className="flex flex-col">
      <PageHeader title="책 상세" />
      {renderContent()}
      {holdingMounted && result?.book && (
        <HoldingSheet
          open={holdingOpen}
          isbn13={isbn}
          title={result.book.title}
          onClose={() => setHoldingOpen(false)}
        />
      )}
      <LoginRequiredPopup open={loginPopupOpen} subject="내 서재 기록은" onClose={() => setLoginPopupOpen(false)} />
      <Popup
        open={deletePopupOpen}
        message={'리뷰를 삭제할까요?\n별점과 내 서재는 그대로 남아요'}
        cancelLabel="취소"
        confirmLabel="삭제"
        onCancel={() => setDeletePopupOpen(false)}
        onConfirm={handleDeleteReview}
      />
    </div>
  )
}
