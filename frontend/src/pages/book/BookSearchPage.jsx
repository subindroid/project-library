import { useEffect, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { X } from 'lucide-react'
import { searchBooksByAi } from '../../api/bookApi'
import LoginRequiredPopup from '../../components/auth/LoginRequiredPopup'
import BookCover from '../../components/common/BookCover'
import Chip from '../../components/common/Chip'
import EmptyState from '../../components/common/EmptyState'
import HorongiFigure from '../../components/common/HorongiFigure'
import PageHeader from '../../components/common/PageHeader'
import { useAuth } from '../../context/AuthContext'
import { AI_BOOK_LAST_KEY, AI_BOOK_RECENT_KEY } from '../../utils/aiBookSearchStorage'

// S14 책 검색: 탭 [제목·저자로] / [기억나는 내용으로](S14-2)
// 탭은 주소 ?tab=memory 에 둠 → S12 갔다가 뒤로 와도 같은 탭

const MAX_TEXT = 200 // 서버 SENTENCE_TOO_LONG과 같음
const SLOW_MS = 20000 // 이 시간 넘으면 "조금만 더 기다려 주세요"
const RECENT_MAX = 3 // SB S14-2 ③ 최근 검색 3개

// SB엔 없지만 서버 mode가 꼭 필요 → 입력칸 위 칩 (11/30 승은 결정, 기본 줄거리)
const MODES = [
  { value: 'PLOT', label: '줄거리·분위기', placeholder: '기억나는 장면, 등장인물, 줄거리를 적어 보세요' },
  { value: 'QUOTE', label: '구절', placeholder: '기억나는 책 속 문장을 적어 보세요' },
]

// 0권 문구 (줄거리는 SB 그대로, 구절은 "장면·등장인물"이 안 맞아서 바꿈)
const NOT_FOUND_TEXT = {
  PLOT: '찾지 못했어요\n장면이나 등장인물을 더 자세히 적어 보세요',
  QUOTE: '찾지 못했어요\n기억나는 장면이나 인물을 같이 적어 보세요', // #117 구절은 장면·인물 단서가 있어야 잘 찾음
}

// 최근 검색 3개는 기기에 (SB ④ 기기 저장). [{ mode, text }]
const RECENT_KEY = AI_BOOK_RECENT_KEY
function loadRecent() {
  try {
    const list = JSON.parse(localStorage.getItem(RECENT_KEY))
    return Array.isArray(list) ? list : []
  } catch {
    return []
  }
}
function saveRecent(list) {
  try {
    localStorage.setItem(RECENT_KEY, JSON.stringify(list))
  } catch {
    // 못 쓰면 다음에 안 보일 뿐
  }
}

// 마지막 결과는 이 탭에만 (AI는 느리고 돈이 들어서, S12 갔다 와도 다시 안 부르게)
const LAST_KEY = AI_BOOK_LAST_KEY
function loadLast() {
  try {
    return JSON.parse(sessionStorage.getItem(LAST_KEY))
  } catch {
    return null
  }
}
function saveLast(data) {
  try {
    sessionStorage.setItem(LAST_KEY, JSON.stringify(data))
  } catch {
    // 못 쓰면 돌아왔을 때 처음 화면
  }
}

// 결과 책 한 줄: 표지 · 제목 · 저자 · 이유 → S12
function BookRow({ book }) {
  return (
    <li className="border-b border-[#EEEEEE]">
      <Link to={`/books/${book.isbn13}`} className="flex gap-3 py-3">
        <BookCover src={book.coverUrl} width={56} />
        <div className="min-w-0">
          <p className="break-keep text-sm font-medium text-[#212121]">{book.title}</p>
          <p className="mt-0.5 text-xs text-[#616161]">{book.author}</p>
          {book.reason && <p className="mt-1 break-keep text-xs text-[#424242]">{book.reason}</p>}
        </div>
      </Link>
    </li>
  )
}

function BookGroup({ title, books }) {
  if (books.length === 0) return null // 잘 맞는 책이 0권이어도 비슷한 책은 보임 (#103)
  return (
    <section className="mt-4">
      <h2 className="text-sm font-bold text-[#212121]">{title}</h2>
      <ul className="mt-1">
        {books.map((book) => (
          <BookRow key={book.isbn13} book={book} />
        ))}
      </ul>
    </section>
  )
}

// S14-2 기억나는 내용으로
function MemorySearch() {
  const { me } = useAuth()
  const [last] = useState(loadLast)
  const [mode, setMode] = useState(last?.mode ?? 'PLOT')
  const [text, setText] = useState(last?.text ?? '')
  const [result, setResult] = useState(last?.result ?? null) // { mode, matches, similar }
  const [loading, setLoading] = useState(false)
  const [slow, setSlow] = useState(false)
  const [error, setError] = useState(null)
  const [recent, setRecent] = useState(loadRecent)
  const [loginOpen, setLoginOpen] = useState(false)
  const tokenRef = useRef(0) // 이름표: 화면을 떠난 뒤 온 답은 버림

  const trimmed = text.trim()
  const tooLong = text.length > MAX_TEXT
  const canSearch = trimmed !== '' && !tooLong && !loading
  const placeholder = MODES.find((m) => m.value === mode).placeholder

  // 줄거리 ↔ 구절을 바꾸면 적은 글은 두고 앞 방식 결과만 지움 
  const changeMode = (next) => {
    if (next === mode) return
    setMode(next)
    setResult(null)
  }
  
  // 화면을 떠나면 이름표를 바꿔서 늦게 온 답 버림
  useEffect(() => () => {
    tokenRef.current += 1
  }, [])

  // 20초 넘으면 안내 한 줄 (setState는 타이머 안에서)
  useEffect(() => {
    if (!loading) return
    const timer = setTimeout(() => setSlow(true), SLOW_MS)
    return () => clearTimeout(timer)
  }, [loading])

  const search = (searchMode, searchText) => {
    if (me === null) {
      setLoginOpen(true) // 비회원 (주소로 바로 들어온 경우)
      return
    }
    tokenRef.current += 1
    const token = tokenRef.current
    setLoading(true)
    setSlow(false)
    setError(null)
    setResult(null)

    // 최근 검색 맨 앞에 (같은 글이면 앞으로 옮김)
    const nextRecent = [
      { mode: searchMode, text: searchText },
      ...recent.filter((r) => !(r.mode === searchMode && r.text === searchText)),
    ].slice(0, RECENT_MAX)
    setRecent(nextRecent)
    saveRecent(nextRecent)

    searchBooksByAi(searchMode, searchText)
      .then((data) => {
        if (token !== tokenRef.current) return
        setResult(data)
        saveLast({ mode: searchMode, text: searchText, result: data })
      })
      .catch((err) => {
        if (token !== tokenRef.current) return
        if (err.code === 'LOGIN_REQUIRED') setLoginOpen(true)
        else setError(err) // AI_FAILED(503)·시간 초과 등 → 문구 + [다시 시도]
      })
      .finally(() => {
        if (token === tokenRef.current) setLoading(false)
      })
  }

  const handleSubmit = (e) => {
    e.preventDefault()
    if (canSearch) search(mode, trimmed)
  }

  // ✕: 그 줄만 지움 (제목·저자 탭 최근 검색어와 같게)
  const removeRecent = (item) => {
    const next = recent.filter((r) => !(r.mode === item.mode && r.text === item.text))
    setRecent(next)
    saveRecent(next)
  }

  // 최근 검색을 누르면 입력칸에 다시 채움 (바로 찾지는 않음, SB ③)
  const fillRecent = (item) => {
    setMode(item.mode)
    setText(item.text)
  }

  const renderResult = () => {
    if (loading) {
      return (
        <div className="flex flex-col items-center gap-3 py-12 text-center">
          <HorongiFigure size={100} />
          <p className="whitespace-pre-line text-sm text-[#212121]">
            {slow ? '호롱이가 기억을 더듬는 중…\n조금만 더 기다려 주세요' : '호롱이가 기억을 더듬는 중…'}
          </p>
        </div>
      )
    }
    if (error) {
      const message = FAIL_CODES.includes(error.code) ? FAIL_TEXT : error.message
      return <EmptyState message={message} actionLabel="다시 시도" onAction={() => search(mode, trimmed)} />
    }
    if (!result) return null
    const { matches = [], similar = [] } = result
    if (matches.length === 0 && similar.length === 0) {
      return <EmptyState message={NOT_FOUND_TEXT[result.mode] ?? NOT_FOUND_TEXT.PLOT} />
    }
    
// 실패 문구: 서버 AI_FAILED 기본 문구는 추천 화면용이라 화면에서 따로 (#105 리뷰 1). 시간 초과(NETWORK_ERROR)도 같이
const FAIL_CODES = ['AI_FAILED', 'NETWORK_ERROR']
const FAIL_TEXT = '책을 찾지 못했어요\n다시 시도해 주세요'

    return (
      <>
        <p className="mt-4 rounded-lg bg-[#F5F5F5] px-3 py-2 text-xs text-[#616161]">
          AI가 추측한 책이에요. 책 소개로 확인해 보세요
        </p>
        {/* #117 구절은 짐작으로 고른 책이라 단정하지 않음 */}
        <BookGroup title={result.mode === 'QUOTE' ? '이 구절이 나온 책일 수 있어요' : '잘 맞는 책'} books={matches} />
        <BookGroup title="비슷한 책" books={similar} />
      </>
    )
  }

  return (
    <>
      <form onSubmit={handleSubmit} className="flex flex-col gap-2">
        {/* 줄거리 / 구절 */}
        <div className="flex gap-2">
          {MODES.map((m) => (
            <Chip key={m.value} on={mode === m.value} onClick={() => changeMode(m.value)} disabled={loading}>
              {m.label}
            </Chip>
          ))}
        </div>

        {/* 내용 입력칸 + n/200 (치는 동안 자동 검색 안 함) */}
        <textarea
          value={text}
          onChange={(e) => setText(e.target.value)}
          placeholder={placeholder}
          aria-label="기억나는 내용"
          rows={4}
          className={`w-full resize-none rounded-lg border p-3 text-sm ${
            tooLong ? 'border-[#D32F2F]' : 'border-[#D9D9D9]'
          }`}
        />
        <div className="flex h-4 items-center justify-between text-xs">
          <span className="text-[#D32F2F]">{tooLong && `${MAX_TEXT}자 이내로 입력해 주세요.`}</span>
          <span className={tooLong ? 'text-[#D32F2F]' : 'text-[#9E9E9E]'}>
            {text.length}/{MAX_TEXT}
          </span>
        </div>

        <button
          type="submit"
          disabled={!canSearch}
          className="h-12 rounded-lg bg-primary text-sm font-medium text-white disabled:bg-[#BDBDBD]"
        >
          찾기
        </button>

        {/* 최근 검색 3개 (한 줄 말줄임, 누르면 입력칸에, ✕로 하나 지우기)
            [찾기] 아래에 둬서 줄 수가 바뀌어도 [찾기]는 안 움직임. 찾는 중에도 안 숨김 (누르기만 막음) */}
        {recent.length > 0 && (
          <div className="mt-2">
            <p className="text-xs font-medium text-[#212121]">최근 검색</p>
            <ul className="mt-1 flex flex-col">
              {recent.map((item) => (
                <li key={`${item.mode}-${item.text}`} className="flex items-center">
                  <button
                    type="button"
                    onClick={() => fillRecent(item)}
                    disabled={loading}
                    className="min-w-0 flex-1 truncate py-1.5 text-left text-xs text-[#616161]"
                  >
                    {item.mode === 'QUOTE' ? '구절 · ' : '줄거리 · '}
                    {item.text}
                  </button>
                  <button
                    type="button"
                    onClick={() => removeRecent(item)}
                    disabled={loading}
                    aria-label="이 검색 지우기"
                    className="flex h-8 w-8 shrink-0 items-center justify-center text-[#9E9E9E]"
                  >
                    <X size={14} aria-hidden="true" />
                  </button>
                </li>
              ))}
            </ul>
          </div>
        )}
      </form>

      {renderResult()}

      <LoginRequiredPopup open={loginOpen} subject="기억나는 내용으로 찾기는" onClose={() => setLoginOpen(false)} />
    </>
  )
}

export default function BookSearchPage() {
  const { me } = useAuth()
  const [searchParams, setSearchParams] = useSearchParams()
  const tab = searchParams.get('tab') === 'memory' ? 'memory' : 'title'
  const [loginOpen, setLoginOpen] = useState(false)

  const changeTab = (next) => {
    if (next === 'memory' && me === null) {
      setLoginOpen(true) // 비회원은 탭부터 막음 (SB ②)
      return
    }
    setSearchParams(next === 'memory' ? { tab: 'memory' } : {}, { replace: true })
  }

  return (
    <div className="flex flex-col">
      <PageHeader title="책 검색" />

      <div className="flex flex-col p-4">
        {/* ② 탭 */}
        <div className="mb-3 flex gap-2">
          <Chip on={tab === 'title'} onClick={() => changeTab('title')}>
            제목·저자로
          </Chip>
          <Chip on={tab === 'memory'} onClick={() => changeTab('memory')}>
            기억나는 내용으로
          </Chip>
        </div>

        {tab === 'memory' ? (
          <MemorySearch />
        ) : (
          // TODO(API): BOOK-02 제목·저자 검색 (카카오, 20개씩 + 최근 검색어 10개) — 서버 API 생기면
          <EmptyState message={'제목·저자 검색은 준비 중이에요\n기억나는 내용으로 찾아 보세요'} />
        )}
      </div>

      <LoginRequiredPopup open={loginOpen} subject="기억나는 내용으로 찾기는" onClose={() => setLoginOpen(false)} />
    </div>
  )
}
