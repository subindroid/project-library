import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { getEvents } from '../../api/eventApi'
import { getLibrary } from '../../api/libraryApi'
import Chip from '../../components/common/Chip'
import EmptyState from '../../components/common/EmptyState'
import Skeleton from '../../components/common/Skeleton'
import { useToast } from '../../context/ToastContext'
import { RotateCcw, X } from 'lucide-react'
import Signboard from '../../components/common/Signboard'
import GiwaStrip from '../../components/common/GiwaStrip'

const PAGE_SIZE = 20
const TARGET_LABEL = { CHILD: '어린이', ADULT: '성인', BOTH: '누구나' }
const WEEKDAY_KO = ['일', '월', '화', '수', '목', '금', '토']
const DAY_MS = 86400000

// 주소창 → 화면 값 (이상한 값이면 기본값. 행사·진행 중·대상 전체·요금 전체가 기본)
function readFilters(searchParams) {
  const kind = searchParams.get('kind') === 'PROGRAM' ? 'PROGRAM' : 'EVENT'
  const status = searchParams.get('status') === 'UPCOMING' ? 'UPCOMING' : 'ONGOING'
  const targetValue = searchParams.get('target')
  const target = targetValue === 'CHILD' || targetValue === 'ADULT' ? targetValue : null
  const feeValue = searchParams.get('fee')
  const fee = feeValue === 'FREE' || feeValue === 'PAID' ? feeValue : null
  const libraryValue = searchParams.get('libraryId')
  const libraryId = libraryValue && /^\d+$/.test(libraryValue) ? Number(libraryValue) : null
  return { kind, status, target, fee, libraryId }
}

// "2026-11-19" → Date (그날 0시, 우리 시간)
function toDate(dateText) {
  return new Date(`${dateText}T00:00:00`)
}

const pad = (n) => String(n).padStart(2, '0')

// ④ 카드 왼쪽 날짜 블록 = "언제" (11/19 결정)
//   프로그램: "~12.27 / 까지"
//   행사 하루: "19 / 목" · 여러 날(같은 달): "18~21 / 수~토" · 달이 바뀜: "11.30~ / ~12.02"
function DateBlock({ event }) {
  const boxClass = 'flex w-14 shrink-0 flex-col items-center justify-center rounded-lg bg-tint py-2'
  const start = toDate(event.startDate)
  const end = toDate(event.endDate)

  if (event.kind === 'PROGRAM') {
    return (
      <div className={boxClass}>
        <span className="text-sm font-bold text-[#212121]">~{pad(end.getMonth() + 1)}.{pad(end.getDate())}</span>
        <span className="text-xs text-[#616161]">까지</span>
      </div>
    )
  }
  if (event.startDate === event.endDate) {
    return (
      <div className={boxClass}>
        <span className="text-xl font-bold text-[#212121]">{pad(start.getDate())}</span>
        <span className="text-xs text-[#616161]">{WEEKDAY_KO[start.getDay()]}</span>
      </div>
    )
  }
  const sameMonth = start.getMonth() === end.getMonth()
  return (
    <div className={boxClass}>
      <span className="text-sm font-bold text-[#212121]">
        {sameMonth ? `${pad(start.getDate())}~${pad(end.getDate())}` : `${pad(start.getMonth() + 1)}.${pad(start.getDate())}~`}
      </span>
      <span className="text-xs text-[#616161]">
        {sameMonth
          ? `${WEEKDAY_KO[start.getDay()]}~${WEEKDAY_KO[end.getDay()]}`
          : `~${pad(end.getMonth() + 1)}.${pad(end.getDate())}`}
      </span>
    </div>
  )
}
// ⑤ 카드 오른쪽 배지 = "얼마나 남았나" (11/19 결정)
//   진행 예정: "D-3" (시작까지) / 진행 중: "오늘까지" 또는 "2일 남음" (끝까지)
//   진행 중인데 URGENT_DAYS일 이하 남으면 연한 붉은색 = "곧 끝나요" (11/20 #58 리뷰)
//   진행 예정은 급하지 않아서 그대로 (D-n까지 붉게 하면 붉은 칩이 너무 많아짐)
// today = 화면이 뜰 때 한 번 읽은 오늘 0시 (그릴 때마다 new Date() 하면 lint purity 경고)
const URGENT_DAYS = 3

