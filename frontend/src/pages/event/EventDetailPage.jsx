import { useState } from 'react'
import { useEffect } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { getEvent } from '../../api/eventApi'
import EmptyState from '../../components/common/EmptyState'
import PageHeader from '../../components/common/PageHeader'
import Skeleton from '../../components/common/Skeleton'
import { ExternalLink, X, ZoomIn } from 'lucide-react'
import ExpandableText from '../../components/common/ExpandableText'

const TARGET_LABEL = { CHILD: '어린이', ADULT: '성인', BOTH: '누구나' }
const WEEKDAY_KO = ['일', '월', '화', '수', '목', '금', '토']
const NO_INFO = '정보 없음'
// 다시 시도해도 소용없는 오류 → [뒤로 가기] (S3과 같은 방식, 퀴즈 1)
const BACK_CODES = ['EVENT_NOT_FOUND', 'INVALID_INPUT']

const pad = (n) => String(n).padStart(2, '0')

// 오늘 → "2026-11-19" (우리 시간)
function todayText() {
  const d = new Date()
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

// "2026-11-19" → "2026.11.19 (목)"
function formatDay(dateText) {
  const d = new Date(`${dateText}T00:00:00`)
  return `${d.getFullYear()}.${pad(d.getMonth() + 1)}.${pad(d.getDate())} (${WEEKDAY_KO[d.getDay()]})`
}

// 기간: 하루면 하루만, 여러 날이면 "시작 ~ 끝"
function formatPeriod(event) {
  if (event.startDate === event.endDate) return formatDay(event.startDate)
  return `${formatDay(event.startDate)} ~ ${formatDay(event.endDate)}`
}

// 요금: 요금 문구 → 무료 → 유료 → 정보 없음 (SB S5 ④, 퀴즈 3)
function formatFee(event) {
  if (event.feeText) return event.feeText
  if (event.free === true) return '무료'
  if (event.free === false) return '유료'
  return NO_INFO
}

// 대상: 원문 → 나눈 값 → 정보 없음 (원문이 "우리 애가 갈 수 있나"에 더 쓸모 있음, 퀴즈 2)
function formatTarget(event) {
  return event.targetText ?? TARGET_LABEL[event.targetGroup] ?? NO_INFO
}

// ② 대표 이미지. 없거나 못 불러오면 호롱이 기본 (SB 노출 정책)
// 행사 이미지는 대부분 세로 포스터 + 안에 일시·대상·장소 글자 → 잘리면 안 됨 (11/25)
// 원래 비율 그대로, 높이는 화면의 60%까지만. 누르면 화면 가득 크게 보기
function EventImage({ src, title }) {
  const [failed, setFailed] = useState(false)
  const [zoomed, setZoomed] = useState(false) // 크게 보는 중인지

  // 크게 보는 동안만: Esc로 닫기 + 뒤 화면 스크롤 막기
  useEffect(() => {
    if (!zoomed) return
    const onKey = (e) => {
      if (e.key === 'Escape') setZoomed(false)
    }
    document.addEventListener('keydown', onKey)
    const prevOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      document.removeEventListener('keydown', onKey)
      document.body.style.overflow = prevOverflow // 닫으면 원래대로
    }
  }, [zoomed])

  if (!src || failed) {
    return (
      <div className="flex aspect-[4/3] w-full items-center justify-center rounded-xl bg-[#EEEEEE] text-xs text-[#999999]">
        호롱이 기본 그림
      </div>
    )
  }

  return (
    <>
      <button
        type="button"
        onClick={() => setZoomed(true)}
        aria-label={`${title} 대표 이미지 크게 보기`}
        className="relative flex w-full justify-center overflow-hidden rounded-xl bg-tint"
      >
        <img
          src={src}
          alt=""
          onError={() => setFailed(true)}
          className="max-h-[60vh] w-auto max-w-full object-contain"
        />
        {/* 눌린다는 표시 */}
        <span className="absolute bottom-2 right-2 flex items-center gap-1 rounded-full bg-black/50 px-2 py-1 text-xs text-white">
          <ZoomIn size={14} aria-hidden="true" />
          크게 보기
        </span>
      </button>

      {zoomed && (
        // 어두운 바탕 아무 데나 누르면 닫힘
        <div
          role="dialog"
          aria-modal="true"
          aria-label={`${title} 대표 이미지`}
          onClick={() => setZoomed(false)}
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/85 p-4"
        >
          <img src={src} alt={`${title} 대표 이미지`} className="max-h-full max-w-full object-contain" />
          <button
            type="button"
            aria-label="닫기"
            onClick={() => setZoomed(false)}
            className="absolute right-3 top-3 flex h-11 w-11 items-center justify-center rounded-full bg-black/50 text-white"
          >
            <X size={22} aria-hidden="true" />
          </button>
        </div>
      )}
    </>
  )
}

// ④ 정보 표 한 줄
function InfoRow({ label, value }) {
  return (
    <div className="flex justify-between gap-4 border-b border-[#EEEEEE] py-3 text-sm last:border-b-0">
      <dt className="shrink-0 text-[#9E9E9E]">{label}</dt>
      <dd className="text-right text-[#212121]">{value}</dd>
    </div>
  )
}

