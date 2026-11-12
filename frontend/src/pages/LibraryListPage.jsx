import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { libraries } from '../mocks/libraries'

const DAY_OPTIONS = ['요일 전체', '평일', '주말', '월', '화', '수', '목', '금', '토', '일']
const TIME_OPTIONS = ['시간 전체', '오전', '오후', '저녁', '밤 21시 이후']
const DISTRICT_OPTIONS = [
  '서울 전체',
  '강남구', '강동구', '강북구', '강서구', '관악구', '광진구', '구로구', '금천구', '노원구',
  '도봉구', '동대문구', '동작구', '마포구', '서대문구', '서초구', '성동구', '성북구', '송파구',
  '양천구', '영등포구', '용산구', '은평구', '종로구', '중구', '중랑구',
]
const MAX_KEYWORD = 200

// S3 갔다 와도 조건·결과 그대로 (탭 닫으면 지워짐)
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
  sessionStorage.setItem(SAVED_SEARCH_KEY, JSON.stringify(data))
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

// 결과 한 줄 (S2 ⑨): 이름 / 운영 상태·마감 / 거리 → S3
function LibraryRow({ library, showDistance }) {
  const status = library.isOpen ? `운영 중 · ${library.closeTime}까지` : '오늘 휴관'
  return (
    <li className="border-b border-[#EEEEEE]">
      <Link to={`/libraries/${library.id}`} className="block py-3">
        <p className="text-sm font-medium text-[#212121]">{library.name}</p>
        <p className="mt-1 text-xs text-[#616161]">
          {status}
          {showDistance && ` · ${library.distanceKm}km`}
        </p>
      </Link>
    </li>
  )
}

export default function LibraryListPage() {
  const navigate = useNavigate()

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
    const filtered = libraries.filter((lib) => {
      if (word && !(lib.name.includes(word) || lib.address.includes(word) || lib.district.includes(word))) {
        return false
      }
      if (district !== '서울 전체' && lib.district !== district) return false
      if (nowOpen && !lib.isOpen) return false
      // TODO(API): 공공도서관만 = 공공 + 국립 (type=PUBLIC,NATIONAL, 결정 로그 11/5). 가짜 데이터엔 국립이 없어서 지금은 공공만
      if (publicOnly && lib.type !== '공공도서관') return false
      return true
    })

    // 위치 있으면 가까운 순, 없으면 이름순 (노출 정책)
    const sorted = nearMe
      ? [...filtered].sort((a, b) => a.distanceKm - b.distanceKm)
      : [...filtered].sort((a, b) => a.name.localeCompare(b.name))

    setResults(sorted)
    setSortedByDistance(nearMe)
    setSearched(true)
    
    saveSearch({
      keyword, nowOpen, nearMe, publicOnly, day, time, district,
      searched: true, results: sorted, sortedByDistance: nearMe, view,
    })
  }

  
  // ⑧ 목록|지도 바꿀 때도 저장 (지도 보다가 S3 갔다 오면 지도로)
  const changeView = (nextView) => {
    setView(nextView)
    const prev = loadSavedSearch()
    if (prev) saveSearch({ ...prev, view: nextView })
  }

  return (
    <div className="flex flex-col">
      {/* ① 상단 */}
      <header className="relative flex h-14 items-center justify-center border-b border-[#EEEEEE]">
        <button
          type="button"
          onClick={() => navigate(-1)}
          aria-label="뒤로"
          className="absolute left-2 h-11 w-11 text-xl text-[#212121]"
        >
          ←
        </button>
        <h1 className="text-base font-bold text-[#212121]">도서관 찾기</h1>
      </header>

      <div className="flex flex-col gap-3 p-4">
        {/* ② 검색칸 */}
        <div>
          <input
            type="text"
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

        {/* ③ 빠른 칩 */}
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

        {/* ⑤ 찾기 */}
        <button
          type="button"
          onClick={handleSearch}
          className="h-12 rounded-lg bg-[#212121] text-sm font-medium text-white"
        >
          찾기
        </button>
      </div>

      {searched ? (
                <section className="px-4">
          {results.length === 0 ? (
            <div className="mt-10 text-center">
              <p className="text-sm text-[#616161]">조건에 맞는 도서관이 없어요</p>
              <p className="mt-1 text-xs text-[#9E9E9E]">조건을 하나씩 풀어 보세요</p>
            </div>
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
                    {results.map((lib) => (
                      <LibraryRow key={lib.id} library={lib} showDistance={sortedByDistance} />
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
        <div className="mt-10 flex flex-col items-center gap-4 px-4 text-center">
          {/* TODO(그림): 호롱이 이미지로 바꾸기 */}
          <div className="h-24 w-24 rounded-full bg-[#EEEEEE]" />
          <p className="text-sm text-[#616161]">
            조건을 고르고 [찾기]를 눌러 주세요
            <br />
            말로 검색해도 돼요
          </p>
        </div>
      )}
    </div>
  )
}