function RemainBadge({ event, today }) {
  const start = toDate(event.startDate)
  const end = toDate(event.endDate)
  let text
  let urgent = false
  if (start > today) {
    text = `D-${Math.round((start - today) / DAY_MS)}`
  } else {
    const daysLeft = Math.round((end - today) / DAY_MS)
    text = daysLeft === 0 ? '오늘까지' : `${daysLeft}일 남음`
    urgent = daysLeft <= URGENT_DAYS
  }
  // 오류 문구 빨강(#D32F2F)과 헷갈리지 않게 진한 빨강 대신 "연한 바탕 + 진한 글씨"
  const colorClass = urgent ? 'bg-[#FBE9E7] text-[#B3261E]' : 'bg-tint text-[#212121]'
  return (
    <span className={`shrink-0 self-start rounded-full px-2 py-0.5 text-xs font-medium ${colorClass}`}>
      {text}
    </span>
  )
}

// ④ 행사 카드: 날짜 | 대상·요금 → 이름 → 시간·장소 | 남은 날. 누르면 S5
function EventCard({ event, today }) {
  const tags = []
  if (event.targetGroup) tags.push(TARGET_LABEL[event.targetGroup])
  if (event.free != null) tags.push(event.free ? '무료' : '유료') // 요금 빈칸이면 안 씀
  // 도서관에 연결된 행사는 도서관 이름, 아니면 장소 원문 (API EVT-01)
  const where = event.libraryName ?? event.place
  const bottom = [event.timeText, where].filter(Boolean).join(' · ')

  return (
    <li>
      <Link to={`/events/${event.id}`} className="flex gap-3 rounded-xl border border-[#D9D9D9] bg-white p-3">
        <DateBlock event={event} />
        <div className="min-w-0 flex-1">
          {tags.length > 0 && <p className="text-xs text-[#9E9E9E]">{tags.join(' · ')}</p>}
          <p className="mt-0.5 line-clamp-2 text-sm font-bold text-[#212121]">{event.title}</p>
          {bottom && <p className="mt-0.5 truncate text-xs text-[#616161]">{bottom}</p>}
        </div>
        <RemainBadge event={event} today={today} />
      </Link>
    </li>
  )
}

// 로딩 중 카드 자리 (회색 카드 4개)
function ListSkeleton() {
  return (
    <ul className="flex flex-col gap-2">
      {[0, 1, 2, 3].map((n) => (
        <li key={n} className="flex gap-3 rounded-xl border border-[#EEEEEE] p-3">
          <Skeleton className="h-14 w-14" />
          <div className="flex-1">
            <Skeleton className="h-3 w-1/3" />
            <Skeleton className="mt-2 h-4 w-2/3" />
            <Skeleton className="mt-2 h-3 w-1/2" />
          </div>
        </li>
      ))}
    </ul>
  )
}