// 로딩 중 자리
function DetailSkeleton() {
  return (
    <div className="flex flex-col gap-4 p-4">
      <Skeleton className="aspect-[4/3] w-full" />
      <Skeleton className="h-6 w-2/3" />
      <Skeleton className="h-40 w-full" />
    </div>
  )
}

// S5 행사 상세 (SB v1.1, API-EVT-02)
export default function EventDetailPage() {
  const { id } = useParams()
  const navigate = useNavigate()

  // 오늘: 처음 뜰 때 한 번만 읽음 (lint purity, 퀴즈 8)
  const [today] = useState(todayText)
  const [reloadKey, setReloadKey] = useState(0)
  const [result, setResult] = useState(null) // { key, event, error }

  // S4와 같은 이름표 방식: 받아 둔 결과의 이름표가 지금과 다르면 로딩 중
  const requestKey = `${id}|${reloadKey}`
  const loading = result?.key !== requestKey

  useEffect(() => {
    let ignore = false
    getEvent(id)
      .then((data) => {
        if (!ignore) setResult({ key: requestKey, event: data, error: null })
      })
      .catch((err) => {
        if (!ignore) setResult({ key: requestKey, event: null, error: err })
      })
    return () => {
      ignore = true
    }
  }, [requestKey, id])

  const renderContent = () => {
    if (loading) return <DetailSkeleton />
    if (result.error) {
      return BACK_CODES.includes(result.error.code) ? (
        <EmptyState message={result.error.message} actionLabel="뒤로 가기" onAction={() => navigate(-1)} />
      ) : (
        <EmptyState message={result.error.message} actionLabel="다시 시도" onAction={() => setReloadKey((n) => n + 1)} />
      )
    }

    const event = result.event
    const ended = event.endDate < today // "YYYY-MM-DD" 글자끼리 비교해도 날짜 순서와 같음
    const chipClass = 'rounded-full border border-[#D9D9D9] px-3 py-1 text-xs text-[#212121]'

    return (
      <div className="flex flex-col gap-4 p-4">
        {/* 끝난 행사: 맨 위 안내 (문구표) */}
        {ended && <p className="rounded-lg bg-tint px-3 py-2 text-sm text-[#616161]">종료된 행사예요</p>}

        <EventImage src={event.imageUrl} title={event.title} />

        {/* ③ 칩 (보기만). 요금 빈칸이면 무료/유료 칩 숨김 */}
        <div className="flex flex-wrap gap-2">
          {event.category && <span className={chipClass}>{event.category}</span>}
          {event.free != null && <span className={chipClass}>{event.free ? '무료' : '유료'}</span>}
        </div>

        <h2 className="text-xl font-bold text-[#212121]">{event.title}</h2>

        {/* ④ 정보 표. 도서관 줄은 도서관에 연결된 행사만 */}
        <dl className="rounded-xl border border-[#D9D9D9] px-3">
          {/* 도서관에 연결된 행사만: 누르면 S3 (지도·주소, #53 리뷰). 앱 안 이동이라 Link (퀴즈 5) */}
          {event.libraryId != null && event.libraryName && (
            <InfoRow
              label="도서관"
              value={
                <Link to={`/libraries/${event.libraryId}`} className="text-[#212121]">
                  {event.libraryName} <span className="text-[#616161] underline">위치 보기 ›</span>
                </Link>
              }
            />
          )}
          <InfoRow label="장소" value={event.place ?? NO_INFO} />
          <InfoRow label="기간" value={formatPeriod(event)} />
          <InfoRow label="시간" value={event.timeText ?? NO_INFO} />
          <InfoRow label="대상" value={formatTarget(event)} />
          <InfoRow label="요금" value={formatFee(event)} />
        </dl>

        {/* ⑤ 행사 안내: 없으면 섹션 숨김 */}
        {event.programText && <ExpandableText title="행사 안내" text={event.programText} />}

        {/* ⑥ 신청·안내: 바깥 주소라 <a> + 새 창 (퀴즈 6·7). 주소가 없으면 숨김, 끝난 행사면 비활성 */}
        {event.linkUrl && (
          <div className="flex flex-col gap-2">
            <p className="text-xs text-[#9E9E9E]">신청 여부는 기관 페이지에서 확인해 주세요</p>
            {ended ? (
              <button
                type="button"
                disabled
                className="flex h-12 items-center justify-center gap-1 rounded-lg bg-[#BDBDBD] text-sm font-bold text-white"
              >
                신청·안내 페이지로 이동 <ExternalLink size={16} aria-hidden="true" />
              </button>
            ) : (
              <a
                href={event.linkUrl}
                target="_blank"
                rel="noopener noreferrer"
                className="flex h-12 items-center justify-center gap-1 rounded-lg bg-[#212121] text-sm font-bold text-white"
              >
                신청·안내 페이지로 이동 <ExternalLink size={16} aria-hidden="true" />
              </a>
            )}
          </div>
        )}
      </div>
    )
  }

  return (
    <div className="flex flex-col">
      <PageHeader title="행사 상세" />
      {renderContent()}
    </div>
  )
}
