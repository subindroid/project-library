import { useState } from 'react'
import { Link } from 'react-router-dom'
import EmptyState from '../components/EmptyState'
import LibraryName from '../components/LibraryName'
import PageHeader from '../components/PageHeader'
import { libraries } from '../mocks/libraries'
import { getStatusText } from '../utils/libraryStatus'

const DAY_OPTIONS = ['요일 전체', '평일', '주말', '월', '화', '수', '목', '금', '토', '일']
const TIME_OPTIONS = ['시간 전체', '오전', '오후', '저녁', '밤 21시 이후']
// TODO(5.4): 드롭다운 → API 값 (결정 로그 11/12)
//   평일 days=MON,TUE,WED,THU,FRI / 주말 quick=WEEKEND / 월~일 days=MON 등
//   오전 from=09:00&to=12:00 / 오후 from=12:00&to=18:00 / 저녁 from=18:00&to=22:00 / 밤 21시 이후 quick=NIGHT
const DISTRICT_OPTIONS = [
  '서울 전체',
  '강남구', '강동구', '강북구', '강서구', '관악구', '광진구', '구로구', '금천구', '노원구',
  '도봉구', '동대문구', '동작구', '마포구', '서대문구', '서초구', '성동구', '성북구', '송파구',
  '양천구', '영등포구', '용산구', '은평구', '종로구', '중구', '중랑구',
]
// TODO(5.4, 수빈 리뷰 6): 구는 이름 말고 코드로 (district=0017). GET /api/districts(code, name)로 목록 받기

const MAX_KEYWORD = 200
// TODO(5.4, 수빈 리뷰 5): API keyword는 1~50자. 50자 넘거나 문장이면 말로 검색(API-AI-01)으로 보내기

// API libraryType → 화면 글자 (key로 값 찾기)
const LIBRARY_TYPE_LABEL = {
  PUBLIC: '공공도서관',
  SMALL: '작은도서관',
  NATIONAL: '국립도서관',
}

// [공공도서관만] = 공공 + 국립 (결정 로그 11/5)
const PUBLIC_TYPES = ['PUBLIC', 'NATIONAL']

// S3 갔다 와도 조건·결과 그대로 (탭 닫으면 지워짐)
// TODO(5.4, 수빈 제안 1): API 붙인 뒤엔 results는 저장하지 말고 조건만 → 돌아오면 다시 요청 (운영 중 여부가 시간 지나면 바뀜)
const SAVED_SEARCH_KEY = 'librarySearch'

function loadSavedSearch() {
  try {
    const text = sessionStorage.getItem(SAVED_SEARCH_KEY)
    return text ? JSON.parse(text) : null
  } catch {
    return null // 저장된 글자가 깨져 있으면 없는 걸로
  }
}

function saveSearch(data) {
  try {
    sessionStorage.setItem(SAVED_SEARCH_KEY, JSON.stringify(data))
  } catch {
    // 저장 못 하는 브라우저(사파리 개인정보 보호 모드 등)면 그냥 넘어감. 돌아왔을 때 처음 화면이 될 뿐
  }
}

// 켜짐/꺼짐 칩 (S2 ③)
function Chip({ on, onClick, children }) {
  return (
    <button
      type="button"
      onClick={onClick}
      aria-pressed={on}
      className={`h-9 rounded-full px-3 text-sm ${
        on ? 'bg-[#212121] text-white' : 'border border-[#D9D9D9] bg-white text-[#212121]'
      }`}
    >
      {children}
    </button>
  )
}

// 드롭다운 (S2 ④)
function Dropdown({ label, value, options, onChange }) {
  return (
    <select
      aria-label={label}
      value={value}
      onChange={(e) => onChange(e.target.value)}
      className="h-10 flex-1 rounded-lg border border-[#D9D9D9] bg-white px-2 text-sm text-[#212121]"
    >
      {options.map((option) => (
        <option key={option} value={option}>
          {option}
        </option>
      ))}
    </select>
  )
}

