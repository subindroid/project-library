import { useEffect, useState } from 'react'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { ChevronLeft } from 'lucide-react'
import { getRecommendations } from '../../api/recommendApi'
import HorongiFigure from '../../components/common/HorongiFigure'
import Popup from '../../components/common/Popup'
import { HORONGI_STORIES, takeStoryIndex } from './horongiStories'

// S10 추천 로딩 · S10-1 호롱이 이야기 · S10-3 추천 실패 (SB v1.1, API-AI-02)
// 마법사가 넘긴 값(location.state: request·visit·tags)으로 AI-02를 부름
// 시간 규칙(화면 타이머, 서버는 최대 약 58초): 25초 "조금만 더" → 40초 [인기 도서 5권 바로 보기] → 60초 실패
// 이야기는 같은 화면 안에서 바꿔 보여 줌 → 보는 중에도 요청·타이머가 그대로 감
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
  const routeState = useLocation().state // { request, visit, tags }
  const request = routeState?.request

  const [line] = useState(() => LINES[Math.floor(Math.random() * LINES.length)]) // 로딩 한 번에 고정
  const [attempt, setAttempt] = useState(0)
  const [startedAt, setStartedAt] = useState(() => Date.now())
  const [elapsed, setElapsed] = useState(0) // 초
  const [ai, setAi] = useState(null) // { key, data, error, doneAt }
  const [view, setView] = useState('loading') // loading · story
  const [storyIndex, setStoryIndex] = useState(null)
  const [exitOpen, setExitOpen] = useState(false)

  // 1초마다 지난 시간
  useEffect(() => {
    const timer = setInterval(() => setElapsed(Math.floor((Date.now() - startedAt) / 1000)), 1000)
    return () => clearInterval(timer)
  }, [startedAt])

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

  const goResult = (mode) =>
    navigate('/recommend/result', {
      replace: true, // 결과에서 뒤로 가도 로딩으로 안 돌아옴
      state: { ...routeState, mode, books: mode === 'AI' ? books : null },
    })

  const retry = () => {
    setAttempt((n) => n + 1)
    setStartedAt(Date.now())
    setElapsed(0)
    setView('loading')
  }

  const openStory = () => {
    if (storyIndex == null) setStoryIndex(takeStoryIndex()) // 한 추천에 한 편
    setView('story')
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
              onClick={() => goResult('POPULAR')}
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
      className="rounded-lg bg-primary py-3 text-sm font-medium text-white disabled:opacity-30"
    >
      찾은 책 보러가기
    </button>
  )
  // 결과가 오면 시간 안내(25초 "조금만 더" · 40초 인기 도서)는 다 숨김 → [찾은 책 보러가기]만
  const notes = done ? null : (
    <TimeNotes elapsed={elapsed} canPopular={elapsed >= 40} onPopular={() => goResult('POPULAR')} />
  )

  // ── S10-1 호롱이 이야기 ──
  if (view === 'story') {
    const story = HORONGI_STORIES[storyIndex ?? 0] // { lines: [두 문장], image }
    return (
      <div className="flex flex-col">
        <header className="relative flex h-14 items-center justify-center border-b border-[#EEEEEE]">
          <button
            type="button"
            onClick={() => setView('loading')}
            aria-label="로딩 화면으로"
            className="absolute left-2 flex h-11 w-11 items-center justify-center text-[#212121]"
          >
            <ChevronLeft size={24} aria-hidden="true" />
          </button>
          <h1 className="font-['Gowun_Batang'] text-base font-bold text-[#4A3424]">호롱이 이야기 {(storyIndex ?? 0) + 1}/{HORONGI_STORIES.length}</h1>
        </header>
        <div className="flex flex-col gap-4 px-4 py-6">
          {/* 장면 그림 (832×624 = 4:3). 아직 없으면 호롱이 기본 그림 */}
          {story.image ? (
            <img src={story.image} alt="" className="block aspect-[4/3] w-full rounded-[3px] object-cover" />
          ) : (
            <div className="flex aspect-[4/3] items-center justify-center rounded-[3px] bg-tint">
              <HorongiFigure size={120} />
            </div>
          )}
          {/* 장면마다 두 문장 (12/2: 10편 → 5장면) */}
          <div className="flex flex-col gap-2 break-keep text-center font-['Gowun_Batang'] text-base leading-relaxed text-[#2A1E16]">
            {story.lines.map((line) => (
              <p key={line}>{line}</p>
            ))}
          </div>
          {goButton}
          {notes}
        </div>
      </div>
    )
  }

  // ── S10 추천 로딩 ──
  const storyButtonShown = !(done && current.doneAt < 5) // 5초 전에 결과가 오면 이야기 버튼 없이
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
        <div className="flex aspect-[4/3] items-center justify-center rounded-2xl bg-tint">
          <div className={done ? '' : 'animate-pulse'}>
            <HorongiFigure size={120} />
          </div>
        </div>
        <div className="text-center" aria-live="polite">
          <p className="text-base font-bold text-[#212121]">{done ? '호롱이가 책을 찾았어요!' : line}</p>
          <p className="mt-1 text-xs text-[#9E9E9E]">주제·시간·지역을 함께 보고 있어요</p>
        </div>
        {storyButtonShown && (
          <button
            type="button"
            onClick={openStory}
            className="rounded-lg border border-[#D9D9D9] bg-white py-3 text-sm font-medium text-[#212121] disabled:opacity-40"
          >
            호롱이 이야기 보기
          </button>
        )}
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
