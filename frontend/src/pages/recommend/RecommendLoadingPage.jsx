import { useEffect, useRef, useState } from 'react'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { ChevronLeft, ChevronRight } from 'lucide-react'
import { getRecommendations } from '../../api/recommendApi'
import HorongiFigure from '../../components/common/HorongiFigure'
import Popup from '../../components/common/Popup'
import { HORONGI_STORIES, markStorySeen, storyIndexFor } from './horongiStories'

// S10 추천 로딩 · S10-1 호롱이 이야기 · S10-3 추천 실패 (SB v1.1, API-AI-02)
// 마법사가 넘긴 값(location.state: request·visit·tags)으로 AI-02를 부름
// 시간 규칙(화면 타이머, 서버는 최대 약 58초): 25초 "조금만 더" → 40초 [인기 도서 5권 바로 보기] → 60초 실패
// 12/2 멘토링 8: [호롱이 이야기 보기] 버튼 없이 기다리는 화면에 이야기를 바로 보여 줌 (한 추천에 한 편)
// 결과가 와도 자동으로 안 넘어감 → [찾은 책 보러가기] (SB ④)
const LINES = ['호롱이가 서재 사이를 날아다니는 중…', '호롱이가 빛을 비추는 중…', '호롱이가 책장을 넘겨 보는 중…']
const MAX_RETRY = 2 // [다시 시도하기] 연속 2번까지

function TimeNotes({ elapsed, canPopular, onPopular }) {
  if (elapsed < 25) return null
  return (
    <div className="flex flex-col gap-2 rounded-xl bg-tint px-4 py-3 text-center">
      <p className="text-sm text-[#616161]">조금만 더 기다려 주세요</p>
      {canPopular && (
        <button
          type="button"
          onClick={onPopular}
          className="rounded-lg border border-[#D9D9D9] bg-white py-2 text-sm font-medium text-[#212121]"
        >
          인기 도서 5권 바로 보기
        </button>
      )}
    </div>
  )
}

