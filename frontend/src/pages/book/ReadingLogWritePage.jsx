import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { Star } from 'lucide-react'
import { getBook } from '../../api/bookApi'
import { createReadingLog, updateReadingLog } from '../../api/readingLogApi'
import BookCover from '../../components/common/BookCover'
import EmptyState from '../../components/common/EmptyState'
import PageHeader from '../../components/common/PageHeader'
import Popup from '../../components/common/Popup'
import Skeleton from '../../components/common/Skeleton'
import { useToast } from '../../context/ToastContext'

const MAX_REVIEW = 300
// maxLength는 한글을 조합하는 중엔 못 막아서(폰 키보드) 301자 넘게 써짐 → 조합이 끝날 때·조합 아닐 때 300자로 자름 (12/7 QA BUG-04)
// 조합 중에 자르면 글자가 깨져서, 조합 중엔 그대로 두고 끝난 뒤 자름
const cutReview = (text) => text.slice(0, MAX_REVIEW)
// 다시 시도해도 소용없는 오류 → [뒤로 가기] (S12와 같음)
const BACK_CODES = ['BOOK_NOT_FOUND', 'INVALID_INPUT']

// 별 5개 고르기. 누른 별까지 채움
function StarPicker({ value, onChange }) {
  return (
    <div className="flex justify-center gap-1" role="radiogroup" aria-label="별점">
      {[1, 2, 3, 4, 5].map((n) => (
        <button
          key={n}
          type="button"
          role="radio"
          aria-checked={value === n}
          aria-label={`${n}점`}
          onClick={() => onChange(n)}
          className="flex h-11 w-11 items-center justify-center"
        >
          <Star
            size={32}
            strokeWidth={1.5}
            aria-hidden="true"
            className={n <= value ? 'fill-[#212121] text-[#212121]' : 'text-[#BDBDBD]'}
          />
        </button>
      ))}
    </div>
  )
}

function WriteSkeleton() {
  return (
    <div className="flex flex-col gap-6 p-4">
      <Skeleton className="h-16 w-full" />
      <Skeleton className="mx-auto h-11 w-60" />
      <Skeleton className="h-36 w-full" />
    </div>
  )
}

