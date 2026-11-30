import { useEffect, useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import { ChevronRight, MapPin } from 'lucide-react'
import { getPopularBooks } from '../../api/bookApi'
import { getDistricts } from '../../api/districtApi'
import { getVisitableLibraries } from '../../api/libraryApi'
import { useAuth } from '../../context/AuthContext'
import BookCover from '../../components/common/BookCover'
import Skeleton from '../../components/common/Skeleton'
import HoldingSheet from '../../components/book/HoldingSheet'
import LibraryName from '../../components/library/LibraryName'

// S10-2 추천 결과 (SB v1.2, API-AI-02 · LIB-04 · BOOK-05 · BOOK-01)
// location.state = { mode: 'AI' | 'POPULAR', books, request, visit, tags } (S10 로딩이 넘김)
// S12에 갔다 돌아오면 그대로 (state가 방문 기록에 같이 남음), 다른 탭으로 나가면 사라짐 (서버 저장 안 함)
const DAY_TEXT = { WEEKDAY: '평일', SAT: '토', SUN: '일' }
const SLOT_TEXT = { MORNING: '오전', AFTERNOON: '오후', EVENING: '저녁' }
const POPULAR_REASON = '요즘 많이 읽는 책이에요'
const toAll = (v) => (v == null || v === 'NONE' ? 'ALL' : v) // 마법사 '선택 안 함' → 인기 대출 '전체'

// "WEEKDAY_EVENING" → "평일 저녁"
const slotPairText = (pair) => {
  const [day, slot] = pair.split('_')
  return `${DAY_TEXT[day] ?? day} ${SLOT_TEXT[slot] ?? slot}`
}

function Tag({ children }) {
  return (
    <span className="rounded-full border border-[#D9D9D9] bg-white px-3 py-1 text-xs text-[#616161]">{children}</span>
  )
}

// 책 카드: 표지 · 제목 · 저자 · 이유 + [소장 도서관 보기] [책 자세히] (11/4)
function RecommendCard({ book, onHolding }) {
  const popular = book.filledBy === 'POPULAR'
  return (
    <li className="flex gap-3 rounded-xl border border-[#D9D9D9] bg-white p-3">
      <Link to={`/books/${book.isbn13}`} className="shrink-0">
        <BookCover src={book.coverUrl} width={64} />
      </Link>
      <div className="flex min-w-0 flex-1 flex-col">
        {popular && (
          <span className="mb-1 self-start rounded-full bg-tint px-2 py-0.5 text-[10px] text-[#616161]">인기 도서</span>
        )}
        <Link to={`/books/${book.isbn13}`} className="line-clamp-2 text-sm font-bold text-[#212121]">
          {book.title ?? '정보 없음'}
        </Link>
        <p className="mt-0.5 truncate text-xs text-[#9E9E9E]">{book.author}</p>
        <p className="mt-1 line-clamp-2 text-xs text-[#616161]">{book.reason || POPULAR_REASON}</p>
        <div className="mt-2 flex gap-3 text-xs">
          <button type="button" onClick={() => onHolding(book)} className="flex items-center gap-0.5 text-[#212121]">
            <MapPin size={12} aria-hidden="true" /> 소장 도서관 보기 ›
          </button>
          <Link to={`/books/${book.isbn13}`} className="text-[#616161]">
            책 자세히 ›
          </Link>
        </div>
      </div>
    </li>
  )
}

export default function RecommendResultPage() {
  const navigate = useNavigate()
  const routeState = useLocation().state
  const { me } = useAuth()
  const mode = routeState?.mode
  const request = routeState?.request
  const visit = routeState?.visit

  // 인기 도서 모드 (40초 버튼 · 실패 화면): 고른 연령대·성별, '선택 안 함'이면 전체 (SB S10 메모)
  const [popular, setPopular] = useState(null) // { books, error }
  useEffect(() => {
    if (mode !== 'POPULAR') return
    let ignore = false
    getPopularBooks({ listType: 'POPULAR', ageGroup: toAll(request?.ageGroup), gender: toAll(request?.gender), size: 5 })
      .then((data) => {
        if (!ignore) setPopular({ books: data.items.map((b) => ({ ...b, filledBy: 'POPULAR' })), error: null })
      })
      .catch((err) => {
        if (!ignore) setPopular({ books: [], error: err })
      })
    return () => {
      ignore = true
    }
  }, [mode, request])

  // 갈 수 있는 도서관 (LIB-04). '어디서 상관없음'이면 안 부름
  const [visitable, setVisitable] = useState(null) // { data, error }
  useEffect(() => {
    if (!visit || visit.anyPlace) return
    let ignore = false
    const where = visit.location
      ? { lat: visit.location.lat, lng: visit.location.lng }
      : { districts: visit.districts.join(',') }
    getVisitableLibraries({ days: visit.days.join(','), slots: visit.slots.join(','), ...where })
      .then((data) => {
        if (!ignore) setVisitable({ data, error: null })
      })
      .catch((err) => {
        if (!ignore) setVisitable({ data: null, error: err })
      })
    return () => {
      ignore = true
    }
  }, [visit])

  // 도서관 조건 태그의 구 이름
  const [districts, setDistricts] = useState([])
  useEffect(() => {
    getDistricts()
      .then(setDistricts)
      .catch(() => {})
  }, [])

  // 소장 시트: 처음 누를 때 붙이고, 닫아도 남겨 둠 (같은 책 다시 열면 다시 안 부름)
  const [sheetBook, setSheetBook] = useState(null)
  const [sheetOpen, setSheetOpen] = useState(false)
  const openHolding = (book) => {
    setSheetBook(book)
    setSheetOpen(true)
  }

  if (!routeState) return <Navigate to="/recommend" replace />

  const name = me?.nickname ?? '회원'
  const books = mode === 'AI' ? routeState.books : popular?.books
  const aiBooks = books?.filter((b) => b.filledBy !== 'POPULAR') ?? []
  const filledBooks = books?.filter((b) => b.filledBy === 'POPULAR') ?? []

  // 도서관 조건 태그: 요일 · 시간대 · 구 (모두 골랐으면 '상관없음')
  const dayTag = visit && visit.days.length === 3 ? '요일 상관없음' : visit?.days.map((d) => DAY_TEXT[d]).join('·')
  const slotTag = visit && visit.slots.length === 3 ? '시간 상관없음' : visit?.slots.map((s) => SLOT_TEXT[s]).join('·')
  const placeTags = visit?.location
    ? ['내 위치']
    : (visit?.districts ?? []).map((code) => districts.find((d) => d.code === code)?.name).filter(Boolean)

  return (
    <div className="flex flex-col">
      <header className="flex h-14 items-center justify-center border-b border-[#EEEEEE]">
        <h1 className="text-base font-bold text-[#212121]">추천 결과</h1>
      </header>

      <div className="flex flex-col gap-5 px-4 py-5">
        {/* ① 고른 키워드 (선택 안 함은 안 보임) */}
        {mode === 'AI' && routeState.tags?.length > 0 && (
          <section>
            <p className="mb-2 text-xs text-[#9E9E9E]">{name}님이 고른 키워드</p>
            <div className="flex flex-wrap gap-1.5">
              {routeState.tags.map((tag) => (
                <Tag key={tag}>{tag}</Tag>
              ))}
            </div>
          </section>
        )}

        {/* ② 책 카드 */}
        <section className="flex flex-col gap-3">
          {mode === 'AI' ? (
            <h2 className="text-lg font-bold text-[#212121]">
              {name}님께 맞는 책 {books.length}권
            </h2>
          ) : (
            <>
              <h2 className="text-lg font-bold text-[#212121]">지금 인기 있는 책 5권</h2>
              <p className="rounded-lg bg-tint px-3 py-2 text-xs text-[#616161]">
                추천이 오래 걸려서 인기 도서를 보여 드려요
              </p>
            </>
          )}

          {mode === 'POPULAR' && popular == null ? (
            [0, 1, 2].map((n) => <Skeleton key={n} className="h-28 w-full rounded-xl" />)
          ) : mode === 'POPULAR' && popular.error ? (
            <p className="text-sm text-[#616161]">{popular.error.message}</p>
          ) : (
            <>
              <ul className="flex flex-col gap-3">
                {aiBooks.map((book) => (
                  <RecommendCard key={book.isbn13} book={book} onHolding={openHolding} />
                ))}
              </ul>
              {/* ③ AI 책이 모자라 인기 도서로 채웠을 때만 구분선 (5권 다 AI면 없음) */}
              {mode === 'AI' && filledBooks.length > 0 && (
                <p className="border-t border-[#EEEEEE] pt-3 text-xs text-[#9E9E9E]">
                  취향에 딱 맞는 책이 부족해서, 요즘 많이 읽는 책으로 채웠어요
                </p>
              )}
              <ul className="flex flex-col gap-3">
                {filledBooks.map((book) => (
                  <RecommendCard key={book.isbn13} book={book} onHolding={openHolding} />
                ))}
              </ul>
            </>
          )}
        </section>

        {/* ⑤ 갈 수 있는 도서관 ('어디서 상관없음'이면 칸 없음) */}
        {visit && !visit.anyPlace && (
          <section className="rounded-xl bg-tint p-4">
            <h2 className="text-base font-bold text-[#212121]">{name}님이 갈 수 있는 도서관</h2>
            <div className="mt-2 flex flex-wrap gap-1.5">
              <Tag>{dayTag}</Tag>
              <Tag>{slotTag}</Tag>
              {placeTags.map((t) => (
                <Tag key={t}>{t}</Tag>
              ))}
            </div>
            <p className="mt-2 text-xs text-[#9E9E9E]">책이 있는지는 책마다 확인해 주세요</p>

            {visitable == null ? (
              <div className="mt-3 flex flex-col gap-2">
                <Skeleton className="h-10 w-full" />
                <Skeleton className="h-10 w-full" />
              </div>
            ) : visitable.error ? (
              <p className="mt-3 text-sm text-[#616161]">{visitable.error.message}</p>
            ) : visitable.data.libraries.length === 0 ? (
              <Link to="/libraries" className="mt-3 block text-sm text-[#616161]">
                고른 시간에 열린 도서관이 없어요 · 도서관 찾기 ›
              </Link>
            ) : (
              <ul className="mt-2">
                {visitable.data.libraries.map((lib) => (
                  <li key={lib.id} className="border-b border-[#E6E0D4] last:border-b-0">
                    <Link to={`/libraries/${lib.id}`} className="flex items-center gap-2 py-3">
                      <div className="min-w-0 flex-1">
                        <p className="text-sm font-medium text-[#212121]">
                          <LibraryName name={lib.name} />
                        </p>
                        <p className="mt-0.5 text-xs text-[#616161]">
                          {lib.districtName}
                          {lib.distanceKm != null && ` · ${lib.distanceKm}km`}
                          {` · ${lib.todayHours ? `오늘 ${lib.todayHours}` : '오늘 휴관'}`}
                        </p>
                        {lib.matchedSlots?.length > 0 && (
                          <p className="mt-0.5 text-[11px] text-[#9E9E9E]">
                            {lib.matchedSlots.map(slotPairText).join(' · ')}에 열려요
                          </p>
                        )}
                      </div>
                      <ChevronRight size={16} aria-hidden="true" className="shrink-0 text-[#9E9E9E]" />
                    </Link>
                  </li>
                ))}
              </ul>
            )}
          </section>
        )}

        {/* ⑧ 다시 추천 받기 (S9-0 건너뛰고 1/4부터) · ⑨ 홈으로 */}
        <div className="flex gap-2">
          <button
            type="button"
            onClick={() => navigate('/recommend', { replace: true, state: { restart: true } })}
            className="flex-1 rounded-lg border border-[#D9D9D9] bg-white py-3 text-sm font-medium text-[#212121]"
          >
            다시 추천 받기
          </button>
          <button
            type="button"
            onClick={() => navigate('/', { replace: true })}
            className="flex-1 rounded-lg bg-[#212121] py-3 text-sm font-medium text-white"
          >
            홈으로
          </button>
        </div>
      </div>

      {/* 소장 시트: 마법사에서 고른 요일·시간을 같이 보내서 "고른 시간에 갈 수 있어요" 배지 (BOOK-05) */}
      {sheetBook && (
        <HoldingSheet
          key={sheetBook.isbn13}
          open={sheetOpen}
          isbn13={sheetBook.isbn13}
          title={sheetBook.title}
          visit={visit}
          onClose={() => setSheetOpen(false)}
        />
      )}
    </div>
  )
}
