import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ExternalLink } from 'lucide-react'
import { getBookLibraries } from '../../api/bookApi'
import { getDistricts } from '../../api/districtApi'
import { getMyLocation, isInSeoul, loadLastDistrict, saveLastDistrict } from '../../utils/location'
import BottomSheet from '../common/BottomSheet'
import Dropdown from '../common/Dropdown'
import LibraryName from '../library/LibraryName'

const PAGE_SIZE = 5
const toDot = (dateText) => dateText.replaceAll('-', '.') // "2026-11-23" → "2026.11.23"

// 소장 도서관 한 줄: 줄 = S3(Link), 홈페이지 = 새 창(<a>)
function HoldingRow({ library }) {
  return (
    <li className="flex items-center justify-between gap-2 border-b border-[#EEEEEE] py-3">
      <Link to={`/libraries/${library.id}`} className="min-w-0 flex-1">
        <p className="text-sm font-medium text-[#212121]">
          <LibraryName name={library.name} />
        </p>
        <p className="mt-1 text-xs text-[#616161]">
          {library.districtName}
          {/* 위치를 모르면 거리 칸 자체를 숨김 */}
          {library.distanceKm != null && ` · ${library.distanceKm}km`}
          {library.openNow && ' · 지금 열림'}
        </p>
        {/* 국립중앙: 대출 불가 (문구표) */}
        {/* 추천 결과에서 연 시트: 고른 요일·시간에 열고 대출도 되는 곳 (BOOK-05 visitable, 7.1) */}
        {library.visitable && (
          <p className="mt-1 self-start text-xs font-medium text-[#2E7D32]">고른 시간에 갈 수 있어요</p>
        )}
        {library.lendingType === 'IN_LIBRARY_ONLY' && (
          <p className="mt-1 text-xs text-[#9E9E9E]">관내 열람 전용(대출 불가)</p>
        )}
      </Link>
      {library.homepageUrl && (
        <a
          href={library.homepageUrl}
          target="_blank"
          rel="noopener noreferrer"
          className="flex h-8 shrink-0 items-center gap-1 rounded-full border border-[#D9D9D9] bg-white px-3 text-xs text-[#616161]"
        >
          홈페이지 <ExternalLink size={12} aria-hidden="true" />
        </a>
      )}
    </li>
  )
}

// 가운데 안내 글 + (있으면) [다시 시도]
function Message({ text, onRetry, actionLabel = '다시 시도' }) {
  return (
    <div className="flex flex-col items-center gap-3 py-8 text-center">
      <p className="text-sm text-[#616161]">{text}</p>
      {onRetry && (
        <button
          type="button"
          onClick={onRetry}
          className="rounded-lg border border-[#D9D9D9] bg-white px-4 py-2 text-sm font-medium text-[#212121]"
        >
          {actionLabel}
        </button>
      )}
    </div>
  )
}

// 목록 아래 안내 (문구표 · API 문서)
function Notes({ checkedAt }) {
  return (
    // mt-6: [더 보기]가 없을 때도 목록과 안내 사이를 띄움 (12/2 피드백)
    <div className="mt-6 flex flex-col gap-1 text-xs text-[#9E9E9E]">
      <p>{toDot(checkedAt)} 조회 기준</p>
      <p>대출 가능 여부는 도서관마다 달라요. 방문 전 꼭 확인하세요</p>
      {/* 정보나루 서울 참여 도서관은 약 360곳 (우리 1,338곳 중, 10/15 결정 로그). #78 리뷰 1 */}
      <p>정보나루에 참여한 도서관(서울 약 360곳)만 확인할 수 있어요</p>
    </div>
  )
}

