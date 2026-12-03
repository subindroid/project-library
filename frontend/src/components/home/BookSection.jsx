import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import BookCard from './BookCard'
import Skeleton from '../common/Skeleton'
import EmptyState from '../common/EmptyState'
import { isTied } from '../../utils/rank'
import Chip from '../common/Chip'

const AUTO_MS = 6000 // 자동 넘김 간격 (11/25 승은)
// 칸 3개: 인기 · 급상승 · 인기 복사본 → 늘 왼쪽으로만 흐르게 (11/25 승은: 왔다 갔다 X)
// 복사본에 닿으면 움직임 없이 진짜 인기 칸(0)으로 순간 이동 → 눈에는 계속 왼쪽으로 감
const SLIDES = ['popular', 'rising', 'popular']

// "2026-11-24" → "2026.11.24"
const dotDate = (dateText) => dateText?.replaceAll('-', '.')

// S1 홈 책 칸: 이달의 인기 / 대출 급상승 탭 + 책 3권 + 전체 보기(S11)
// popular·rising = BOOK-01 응답 data (null = 받는 중). failed면 "불러오지 못했어요" + [다시 시도] (문구표 S1)
// 11/25: 6초마다 왼쪽으로 슬라이드. 칩을 누르거나 책 칸을 만지면 이번 방문 동안 멈춤 (퀴즈 4)
//        '동작 줄이기'면 자동으로 안 넘어감 (퀴즈 5, 히어로와 같은 규칙)
export default function BookSection({ popular, rising, failed, onRetry }) {
  const [slide, setSlide] = useState(0) // 지금 보이는 칸 번호 (0·1·2)
  const [animate, setAnimate] = useState(true) // false = 순간 이동 중 (움직임 없이)
  // 처음 한 번만 읽음 (lint purity)
  const [autoplay, setAutoplay] = useState(
    () => !window.matchMedia('(prefers-reduced-motion: reduce)').matches,
  )
  const tab = SLIDES[slide]
  const list = tab === 'popular' ? popular : rising

  // 자동 넘김: 지금 칸에서 6초 뒤 다음 칸(왼쪽)으로. 받는 중·실패면 안 넘김. 홈을 떠나면 타이머 지움 (퀴즈 3)
  // 칸이 바뀔 때마다 타이머를 새로 걸어서 늘 '바뀐 뒤 6초'
  // 복사본(마지막 칸)에 머물러 있으면(탭을 뒤에 둬서 transitionend가 안 온 경우) 여기서도 처음으로 (#78 리뷰 3)
  useEffect(() => {
    if (!autoplay || failed || popular == null || rising == null) return
    const timer = setTimeout(() => {
      if (slide === SLIDES.length - 1) {
        setAnimate(false)
        setSlide(0)
        return
      }
      setAnimate(true)
      setSlide(slide + 1)
    }, AUTO_MS)
    return () => clearTimeout(timer)
  }, [autoplay, failed, popular, rising, slide])

  // 순간 이동이 화면에 그려진 다음 프레임에 움직임을 다시 켬 (두 프레임 기다려야 깜빡임 없음)
  useEffect(() => {
    if (animate) return
    let second = 0
    const first = requestAnimationFrame(() => {
      second = requestAnimationFrame(() => setAnimate(true))
    })
    return () => {
      cancelAnimationFrame(first)
      cancelAnimationFrame(second)
    }
  }, [animate])

  // 복사본(마지막 칸)까지 미끄러져 도착하면 → 움직임 끄고 진짜 인기 칸(0)으로
  const handleSlideEnd = (e) => {
    if (e.target !== e.currentTarget) return // 안쪽 요소의 transition은 무시
    if (slide === SLIDES.length - 1) {
      setAnimate(false)
      setSlide(0)
    }
  }

  // 사용자가 직접 고름 → 그 탭으로 + 자동 넘김 멈춤
  const choose = (next) => {
    setAutoplay(false)
    setAnimate(true)
    setSlide(next === 'popular' ? 0 : 1)
  }

  // 한 탭 칸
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
          <BookCard
            key={book.isbn13}
            rank={book.ranking}
            book={book}
            medal={name === 'popular'}
            tied={isTied(data.items, book.ranking)}
          />
        ))}
      </div>
    )
  }

  // 기준 문구는 서버 baseDate 그대로 (S11과 같은 내용, NFR-06)
  // 두 단: 큰 단(범위) + 작은 단(출처·날짜). 12/2 피드백으로 다시 책 아래로
  const scopeText = list?.baseDate == null ? null : tab === 'popular' ? '서울 · 최근 30일' : '전국'
  const sourceText = list?.baseDate == null ? null : `도서관 정보나루 · ${dotDate(list.baseDate)} 기준`
  // '책' 제목은 뺌 (12/1 승은: …). 화면 읽기용 이름표만
  return (
    <section aria-label="책" className="flex flex-col gap-3">
      <div className="flex items-center gap-2">
        {/* 다른 화면 칩과 같은 모양 (8.8) */}
        <Chip on={tab === 'popular'} onClick={() => choose('popular')}>
          이달의 인기
        </Chip>
        <Chip on={tab === 'rising'} onClick={() => choose('rising')}>
          대출 급상승
        </Chip>
        {/* 홈에서 고른 탭으로 S11 열기 (SB S11 ②) */}
        <Link
          to={tab === 'rising' ? '/books/popular?list=TRENDING' : '/books/popular'}
          className="mt-1.5 mr-1 ml-auto font-['Gowun_Batang'] text-sm text-[#8B6B4A]"
        >
          전체 보기 ›
        </Link>
      </div>

      {/* 슬라이드: 칸 3개를 나란히 놓고 한 칸(1/3)씩 왼쪽으로 밈. 만지면 자동 넘김 멈춤
          칸마다 양옆 4px 여유 (-mx-1 + px-1): 도장 테두리가 가장자리에서 잘리거나 옆 칸 도장이 비치지 않게 (12/1 밤) */}
      <div className="-mx-1 overflow-hidden" onPointerDown={() => setAutoplay(false)}>
        <div
          onTransitionEnd={handleSlideEnd}
          className={`flex w-[300%] ${animate ? 'transition-transform duration-500 ease-out' : ''} motion-reduce:transition-none`}
          style={{ transform: `translateX(-${(slide * 100) / SLIDES.length}%)` }}
        >
          {SLIDES.map((name, i) => (
            // 안 보이는 칸은 화면 읽기·Tab에서 빠지게 (inert). 복사본은 key를 따로
            <div key={i === SLIDES.length - 1 ? 'popular-copy' : name} className="w-1/3 shrink-0 px-1" inert={i !== slide}>
              {renderPanel(name)}
            </div>
          ))}
        </div>
      </div>

      {/* 기준 (책 아래, 작게 — 12/2 피드백: 책 위에 있으면 책보다 먼저 읽혀서) */}
      {scopeText && (
        <p className="-mt-1 flex flex-wrap items-baseline gap-x-1.5 text-[#8B6B4A]">
          <span className="font-['Gowun_Batang'] text-xs">{scopeText}</span>
          <span className="font-['Gowun_Dodum'] text-[10px] text-[#A8957A]">{sourceText}</span>
        </p>
      )}
    </section>
  )
}