// 결과 한 줄 (S2 ⑨): 이름 / 종류 · 운영 상태 / 거리 → S3
function LibraryRow({ library, showDistance }) {
  return (
    <li className="border-b border-[#EEEEEE]">
      <Link to={`/libraries/${library.id}`} className="block py-3">
        <p className="break-keep text-sm font-medium text-[#212121] wrap-anywhere">
          <LibraryName name={library.name} />
        </p>
        <p className="mt-1 text-xs text-[#616161]">
          {LIBRARY_TYPE_LABEL[library.libraryType]} · {getStatusText(library)}
          {showDistance && ` · ${library.distanceKm}km`}
        </p>
      </Link>
    </li>
  )
}

export default function LibraryListPage() {
  // 켜질 때 한 번만 꺼내 둠 (없으면 null)
  const [saved] = useState(loadSavedSearch)

  const [keyword, setKeyword] = useState(saved?.keyword ?? '')
  const [nowOpen, setNowOpen] = useState(saved?.nowOpen ?? false)
  const [nearMe, setNearMe] = useState(saved?.nearMe ?? false)
  const [publicOnly, setPublicOnly] = useState(saved?.publicOnly ?? false)
  const [day, setDay] = useState(saved?.day ?? DAY_OPTIONS[0])
  const [time, setTime] = useState(saved?.time ?? TIME_OPTIONS[0])
  // TODO(위치): 위치 거부면 마지막에 고른 구를 localStorage에서 (결정 로그 11/4)
  const [district, setDistrict] = useState(saved?.district ?? DISTRICT_OPTIONS[0])
  const [searched, setSearched] = useState(saved?.searched ?? false)
  const [results, setResults] = useState(saved?.results ?? [])
  const [sortedByDistance, setSortedByDistance] = useState(saved?.sortedByDistance ?? false)
  const [view, setView] = useState(saved?.view ?? 'list') // ⑧ 목록이 먼저 (SB)

  const tooLong = keyword.length > MAX_KEYWORD

  const handleNearMeClick = () => {
    // TODO(위치): 켤 때 위치 권한 요청, 거부하면 토스트 "위치 권한을 허용하면 쓸 수 있어요" (문구표)
    // TODO(위치): 내 주변 = 반경 2km (결정 로그 11/5). 위치 허용이면 들어오자마자 내 위치 + 오늘·지금으로 결과, 거부면 마지막에 고른 구(기기 저장) (11/4)
    setNearMe(!nearMe)
  }

  const handleSearch = () => {
    if (tooLong) return

    // TODO(API): 5.4 API-LIB-01로 바꾸기. 말로 검색(문장)은 API-AI-01 → ⑦ 안내 띠
    // TODO(API): 요일·시간 조건은 서버가 운영시간으로 거름 (day, time 같이 보내기)
    const word = keyword.trim()
        const filtered = libraries.filter((library) => {
      if (word && !(library.name.includes(word) || library.address.includes(word) || library.districtName.includes(word))) {
        return false
      }
      if (district !== '서울 전체' && library.districtName !== district) return false
      if (nowOpen && library.openNow !== true) return false
      if (publicOnly && !PUBLIC_TYPES.includes(library.libraryType)) return false
      return true
    })

    // 위치 있으면 가까운 순, 없으면 이름순 (노출 정책)
    const sorted = nearMe
      ? [...filtered].sort((a, b) => a.distanceKm - b.distanceKm)
      : [...filtered].sort((a, b) => a.name.localeCompare(b.name, 'ko'))

    setResults(sorted)
    setSortedByDistance(nearMe)
    setSearched(true)

    saveSearch({
      keyword, nowOpen, nearMe, publicOnly, day, time, district,
      searched: true, results: sorted, sortedByDistance: nearMe, view,
    })
  }

  // 키보드 [검색]·Enter로도 찾기 (form 기본 동작인 새로고침은 막음)
  const handleSubmit = (e) => {
    e.preventDefault()
    handleSearch()
  }

  // ⑧ 목록|지도 바꿀 때도 저장 (지도 보다가 S3 갔다 오면 지도로)
  const changeView = (nextView) => {
    setView(nextView)
    const prev = loadSavedSearch()
    if (prev) saveSearch({ ...prev, view: nextView })
  }

  return (
    <div className="flex flex-col">
           {/* ① */}
      <PageHeader title="도서관 찾기" />

      <form onSubmit={handleSubmit} className="flex flex-col gap-3 p-4">
        {/* ② 검색칸 */}
        <div>
          <input
            type="search"
            enterKeyHint="search"
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
            placeholder="키워드·구 또는 말로 검색"
            aria-label="도서관 검색"
            className={`h-11 w-full rounded-lg border px-3 text-sm ${
              tooLong ? 'border-[#D32F2F]' : 'border-[#D9D9D9]'
            }`}
          />
          {tooLong && <p className="mt-1 text-xs text-[#D32F2F]">200자 이내로 입력해 주세요.</p>}
        </div>

        {/* ③ 빠른 칩 (type="button"이라 눌러도 찾기 안 됨) */}
        <div className="flex flex-wrap gap-2">
          <Chip on={nowOpen} onClick={() => setNowOpen(!nowOpen)}>
            지금 운영 중
          </Chip>
          <Chip on={nearMe} onClick={handleNearMeClick}>
            📍 내 주변
          </Chip>
          <Chip on={publicOnly} onClick={() => setPublicOnly(!publicOnly)}>
            공공도서관만
          </Chip>
        </div>

        {/* ④ 드롭다운 */}
        <div className="flex gap-2">
          <Dropdown label="요일" value={day} options={DAY_OPTIONS} onChange={setDay} />
          <Dropdown label="시간" value={time} options={TIME_OPTIONS} onChange={setTime} />
          <Dropdown label="구" value={district} options={DISTRICT_OPTIONS} onChange={setDistrict} />
        </div>

        {/* ⑤ 찾기 (200자 넘으면 못 누름) */}
        <button
          type="submit"
          disabled={tooLong}
          className="h-12 rounded-lg bg-[#212121] text-sm font-medium text-white disabled:bg-[#BDBDBD]"
        >
          찾기
        </button>
      </form>

      {searched ? (
        <section className="px-4">
          {results.length === 0 ? (
          <EmptyState message={'조건에 맞는 도서관이 없어요\n조건을 하나씩 풀어 보세요'} />
          ) : (
            <>
              {/* ⑧ 목록 | 지도 (결과 있을 때만) */}
              <div className="flex gap-2">
                <Chip on={view === 'list'} onClick={() => changeView('list')}>
                  목록
                </Chip>
                <Chip on={view === 'map'} onClick={() => changeView('map')}>
                  지도
                </Chip>
              </div>

              {view === 'list' ? (
                <>
                  <p className="mt-3 text-xs text-[#9E9E9E]">
                    결과 {results.length}곳 · {sortedByDistance ? '가까운 순' : '이름순'}
                  </p>
                  <ul className="mt-2">
                      {results.map((library) => (
                      <LibraryRow key={library.id} library={library} showDistance={sortedByDistance} />
                    ))}
                  </ul>
                </>
              ) : (
                // ⑩ 지도 자리
                // TODO(지도 5.10): 카카오맵 + 결과 도서관 마커, 처음 중심 = 내 위치(거부면 고른 구)
                // TODO(지도): ⑪ 같은 좌표 도서관은 마커 하나 → 탭하면 작은 목록 → S3
                <div className="mt-3 flex h-80 items-center justify-center rounded-lg bg-[#EEEEEE] text-sm text-[#9E9E9E]">
                  지도 준비 중 · 결과 {results.length}곳
                </div>
              )}
            </>
          )}
        </section>
      ) : (
        // ⑥ 처음 화면
        <EmptyState message={'조건을 고르고 [찾기]를 눌러 주세요\n말로 검색해도 돼요'} />
      )}
    </div>
  )
}