// S12-2 소장 도서관 시트 (API-BOOK-05). S12 · 나중에 S10-2 추천 카드 · AI 책찾기 카드 공통
// 부모가 [소장 도서관 보기]를 처음 누를 때 이 부품을 붙임 → 붙을 때 한 번만 부름
// 닫아도 부품은 남아 있어서, 다시 열면 받아 둔 결과를 그대로 보여 줌 (다시 안 부름)
// visit = { days, slots, districts } (추천 결과에서만). 있으면 소장 조회에 같이 보내서 줄마다 '고른 시간에 갈 수 있어요' 배지
// visit.districts: 마법사 5/5에서 [구 고르기]로 고른 구(최대 3개) → 내 위치(GPS) 대신 그 구의 도서관만 보여 줌 (구 칸에서 서울 전체·다른 구로 바꿀 수 있음) (BOOK-03 ②, 12/7 QA BUG-02)
const WIZARD = 'WIZARD' // 구 고르기 칸의 '마법사에서 고른 구' 값
export default function HoldingSheet({ open, isbn13, title, onClose, visit }) {
  const visitDays = visit?.days?.join(',')
  const visitSlots = visit?.slots?.join(',')
  const wizardCodes = visit?.districts?.length > 0 ? visit.districts : null
  const wizardKey = wizardCodes?.join(',') ?? ''
  const [attempt, setAttempt] = useState(0) // [다시 시도]마다 +1
  const [result, setResult] = useState(null) // { key, data, denied, error }
  const [shownCount, setShownCount] = useState(PAGE_SIZE)

    // 위치 거부한 사람만 쓰는 구 고르기 ('' = 서울 전체). S2에서 마지막으로 고른 구로 시작
  const [district, setDistrict] = useState(() => (wizardCodes ? WIZARD : loadLastDistrict()))
  const [districts, setDistricts] = useState([])
  const [withAdjacent, setWithAdjacent] = useState(false) // [옆 구도 보기]로 넓혔는지

  // 이름표 방식 (S4·S5와 같음)
  const requestKey = `${isbn13}|${attempt}`
  const loading = result?.key !== requestKey

  useEffect(() => {
    let ignore = false
    // ① 위치 받기: 서울 안이면 보냄. 거부·실패·서울 밖이면 안 보냄 → 구 고르기 + 안내 (#65 리뷰: 서울 밖도 거부처럼)
    //   denied = 내 위치를 못 씀(구 고르기 보임), outside = 그중 서울 밖이라서 (안내 문구만 다름)
    //   마법사에서 구를 골랐으면 위치를 안 물어보고 그 구로 거름 (denied처럼 구 고르기 칸이 보임)
    const where = wizardKey
      ? Promise.resolve({ location: null, denied: true, outside: false })
      : getMyLocation()
          .then((loc) =>
            isInSeoul(loc)
              ? { location: loc, denied: false, outside: false }
              : { location: null, denied: true, outside: true },
          )
          .catch(() => ({ location: null, denied: true, outside: false }))
    where
      // ② 소장 조회
      .then(({ location, denied, outside }) =>
        getBookLibraries(isbn13, {
          ...(location ?? {}),
          // 요일·시간은 둘 다 보내거나 둘 다 안 보냄 (하나만이면 400)
          ...(visitDays && visitSlots ? { days: visitDays, slots: visitSlots } : {}),
        }).then((data) => ({ data, denied, outside })),
      )
      .then(({ data, denied, outside }) => {
        if (!ignore) setResult({ key: requestKey, data, denied, outside, error: null })
      })
      // 실패 상자·인터넷 끊김만 여기로 옴 (TIMEOUT 등은 위 data.status)
      .catch((err) => {
        if (!ignore) setResult({ key: requestKey, data: null, denied: false, error: err })
      })
    return () => {
      ignore = true
    }
  }, [requestKey, isbn13, visitDays, visitSlots, wizardKey])

    // 구 이름 목록 (COMMON-02). 실패하면 '서울 전체'만 보임 (S2와 같음)
  useEffect(() => {
    getDistricts()
      .then(setDistricts)
      .catch(() => {})
  }, [])

  const wizardNames = (wizardCodes ?? []).map((code) => districts.find((d) => d.code === code)?.name).filter(Boolean)
  const districtOptions = [
    ...(wizardCodes ? [{ value: WIZARD, label: wizardNames.length > 0 ? wizardNames.join('·') : '추천에서 고른 구' }] : []),
    { value: '', label: '서울 전체' },
    ...districts.map((d) => ({ value: d.code, label: d.name })),
  ]

  // 다른 구를 고르면 옆 구 넓히기는 끔 (그 구엔 있을 수도 있어서)
  const changeDistrict = (code) => {
    setDistrict(code)
    setShownCount(PAGE_SIZE)
    setWithAdjacent(false)
    if (code !== WIZARD) saveLastDistrict(code)
  }

  // [옆 구도 보기]: 다시 부르지 않고 받아 둔 목록에서 고른 구 + 옆 구로 거름
  const showAdjacent = () => {
    setWithAdjacent(true)
    setShownCount(PAGE_SIZE)
  }

  const retry = () => {
    setShownCount(PAGE_SIZE)
    setAttempt((n) => n + 1)
  }
  
  // 받은 목록에서 (위치 거부면 구로 거르고) 보여 줄 만큼만 자름
  // 구를 바꿔도·[더 보기]를 눌러도·[옆 구도 보기]를 눌러도 다시 안 부름
  const renderList = (libraries) => {
    // 구 고르기는 위치를 거부한 사람에게만 (허용한 사람은 가까운 순이 곧 내 주변)
    const filtering = result.denied && district !== ''
    // 고른 구: 보통 1개, 마법사에서 왔으면 최대 3개
    const baseCodes = district === WIZARD ? wizardCodes : [district]
    const chosenList = districts.filter((d) => baseCodes.includes(d.code))
    const districtName = chosenList.length > 0 ? chosenList.map((d) => d.name).join('·') : '고른 구'
    // 옆 구 = 구 목록(COMMON-02)의 adjacent (고른 구들의 옆 구를 합치고 고른 구는 뺌). 못 받았으면 빈 목록 → 버튼 안 보임
    const adjacentCodes = [...new Set(chosenList.flatMap((d) => d.adjacent ?? []))].filter((c) => !baseCodes.includes(c))
    const adjacentNames = districts
      .filter((d) => adjacentCodes.includes(d.code))
      .map((d) => d.name)
      .join('·')
    const codes = withAdjacent ? [...baseCodes, ...adjacentCodes] : baseCodes
    const visible = filtering ? libraries.filter((l) => codes.includes(l.districtCode)) : libraries

    let emptyMessage = null
    if (visible.length === 0) {
      if (!withAdjacent && adjacentCodes.length > 0) {
        // 그 구에만 없음 → 옆 구부터 넓혀 보기 (COMMON-02 adjacent, 11/25)
        emptyMessage = (
          <div className="flex flex-col items-center gap-2 py-8 text-center">
            <p className="text-sm text-[#616161]">{districtName}엔 이 책이 없어요</p>
            <button
              type="button"
              onClick={showAdjacent}
              className="rounded-lg border border-[#D9D9D9] bg-white px-4 py-2 text-sm font-medium text-[#212121]"
            >
              옆 구도 보기
            </button>
            <button type="button" onClick={() => changeDistrict('')} className="text-sm text-[#616161] underline">
              서울 전체에서 보기
            </button>
          </div>
        )
      } else {
        // 옆 구까지 없음(또는 옆 구 정보가 없음) → 서울 전체로
        emptyMessage = (
          <Message
            text={withAdjacent ? `${districtName}와 옆 구에도 이 책이 없어요` : `${districtName}엔 이 책이 없어요`}
            onRetry={() => changeDistrict('')}
            actionLabel="서울 전체에서 보기"
          />
        )
      }
    }

    return (
      <>
        {result.denied && (
          <div className="mb-2 flex">
            <Dropdown label="구" value={district} options={districtOptions} onChange={changeDistrict} />
          </div>
        )}
        {emptyMessage ?? (
          <>
            {/* 옆 구까지 넓혔으면 범위를 알려 줌 */}
            {filtering && withAdjacent && (
              <p className="mb-1 text-xs text-[#616161]">
                {districtName}와 옆 구({adjacentNames})에서 찾았어요
              </p>
            )}
            <ul>
              {visible.slice(0, shownCount).map((library) => (
                <HoldingRow key={library.id} library={library} />
              ))}
            </ul>
            {visible.length > shownCount && (
              <button
                type="button"
                onClick={() => setShownCount((n) => n + PAGE_SIZE)}
                className="mt-3 h-10 w-full rounded-lg border border-[#D9D9D9] bg-white text-sm text-[#212121]"
              >
                더 보기 ({shownCount}/{visible.length})
              </button>
            )}
          </>
        )}
      </>
    )
  }
  
  const renderBody = () => {
    if (loading) return <Message text="찾는 중…" />
    if (result.error) return <Message text={result.error.message} onRetry={retry} />

    const { status, checkedAt, libraries } = result.data
    if (status === 'OK') {
      if (libraries.length === 0) return <Message text="서울 정보나루 참여 도서관에는 이 책이 없어요" />
      return (
        <>
          {renderList(libraries)}
          <Notes checkedAt={checkedAt} />
        </>
      )
    }
    // 정보나루를 못 부름: 8초 넘음(TIMEOUT) · 오늘 몫 다 씀(SERVICE_LIMIT) · 정보나루 오류(ERROR)
    // 예전 결과가 있으면 서버가 그 날짜와 목록을 같이 줌 → 줄마다 [홈페이지] (#65 리뷰)
    const message = status === 'TIMEOUT' ? '소장 정보를 불러오지 못했어요' : '도서관 홈페이지에서 확인해 주세요'
    // 오늘 몫을 다 쓴 건 다시 해도 똑같아서 [다시 시도] 없음
    const canRetry = status !== 'SERVICE_LIMIT'
    return (
      <>
        <Message text={message} onRetry={canRetry ? retry : undefined} />
        {libraries.length > 0 && (
          <>
            {renderList(libraries)}
            <Notes checkedAt={checkedAt} />
          </>
        )}
      </>
    )
  }

  return (
    <BottomSheet open={open} title={`소장 도서관 · ${title}`} onClose={onClose}>
      {/* 내 위치를 못 씀: 구 이름순이라는 안내 (거부 = 문구표 '위치 권한 거부' / 서울 밖) */}
      {/* 보여 줄 목록이 있을 때만 (목록이 없으면 순서 안내가 의미 없음) */}
      {!loading && result.denied && result.data?.libraries.length > 0 && (
        <p className="mb-2 rounded-lg bg-tint px-3 py-2 text-xs text-[#616161]">
          {wizardCodes
            ? '추천에서 고른 구의 도서관을 보여 드려요'
            : result.outside
              ? '지금 위치가 서울 밖이라 구 이름순으로 보여 드려요'
              : '위치를 허용하면 내 주변 순으로 보여 드려요'}
        </p>
      )}
      {renderBody()}
    </BottomSheet>
  )
}
