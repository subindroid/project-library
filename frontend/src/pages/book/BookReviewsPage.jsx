import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { Star } from 'lucide-react'
import { getBook, getBookReviews } from '../../api/bookApi'
import { deleteMyReview } from '../../api/readingLogApi'
import Dropdown from '../../components/common/Dropdown'
import EmptyState from '../../components/common/EmptyState'
import PageHeader from '../../components/common/PageHeader'
import Popup from '../../components/common/Popup'
import ReviewItem from '../../components/book/ReviewItem'
import Skeleton from '../../components/common/Skeleton'
import { useToast } from '../../context/ToastContext'
import { useAuth } from '../../context/AuthContext'

const SORT_OPTIONS = [
  { value: 'LATEST', label: '최신순' },
  { value: 'RATING_HIGH', label: '별점 높은 순' },
  { value: 'RATING_LOW', label: '별점 낮은 순' },
]
const SORT_VALUES = SORT_OPTIONS.map((o) => o.value)
const PAGE_SIZE = 20
// 다시 시도해도 소용없는 오류 → [뒤로 가기] (S12와 같음)
const BACK_CODES = ['BOOK_NOT_FOUND', 'INVALID_INPUT']

function ListSkeleton() {
  return (
    <div className="flex flex-col gap-3 p-4">
      <Skeleton className="h-6 w-2/3" />
      <Skeleton className="h-10 w-40" />
      <Skeleton className="h-16 w-full" />
      <Skeleton className="h-16 w-full" />
      <Skeleton className="h-16 w-full" />
    </div>
  )
}

