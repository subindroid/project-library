import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import BookCard from './BookCard'
import Skeleton from '../common/Skeleton'
import EmptyState from '../common/EmptyState'

const AUTO_MS = 6000 // 자동 넘김 간격 (11/25 승은)
const TABS = ['popular', 'rising']

// "2026-11-24" → "2026.11.24"
const dotDate = (dateText) => dateText?.replaceAll('-', '.')

// S1 홈 책 칸: 이달의 인기 / 대출 급상승 탭 + 책 3권 + 전체 보기(S11)
// popular·rising = BOOK-01 응답 data (null = 받는 중). failed면 "불러오지 못했어요" + [다시 시도] (문구표 S1)
// 11/25: 두 탭이 6초마다 왼쪽으로 슬라이드. 칩을 누르거나 책 칸을 만지면 이번 방문 동안 멈춤 (퀴즈 4)
//        '동작 줄이기'면 자동으로 안 넘어감 (퀴즈 5, 히어로와 같은 규칙)
export default function BookSection({ popular, rising, failed, onRetry }) {
  const [tab, setTab] = useState('popular')
  // 처음 한 번만 읽음 (lint purity)
  const [autoplay, setAutoplay] = useState(
    () => !window.matchMedia('(prefers-reduced-motion: reduce)').matches,
  )
  const list = tab === 'popular' ? popular : rising

  // 자동 넘김: 받는 중·실패면 안 넘김. 홈을 떠나면 타이머 지움 (퀴즈 3)
  useEffect(() => {
    if (!autoplay || failed || popular == null || rising == null) return
    const timer = setInterval(() => {
      setTab((current) => (current === 'popular' ? 'rising' : 'popular'))
    }, AUTO_MS)
    return () => clearInterval(timer)
  }, [autoplay, failed, popular, rising])

  // 사용자가 직접 고름 → 그 탭으로 + 자동 넘김 멈춤
  const choose = (next) => {
    setAutoplay(false)
    setTab(next)
  }

  // 한 탭 칸 (슬라이드 안에 두 개가 나란히)
  const renderPanel = (name) => {
    const data = name === 'popular' ? popular : rising
    if (failed) return <EmptyState message="불러오지 못했어요" actionLabel="다시 시도" onAction={onRetry} />
    if (data == null) {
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
    if (data.items.length === 0) {
      return <EmptyState message={name === 'popular' ? '아직 인기 도서 정보가 없어요' : '아직 급상승 정보가 없어요'} />
    }
    return (
      <div className="grid grid-cols-3 gap-2">
        {/* 순위는 서버 ranking (인기는 공동 순위 있음, 급상승은 1~5, #76). 메달은 인기만 */}
        {data.items.map((book) => (
          <BookCard key={book.isbn13} rank={book.ranking} book={book} medal={name === 'popular'} />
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
          onClick={() => choose('popular')}
          aria-pressed={tab === 'popular'}
          className={`rounded-full px-3 py-1.5 text-sm transition-colors ${
            tab === 'popular' ? 'bg-[#212121] text-white' : 'border border-[#d9d9d9] bg-white text-[#212121]'
          }`}
        >
          이달의 인기
        </button>
        <button
          type="button"
          onClick={() => choose('rising')}
          aria-pressed={tab === 'rising'}
          className={`rounded-full px-3 py-1.5 text-sm transition-colors ${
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

      {/* 슬라이드: 두 칸을 나란히 놓고 왼쪽으로 50%씩 밈. 만지면 자동 넘김 멈춤 */}
      <div className="overflow-hidden" onPointerDown={() => setAutoplay(false)}>
        <div
          className="flex w-[200%] transition-transform duration-500 ease-out motion-reduce:transition-none"
          style={{ transform: `translateX(-${TABS.indexOf(tab) * 50}%)` }}
        >
          {TABS.map((name) => (
            // 안 보이는 칸은 화면 읽기·Tab에서 빠지게 (inert)
            <div key={name} className="w-1/2 shrink-0" inert={name !== tab}>
              {renderPanel(name)}
            </div>
          ))}
        </div>
      </div>

      {sourceText && <p className="text-xs text-[#9e9e9e]">{sourceText}</p>}
    </section>
  )
}
