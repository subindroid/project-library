import { useEffect, useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import { ChevronRight, MapPin } from 'lucide-react'
import { getPopularBooks } from '../../api/bookApi'
import { getDistricts } from '../../api/districtApi'
import { getVisitableLibraries } from '../../api/libraryApi'
import { useAuth } from '../../context/AuthContext'
import BookCover from '../../components/common/BookCover'
import Skeleton from '../../components/common/Skeleton'
import HorongiFigure from '../../components/common/HorongiFigure'
import HoldingSheet from '../../components/book/HoldingSheet'
import LibraryName from '../../components/library/LibraryName'

const LIB_FIRST = 3
const LIB_MORE = 5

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
    // 보기만 하는 이름표: 행사 상세와 같은 작은 갈색 테두리 네모 (8.8, 12/3)
    <span className="rounded-[2px] border border-[#B9A88F] bg-[#FFFDF8] px-2.5 py-1 font-['Gowun_Dodum'] text-xs text-[#8B6B4A]">
      {children}
    </span>
  )
}

// 책 카드: 표지 · 제목 · 저자 · 이유 + [소장 도서관 보기] [책 자세히] (11/4)
function RecommendCard({ book, onHolding }) {
  const popular = book.filledBy === 'POPULAR'
  return (
    // 책 한 권 = 나무 액자 한 폭 (12/3 승은: 행사 포스터·도서관 지도와 같은 진갈색 액자), 안은 한지 + 액자 표지
    <li
      className="flex gap-3 bg-[#FFFDF8] p-3"
      style={{ borderStyle: 'solid', borderWidth: 6, borderImage: 'url(/home/home-frame.webp) 10 / 6px stretch' }}
    >
      <Link to={`/books/${book.isbn13}`} className="w-[68px] shrink-0">
        <BookCover src={book.coverUrl} width="fill" framed />
      </Link>
      <div className="flex min-w-0 flex-1 flex-col">
        {popular && (
          <span className="mb-1 self-start rounded-[2px] border border-[#2C4A7E] px-1.5 py-0.5 font-['Gowun_Batang'] text-[10px] text-[#2C4A7E]">
            인기 도서
          </span>
        )}
        <Link to={`/books/${book.isbn13}`} className="line-clamp-2 font-['Gowun_Batang'] text-[15px] font-bold text-[#2A1E16]">
          {book.title ?? '정보 없음'}
        </Link>
        <p className="mt-0.5 truncate font-['Gowun_Dodum'] text-xs text-[#8B6B4A]">{book.author}</p>
        {/* 추천 이유: 호롱이가 해 주는 말처럼 */}
        <p className="mt-1.5 line-clamp-2 font-['Gowun_Dodum'] text-[13px] leading-snug text-[#5C4A3A]">
          “{book.reason || POPULAR_REASON}”
        </p>
        <div className="mt-2 flex gap-4 font-['Gowun_Batang'] text-xs">
          <button type="button" onClick={() => onHolding(book)} className="flex items-center gap-0.5 font-bold text-[#A8352A]">
            <MapPin size={12} aria-hidden="true" /> 소장 도서관 보기 ›
          </button>
          <Link to={`/books/${book.isbn13}`} className="text-[#8B6B4A]">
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
  const [libShown, setLibShown] = useState(LIB_FIRST) // 12/3 처음엔 3곳, [더보기]마다 5곳씩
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
        <h1 className="font-['Gowun_Batang'] text-base font-bold text-[#4A3424]">추천 결과</h1>
      </header>

      <div className="relative flex flex-col gap-5 px-4 py-5">
        {/* 오른쪽 위 호롱이: 인기 도서로 대신 보여 줄 땐 기본 표정 (AI 추천일 땐 아래 첫 책 칸 위에 앉음) */}
        {/* z-10: 아래 안내 상자보다 위에 (상자에 가려 머리·발만 보이던 것, 12/7 QA BUG-10) */}
        {mode !== 'AI' && (
          <span className="pointer-events-none absolute top-1 right-3 z-10">
            <HorongiFigure size={112} />
          </span>
        )}
        {/* ① 고른 키워드 (선택 안 함은 안 보임). 오른쪽은 호롱이 자리라 비워 둠(pr-28) */}
        {mode === 'AI' && routeState.tags?.length > 0 && (
          <section className="pr-28">
            <p className="mb-2 font-['Gowun_Batang'] text-xs text-[#8B6B4A]">{name}님이 고른 키워드</p>
            <div className="flex flex-wrap gap-1.5">
              {routeState.tags.map((tag) => (
                <Tag key={tag}>{tag}</Tag>
              ))}
            </div>
          </section>
        )}

        {/* ② 책 카드 */}
        <section className="relative flex flex-col gap-3">
          {/* AI 추천: 기쁜 호롱이가 첫 책 칸 오른쪽 위에 걸터앉은 느낌 (12/3 승은, 카드와 겹쳐도 됨)
              -top-[78px]: 60px이면 긴 제목을 가려서 카드 테두리에 걸치는 정도로 올림 (12/7 QA IMP-02) */}
          {mode === 'AI' && (
            <span className="pointer-events-none absolute -top-[78px] right-0 z-10">
              <HorongiFigure size={140} mood="happy" />
            </span>
          )}
          {mode === 'AI' ? (
            <h2 className="font-['Gowun_Batang'] text-lg font-bold text-[#2A1E16]">
              {name}님께 맞는 책 {books.length}권
            </h2>
          ) : (
            <>
              <h2 className="font-['Gowun_Batang'] text-lg font-bold text-[#2A1E16]">지금 인기 있는 책 5권</h2>
              {/* 오른쪽은 호롱이 자리라 글자가 안 가리게 pr-28. 문구는 까닭에 따라 (예전 주소로 와서 까닭이 없으면 '오래 걸려서') */}
              <p className="rounded-lg bg-tint py-2 pr-28 pl-3 text-xs text-[#616161]">
                {routeState?.popularReason === 'FAILED'
                  ? '추천을 받지 못해서 인기 도서를 보여 드려요'
                  : '추천이 오래 걸려서 인기 도서를 보여 드려요'}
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
                <p className="border-t border-dashed border-[#D9CBB5] pt-3 font-['Gowun_Dodum'] text-xs text-[#8B6B4A]">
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
          <section className="rounded-[3px] border border-[#E5DCCD] bg-[#F4EEE3] p-4">
            <h2 className="font-['Gowun_Batang'] text-base font-bold text-[#2A1E16]">{name}님이 갈 수 있는 도서관</h2>
            <div className="mt-2 flex flex-wrap gap-1.5">
              <Tag>{dayTag}</Tag>
              <Tag>{slotTag}</Tag>
              {placeTags.map((t) => (
                <Tag key={t}>{t}</Tag>
              ))}
            </div>
            <p className="mt-2 font-['Gowun_Dodum'] text-xs text-[#8B6B4A]">책이 있는지는 책마다 확인해 주세요</p>

            {visitable == null ? (
              <div className="mt-3 flex flex-col gap-2">
                <Skeleton className="h-10 w-full" />
                <Skeleton className="h-10 w-full" />
              </div>
            ) : visitable.error ? (
              <p className="mt-3 text-sm text-[#616161]">{visitable.error.message}</p>
            ) : visitable.data.libraries.length === 0 ? (
              <Link to="/libraries" className="mt-3 block font-['Gowun_Batang'] text-sm text-[#8B6B4A]">
                고른 시간에 열린 도서관이 없어요 · 도서관 찾기 ›
              </Link>
            ) : (
              <>
              <ul className="mt-2">
                {visitable.data.libraries.slice(0, libShown).map((lib) => (
                  <li key={lib.id} className="border-b border-dashed border-[#D9CBB5] last:border-b-0">
                    <Link to={`/libraries/${lib.id}`} className="flex items-center gap-2 py-3">
                      <div className="min-w-0 flex-1">
                        <p className="font-['Gowun_Batang'] text-sm font-bold text-[#2A1E16]">
                          <LibraryName name={lib.name} />
                        </p>
                        <p className="mt-0.5 font-['Gowun_Dodum'] text-xs text-[#8B6B4A]">
                          {lib.districtName}
                          {lib.distanceKm != null && ` · ${lib.distanceKm}km`}
                          {` · ${lib.todayHours ? `오늘 ${lib.todayHours}` : '오늘 휴관'}`}
                        </p>
                        {lib.matchedSlots?.length > 0 && (
                          <p className="mt-0.5 font-['Gowun_Dodum'] text-[11px] text-[#A8352A]">
                            {lib.matchedSlots.map(slotPairText).join(' · ')}에 열려요
                          </p>
                        )}
                      </div>
                      <ChevronRight size={16} aria-hidden="true" className="shrink-0 text-[#B9A88F]" />
                    </Link>
                  </li>
                ))}
              </ul>
              {visitable.data.libraries.length > libShown && (
                <button
                  type="button"
                  onClick={() => setLibShown((n) => n + LIB_MORE)}
                  className="mt-1 w-full rounded-[3px] border border-[#B9A88F] bg-[#FFFDF8] py-2.5 font-['Gowun_Batang'] text-sm text-[#4A3424]"
                >
                  {/* S2·소장 시트와 같은 모양 '더 보기 (보인 수/전체)' (12/7 QA BUG-01) */}
                  더 보기 ({libShown}/{visitable.data.libraries.length})
                </button>
              )}
              </>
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
            className="flex-1 rounded-lg bg-primary py-3 text-sm font-medium text-white"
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
