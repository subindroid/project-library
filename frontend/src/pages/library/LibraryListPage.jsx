import { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { getDistricts } from '../../api/districtApi'
import { getSearchConditions, searchLibraries } from '../../api/libraryApi'
import Chip from '../../components/common/Chip'
import Dropdown from '../../components/common/Dropdown'
import EmptyState from '../../components/common/EmptyState'
import LibraryName from '../../components/library/LibraryName'
import LibraryResultMap from '../../components/library/LibraryResultMap'
import PageHeader from '../../components/common/PageHeader'
import Skeleton from '../../components/common/Skeleton'
import { useToast } from '../../context/ToastContext'
import { getStatusText } from '../../utils/libraryStatus'
import { MapPin, RotateCcw } from 'lucide-react'
import { getMyLocation, isInSeoul, loadLastDistrict, saveLastDistrict } from '../../utils/location'

// 드롭다운 글자 → API 값 (결정 로그 11/12). 객체 순서 = 드롭다운 순서
const DAY_PARAMS = {
  '요일 전체': {},
  평일: { days: 'MON,TUE,WED,THU,FRI' },
  주말: { days: 'SAT,SUN' }, // quick=WEEKEND는 시간 조건이 요일에 안 묶여서 × (#39 리뷰, 결정 로그 11/12 고침)
  월: { days: 'MON' },
  화: { days: 'TUE' },
  수: { days: 'WED' },
  목: { days: 'THU' },
  금: { days: 'FRI' },
  토: { days: 'SAT' },
  일: { days: 'SUN' },
}
const TIME_PARAMS = {
  '시간 전체': {},
  오전: { from: '09:00', to: '12:00' },
  오후: { from: '12:00', to: '18:00' },
  저녁: { from: '18:00', to: '21:00' }, // 11/30: 18~21로 통일 (밤 = 21시 이후와 안 겹치게, 말로 검색·LIB-04와 같음)
  '밤 21시 이후': { quick: 'NIGHT' },
}
const DAY_OPTIONS = Object.keys(DAY_PARAMS)
const TIME_OPTIONS = Object.keys(TIME_PARAMS)

// 검색칸 최대 = AI-01 문장 최대 200자 (넘으면 서버가 SENTENCE_TOO_LONG)
const MAX_INPUT = 200
// API keyword는 1~50자. 띄어쓰기 없고 50자 이하 = 그냥 키워드, 아니면 문장 → AI (SB S2 ②)
const MAX_KEYWORD = 50
const isSentence = (text) => text.length > MAX_KEYWORD || /\s/.test(text)

// 말로 검색이 이 시간 넘으면 "조금만 더 기다려 주세요" (ms)
const AI_SLOW_MS = 20000

// 한 번에 받는 개수 (서버 기본값과 같음, 11/13 승은)
const PAGE_SIZE = 20

// [내 주변] 반경 (결정 로그 11/5)
const NEAR_ME_RADIUS_KM = 2

// API libraryType → 화면 글자 (key로 값 찾기)
const LIBRARY_TYPE_LABEL = {
  PUBLIC: '공공도서관',
  SMALL: '작은도서관',
  NATIONAL: '국립도서관',
}

// [공공도서관만] = 공공 + 국립 (결정 로그 11/5)
const PUBLIC_TYPES = ['PUBLIC', 'NATIONAL']

// S3 갔다 와도 조건 그대로 (탭 닫으면 지워짐). 결과는 저장 안 함 → 돌아오면 다시 검색 (수빈 제안, 운영 중 여부가 시간 따라 바뀜)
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

// 위치 권한 상태를 "묻지 않고" 확인: 'granted'(허용) / 'denied'(거부) / 'prompt'(아직 안 물음) / 'unknown'(알 수 없음)
function getLocationPermission() {
  if (!navigator.permissions?.query) return Promise.resolve('unknown')
  return navigator.permissions
    .query({ name: 'geolocation' })
    .then((result) => result.state)
    .catch(() => 'unknown')
}

// 배열이든 'A,B' 글자든 null이든 → 배열
const toList = (value) => (Array.isArray(value) ? value : value ? String(value).split(',') : [])

// 홈이 센 범위 → 저장된 조건 모양 (내 주변이면 위치는 아래 useEffect가 다시 받음, 이미 허용이라 창 안 뜸)
function homeScopeToSearch(scope) {
  return {
    keyword: '',
    nowOpen: true,
    nearMe: scope.lat != null,
    publicOnly: scope.type != null,
    day: DAY_OPTIONS[0],
    time: TIME_OPTIONS[0],
    districtCode: scope.district ?? '',
    searched: true,
    view: 'list',
  }
}

// 내 주변 켜져 있고 위치 있으면 위치 + 반경 2km 붙이기
// sort는 안 보내도 서버가 위치 있으면 가까운 순 (위치 없이 DISTANCE 보내면 400)
function addNearMe(params, nearMe, myLocation) {
  if (!nearMe || !myLocation) return params
  return { ...params, lat: myLocation.lat, lng: myLocation.lng, radiusKm: NEAR_ME_RADIUS_KM }
}

// AI 조건 → API 값 (AI-01 이름이 LIB-01과 같아서 그대로 옮김). [공공도서관만]은 화면 값 유지
function buildAiParams(conditions, publicOnly) {
  const params = {}
  const word = conditions.keyword?.trim()
  if (word) params.keyword = word
  if (conditions.district) params.district = conditions.district
  if (publicOnly) params.type = PUBLIC_TYPES.join(',')
  const days = toList(conditions.days)
  if (days.length > 0) params.days = days.join(',')
  if (conditions.from && conditions.to) {
    params.from = conditions.from
    params.to = conditions.to
  }
  const quick = toList(conditions.quick)
  if (quick.length > 0) params.quick = quick.join(',')
  return params
}

// AI 요일 → 드롭다운 글자. 딱 맞는 게 없으면 '요일 전체' (검색은 AI 값 그대로, 요약 줄로 알려 줌)
function findDayLabel(days) {
  const joined = days.join(',')
  return DAY_OPTIONS.find((label) => (DAY_PARAMS[label].days ?? '') === joined) ?? DAY_OPTIONS[0]
}

// AI 시간 → 드롭다운 글자. NIGHT면 '밤 21시 이후', 딱 맞는 게 없으면 '시간 전체' (예: 14:00~17:00)
function findTimeLabel(from, to, quick) {
  if (quick.includes('NIGHT')) return '밤 21시 이후'
  if (!from || !to) return TIME_OPTIONS[0]
  return TIME_OPTIONS.find((label) => TIME_PARAMS[label].from === from && TIME_PARAMS[label].to === to) ?? TIME_OPTIONS[0]
}

// 화면 조건 → API에 보낼 값 (안 고른 건 안 보냄)
function buildSearchParams({ keyword, nowOpen, nearMe, publicOnly, day, time, districtCode }, myLocation) {
  const params = {}
  const quick = []

  const word = keyword?.trim()
  if (word) params.keyword = word
  if (districtCode) params.district = districtCode
  if (publicOnly) params.type = PUBLIC_TYPES.join(',')
  if (nowOpen) quick.push('OPEN_NOW')

  const dayParam = DAY_PARAMS[day] ?? {}
  if (dayParam.days) params.days = dayParam.days
  if (dayParam.quick) quick.push(dayParam.quick)

  const timeParam = TIME_PARAMS[time] ?? {}
  if (timeParam.from) {
    params.from = timeParam.from
    params.to = timeParam.to
  }
  if (timeParam.quick) quick.push(timeParam.quick)

  // quick이 여러 개면 쉼표로 이어서 한 번에 (axios 기본은 quick[]=… 모양이라 서버가 못 읽음)
  if (quick.length > 0) params.quick = quick.join(',')

  return addNearMe(params, nearMe, myLocation)
}

// 글자 목록 → 드롭다운 모양 (글자가 값이자 이름)
const toOptions = (labels) => labels.map((text) => ({ value: text, label: text }))

// 결과 한 줄 (S2 ⑨): 이름 / 종류 · 운영 상태 / 거리 → S3
function LibraryRow({ library }) {
  return (
    <li className="border-b border-[#EEEEEE]">
      <Link to={`/libraries/${library.id}`} className="block py-3">
        <p className="break-keep text-sm font-medium text-[#212121] wrap-anywhere">
          <LibraryName name={library.name} />
        </p>
        <p className="mt-1 text-xs text-[#616161]">
          {/* 구 이름: 이름이 같은 도서관(꿈마을도서관 구로구·관악구) 구별 (12/7 QA TC-LIB03-04) */}
          {LIBRARY_TYPE_LABEL[library.libraryType]}
          {library.districtName && ` · ${library.districtName}`} · {getStatusText(library)}
          {/* 거리는 위치를 보냈을 때만 서버가 줌 (내 주변 꺼져 있으면 null → 안 보임) */}
          {library.distanceKm != null && ` · ${library.distanceKm}km`}
        </p>
      </Link>
    </li>
  )
}

// 로딩 중 목록 자리 (회색 줄 5개)
function ListSkeleton() {
  return (
    <ul className="mt-2">
      {[0, 1, 2, 3, 4].map((n) => (
        <li key={n} className="border-b border-[#EEEEEE] py-3">
          <Skeleton className="h-4 w-2/3" />
          <Skeleton className="mt-2 h-3 w-1/2" />
        </li>
      ))}
    </ul>
  )
}

export default function LibraryListPage() {
  // 켜질 때 한 번만 꺼내 둠 (없으면 null)
  // 홈 '지금 열린 도서관 n곳'에서 왔으면 홈이 센 범위 ({ lat, lng, radiusKm } | { district } | { type }) (12/7 QA BUG-15)
  // → 저장된 조건 대신 [지금 운영 중] + 그 범위로 바로 검색해서 홈 숫자와 결과 수가 같게
  const routerLocation = useLocation()
  const navigate = useNavigate()
  const [homeScope] = useState(() => routerLocation.state?.homeScope ?? null)
  const [saved] = useState(() => (homeScope ? homeScopeToSearch(homeScope) : loadSavedSearch()))
  const showToast = useToast()

  // ── 조건 (저장됨) ──
  const [keyword, setKeyword] = useState(saved?.keyword ?? '')
  const [nowOpen, setNowOpen] = useState(saved?.nowOpen ?? false)
  const [nearMe, setNearMe] = useState(saved?.nearMe ?? false)
  const [publicOnly, setPublicOnly] = useState(saved?.publicOnly ?? false)
  const [day, setDay] = useState(saved?.day ?? DAY_OPTIONS[0])
  const [time, setTime] = useState(saved?.time ?? TIME_OPTIONS[0])
  // 위치 거부면 아래 useEffect가 마지막에 고른 구로 채움 (결정 로그 11/4)  
  const [districtCode, setDistrictCode] = useState(saved?.districtCode ?? '') // '' = 서울 전체
  const [view, setView] = useState(saved?.view ?? 'list') // ⑧ 목록이 먼저 (SB)
  const [searched, setSearched] = useState(saved?.searched ?? false)

  // ── 서버에서 받은 것 (저장 안 함) ──
  const [districts, setDistricts] = useState([]) // 구 목록, 받기 전엔 '서울 전체'만
  // 지금 결과를 만든 조건 ([더 보기]도 이 조건으로)
  const [searchParams, setSearchParams] = useState(null) // 돌아왔을 때는 아래 useEffect가 위치까지 보고 채움
  const [myLocation, setMyLocation] = useState(null) // 기기 위치 (저장 안 함: 사람은 움직이니까)
  // 위치 권한 거부: 구 칸 아래에 '구를 골라 주세요' 안내 (토스트만 뜨던 것, 12/7 QA TC-LIB02-02)
  const [locationDenied, setLocationDenied] = useState(false)
  const [results, setResults] = useState([])
  const [totalCount, setTotalCount] = useState(0)
  const [page, setPage] = useState(0)
  const [loading, setLoading] = useState(saved?.searched ?? false)
  const [loadingMore, setLoadingMore] = useState(false)
    const [locating, setLocating] = useState(false) // [내 주변] 위치 찾는 중 (칩 글자 바꾸고 못 누르게, 11/16)
  const [error, setError] = useState(null)

  // ── 말로 검색 (AI-01) ──
  const [aiSummary, setAiSummary] = useState(saved?.aiSummary ?? '') // 결과 위 "말로 찾은 조건: …" (저장됨)
  const [aiStatus, setAiStatus] = useState(null) // null | 'loading' | 'failed'
  const [aiSlow, setAiSlow] = useState(false) // 20초 넘었나
  const aiTokenRef = useRef(0) // 이름표: [그만두기]·새 요청 뒤에 늦게 온 답은 버림
  const aiSentenceRef = useRef('') // [다시 시도]용

  const tooLong = keyword.length > MAX_INPUT
  const aiLoading = aiStatus === 'loading'
  const hasMore = results.length < totalCount

  // 첫 페이지 받기 ([찾기] / 다시 시도 / 돌아왔을 때)
  const loadFirstPage = (params) => {
    searchLibraries({ ...params, page: 0, size: PAGE_SIZE })
      .then((data) => {
        setResults(data.items)
        setTotalCount(data.totalCount)
        setPage(0)
      })
      .catch((err) => setError(err))
      .finally(() => setLoading(false))
  }

  // 화면이 뜰 때 한 번: 구 목록 받기
  useEffect(() => {
    getDistricts()
      .then(setDistricts)
      .catch(() => {}) // 실패하면 '서울 전체'만 보임 (검색은 됨)
  }, [])

    // 들어왔을 때 한 번 (saved는 처음 꺼낸 값이라 안 바뀜 → 한 번만 돔)
  // 1) 저장된 조건 있으면 그걸로 다시 검색  2) 없고 위치 허용이면 내 주변 + 지금 운영 중으로 바로 결과 (SB 11/4)
  // 3) 없고 위치 거부면 마지막에 고른 구만 채워 둠  4) 아직 안 물었으면 처음 화면 그대로 (SB ⑥ 미리 묻지 않음)
  useEffect(() => {
    let ignore = false

    const search = (conditions, location) => {
      // 말로 찾은 검색이었으면 그때 AI 조건 그대로 (드롭다운에 없는 시간도 안 잃게)
      const params = conditions.aiParams
        ? addNearMe(conditions.aiParams, conditions.nearMe, location)
        : buildSearchParams(conditions, location)
      setSearchParams(params)
      loadFirstPage(params)
    }

    // 0) 홈 숫자를 눌러 왔으면 이 조건을 기억해 두고, 방문 기록의 state는 지움 (S3 갔다 뒤로 와도 다시 홈 조건으로 덮지 않게)
    if (homeScope) {
      saveSearch(saved)
      navigate('/libraries', { replace: true, state: null })
    }

    // 1) 저장된 조건 (사용자가 고른 게 기본값보다 먼저)
    if (saved?.searched) {
      if (!saved.nearMe) {
        search(saved, null)
      } else {
        // 내 주변 켜고 검색했었으면 위치를 새로 받아서 (이미 허용했으면 창 안 뜸). 못 받으면 내 주변 끄고 검색
        getMyLocation()
          .then((location) => {
            if (ignore) return
            if (isInSeoul(location)) {
              setMyLocation(location)
              search(saved, location)
            } else {
              setNearMe(false)
              search(saved, null)
            }
          })
          .catch(() => {
            if (ignore) return
            setNearMe(false)
            search(saved, null)
          })
      }
      return () => {
        ignore = true
      }
    }

    // 2)~4) 처음 들어옴: 권한 상태만 조용히 확인
    getLocationPermission().then((state) => {
      if (ignore) return
      if (state === 'granted') {
        getMyLocation()
          .then((location) => {
            if (ignore || !isInSeoul(location)) return // 서울 밖이면 처음 화면 그대로
            const conditions = {
              keyword: '',
              nowOpen: true,
              nearMe: true,
              publicOnly: false,
              day: DAY_OPTIONS[0],
              time: TIME_OPTIONS[0],
              districtCode: '',
            }
            setNowOpen(true)
            setNearMe(true)
            setMyLocation(location)
            setSearched(true)
            setLoading(true)
            search(conditions, location)
            saveSearch({ ...conditions, searched: true, view: 'list' })
          })
          .catch(() => {}) // 허용인데 위치를 못 잡으면 처음 화면 그대로
      } else if (state === 'denied') {
        setLocationDenied(true)
        const lastDistrict = loadLastDistrict()
        if (lastDistrict) setDistrictCode(lastDistrict)
      }
    })

    return () => {
      ignore = true
    }
  }, [saved, homeScope, navigate])

  // [초기화]: 화면 칸만 기본값으로. 결과·저장된 조건은 그대로, [찾기]를 눌러야 새로 검색 (11/13 결정)
  const handleReset = () => {
    setKeyword('')
    setNowOpen(false)
    setNearMe(false)
    setPublicOnly(false)
    setDay(DAY_OPTIONS[0])
    setTime(TIME_OPTIONS[0])
    setDistrictCode('')
  }

    // 말로 검색 뒤 조건을 손으로 바꾸면 "말로 찾은 조건: …" 줄은 지움 (칩·검색칸은 그대로, 서버 확인 12/1 수빈, 승은 결정)
  const clearAiSummary = () => setAiSummary('')

  // [내 주변]: 켤 때만 위치를 물어봄 (SB ⑥ 미리 묻지 않음). 못 받으면 토스트 + 칩은 꺼진 채로 (다시 누르면 재시도)
  const handleNearMeClick = () => {
    clearAiSummary()
    if (nearMe) {
      setNearMe(false)
      return
    }
    setLocating(true)
    getMyLocation()
      .then((location) => {
        if (!isInSeoul(location)) {
          showToast('서울 안에서만 내 주변을 쓸 수 있어요')
          return
        }
        setMyLocation(location)
        setNearMe(true)
        setLocationDenied(false)
      })
      .catch((error) => {
        // error.code 1 = 권한 거부 / 2 = 못 찾음 / 3 = 시간 초과 / 없음 = 위치 기능 없는 기기 (#41 리뷰, 문구표 11/13)
        if (error.code === 1) {
          setLocationDenied(true)
          showToast('위치 권한을 허용하면 쓸 수 있어요')
        } else {
          showToast('위치를 찾지 못했어요. 다시 시도해 주세요')
        }
      })
      .finally(() => setLocating(false)) // 받든 실패하든 끝나면 원래 글자로
  }

  // 20초 넘으면 안내 한 줄 추가 (setState는 타이머 안에서)
  useEffect(() => {
    if (!aiLoading) return
    const timer = setTimeout(() => setAiSlow(true), AI_SLOW_MS)
    return () => clearTimeout(timer)
  }, [aiLoading])

  // AI 답 → 위 칸들 채우고 그 조건으로 바로 검색
  const applyAiConditions = (conditions, summary) => {
    const quick = toList(conditions.quick)
    const nextKeyword = conditions.keyword?.trim() ?? ''
    const nextDay = findDayLabel(toList(conditions.days))
    const nextTime = findTimeLabel(conditions.from, conditions.to, quick)
    const nextNowOpen = quick.includes('OPEN_NOW')
    const nextDistrict = conditions.district ?? ''

    setKeyword(nextKeyword) // 문장 자리엔 AI가 뽑은 키워드 (없으면 빈칸). 문장 뜻은 요약 줄로
    setDay(nextDay)
    setTime(nextTime)
    setNowOpen(nextNowOpen)
    setDistrictCode(nextDistrict)
    setAiStatus(null)
    setAiSummary(summary)

    const aiParams = buildAiParams(conditions, publicOnly)
    const params = addNearMe(aiParams, nearMe, myLocation)
    setSearchParams(params)
    setSearched(true)
    setResults([])
    setError(null)
    setLoading(true)
    loadFirstPage(params)

    // 돌아왔을 때도 AI 조건 그대로 다시 검색 (위치는 저장 X)
    saveSearch({
      keyword: nextKeyword,
      nowOpen: nextNowOpen,
      nearMe,
      publicOnly,
      day: nextDay,
      time: nextTime,
      districtCode: nextDistrict,
      searched: true,
      view,
      aiParams,
      aiSummary: summary,
    })
    if (nextDistrict) saveLastDistrict(nextDistrict)
  }

  // 문장 → AI에게 조건 묻기. 기다리는 동안 이전 결과는 그대로 두고 결과 자리만 "찾는 중"
  const askAi = (sentence) => {
    aiTokenRef.current += 1
    const token = aiTokenRef.current
    aiSentenceRef.current = sentence
    setAiSlow(false)
    setAiStatus('loading')
    getSearchConditions(sentence)
      .then((data) => {
        if (token !== aiTokenRef.current) return // 그만뒀거나 새로 물어봄 → 버림
        applyAiConditions(data.conditions ?? {}, data.summary ?? '')
      })
      .catch(() => {
        if (token !== aiTokenRef.current) return
        setAiStatus('failed') // AI_FAILED(503)·시간 초과 다 같은 안내
      })
  }

  // [그만두기]: 이름표만 바꿔서 늦게 온 답 버림 → 이전 화면으로
  const handleCancelAi = () => {
    aiTokenRef.current += 1
    setAiStatus(null)
  }

  const handleSearch = () => {
    // 찾는 중·더 보기 중·AI 기다리는 중엔 막음 (늦게 온 더 보기 결과가 새 결과 뒤에 붙는 것 방지, #39 리뷰)
    if (tooLong || loading || loadingMore || aiLoading) return

    const text = keyword.trim()
    const sentence = text !== '' && isSentence(text)

    // 말로 검색 실패 뒤 검색칸을 안 건드리고 [찾기] = 직접 고른 칸으로 (수빈 리뷰 2)
    // → 실패한 문장은 지우고 키워드 없이 찾음 (문장을 키워드로 보내면 0건이거나 50자 넘어 400)
    const dropSentence = aiStatus === 'failed' && sentence
    if (sentence && !dropSentence) {
      askAi(text) // 문장(띄어쓰기 있음 또는 50자 넘음)이면 AI로
      return
    }
    const searchKeyword = dropSentence ? '' : keyword
    if (dropSentence) setKeyword('')

    // 그냥 [찾기] → 말로 검색 흔적 지움
    setAiStatus(null)
    setAiSummary('')
    const params = buildSearchParams(
      { keyword: searchKeyword, nowOpen, nearMe, publicOnly, day, time, districtCode },
      myLocation,
    )

    setSearchParams(params)
    setSearched(true)
    setResults([])
    setError(null)
    setLoading(true)
    loadFirstPage(params)

    // 조건만 저장 (결과 X, 위치 X)
    saveSearch({ keyword: searchKeyword, nowOpen, nearMe, publicOnly, day, time, districtCode, searched: true, view })
    // 구를 골랐으면 기기에 기억 (다음에 위치 거부일 때 이 구로 채움)
    if (districtCode) saveLastDistrict(districtCode)
  }

  // 키보드 [검색]·Enter로도 찾기 (form 기본 동작인 새로고침은 막음)
  const handleSubmit = (e) => {
    e.preventDefault()
    handleSearch()
  }

  const handleRetry = () => {
    setError(null)
    setLoading(true)
    loadFirstPage(searchParams)
  }

  // [더 보기]: 같은 조건으로 다음 페이지를 받아서 뒤에 이어 붙임
  const handleMore = () => {
    setLoadingMore(true)
    searchLibraries({ ...searchParams, page: page + 1, size: PAGE_SIZE })
      .then((data) => {
        setResults((prev) => [...prev, ...data.items])
        setPage(data.page)
      })
      .catch((err) => showToast(err.message))
      .finally(() => setLoadingMore(false))
  }

  // ⑧ 목록|지도 바꿀 때도 저장 (지도 보다가 S3 갔다 오면 지도로)
  const changeView = (nextView) => {
    setView(nextView)
    const prev = loadSavedSearch()
    if (prev) saveSearch({ ...prev, view: nextView })
  }

  const districtOptions = [
    { value: '', label: '서울 전체' },
    ...districts.map((district) => ({ value: district.code, label: district.name })),
  ]

  // 결과 자리: 처음 → 로딩 → 오류 → 0건 → 목록/지도 순서로 먼저 거르기
  const renderResults = () => {
    // 말로 검색 중 / 실패가 먼저
    if (aiLoading) {
      return (
        <EmptyState
          message={aiSlow ? '호롱이가 조건을 찾는 중…\n조금만 더 기다려 주세요' : '호롱이가 조건을 찾는 중…'}
          actionLabel="그만두기"
          onAction={handleCancelAi}
        />
      )
    }
    if (aiStatus === 'failed') {
      return (
        <EmptyState
          message={'말로 찾지 못했어요\n위 조건으로 직접 골라 볼까요?'}
          actionLabel="다시 시도"
          onAction={() => askAi(aiSentenceRef.current)}
        />
      )
    }
    if (!searched) {
      // ⑥ 처음 화면
      return <EmptyState message={'조건을 고르고 [찾기]를 눌러 주세요\n말로 검색해도 돼요'} />
    }
    // TODO: 문구표는 "0.5초 넘으면" 스켈레톤. 지금은 바로 보여 줌
    if (loading) return <ListSkeleton />
    if (error) {
      return <EmptyState message={error.message} actionLabel="다시 시도" onAction={handleRetry} />
    }
    if (results.length === 0) {
      return <EmptyState message={'조건에 맞는 도서관이 없어요\n조건을 하나씩 풀어 보세요'} />
    }
    return (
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
            {/* 지금 결과를 위치로 찾았으면 가까운 순 (서버 기본 정렬) */}
            <p className="mt-3 text-xs text-[#9E9E9E]">
              결과 {totalCount}곳 · {searchParams?.lat != null ? '가까운 순' : '이름순'}
            </p>
            <ul className="mt-2">
              {results.map((library) => (
                <LibraryRow key={library.id} library={library} />
              ))}
            </ul>
            {hasMore && (
              <button
                type="button"
                onClick={handleMore}
                disabled={loadingMore}
                className="my-4 h-11 w-full rounded-lg border border-[#D9D9D9] text-sm text-[#212121] disabled:text-[#BDBDBD]"
              >
                {loadingMore ? '불러오는 중…' : `더 보기 (${results.length}/${totalCount})`}
              </button>
            )}
          </>
        ) : (
         // ⑩⑪ 지도 (같은 조건으로 마커, 처음 중심 = 내 위치 / 없으면 결과가 다 보이게)
          <LibraryResultMap params={searchParams} center={myLocation} />
        )}
      </>
    )
  }

  return (
    <div className="flex flex-col">
      {/* ① */}
      <PageHeader title="도서관 찾기" signboard />

      <form onSubmit={handleSubmit} className="flex flex-col gap-3 p-4">
        {/* ② 검색칸 */}
        <div>
          <input
            type="search"
            enterKeyHint="search"
            value={keyword}
            onChange={(e) => {
              setKeyword(e.target.value)
              clearAiSummary()
              if (aiStatus === 'failed') setAiStatus(null) // 고쳐 쓰면 새로 시작 (새 문장은 다시 AI로)
            }}
            placeholder="키워드·구 또는 말로 검색"
            aria-label="도서관 검색"
            className={`h-11 w-full rounded-lg border px-3 text-sm ${
              tooLong ? 'border-[#D32F2F]' : 'border-[#D9D9D9]'
            }`}
          />
          {tooLong && <p className="mt-1 text-xs text-[#D32F2F]">{MAX_INPUT}자 이내로 입력해 주세요.</p>}
        </div>

        {/* ③ 빠른 칩 (type="button"이라 눌러도 찾기 안 됨)
            12/4: 칩 3개 + [초기화]를 한 줄 격자로 (폰 폭에서 [초기화]만 아랫줄로 떨어지던 것) */}
        <div className="grid grid-cols-[1fr_1fr_1fr_auto] items-center gap-1.5">
          <Chip className="w-full px-1! text-[13px]!" on={nowOpen} onClick={() => { clearAiSummary(); setNowOpen(!nowOpen) }}>
            지금 운영 중
          </Chip>
          <Chip className="w-full px-1! text-[13px]!" on={nearMe} onClick={handleNearMeClick} disabled={locating}>
            <span className="flex items-center justify-center gap-1">
              <MapPin size={14} aria-hidden="true" />
              {locating ? '찾는 중…' : '내 주변'}
            </span>
          </Chip>
          <Chip className="w-full px-1! text-[13px]!" on={publicOnly} onClick={() => { clearAiSummary(); setPublicOnly(!publicOnly) }}>
            공공도서관만
          </Chip>
          {/* 칩 줄 맨 끝, 항상 보임. 찾기 버튼과 떨어져 있어 잘못 누를 일이 적음 (수빈 의견 '다'와 절충, 11/13) */}
          {/* 위치 찾는 중엔 막음 (늦게 온 위치가 초기화한 칩을 다시 켜는 것 방지, 11/16) */}
          <button
            type="button"
            onClick={handleReset}
            disabled={locating}
            className="flex h-9 shrink-0 items-center gap-0.5 whitespace-nowrap pl-0.5 font-['Gowun_Batang'] text-[13px] text-[#8B6B4A] disabled:opacity-40"
          >
            <RotateCcw size={14} aria-hidden="true" />
            초기화
          </button>
        </div>

        {/* ④ 드롭다운 */}
        <div className="flex gap-2">
          <Dropdown label="요일" value={day} options={toOptions(DAY_OPTIONS)} onChange={(v) => { clearAiSummary(); setDay(v) }} />
          <Dropdown label="시간" value={time} options={toOptions(TIME_OPTIONS)} onChange={(v) => { clearAiSummary(); setTime(v) }} />
          <Dropdown label="구" value={districtCode} options={districtOptions} onChange={(v) => { clearAiSummary(); setDistrictCode(v) }} />
        </div>
        {/* 위치 거부 + 아직 구를 안 골랐을 때만 */}
        {locationDenied && !districtCode && (
          <p className="break-keep rounded-lg bg-tint px-3 py-2 text-xs text-[#616161]">
            위치를 허용하지 않아서 내 주변으로는 찾을 수 없어요. 구를 골라 찾아 보세요
          </p>
        )}

        {/* ⑤ 찾기 (200자 넘거나 찾는 중·더 보기 중·AI 기다리는 중이면 못 누름) */}
        <button
          type="submit"
          disabled={tooLong || loading || loadingMore || aiLoading}
          className="h-12 rounded-lg bg-primary text-sm font-medium text-white disabled:bg-[#BDBDBD]"
        >
          찾기
        </button>
      </form>

      <section className="px-4">
        {/* 말로 찾은 결과면 무슨 조건으로 찾았는지 (드롭다운에 없는 시간도 여기서 보임) */}
        {searched && !aiStatus && aiSummary && (
          <p className="mb-3 break-keep rounded-lg bg-[#F5F5F5] px-3 py-2 text-xs text-[#616161]">
            말로 찾은 조건: {aiSummary}
          </p>
        )}
        {renderResults()}
      </section>
    </div>
  )
}