// S4 행사 목록 (SB v1.2 + 11/19 [전체]·[초기화]·남은 날 배지)
// 고른 칩은 주소창에 적어 둠 → S5 갔다 와도·새로고침해도 그대로
export default function EventListPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const { kind, status, target, fee, libraryId } = readFilters(searchParams)
  const showToast = useToast()

  // 오늘 0시: 처음 뜰 때 한 번만 읽음 (lint purity)
  const [today] = useState(() => {
    const d = new Date()
    d.setHours(0, 0, 0, 0)
    return d
  })
  const [reloadKey, setReloadKey] = useState(0) // [다시 시도]마다 +1
  const [result, setResult] = useState(null) // { key, items, page, totalCount, error }
  const [loadingMore, setLoadingMore] = useState(false)
  const [libraryInfo, setLibraryInfo] = useState(null) // { id, name } (S3 [더보기]로 왔을 때)

  // 지금 조건 이름표. 받아 둔 결과의 이름표와 다르면 = 아직 새 결과가 안 옴 = 로딩 중
  const requestKey = `${kind}|${status}|${target}|${fee}|${libraryId}|${reloadKey}`
  const loading = result?.key !== requestKey
  const filtered = target != null || fee != null
  // [초기화]할 게 없음 = 행사·진행 중·대상 전체·요금 전체 (도서관 거르기는 ✕가 따로 맡음)
  const isDefault = kind === 'EVENT' && status === 'ONGOING' && !filtered

  // 조건이 바뀔 때마다 첫 페이지 받기 (늦게 온 옛날 답은 버림)
  useEffect(() => {
    let ignore = false
    getEvents({ kind, status, target, fee, libraryId, page: 0, size: PAGE_SIZE })
      .then((data) => {
        if (!ignore) setResult({ key: requestKey, items: data.items, page: data.page, totalCount: data.totalCount, error: null })
      })
      .catch((err) => {
        if (!ignore) setResult({ key: requestKey, items: [], page: 0, totalCount: 0, error: err })
      })
    return () => {
      ignore = true
    }
  }, [requestKey, kind, status, target, fee, libraryId])

  // S3 [더보기]로 왔으면 도서관 이름 받아 두기
  useEffect(() => {
    if (libraryId == null) return
    let ignore = false
    getLibrary(libraryId)
      .then((data) => {
        if (!ignore) setLibraryInfo({ id: libraryId, name: data.name })
      })
      .catch(() => {
        // 이름을 못 받아도 목록은 보여 줌 → 아래에서 '선택한 도서관'으로
      })
    return () => {
      ignore = true
    }
  }, [libraryId])
  const libraryName = libraryInfo?.id === libraryId ? libraryInfo.name : '선택한 도서관'

  // 칩 누르기 → 주소창 고치기. null이면 그 값을 지움 (= 기본값·전체)
  // replace: 칩 누를 때마다 방문 기록이 쌓이면 ←를 여러 번 눌러야 나가서
  const changeFilters = (changes) => {
    const next = new URLSearchParams(searchParams)
    Object.entries(changes).forEach(([name, value]) => {
      if (value == null) next.delete(name)
      else next.set(name, value)
    })
    setSearchParams(next, { replace: true })
  }
    // 대상·요금: 같은 칩을 다시 누르면 꺼짐 = 전체 (SB S4 ②③ 원래 규칙, 11/19 두 줄로 바꾸며 [전체] 칩 뺌)
  const toggle = (name, current, value) => changeFilters({ [name]: current === value ? null : value })

  // [더 보기]: 다음 페이지를 뒤에 이어 붙임. 그새 조건이 바뀌었으면 버림
  const handleMore = () => {
    setLoadingMore(true)
    getEvents({ kind, status, target, fee, libraryId, page: result.page + 1, size: PAGE_SIZE })
      .then((data) => {
        setResult((prev) =>
          prev.key === requestKey ? { ...prev, items: [...prev.items, ...data.items], page: data.page } : prev,
        )
      })
      .catch((err) => showToast(err.message))
      .finally(() => setLoadingMore(false))
  }

  // 목록 자리: 로딩 → 오류 → 0건(필터 때문? 원래 없음?) → 카드
  const renderList = () => {
    // 처음(받아 둔 게 없음)이거나 이전 결과가 오류·0건이면 회색 칸
    // 이전 목록이 있으면 그걸 흐리게 남겨 두고 바꿈 → 칩 바꿀 때마다 깜빡이지 않게 (11/25)
    if (loading && (!result || result.error || result.items.length === 0)) return <ListSkeleton />
    if (result.error) {
      return (
        <EmptyState
          message={result.error.message}
          actionLabel="다시 시도"
          onAction={() => setReloadKey((n) => n + 1)}
        />
      )
    }
    if (result.items.length === 0) {
      return filtered ? (
        <EmptyState
          message="조건에 맞는 행사가 없어요"
          actionLabel="필터 풀기"
          onAction={() => changeFilters({ target: null, fee: null })}
        />
      ) : (
        <EmptyState message="아직 등록된 행사가 없어요" />
      )
    }
    const hasMore = result.items.length < result.totalCount
    return (
      <>
        <ul
          className={`flex flex-col gap-2 transition-opacity ${loading ? 'pointer-events-none opacity-50' : ''}`}
          aria-busy={loading}
        >
          {result.items.map((event) => (
            <EventCard key={event.id} event={event} today={today} />
          ))}
        </ul>
        {hasMore && !loading && (
          <button
            type="button"
            onClick={handleMore}
            disabled={loadingMore}
            className="my-2 h-11 w-full rounded-lg border border-[#D9D9D9] text-sm text-[#212121] disabled:text-[#BDBDBD]"
          >
            {loadingMore ? '불러오는 중…' : `더 보기 (${result.items.length}/${result.totalCount})`}
          </button>
        )}
      </>
    )
  }

  return (
    <div className="flex flex-col">
      {/* 하단 탭 첫 화면이라 ← 없음 (SB S4 공통) */}
      <header className="relative flex h-14 items-center justify-center border-b border-[#EEEEEE]">
        <GiwaStrip size={43} className="absolute inset-x-0 top-1/2 -translate-y-1/2" />
        <Signboard>행사</Signboard>
      </header>

      <div className="flex flex-col gap-2 p-4">
        {/* S3 [더보기]로 왔을 때만: 이 도서관 행사만 + ✕로 풀기 */}
        {libraryId != null && (
          <div className="flex items-center justify-between rounded-lg bg-tint px-3 py-1 text-sm text-[#212121]">
            <span className="truncate">{libraryName} 행사만 보는 중</span>
            <button
              type="button"
              aria-label="도서관 거르기 풀기"
              onClick={() => changeFilters({ libraryId: null })}
              className="flex h-9 w-9 shrink-0 items-center justify-center text-[#616161]"
            >
              <X size={18} aria-hidden="true" />
            </button>
          </div>
        )}

        {/* 칩 격자 (12/1 밤 승은): 두 개씩 짝 4묶음을 2줄로. 칸 폭을 똑같이, 짝 사이는 넓게
            ① 행사|프로그램 · 진행 중|진행 예정 = 하나는 꼭 켜짐 (멘토링 #4) / ② 대상 · ③ 요금 = 꺼짐이 전체 */}
        <div className="grid grid-cols-2 gap-x-3 gap-y-2">
          <div className="grid grid-cols-2 gap-1">
            <Chip className="w-full px-1!" on={kind === 'EVENT'} onClick={() => changeFilters({ kind: 'EVENT' })}>
              행사
            </Chip>
            <Chip className="w-full px-1!" on={kind === 'PROGRAM'} onClick={() => changeFilters({ kind: 'PROGRAM' })}>
              프로그램
            </Chip>
          </div>
          <div className="grid grid-cols-2 gap-1">
            <Chip className="w-full px-1!" on={status === 'ONGOING'} onClick={() => changeFilters({ status: 'ONGOING' })}>
              진행 중
            </Chip>
            <Chip className="w-full px-1!" on={status === 'UPCOMING'} onClick={() => changeFilters({ status: 'UPCOMING' })}>
              진행 예정
            </Chip>
          </div>
          <div className="grid grid-cols-2 gap-1">
            <Chip className="w-full px-1!" on={target === 'CHILD'} onClick={() => toggle('target', target, 'CHILD')}>
              어린이
            </Chip>
            <Chip className="w-full px-1!" on={target === 'ADULT'} onClick={() => toggle('target', target, 'ADULT')}>
              성인
            </Chip>
          </div>
          <div className="grid grid-cols-2 gap-1">
            <Chip className="w-full px-1!" on={fee === 'FREE'} onClick={() => toggle('fee', fee, 'FREE')}>
              무료
            </Chip>
            <Chip className="w-full px-1!" on={fee === 'PAID'} onClick={() => toggle('fee', fee, 'PAID')}>
              유료
            </Chip>
          </div>
        </div>

        {/* ↺ 초기화: 격자 아래 오른쪽. 화살표만 있으면 '되돌리기'로 보일 수 있어서 글자까지 (#53 리뷰) */}
        <button
          type="button"
          onClick={() => changeFilters({ kind: null, status: null, target: null, fee: null })}
          disabled={isDefault}
          className="mb-2 flex h-8 items-center gap-1 self-end px-1 font-['Gowun_Batang'] text-sm text-[#8B6B4A] disabled:opacity-40"
        >
          <RotateCcw size={14} aria-hidden="true" />
          초기화
        </button>

        {renderList()}
      </div>
    </div>
  )
}