// S12-3 서로의 책 이야기 (그 책의 리뷰 전체, API-BOOK-04). 회원만: router의 RequireMember가 막음
// 책 상세(BOOK-03)도 같이 부름: 제목·평균 별점 + "어느 줄이 내 리뷰인지"(myReadingLog.id) 알려고
export default function BookReviewsPage() {
  const { isbn } = useParams()
  const navigate = useNavigate()
  const location = useLocation()
  const showToast = useToast()
  const { me } = useAuth()
  const [searchParams, setSearchParams] = useSearchParams()

  // 정렬은 URL에 (S4·S11처럼 뒤로 가기·새로고침해도 그대로). 이상한 값이면 최신순
  const sortParam = searchParams.get('sort')
  const sort = SORT_VALUES.includes(sortParam) ? sortParam : 'LATEST'

  const [reloadKey, setReloadKey] = useState(0)
  const [bookResult, setBookResult] = useState(null) // { key, book, error }
  const [list, setList] = useState(null) // { key, items, page, totalCount, error }
  const [loadingMore, setLoadingMore] = useState(false)
  const [deletePopupOpen, setDeletePopupOpen] = useState(false)
  const [deleting, setDeleting] = useState(false)

  // 이름표 방식. 목록 이름표에 sort가 들어 있어서, 정렬을 바꾸면 page 0부터 새로 받음
  const bookKey = `${isbn}|${reloadKey}`
  const listKey = `${isbn}|${sort}|${reloadKey}`
  const loading = bookResult?.key !== bookKey || list?.key !== listKey

  useEffect(() => {
    let ignore = false
    getBook(isbn)
      .then((data) => {
        if (!ignore) setBookResult({ key: bookKey, book: data, error: null })
      })
      .catch((err) => {
        if (!ignore) setBookResult({ key: bookKey, book: null, error: err })
      })
    return () => {
      ignore = true
    }
  }, [bookKey, isbn])

  useEffect(() => {
    let ignore = false
    getBookReviews(isbn, { sort, page: 0, size: PAGE_SIZE })
      .then((data) => {
        if (!ignore) {
          setList({ key: listKey, items: data.items, page: data.page, totalCount: data.totalCount, error: null })
        }
      })
      .catch((err) => {
        if (!ignore) setList({ key: listKey, items: [], page: 0, totalCount: 0, error: err })
      })
    return () => {
      ignore = true
    }
  }, [listKey, isbn, sort])

  // 정렬 바꾸기: 최신순(기본)이면 주소에서 지움
  const changeSort = (value) => {
    setSearchParams(value === 'LATEST' ? {} : { sort: value }, { replace: true })
  }

  // [더 보기]: 다음 page를 받아서 뒤에 붙임
  // 받는 사이에 정렬을 바꿨으면(이름표가 달라졌으면) 버림
  const loadMore = () => {
    const key = list.key
    setLoadingMore(true)
    getBookReviews(isbn, { sort, page: list.page + 1, size: PAGE_SIZE })
      .then((data) => {
        setList((prev) =>
          prev.key === key
            ? { ...prev, items: [...prev.items, ...data.items], page: data.page, totalCount: data.totalCount }
            : prev,
        )
      })
      .catch((err) => showToast(err.message))
      .finally(() => setLoadingMore(false))
  }

  const myLogId = bookResult?.book?.myReadingLog?.id

  // 내 리뷰 삭제 → 책·목록을 처음(page 0)부터 다시 받음 (#65 리뷰)
  // 화면에서 한 줄만 빼면, 서버에선 뒤 리뷰가 한 칸씩 당겨져서 [더 보기]가 1개를 건너뜀
  const handleDeleteReview = () => {
    setDeletePopupOpen(false)
    setDeleting(true)
    deleteMyReview(myLogId)
      .then(() => setReloadKey((n) => n + 1))
      .catch((err) => showToast(err.message))
      .finally(() => setDeleting(false))
  }

  // 주소를 바로 열어서 앞 화면이 없으면 S12로
  const goBack = () => (window.history.state?.idx > 0 ? navigate(-1) : navigate(`/books/${isbn}`))

  const renderContent = () => {
    if (loading) return <ListSkeleton />

    const error = bookResult.error ?? list.error
    if (error) {
      // 비회원(401): 다시 시도해도 똑같으니 로그인으로 → 로그인하고 이 화면으로 돌아옴 (12/3 승은)
      if (error.code === 'LOGIN_REQUIRED' || error.status === 401) {
        return (
          <EmptyState
            message={'로그인하면 리뷰를 볼 수 있어요'}
            actionLabel="로그인하러 가기"
            onAction={() => navigate('/login', { state: { from: location.pathname + location.search } })}
          />
        )
      }
      return BACK_CODES.includes(error.code) ? (
        <EmptyState message={error.message} actionLabel="뒤로 가기" onAction={goBack} />
      ) : (
        <EmptyState message={error.message} actionLabel="다시 시도" onAction={() => setReloadKey((n) => n + 1)} />
      )
    }

    const book = bookResult.book

    return (
      <div className="flex flex-col gap-4 p-4">
        {/* ① 책 제목 + 평균 별점 · 리뷰 수 */}
        <div>
          <Link to={`/books/${isbn}`} className="text-base font-bold text-[#212121]">
            {book.title} <span className="text-sm font-normal text-[#616161]">›</span>
          </Link>
          <p className="mt-1 flex items-center gap-1 text-sm text-[#212121]">
            {book.ratingAverage != null && (
              <>
                <Star size={14} aria-hidden="true" className="fill-[#212121] text-[#212121]" />
                {book.ratingAverage.toFixed(1)}
                <span className="text-[#9E9E9E]">·</span>
              </>
            )}
            <span className="text-[#9E9E9E]">리뷰 {list.totalCount}개</span>
          </p>
        </div>

        {/* ② 정렬 + [나도 기록하기] (내 기록이 없는 책만) */}
        <div className="flex items-center gap-2">
          <div className="flex w-40">
            <Dropdown label="정렬" value={sort} options={SORT_OPTIONS} onChange={changeSort} />
          </div>
          {!book.myReadingLog && (
            <button
              type="button"
              // TODO(S13-1): 별점·리뷰 쓰기 화면이 생기면 그리로
              onClick={() => navigate(`/books/${isbn}/log`)}
              className="ml-auto h-10 rounded-lg bg-primary px-4 text-sm font-bold text-white"
            >
              나도 기록하기
            </button>
          )}
        </div>

        {/* ③ 목록: 서버가 준 순서 그대로 (내 리뷰는 서버가 맨 위에 넣어 줌) */}
        {list.items.length === 0 ? (
          // 첫 리뷰 독려 (11/25). 기록이 없는 사람은 위 [나도 기록하기], 별점만 남긴 사람은 여기 [리뷰 쓰기]
          <div className="flex flex-col items-center gap-3 py-8 text-center">
            <p className="text-sm text-[#9E9E9E]">아직 리뷰가 없어요. 이 책의 첫 리뷰를 남겨 보세요</p>
            {myLogId != null && (
              <button
                type="button"
                onClick={() => navigate(`/books/${isbn}/log`)}
                className="rounded-lg border border-[#D9D9D9] bg-white px-4 py-2 text-sm font-medium text-[#212121]"
              >
                리뷰 쓰기
              </button>
            )}
          </div>
        ) : (
          <ul className="flex flex-col">
            {list.items.map((r) => (
              <ReviewItem
                key={r.id}
                review={r.id === myLogId ? { ...r, authorProfile: me.profile } : r}
                mine={r.id === myLogId}
                onEdit={() => navigate(`/books/${isbn}/log`)}
                onDelete={() => setDeletePopupOpen(true)}
                deleting={deleting}
              />
            ))}
          </ul>
        )}

        {/* ④ 서버에 더 있으면 [더 보기] */}
        {list.items.length < list.totalCount && (
          <button
            type="button"
            onClick={loadMore}
            disabled={loadingMore}
            className="h-10 w-full rounded-lg border border-[#D9D9D9] bg-white text-sm text-[#212121] disabled:opacity-40"
          >
            {loadingMore ? '불러오는 중…' : '더 보기'}
          </button>
        )}
      </div>
    )
  }

  return (
    <div className="flex flex-col">
      <PageHeader title="서로의 책 이야기" />
      {renderContent()}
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