export default function RecommendLoadingPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const routeState = location.state // { request, visit, tags }
  const request = routeState?.request

  const [line] = useState(() => LINES[Math.floor(Math.random() * LINES.length)]) // 로딩 한 번에 고정
  const [attempt, setAttempt] = useState(0)
  const [startedAt, setStartedAt] = useState(() => Date.now())
  const [elapsed, setElapsed] = useState(0) // 초
  const [ai, setAi] = useState(null) // { key, data, error, doneAt }
  // 한 추천에 한 편: 다시 시도·새로고침해도 같은 편 (location.key는 새로고침해도 그대로)
  const [storyIndex] = useState(() => storyIndexFor(location.key))
  // 기다리는 동안 다른 편도 넘겨 볼 수 있게: 처음엔 이번 편, ‹ › 또는 좌우로 밀어서 1~5편 (12/7 QA IMP-01)
  // 기기에 '본 편'으로 적는 건 이번 편(storyIndex)만 → 다음 추천 때 다음 편부터 (지금 규칙 그대로)
  const [viewIndex, setViewIndex] = useState(storyIndex)
  const touchX = useRef(null) // 밀기 시작한 x
  const [exitOpen, setExitOpen] = useState(false)

  // 1초마다 지난 시간
  useEffect(() => {
    const timer = setInterval(() => setElapsed(Math.floor((Date.now() - startedAt) / 1000)), 1000)
    return () => clearInterval(timer)
  }, [startedAt])

  // 본 편을 기기에 적기 (다음 추천 때 다음 편)
  useEffect(() => {
    markStorySeen(storyIndex)
  }, [storyIndex])

  // AI-02 (시도마다 한 번)
  useEffect(() => {
    if (!request) return
    let ignore = false
    getRecommendations(request)
      .then((data) => {
        if (!ignore) setAi({ key: attempt, data, error: null, doneAt: (Date.now() - startedAt) / 1000 })
      })
      .catch((err) => {
        if (!ignore) setAi({ key: attempt, data: null, error: err, doneAt: null })
      })
    return () => {
      ignore = true
    }
  }, [attempt, request, startedAt])

  if (!routeState) return <Navigate to="/recommend" replace /> // 주소로 바로 들어옴

  const current = ai?.key === attempt ? ai : null
  const books = current?.data?.books ?? []
  // 60초가 지난 뒤에 온 답은 버림 → 실패 화면이 다시 "찾았어요"로 안 바뀜 (#96 리뷰)
  const done = current?.data != null && books.length > 0 && current.doneAt < 60
  const failed = !done && (current?.error != null || current?.data != null || elapsed >= 60) // 0권도 실패로

  // popularReason: 인기 도서로 보여 주는 까닭 (SLOW = 40초 버튼, FAILED = 실패 화면) → 결과 화면 안내 문구가 달라짐 (12/7 QA BUG-10)
  const goResult = (mode, popularReason = null) =>
    navigate('/recommend/result', {
      replace: true, // 결과에서 뒤로 가도 로딩으로 안 돌아옴
      state: { ...routeState, mode, books: mode === 'AI' ? books : null, popularReason },
    })

  const retry = () => {
    setAttempt((n) => n + 1)
    setStartedAt(Date.now())
    setElapsed(0)
  }

  // ── S10-3 추천 실패 ──
  if (failed) {
    return (
      <div className="flex flex-col">
        <header className="flex h-14 items-center justify-center border-b border-[#EEEEEE]">
          <h1 className="text-base font-bold text-[#212121]">추천 결과</h1>
        </header>
        <div className="flex flex-col items-center gap-4 px-4 py-10">
          <HorongiFigure size={130} mood="sad" />
          <p className="text-base font-bold text-[#212121]">호롱이가 책을 찾지 못했어요…</p>
          {current?.error?.status === 401 && (
            <p className="text-sm text-[#616161]">로그인이 풀렸어요. 다시 로그인해 주세요.</p>
          )}
          <div className="flex w-full flex-col gap-2">
            {attempt < MAX_RETRY && (
              <button type="button" onClick={retry} className="rounded-lg bg-primary py-3 text-sm font-medium text-white">
                다시 시도하기
              </button>
            )}
            <button
              type="button"
              onClick={() => goResult('POPULAR', 'FAILED')}
              className="rounded-lg border border-[#D9D9D9] bg-white py-3 text-sm font-medium text-[#212121]"
            >
              인기 도서 보기
            </button>
            <button
              type="button"
              onClick={() => navigate('/', { replace: true })}
              className="rounded-lg border border-[#D9D9D9] bg-white py-3 text-sm font-medium text-[#212121]"
            >
              홈으로
            </button>
          </div>
        </div>
      </div>
    )
  }

  const goButton = (
    <button
      type="button"
      onClick={() => goResult('AI')}
      disabled={!done}
      // 12/3: 추천 표지 [추천받기]와 같은 붉은 도장 버튼. 결과 오기 전엔 흐리게 막힘
      className="h-12 rounded-[3px] bg-[#A8352A] font-['Gowun_Batang'] text-[15px] text-[#FFF8EE] shadow-[inset_0_0_0_3px_#A8352A,inset_0_0_0_4px_rgba(255,248,238,0.5)] disabled:opacity-35"
    >
      찾은 책 보러가기
    </button>
  )
  // 결과가 오면 시간 안내(25초 "조금만 더" · 40초 인기 도서)는 다 숨김 → [찾은 책 보러가기]만
  const notes = done ? null : (
    <TimeNotes elapsed={elapsed} canPopular={elapsed >= 40} onPopular={() => goResult('POPULAR', 'SLOW')} />
  )

  // ── S10 추천 로딩 + S10-1 호롱이 이야기 (한 화면) ──
  const story = HORONGI_STORIES[viewIndex] // { lines: [두 문장], image }
  const lastIndex = HORONGI_STORIES.length - 1
  const showStory = (i) => setViewIndex(Math.min(lastIndex, Math.max(0, i)))
  // 좌우로 40px 넘게 밀면 이전·다음 편 (위아래 스크롤은 그대로)
  const onTouchStart = (e) => {
    touchX.current = e.touches[0].clientX
  }
  const onTouchEnd = (e) => {
    if (touchX.current == null) return
    const dx = e.changedTouches[0].clientX - touchX.current
    touchX.current = null
    if (dx <= -40) showStory(viewIndex + 1)
    else if (dx >= 40) showStory(viewIndex - 1)
  }
  const arrowClass =
    'flex h-11 w-11 shrink-0 items-center justify-center text-[#8B6B4A] disabled:opacity-25'
  return (
    <div className="flex flex-col">
      <header className="relative flex h-14 items-center justify-center border-b border-[#EEEEEE]">
        <button
          type="button"
          onClick={() => setExitOpen(true)}
          aria-label="뒤로"
          className="absolute left-2 flex h-11 w-11 items-center justify-center text-[#212121]"
        >
          <ChevronLeft size={24} aria-hidden="true" />
        </button>
        <h1 className="text-base font-bold text-[#212121]">추천 결과</h1>
      </header>

      <div className="flex flex-col gap-4 px-4 py-6">
        {/* 그림 + 이야기 칸: 좌우로 밀면 이전·다음 편 */}
        <div className="flex flex-col gap-4" onTouchStart={onTouchStart} onTouchEnd={onTouchEnd}>
        {/* 장면 그림 (832×624 = 4:3). 아직 없으면 호롱이 기본 그림 */}
        {story.image ? (
          <img src={story.image} alt="" className="block aspect-[4/3] w-full rounded-[3px] object-cover" />
        ) : (
          <div className="flex aspect-[4/3] items-center justify-center rounded-[3px] bg-tint">
            <div className={done ? '' : 'animate-pulse'}>
              <HorongiFigure size={120} />
            </div>
          </div>
        )}
        <section aria-label={`호롱이 이야기 ${viewIndex + 1}/${HORONGI_STORIES.length}`} className="flex flex-col gap-2">
          {/* 장면마다 두 문장 (12/2: 10편 → 5장면). 12/3 승은: 장식 없는 연베이지 한지 카드 (그림이 주인공) */}
          <div className="flex flex-col gap-2 rounded-[3px] border border-[#E5D8C2] bg-[#F8F0E0] px-5 py-4 break-keep text-center font-['Gowun_Batang'] text-base leading-relaxed text-[#2A1E16]">
            {/* ‹ 호롱이 이야기 · n/5 › : 화살표로 이전·다음 편 (처음·끝 편에선 흐리게) */}
            <div className="-my-2 flex items-center justify-between">
              <button
                type="button"
                onClick={() => showStory(viewIndex - 1)}
                disabled={viewIndex === 0}
                aria-label="이전 이야기"
                className={arrowClass}
              >
                <ChevronLeft size={20} aria-hidden="true" />
              </button>
              <p className="font-['Gowun_Batang'] text-xs tracking-[0.15em] text-[#A8352A]">
                호롱이 이야기 · {viewIndex + 1}/{HORONGI_STORIES.length}
              </p>
              <button
                type="button"
                onClick={() => showStory(viewIndex + 1)}
                disabled={viewIndex === lastIndex}
                aria-label="다음 이야기"
                className={arrowClass}
              >
                <ChevronRight size={20} aria-hidden="true" />
              </button>
            </div>
            {/* 다섯 편을 같은 칸에 겹쳐 두고 지금 편만 보이게 → 칸 높이가 가장 긴 편에 맞춰져서
                넘길 때 아래 버튼이 위아래로 안 움직임 (12/7 QA IMP-01) */}
            <div className="grid">
              {HORONGI_STORIES.map((s, i) => (
                <div
                  key={i}
                  aria-hidden={i !== viewIndex}
                  className={`col-start-1 row-start-1 flex flex-col justify-center gap-2 ${i === viewIndex ? '' : 'invisible'}`}
                >
                  {/* text-balance: 줄 길이를 고르게 나눠서 "있었어요." 같은 끝말만 혼자 다음 줄로 떨어지지 않게 */}
                  {s.lines.map((text) => (
                    <p key={text} className="text-balance">
                      {text}
                    </p>
                  ))}
                </div>
              ))}
            </div>
          </div>
        </section>
        </div>
        <p className="text-center font-['Gowun_Batang'] text-[15px] font-bold text-[#4A3424]" aria-live="polite">
          {done ? '호롱이가 책을 찾았어요!' : line}
        </p>
        {goButton}
        {notes}
      </div>

      <Popup
        open={exitOpen}
        message="책 찾기를 멈추고 나갈까요?"
        cancelLabel="계속 기다리기"
        confirmLabel="나가기"
        onCancel={() => setExitOpen(false)}
        onConfirm={() => navigate('/recommend', { replace: true })}
      />
    </div>
  )
}
