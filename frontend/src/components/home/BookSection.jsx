import { useState } from 'react'
import { Link } from 'react-router-dom'
import BookCard from './BookCard'
import Skeleton from '../common/Skeleton'
import EmptyState from '../common/EmptyState'

// "2026-11-24" → "2026.11.24"
const dotDate = (dateText) => dateText?.replaceAll('-', '.')

// S1 홈 책 칸: 이달의 인기 / 대출 급상승 탭 + 책 3권 + 전체 보기(S11)
// popular·rising = BOOK-01 응답 data (null = 받는 중). failed면 "불러오지 못했어요" + [다시 시도] (문구표 S1)
export default function BookSection({ popular, rising, failed, onRetry }) {
  const [tab, setTab] = useState('popular')
  const list = tab === 'popular' ? popular : rising
  const loading = !failed && list == null

  const renderBooks = () => {
    if (failed) return <EmptyState message="불러오지 못했어요" actionLabel="다시 시도" onAction={onRetry} />
    if (loading) {
      return (
        <div className="grid grid-cols-3 gap-2">
          {[0, 1, 2].map((n) => (
            <div key={n} className="flex flex-col gap-1">
              <Skeleton className="h-36 w-full" />
              <Skeleton className="h-4 w-3/4" />
            </div>
          ))}
        </div>
      )
    }
    // 탭마다 문구 나눔 (#75 리뷰 2)
    if (list.items.length === 0) {
      return <EmptyState message={tab === 'popular' ? '아직 인기 도서 정보가 없어요' : '아직 급상승 정보가 없어요'} />
    }
    return (
      <div className="grid grid-cols-3 gap-2">
        {/* 인기: 서버 ranking (공동 순위 있음) + 메달 */}
        {/* 급상승: ranking은 '그 주 전체 대출 순위'(정보나루 baseWeekRank)라서 받은 순서 1~5로 (11/25) */}
        {list.items.map((book, i) => (
          <BookCard
            key={book.isbn13}
            rank={tab === 'popular' ? book.ranking : i + 1}
            book={book}
            medal={tab === 'popular'}
          />
        ))}
      </div>
    )
  }

  // 기준 문구는 서버 baseDate 그대로 (S11과 같은 글자, NFR-06)
  const sourceText =
    list?.baseDate == null
      ? null
      : tab === 'popular'
        ? `도서관 정보나루 · 서울 · ${dotDate(list.baseDate)} 기준 최근 30일`
        : `도서관 정보나루 · 전국 · ${dotDate(list.baseDate)} 기준`

  return (
    <section className="flex flex-col gap-3">
      <h2 className="text-base font-bold text-[#212121]">책</h2>

      <div className="flex items-center gap-2">
        <button
          type="button"
          onClick={() => setTab('popular')}
          className={`rounded-full px-3 py-1.5 text-sm ${
            tab === 'popular' ? 'bg-[#212121] text-white' : 'border border-[#d9d9d9] bg-white text-[#212121]'
          }`}
        >
          이달의 인기
        </button>
        <button
          type="button"
          onClick={() => setTab('rising')}
          className={`rounded-full px-3 py-1.5 text-sm ${
            tab === 'rising' ? 'bg-[#212121] text-white' : 'border border-[#d9d9d9] bg-white text-[#212121]'
          }`}
        >
          대출 급상승
        </button>
        {/* 홈에서 고른 탭으로 S11 열기 (SB S11 ②) */}
        <Link
          to={tab === 'rising' ? '/books/popular?list=TRENDING' : '/books/popular'}
          className="ml-auto text-sm text-[#616161]"
        >
          전체 보기
        </Link>
      </div>

      {renderBooks()}

      {sourceText && <p className="text-xs text-[#9e9e9e]">{sourceText}</p>}
    </section>
  )
}
