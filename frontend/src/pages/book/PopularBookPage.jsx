import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { RotateCcw } from 'lucide-react'
import { getPopularBooks } from '../../api/bookApi'
import BookCover from '../../components/common/BookCover'
import Chip from '../../components/common/Chip'
import Dropdown from '../../components/common/Dropdown'
import EmptyState from '../../components/common/EmptyState'
import PageHeader from '../../components/common/PageHeader'
import Skeleton from '../../components/common/Skeleton'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import RankBadge from '../../components/common/RankBadge'
import { isTied } from '../../utils/rank'

const AGE_OPTIONS = [
  { value: 'ALL', label: '연령 전체' },
  { value: 'TEENS', label: '10대' },
  { value: 'TWENTIES', label: '20대' },
  { value: 'THIRTIES', label: '30대' },
  { value: 'FORTIES', label: '40대' },
  { value: 'FIFTIES_PLUS', label: '50대 이상' },
]
const GENDER_OPTIONS = [
  { value: 'ALL', label: '성별 전체' },
  { value: 'FEMALE', label: '여성' },
  { value: 'MALE', label: '남성' },
]
const AGE_VALUES = AGE_OPTIONS.map((o) => o.value)
const GENDER_VALUES = GENDER_OPTIONS.map((o) => o.value)
const PAGE_SIZE = { POPULAR: 20, TRENDING: 5 } // 인기 20권씩 + 더보기(100권까지) / 급상승 5권 (SB ⑤)

// "2026-11-04" → "2026.11.04"
const dotDate = (dateText) => dateText?.replaceAll('-', '.')

// ⑤ 책 한 줄: 순위 · 표지 · 제목 · 저자 → S12
// medal = 이달의 인기일 때만 1~3위 금·은·동 (11/25, 급상승은 안 씀)
// rank = 보여 줄 순위 (인기는 서버 ranking, 급상승은 받은 순서 1~5)
function BookRow({ book, medal, rank, tied }) {
  return (
    <li className="border-b border-[#EEEEEE]">
      <Link to={`/books/${book.isbn13}`} className="flex items-center gap-3 py-3">
        <span className="flex w-12 shrink-0 justify-end">
          <RankBadge rank={rank} medal={medal} size={24} tied={tied} />
        </span>
        <BookCover src={book.coverUrl} width={48} framed />
        <div className="min-w-0">
          <p className="line-clamp-2 text-sm font-medium text-[#212121]">{book.title ?? '정보 없음'}</p>
          <p className="mt-0.5 truncate text-xs text-[#616161]">{book.author}</p>
        </div>
      </Link>
    </li>
  )
}

function ListSkeleton() {
  return (
    <ul>
      {[0, 1, 2, 3, 4].map((n) => (
        <li key={n} className="flex items-center gap-3 border-b border-[#EEEEEE] py-3">
          <Skeleton className="h-6 w-6" />
          <Skeleton className="h-[70px] w-12" />
          <div className="flex-1">
            <Skeleton className="h-4 w-2/3" />
            <Skeleton className="mt-2 h-3 w-1/3" />
          </div>
        </li>
      ))}
    </ul>
  )
}