// S13-1 별점·리뷰 쓰기 (SB v1.1, API-LOG-02·03). 회원만: router의 RequireMember
// 새로 쓰기 / 수정은 BOOK-03 myReadingLog로 판단
export default function ReadingLogWritePage() {
  const { isbn } = useParams()
  const navigate = useNavigate()
  const showToast = useToast()

  const [reloadKey, setReloadKey] = useState(0)
  const [result, setResult] = useState(null) // { key, book, error }
  const [form, setForm] = useState({ rating: 0, review: '' })
  const [saving, setSaving] = useState(false)
  const [errorText, setErrorText] = useState('') // 리뷰 칸 아래 빨간 글씨
  const [leavePopupOpen, setLeavePopupOpen] = useState(false)

  const requestKey = `${isbn}|${reloadKey}`
  const loading = result?.key !== requestKey

  // 책 받기 + 수정이면 내 별점·리뷰를 미리 채움 (받은 그 자리에서 같이 → effect 안에서 바로 setState 안 함)
  useEffect(() => {
    let ignore = false
    getBook(isbn)
      .then((data) => {
        if (ignore) return
        setResult({ key: requestKey, book: data, error: null })
        setForm({ rating: data.myReadingLog?.rating ?? 0, review: data.myReadingLog?.review ?? '' })
      })
      .catch((err) => {
        if (!ignore) setResult({ key: requestKey, book: null, error: err })
      })
    return () => {
      ignore = true
    }
  }, [requestKey, isbn])

  const myLog = result?.book?.myReadingLog ?? null
  // 쓴 내용이 있나 = 처음 값과 달라졌나
  const dirty = !loading && !result.error && (form.rating !== (myLog?.rating ?? 0) || form.review !== (myLog?.review ?? ''))

  // 앞 화면이 없으면(주소로 바로 옴) S12로
  const goBack = () => (window.history.state?.idx > 0 ? navigate(-1) : navigate(`/books/${isbn}`, { replace: true }))
  const handleBack = () => (dirty ? setLeavePopupOpen(true) : goBack())

  const handleSave = () => {
    const body = { rating: form.rating, review: cutReview(form.review).trim() || null } // 빈칸·공백만이면 null, 조합 중에 눌러도 300자까지
    setSaving(true)
    setErrorText('')
    const request = myLog ? updateReadingLog(myLog.id, body) : createReadingLog({ isbn13: isbn, ...body })
    request
      .then(() => {
        showToast('저장했어요')
        goBack() // 이전 화면으로 → S12가 다시 불러서 버튼이 바뀜
      })
      .catch((err) => {
        if (err.code === 'FORBIDDEN_WORD') setErrorText(err.message) // 칸 아래
        else showToast(err.message)
        setSaving(false)
      })
  }

  const renderContent = () => {
    if (loading) return <WriteSkeleton />
    if (result.error) {
      return BACK_CODES.includes(result.error.code) ? (
        <EmptyState message={result.error.message} actionLabel="뒤로 가기" onAction={goBack} />
      ) : (
        <EmptyState message={result.error.message} actionLabel="다시 시도" onAction={() => setReloadKey((n) => n + 1)} />
      )
    }

    const book = result.book
    return (
      <div className="flex flex-col gap-6 p-4">
        {/* ② 어떤 책인지 (보기만) */}
        <div className="flex items-center gap-3">
          <BookCover src={book.coverUrl} width={48} />
          <div className="min-w-0">
            <p className="truncate text-base font-bold text-[#212121]">{book.title}</p>
            <p className="truncate text-xs text-[#616161]">
              {[book.author, book.publisher, book.pubYear].filter(Boolean).join(' · ')}
            </p>
          </div>
        </div>

        {/* ③ 별점 (필수, 수정이면 내 별점이 미리 골라져 있음) */}
        <section className="flex flex-col items-center gap-2">
          <p className="text-sm font-medium text-[#212121]">이 책은 어땠어요?</p>
          <StarPicker value={form.rating} onChange={(n) => setForm((f) => ({ ...f, rating: n }))} />
          <p className="text-xs text-[#9E9E9E]">별점 1~5 필수</p>
        </section>

        {/* ④ 리뷰 (선택, 300자) */}
        <section>
          <label htmlFor="review" className="text-sm font-medium text-[#212121]">
            리뷰 <span className="text-[#9E9E9E]">(선택)</span>
          </label>
          <textarea
            id="review"
            value={form.review}
            maxLength={MAX_REVIEW}
            rows={6}
            onChange={(e) => {
              const text = e.nativeEvent.isComposing ? e.target.value : cutReview(e.target.value)
              setForm((f) => ({ ...f, review: text }))
              setErrorText('')
            }}
            onCompositionEnd={(e) => {
              const text = cutReview(e.currentTarget.value)
              setForm((f) => ({ ...f, review: text }))
            }}
            placeholder="기억에 남는 장면이나 느낌을 남겨 보세요"
            className="mt-2 w-full resize-none rounded-lg border border-[#D9D9D9] bg-white p-3 text-sm text-[#212121]"
          />
          <div className="flex justify-between gap-2 text-xs">
            <p className="min-h-4 text-[#D32F2F]">{errorText}</p>
            <p className="shrink-0 text-[#9E9E9E]">
              {Math.min(form.review.length, MAX_REVIEW)}/{MAX_REVIEW}
            </p>
          </div>
          <p className="mt-1 text-xs text-[#9E9E9E]">리뷰는 '서로의 책 이야기'에 모두에게 보여요</p>
        </section>

        {/* ⑤ 저장: 별점을 골라야 누를 수 있음 */}
        <button
          type="button"
          onClick={handleSave}
          disabled={form.rating === 0 || saving}
          className="h-12 rounded-lg bg-primary text-sm font-bold text-white disabled:bg-[#BDBDBD]"
        >
          {saving ? '저장 중…' : '저장'}
        </button>
      </div>
    )
  }

  return (
    <div className="flex flex-col">
      <PageHeader title="별점·리뷰 쓰기" onBack={handleBack} />
      {renderContent()}
      {/* ⑥ 나가기 팝업 */}
      <Popup
        open={leavePopupOpen}
        message={'작성한 내용이 저장되지 않아요\n나갈까요?'}
        cancelLabel="계속 쓰기"
        confirmLabel="나가기"
        onCancel={() => setLeavePopupOpen(false)}
        onConfirm={() => {
          setLeavePopupOpen(false)
          goBack()
        }}
      />
    </div>
  )
}
