import { useState } from 'react'
import { Link } from 'react-router-dom'
import BookCard from './BookCard'


// S1 홈 책 칸: 이달의 인기 / 대출 급상승 탭 + 책 3권 + 전체 보기(S11)
export default function BookSection({ popularBooks, risingBooks, sourceText }) {
  const [tab, setTab] = useState('popular')
  const books = tab === 'popular' ? popularBooks : risingBooks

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

      <div className="grid grid-cols-3 gap-2">
        {books.map((book, i) => (
          // 순위는 서버 ranking (공동 순위 있음). 지금 홈 가짜 데이터엔 없어서 순서로 대신 (TODO(API BOOK-01))
          <BookCard key={book.isbn} rank={book.ranking ?? i + 1} book={book} medal={tab === 'popular'} />
        ))}
      </div>

      <p className="text-xs text-[#9e9e9e]">{sourceText}</p>
    </section>
  )
}