// S11 인기 도서 (SB v1.1, API-BOOK-01). 탭·연령대·성별은 주소창에 (퀴즈 1)
export default function PopularBookPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const { me } = useAuth()
  const showToast = useToast()

  const listType = searchParams.get('list') === 'TRENDING' ? 'TRENDING' : 'POPULAR'
  // 주소에 없으면: 회원은 내 연령대·성별, 비회원은 전체 (SB ③④, 퀴즈 3)
  const ageParam = searchParams.get('age')
  const genderParam = searchParams.get('gender')
  const ageGroup = AGE_VALUES.includes(ageParam) ? ageParam : (me?.ageGroup ?? 'ALL')
  const gender = GENDER_VALUES.includes(genderParam) ? genderParam : (me?.gender ?? 'ALL')

  const ready = me !== undefined // 로그인 확인 중엔 안 부름 → 전체 목록이 번쩍 보였다 바뀌지 않게 (퀴즈 2)
  const [reloadKey, setReloadKey] = useState(0)
  const [result, setResult] = useState(null) // { key, data, error }
  const [loadingMore, setLoadingMore] = useState(false)

  const requestKey = `${listType}|${ageGroup}|${gender}|${reloadKey}`
  const loading = !ready || result?.key !== requestKey
  const filtered = listType === 'POPULAR' && (ageGroup !== 'ALL' || gender !== 'ALL')
    // 처음 상태 = 주소에 age·gender가 없음 (회원은 내 값, 비회원은 전체로 보이는 상태) → 초기화 흐리게
  const isDefault = ageParam == null && genderParam == null

  useEffect(() => {
    if (!ready) return
    let ignore = false
    getPopularBooks({ listType, ageGroup, gender, page: 0, size: PAGE_SIZE[listType] })
      .then((data) => {
        if (!ignore) setResult({ key: requestKey, data, error: null })
      })
      .catch((err) => {
        if (!ignore) setResult({ key: requestKey, data: null, error: err })
      })
    return () => {
      ignore = true
    }
  }, [ready, requestKey, listType, ageGroup, gender])

  // 주소창 고치기 (S4와 같은 방식, replace라 방문 기록 안 쌓임)
  const changeParams = (changes) => {
    const next = new URLSearchParams(searchParams)
    Object.entries(changes).forEach(([name, value]) => {
      if (value == null) next.delete(name)
      else next.set(name, value)
    })
    setSearchParams(next, { replace: true })
  }

  // [더보기]: 다음 20권 이어 붙이기 (100권까지, 퀴즈 7)
  const handleMore = () => {
    setLoadingMore(true)
    getPopularBooks({ listType, ageGroup, gender, page: result.data.page + 1, size: PAGE_SIZE[listType] })
      .then((data) => {
        setResult((prev) =>
          prev.key === requestKey
            ? { ...prev, data: { ...prev.data, items: [...prev.data.items, ...data.items], page: data.page } }
            : prev,
        )
      })
      .catch((err) => showToast(err.message))
      .finally(() => setLoadingMore(false))
  }

  const renderList = () => {
    if (loading) return <ListSkeleton />
    if (result.error) {
      return (
        <EmptyState message={result.error.message} actionLabel="다시 시도" onAction={() => setReloadKey((n) => n + 1)} />
      )
    }
    const { items, totalCount, baseDate } = result.data
    if (items.length === 0) {
      return filtered ? (
        // [필터 풀기] = 전체·전체 "로 적기". 주소에서 지우면 회원은 다시 내 값으로 돌아가서 (퀴즈 4)
        <EmptyState
          message="조건에 맞는 인기 도서가 없어요"
          actionLabel="필터 풀기"
          onAction={() => changeParams({ age: 'ALL', gender: 'ALL' })}
        />
      ) : (
        <EmptyState message="아직 인기 도서 정보가 없어요" />
      )
    }
    const hasMore = items.length < totalCount
    return (
      <>
        <ul>
          {items.map((book) => (
            // 순위는 서버 ranking (급상승도 1~5로 옴, #76)
            <BookRow
              key={book.isbn13}
              book={book}
              medal={listType === 'POPULAR'}
              rank={book.ranking}
              tied={isTied(items, book.ranking)}
            />
          ))}
        </ul>
        {hasMore && (
          <button
            type="button"
            onClick={handleMore}
            disabled={loadingMore}
            className="my-3 h-11 w-full rounded-lg border border-[#D9D9D9] bg-white text-sm text-[#212121] disabled:text-[#BDBDBD]"
          >
            {loadingMore ? '불러오는 중…' : `더보기 (${items.length}/${totalCount})`}
          </button>
        )}
        {/* 기준 문구: 날짜는 서버 baseDate 그대로 (퀴즈 8, NFR-06) */}
        <p className="mt-3 text-xs text-[#9E9E9E]">
          {listType === 'POPULAR'
            ? `도서관 정보나루 · 서울 · ${dotDate(baseDate)} 기준 최근 30일`
            : `도서관 정보나루 · 전국 · ${dotDate(baseDate)} 기준`}
        </p>
      </>
    )
  }

  return (
    <div className="flex flex-col">
      <PageHeader title="인기 도서" signboard />
      <div className="flex flex-col gap-3 p-4">
        {/* ② 탭 */}
        <div className="flex gap-2">
          <Chip on={listType === 'POPULAR'} onClick={() => changeParams({ list: null })}>
            인기 대출 100권
          </Chip>
          <Chip on={listType === 'TRENDING'} onClick={() => changeParams({ list: 'TRENDING' })}>
            대출 급상승
          </Chip>
        </div>

        {/* ③④ 연령대·성별: 인기 대출만 (급상승은 전국 전체라 숨김, 퀴즈 6) */}
        {listType === 'POPULAR' && (
          <div className="flex items-center gap-2">
            <Dropdown className="w-28 shrink-0" label="연령대" value={ageGroup} options={AGE_OPTIONS} onChange={(v) => changeParams({ age: v })} />
            <Dropdown className="w-28 shrink-0" label="성별" value={gender} options={GENDER_OPTIONS} onChange={(v) => changeParams({ gender: v })} />
            {/* ↺ 초기화 = 처음 들어왔을 때로 (주소에서 지움 → 회원은 내 연령대·성별, 비회원은 전체). S2·S4와 같은 모양 */}
            <button
              type="button"
              onClick={() => changeParams({ age: null, gender: null })}
              disabled={isDefault}
              className="flex h-9 shrink-0 items-center gap-1 px-1 font-['Gowun_Batang'] text-sm text-[#8B6B4A] disabled:opacity-40"
            >
              <RotateCcw size={14} aria-hidden="true" />
              초기화
            </button>
          </div>
        )}

        {renderList()}
      </div>
    </div>
  )
}
