import { useEffect, useRef, useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { MapPin, X } from 'lucide-react'
import Chip from '../../components/common/Chip'
import Dropdown from '../../components/common/Dropdown'
import Popup from '../../components/common/Popup'
import Skeleton from '../../components/common/Skeleton'
import EmptyState from '../../components/common/EmptyState'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { getGenreKeywords, getGenres } from '../../api/recommendApi'
import { getDistricts } from '../../api/districtApi'
import { getDistrictName } from '../../utils/kakaoMap'
import {
  getMyLocation,
  isInSeoul,
  loadLastDistrict,
  loadWizardLocationChoice,
  saveLastDistrict,
  saveWizardLocationChoice,
} from '../../utils/location'
import Signboard from '../../components/common/Signboard'
import GiwaStrip from '../../components/common/GiwaStrip'
import { getTimeSlot } from '../../utils/timeSlot'
import HorongiAsk from '../../components/common/HorongiAsk'
import { STORY_PREVIEW_KEY } from './horongiStories'

const MAX_GENRES = 3 // 장르 최대 3개 (AI-02 검증)
const MAX_KEYWORDS = 5 // 키워드 최대 5개, 고른 장르 합쳐서 (11/27 3 → 5)
const MAX_DISTRICTS = 3 // 5/5 구 최대 3개 (LIB-04 districts)
const ANY = 'ANY' // '상관없음' 칩

const GENDERS = [
  { value: 'FEMALE', label: '여성' },
  { value: 'MALE', label: '남성' },
  { value: 'NONE', label: '선택 안 함' }, // AI-02는 NONE (BOOK-01의 ALL과 다름)
]
const AGES = [
  { value: 'TEENS', label: '10대' },
  { value: 'TWENTIES', label: '20대' },
  { value: 'THIRTIES', label: '30대' },
  { value: 'FORTIES', label: '40대' },
  { value: 'FIFTIES_PLUS', label: '50대 이상' },
  { value: 'NONE', label: '선택 안 함' },
]
const DAYS = [
  { value: 'WEEKDAY', label: '평일' },
  { value: 'SAT', label: '토' },
  { value: 'SUN', label: '일' },
  { value: ANY, label: '상관없음' },
]
const SLOTS = [
  { value: 'MORNING', label: '오전' },
  { value: 'AFTERNOON', label: '오후' },
  { value: 'EVENING', label: '저녁' },
  { value: ANY, label: '상관없음' },
]
// 상관없음이면 서버엔 전부 보냄 (LIB-04·소장 배지 값)
const ALL_DAYS = ['WEEKDAY', 'SAT', 'SUN']
const ALL_SLOTS = ['MORNING', 'AFTERNOON', 'EVENING']

// 단계 (11/25: '언제'와 '어디서'를 나눔 → 5단계)
const STEPS = ['genre', 'keyword', 'profile', 'time', 'place']

// S9-0 표지 그림 (12/3 승은 그림 896×1600, 4장): 홈 히어로처럼 시간대마다 다른 하늘
// 낮 그림은 밝은 아이보리라 글씨를 진하게, 나머지는 어두운 바탕이라 흰 글씨
// 폴더 이름을 화면 주소(/recommend)와 다르게 둠: 같으면 새로고침 때 Nginx가 폴더로 보고 403 (12/7 QA BUG-06)
const COVERS = {
  dawn: { src: '/recommend-art/cover-dawn.webp', light: false },
  morning: { src: '/recommend-art/cover-day.webp', light: true },
  day: { src: '/recommend-art/cover-day.webp', light: true },
  dusk: { src: '/recommend-art/cover-dusk.webp', light: false },
  night: { src: '/recommend-art/cover-night.webp', light: false },
}

// 칩 여러 개(최대 max개) 켜고 끄기 → { next, over }. over = 이미 max개라 더 못 켬
function toggleLimited(list, value, max) {
  if (list.includes(value)) return { next: list.filter((v) => v !== value), over: false }
  if (list.length >= max) return { next: list, over: true }
  return { next: [...list, value], over: false }
}
// '상관없음' 칩: 켜면 그 줄의 다른 칩은 꺼짐, 다른 칩을 누르면 '상관없음'이 꺼짐 (11/25)
function toggleWithAny(list, value) {
  if (value === ANY) return list.includes(ANY) ? [] : [ANY]
  const rest = list.filter((v) => v !== ANY)
  return rest.includes(value) ? rest.filter((v) => v !== value) : [...rest, value]
}

function LimitNote({ show, max }) {
  if (!show) return null
  // 문구표 추천: 칩을 최대 개수 넘게 누름 → 자리(말풍선 아래)
  return <p className="text-xs text-[#C62828]">최대 {max}개까지 고를 수 있어요</p>
}

// 5/5 '어디서' 고르기 한 줄 (라디오처럼 하나만)
// 5/5 어디서 고르기 카드 (8.8, 12/3): 한지 카드, 고르면 빨간 테두리 + 옅은 붉은 바탕, 동그라미도 빨강
function PlaceOption({ selected, onSelect, children, extra }) {
  return (
    <div
      className={`flex flex-col gap-2.5 rounded-[3px] border px-4 py-3.5 transition-colors ${
        selected ? 'border-[#A8352A] bg-[#FBF1EC]' : 'border-[#B9A88F] bg-[#FFFDF8]'
      }`}
    >
      <button type="button" role="radio" aria-checked={selected} onClick={onSelect} className="flex items-center gap-3 text-left">
        <span
          className={`flex h-5 w-5 shrink-0 items-center justify-center rounded-full border-2 ${
            selected ? 'border-[#A8352A]' : 'border-[#B9A88F]'
          }`}
          aria-hidden="true"
        >
          {selected && <span className="h-2.5 w-2.5 rounded-full bg-[#A8352A]" />}
        </span>
        <span className="font-['Gowun_Batang'] text-[15px] font-bold text-[#2A1E16]">{children}</span>
      </button>
      {selected && extra}
    </div>
  )
}

// S9-0 추천 시작 + S9 마법사 1/5~5/5 (WBS 7.6, AI-04)
// 고른 값은 이 화면 state에만 (저장 안 함, 매번 빈 상태로 시작 10/29) → 끝나면 S10 로딩으로 넘김
// 예외: 5/5 '어디서'는 지난번 답·마지막 구를 미리 채워 둠 (기기 저장, 11/4·11/25)
export default function RecommendPage() {
  const navigate = useNavigate()
  const { me } = useAuth()
  const showToast = useToast()
  // 표지 시간대: 화면이 뜰 때 한 번만 정함 (그릴 때마다 new Date() 하면 lint purity 경고, 홈 히어로와 같은 방식)
  const [coverSlot] = useState(() => getTimeSlot(new Date().getHours()))
  // 표지 → 1/5로 넘어갈 때 스르르 사라지게 (12/3 승은: 밤 표지에서 흰 화면으로 확 바뀌면 눈부심)
  const [coverLeaving, setCoverLeaving] = useState(false)
  const leaveCover = () => {
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
      setStep('genre') // '동작 줄이기'면 바로
      return
    }
    setCoverLeaving(true)
    setTimeout(() => {
      setStep('genre')
      setCoverLeaving(false)
    }, 500)
  }

  // S10-2 [다시 추천 받기]로 오면 S9-0을 건너뛰고 1/5부터 (빈 상태)
  const route = useLocation()
  const restart = route.state?.restart === true
  // 개발 중에만: /recommend?story=3 → 다음 추천 기다리는 화면에 3번 장면 (그림 확인용)
  useEffect(() => {
    if (!import.meta.env.DEV) return
    const n = new URLSearchParams(route.search).get('story')
    if (n) sessionStorage.setItem(STORY_PREVIEW_KEY, n)
  }, [route.search])
  const [step, setStep] = useState(restart ? 'genre' : 'intro') // intro · genre · keyword · profile · time · place
  const [picked, setPicked] = useState({
    genreIds: [],
    keywords: [],
    gender: null,
    ageGroup: null,
    days: [],
    slots: [],
  })
  const [over, setOver] = useState(null) // 최대 개수 넘게 누른 칸 ('genre' · 'keyword')
  const [exitOpen, setExitOpen] = useState(false)

  const [genres, setGenres] = useState(null) // [{ id, name }]
  const [genreError, setGenreError] = useState(null)
  const [genreTry, setGenreTry] = useState(0) // [다시 시도]마다 +1 → 장르 effect가 다시 돎 (#92 리뷰 필수)
  const [keywordResult, setKeywordResult] = useState(null) // { key, groups, error }

  // 5/5 어디서: 'NEAR' · 'DISTRICT' · 'ANY' (지난번 답, 없으면 구 고르기)
  const [placeMode, setPlaceMode] = useState(() => loadWizardLocationChoice() ?? 'DISTRICT')
  // 고른 구들 (칸마다 하나, '' = 아직 안 고름). 처음엔 마지막으로 고른 구 한 칸
  const [pickedDistricts, setPickedDistricts] = useState(() => [loadLastDistrict() || ''])
  const [districts, setDistricts] = useState([])
  const [location, setLocation] = useState(null) // 내 위치 { lat, lng } (서울 안일 때만)
  const [locating, setLocating] = useState(false)
  const [locationFailed, setLocationFailed] = useState(false)
  const [districtName, setDistrictName] = useState(null) // 내 위치의 구 이름 ("현재 위치: 마포구", 못 찾으면 null)
  const locationTokenRef = useRef(0) // 이름표: 위치를 여러 번 찾으면 마지막 것의 구 이름만 씀 (#105 리뷰 3)
  const update = (changes) => setPicked((prev) => ({ ...prev, ...changes }))

  // 1/5 장르 목록 (처음 한 번 + [다시 시도])
  useEffect(() => {
    if (step !== 'genre' || genres) return
    let ignore = false
    getGenres()
      .then((data) => {
        if (!ignore) setGenres(data)
      })
      .catch((err) => {
        if (!ignore) setGenreError(err)
      })
    return () => {
      ignore = true
    }
  }, [step, genres, genreTry])

  // 2/5 키워드: 고른 장르가 바뀌면 다시 받음 → 받은 목록에 없는 키워드(뺀 장르의 것)는 지움
  const keywordKey = picked.genreIds.join(',')
  useEffect(() => {
    if (step !== 'keyword' || keywordResult?.key === keywordKey) return
    let ignore = false
    getGenreKeywords(picked.genreIds)
      .then((groups) => {
        if (ignore) return
        setKeywordResult({ key: keywordKey, groups, error: null })
        const all = groups.flatMap((g) => g.keywords)
        setPicked((prev) => ({ ...prev, keywords: prev.keywords.filter((k) => all.includes(k)) }))
      })
      .catch((err) => {
        if (!ignore) setKeywordResult({ key: keywordKey, groups: null, error: err })
      })
    return () => {
      ignore = true
    }
  }, [step, keywordKey, keywordResult, picked.genreIds])

  // 5/5 구 목록. 실패하면 토스트 (#92 리뷰 제안 2)
  useEffect(() => {
    if (step !== 'place' || districts.length > 0) return
    getDistricts()
      .then(setDistricts)
      .catch(() => showToast('구 목록을 불러오지 못했어요. 다시 들어와 주세요'))
  }, [step, districts.length, showToast])

  // 위치 받기: 서울 안이면 씀. 거부·실패·서울 밖이면 구 고르기로 바꾸고 안내
  const tryLocation = () => {
    setLocating(true)
    setLocationFailed(false)
    setDistrictName(null)
    locationTokenRef.current += 1
    const token = locationTokenRef.current
    getMyLocation()
      .then((loc) => {
        if (isInSeoul(loc)) {
          setLocation(loc)
          // 위치가 엉뚱하게 잡혔는지 알아챌 수 있게 구 이름도 (못 찾으면 원래 문구 그대로)
          getDistrictName(loc)
            .then((name) => {
              if (token === locationTokenRef.current) setDistrictName(name) // 늦게 온 앞 요청 답은 버림
            })
            .catch(() => {
              if (token === locationTokenRef.current) setDistrictName(null)
            })
        } else {
          setLocation(null)
          setLocationFailed(true)
          setPlaceMode('DISTRICT')
        }
      })
      .catch(() => {
        setLocation(null)
        setLocationFailed(true)
        setPlaceMode('DISTRICT')
      })
      .finally(() => setLocating(false))
  }

  const choosePlace = (mode) => {
    setPlaceMode(mode)
    if (mode === 'NEAR' && location == null) tryLocation() // 누를 때만 권한 물음
  }

  // 구 칸: 고르기 · [+ 구 추가하기](최대 3칸) · ✕ 지우기
  const changeDistrict = (index, code) => setPickedDistricts((list) => list.map((c, i) => (i === index ? code : c)))
  const addDistrict = () => setPickedDistricts((list) => (list.length < MAX_DISTRICTS ? [...list, ''] : list))
  const removeDistrict = (index) => setPickedDistricts((list) => list.filter((_, i) => i !== index))

  const stepIndex = STEPS.indexOf(step) // 0~4
  const goBack = () => {
    setOver(null)
    setStep(stepIndex <= 0 ? 'intro' : STEPS[stepIndex - 1])
  }
  const goNext = () => {
    setOver(null)
    const next = STEPS[stepIndex + 1]
    setStep(next)
    // 5/5에 들어갈 때 지난번 답이 '내 위치'면 바로 위치 받기 (이미 허용했으면 창 없이 바로 됨)
    // effect 안에서 하면 lint set-state-in-effect 경고 → 넘어가는 순간에 함
    if (next === 'place' && placeMode === 'NEAR' && location == null && !locating && !locationFailed) tryLocation()
  }

  // 단계마다 [다음]을 누를 수 있는 조건
  const canNext = {
    genre: picked.genreIds.length > 0,
    keyword: picked.keywords.length > 0,
    profile: picked.gender != null && picked.ageGroup != null,
    time: picked.days.length > 0 && picked.slots.length > 0,
    place:
      placeMode === 'NEAR'
        ? location != null && !locating
        : placeMode === 'DISTRICT'
          ? pickedDistricts.some((code) => code !== '') // 하나라도 골랐으면
          : true,
  }[step]

  // 5/5 → S10 로딩
  const submit = () => {
    saveWizardLocationChoice(placeMode)
    const chosenDistricts = [...new Set(pickedDistricts.filter(Boolean))] // 빈칸 빼고, 겹치면 하나만
    if (placeMode === 'DISTRICT') saveLastDistrict(chosenDistricts[0]) // S2·소장 시트와 같이 기억 (첫 칸)
    const genreNames = picked.genreIds.map((id) => genres?.find((g) => g.id === id)?.name).filter(Boolean)
    navigate('/recommend/loading', {
      state: {
        // AI-02 요청 값 그대로
        request: {
          genreIds: picked.genreIds,
          keywords: picked.keywords,
          gender: picked.gender,
          ageGroup: picked.ageGroup,
        },
        // LIB-04 갈 수 있는 도서관 + 소장 시트 배지용 (상관없음이면 전부)
        visit: {
          days: picked.days.includes(ANY) ? ALL_DAYS : picked.days,
          slots: picked.slots.includes(ANY) ? ALL_SLOTS : picked.slots,
          location: placeMode === 'NEAR' ? location : null,
          districts: placeMode === 'DISTRICT' ? chosenDistricts : [],
          anyPlace: placeMode === 'ANY', // true면 결과에서 '갈 수 있는 도서관' 칸 없이 책만
        },
        // S10-2 조건 태그용 이름 ('선택 안 함'은 안 보임, 노출 정책 S10-2)
        tags: [
          ...genreNames,
          ...picked.keywords,
          GENDERS.find((g) => g.value === picked.gender && g.value !== 'NONE')?.label,
          AGES.find((a) => a.value === picked.ageGroup && a.value !== 'NONE')?.label,
        ].filter(Boolean),
      },
    })
  }

  // ── S9-0 추천 시작 ──
  if (step === 'intro') {
    // 표지: 그림이 화면(하단 탭 위) 전체, 왼쪽 위 제목 + 아래 가운데 [추천 받기] (12/3 승은: 현판 대신 일러스트)
    // 그림이 폰보다 조금 넓으면 오른쪽 책장 끝을 조금 자름 → 왼쪽 위 캘리 제목이 안 잘리게 (object-[15%_50%])
    const cover = COVERS[coverSlot]
    return (
      <section
        className={`relative h-[calc(100dvh-3.5rem)] min-h-[560px] overflow-hidden transition-opacity duration-500 ease-out ${
          coverLeaving ? 'pointer-events-none opacity-0' : 'opacity-100'
        }`}
      >
        <img src={cover.src} alt="" className="absolute inset-0 h-full w-full object-cover object-[15%_50%]" />
        {/* 제목 캘리 '호롱이의 책추천'은 표지 그림에 같이 그려 넣음 (12/3 승은 배치, 청사초롱 왼쪽·기울여서)
            → 화면 크기가 달라도 그림과 같이 움직임. 화면 읽기용 제목만 따로 */}
        <h1 className="sr-only">호롱이의 책추천</h1>
        {/* 아래 가운데: [추천 받기] 하나만. 빨간 도장 모양·작게 (12/3 승은: 남색은 밤 그림에 묻힘) */}
        <div className="absolute inset-x-0 bottom-0 flex justify-center px-6 pb-10">
          {me === undefined ? null : me ? (
            <button
              type="button"
              onClick={leaveCover}
              className="h-11 rounded-[3px] bg-[#A8352A] px-10 font-['Gowun_Batang'] text-base font-bold text-[#FFF8EE] shadow-[inset_0_0_0_1px_#8C2A20,inset_0_0_0_3px_#A8352A,inset_0_0_0_4px_rgba(255,248,238,0.5)]"
            >
              추천 받기
            </button>
          ) : (
            // 비회원: 로그인 → 다시 S9-0 (노출 정책 S9-0)
            <button
              type="button"
              onClick={() => navigate('/login', { state: { from: '/recommend' } })}
              className="h-11 rounded-[3px] bg-[#A8352A] px-10 font-['Gowun_Batang'] text-base font-bold text-[#FFF8EE] shadow-[inset_0_0_0_1px_#8C2A20,inset_0_0_0_3px_#A8352A,inset_0_0_0_4px_rgba(255,248,238,0.5)]"
            >
              로그인하고 추천 받기
            </button>
          )}
        </div>
      </section>
    )
  }
  // ── 단계별 본문 ──
  const renderStep = () => {
    if (step === 'genre') {
      if (genreError) {
        return (
          <EmptyState
            message={genreError.message}
            actionLabel="다시 시도"
            onAction={() => {
              setGenreError(null)
              setGenreTry((n) => n + 1)
            }}
          />
        )
      }
      if (!genres) return <Skeleton className="h-24 w-full" />
      return (
        <>
          <HorongiAsk hint={<>최대 {MAX_GENRES}개까지 골라 주세요</>}>어떤 장르를 좋아해요?</HorongiAsk>
          {/* 장르 12개 = 3칸씩 4줄 격자, 칸 폭 똑같이 (12/3 승은: 마지막 줄에 하나만 남는 게 어색) */}
          <div className="grid grid-cols-3 gap-x-2 gap-y-3">
            {genres.map((g) => (
              <Chip
                // #121: 관리자가 장르 이름을 20자까지 넣을 수 있음 → 긴 이름(7자 이상)은 두 줄로 줄바꿈, 칸 밖으로 안 나가게
                className={
                  g.name.length > 6
                    ? 'h-auto! min-h-10 w-full px-1! py-1 text-[13px]! leading-tight whitespace-normal! break-keep'
                    : 'h-10! w-full px-1! text-[14px]!'
                }
                key={g.id}
                on={picked.genreIds.includes(g.id)}
                onClick={() => {
                  const { next, over: isOver } = toggleLimited(picked.genreIds, g.id, MAX_GENRES)
                  update({ genreIds: next })
                  setOver(isOver ? 'genre' : null)
                }}
              >
                {g.name}
              </Chip>
            ))}
          </div>
          <LimitNote show={over === 'genre'} max={MAX_GENRES} />
        </>
      )
    }

    if (step === 'keyword') {
      const current = keywordResult?.key === keywordKey ? keywordResult : null
      if (!current) return <Skeleton className="h-32 w-full" />
      // 실패: 안내 + [다시 시도]. 결과를 비우면 이름표가 안 맞아서 effect가 다시 돎 (#92 리뷰 제안 1)
      if (current.error) {
        return <EmptyState message={current.error.message} actionLabel="다시 시도" onAction={() => setKeywordResult(null)} />
      }
      // 같은 키워드가 여러 장르에 있으면(예: 소설·과학의 '우주') 양쪽 다 보여 줌 (11/27, 11/25 숨기기 대체)
      // 키워드는 장르와 짝 없이 한 줄로 보내서(AI-02) 같은 칩 → 어느 쪽을 눌러도 둘 다 켜지고 1개로 셈
      const groups = current.groups.filter((group) => group.keywords.length > 0)
      return (
        <>
          <HorongiAsk hint={<>최대 {MAX_KEYWORDS}개까지 골라 주세요</>}>요즘 끌리는 키워드는요?</HorongiAsk>
          {groups.map((group) => (
            <div key={group.genreId} className="mt-2 flex flex-col gap-2.5">
              <p className="font-['Gowun_Batang'] text-xs font-bold text-[#8B6B4A]">{group.genreName}</p>
              <div className="flex flex-wrap gap-x-2.5 gap-y-3">
                {group.keywords.map((k) => (
                  <Chip className="h-10! max-w-full truncate px-4! text-[15px]!" // #121: 칩 글자 30자까지 → 넘치면 말줄임
                    key={k}
                    on={picked.keywords.includes(k)}
                    onClick={() => {
                      const { next, over: isOver } = toggleLimited(picked.keywords, k, MAX_KEYWORDS)
                      update({ keywords: next })
                      setOver(isOver ? 'keyword' : null)
                    }}
                  >
                    {k}
                  </Chip>
                ))}
              </div>
            </div>
          ))}
          <LimitNote show={over === 'keyword'} max={MAX_KEYWORDS} />
        </>
      )
    }

    if (step === 'profile') {
      return (
        <>
          <HorongiAsk hint={<>다른 사람 책을 골라도 돼요. 고른 값은 저장하지 않아요</>}>누구를 위한 책인가요?</HorongiAsk>
          <p className="mt-4 font-['Gowun_Batang'] text-sm font-bold text-[#4A3424]">성별</p>
          <div className="flex flex-wrap gap-x-2.5 gap-y-3">
            {GENDERS.map((g) => (
              <Chip className="h-10! px-4! text-[15px]!" key={g.value} on={picked.gender === g.value} onClick={() => update({ gender: g.value })}>
                {g.label}
              </Chip>
            ))}
          </div>
          <p className="mt-4 font-['Gowun_Batang'] text-sm font-bold text-[#4A3424]">연령대</p>
          {/* 두 줄로 나눔: 10~40대 / 50대 이상·선택 안 함 (12/3 승은: '선택 안 함'만 혼자 남는 게 어색) */}
          <div className="flex flex-col gap-3">
            {[AGES.slice(0, 4), AGES.slice(4)].map((row) => (
              <div key={row[0].value} className="flex flex-wrap gap-x-2.5 gap-y-3">
                {row.map((a) => (
                  <Chip className="h-10! px-4! text-[15px]!" key={a.value} on={picked.ageGroup === a.value} onClick={() => update({ ageGroup: a.value })}>
                    {a.label}
                  </Chip>
                ))}
              </div>
            ))}
          </div>
        </>
      )
    }

    if (step === 'time') {
      return (
        <>
          <HorongiAsk hint={<>여러 개 골라도 돼요</>}>언제 도서관에 갈 수 있어요?</HorongiAsk>
          <p className="mt-4 font-['Gowun_Batang'] text-sm font-bold text-[#4A3424]">요일</p>
          <div className="flex flex-wrap gap-x-2.5 gap-y-3">
            {DAYS.map((d) => (
              <Chip className="h-10! px-4! text-[15px]!" key={d.value} on={picked.days.includes(d.value)} onClick={() => update({ days: toggleWithAny(picked.days, d.value) })}>
                {d.label}
              </Chip>
            ))}
          </div>
          <p className="mt-4 font-['Gowun_Batang'] text-sm font-bold text-[#4A3424]">시간대</p>
          <div className="flex flex-wrap gap-x-2.5 gap-y-3">
            {SLOTS.map((s) => (
              <Chip className="h-10! px-4! text-[15px]!" key={s.value} on={picked.slots.includes(s.value)} onClick={() => update({ slots: toggleWithAny(picked.slots, s.value) })}>
                {s.label}
              </Chip>
            ))}
          </div>
          <p className="text-xs text-[#9E9E9E]">오전 9~12시 · 오후 12~18시 · 저녁 18~21시</p>
        </>
      )
    }

    // step === 'place' (5/5 어디서)
    const districtOptions = [
      { value: '', label: '구 고르기' },
      ...districts.map((d) => ({ value: d.code, label: d.name })),
    ]
    return (
      <>
        <HorongiAsk hint={<>고른 시간에 열려 있는 도서관을 같이 찾아 드려요</>}>어느 쪽 도서관이 좋아요?</HorongiAsk>
        <div role="radiogroup" className="mt-2 flex flex-col gap-3">
          <PlaceOption
            selected={placeMode === 'NEAR'}
            onSelect={() => choosePlace('NEAR')}
            extra={
              <p className="flex items-center gap-1 pl-8 font-['Gowun_Dodum'] text-xs text-[#8B6B4A]">
                <MapPin size={12} aria-hidden="true" />
                {locating
                  ? '위치 찾는 중…'
                  : location
                    ? districtName
                      ? `현재 위치: ${districtName} · 가까운 도서관으로 찾아요`
                      : '내 위치에서 가까운 도서관으로 찾아요'
                    : ''}
              </p>
            }
          >
            내 위치 근처
          </PlaceOption>
          <PlaceOption
            selected={placeMode === 'DISTRICT'}
            onSelect={() => choosePlace('DISTRICT')}
            extra={
              <div className="flex flex-col gap-2 pl-8">
                {locationFailed && <p className="text-xs text-[#C62828]">위치를 쓸 수 없어요. 구를 골라 주세요</p>}
                {pickedDistricts.map((code, index) => {
                  // 다른 칸에서 고른 구는 이 칸 목록에서 뺌
                  const taken = pickedDistricts.filter((c, i) => i !== index && c)
                  const options = districtOptions.filter((o) => !taken.includes(o.value))
                  return (
                    <div key={index} className="flex items-center gap-2">
                      <Dropdown
                        label={`구 ${index + 1}`}
                        value={code}
                        options={options}
                        onChange={(value) => changeDistrict(index, value)}
                      />
                      {index > 0 && (
                        <button
                          type="button"
                          onClick={() => removeDistrict(index)}
                          aria-label={`구 ${index + 1} 지우기`}
                          className="flex h-9 w-9 shrink-0 items-center justify-center text-[#8B6B4A]"
                        >
                          <X size={18} aria-hidden="true" />
                        </button>
                      )}
                    </div>
                  )
                })}
                {pickedDistricts.length < MAX_DISTRICTS && (
                  <button
                    type="button"
                    onClick={addDistrict}
                    className="self-start rounded-[3px] border border-dashed border-[#B9A88F] px-3 py-1.5 font-['Gowun_Batang'] text-sm text-[#8B6B4A]"
                  >
                    + 구 추가하기
                  </button>
                )}
              </div>
            }
          >
            구 고르기
          </PlaceOption>
          <PlaceOption selected={placeMode === 'ANY'} onSelect={() => choosePlace('ANY')}>
            상관없음 <span className="font-['Gowun_Dodum'] text-xs font-normal text-[#8B6B4A]">(책만 추천받기)</span>
          </PlaceOption>
        </div>
      </>
    )
  }

  const isLast = step === 'place'

  return (
    <div className="flex min-h-[80vh] flex-col">
      {/* 위: ← 이전 단계 · n/5 · ✕ 그만두기 */}
      <header className="relative flex h-14 items-center justify-between border-b border-[#EEEEEE] px-2">
        <GiwaStrip size={56} className="absolute inset-x-0 top-1/2 -translate-y-1/2" />
        {/* [이전]은 아래 [다음] 옆으로 (#96 리뷰, 원래 SB) → 여기는 자리만 맞춤 */}
        <span className="h-11 w-11" aria-hidden="true" />
        {/* 현판 (12/1 승은). 몇 번째 질문인지는 현판 안에 작게 */}
        <Signboard>
          추천 받기
          <span className="ml-1.5 text-xs font-normal opacity-80">
            {stepIndex + 1}/{STEPS.length}
          </span>
        </Signboard>
        <button type="button" onClick={() => setExitOpen(true)} aria-label="추천 그만두기" className="relative flex h-11 w-11 items-center justify-center text-[#FFF8EE] drop-shadow-[0_1px_1px_rgba(0,0,0,0.5)]">
          <X size={22} aria-hidden="true" />
        </button>
      </header>
      {/* 진행 막대: 현판이 헤더 바닥까지 내려와서 조금 띄우고 굵게 (12/3 승은: 잘 안 보임) */}
      <div className="mx-4 mt-3 h-1.5 overflow-hidden rounded-full bg-[#E5DCCD]">
        <div className="h-full rounded-full bg-[#A8352A] transition-all" style={{ width: `${((stepIndex + 1) / STEPS.length) * 100}%` }} />
      </div>

      {/* 12/3 승은: 칩이 위로 몰려 보여서 위 여백·칸 사이·칩 크기를 키움 */}
      <div className="flex flex-1 flex-col gap-5 px-4 pt-7 pb-4">{renderStep()}</div>
      <div className="flex gap-2 p-4">
        <button
          type="button"
          onClick={goBack}
          className="h-12 w-28 shrink-0 rounded-xl border border-[#D9D9D9] bg-white text-base font-bold text-[#212121]"
        >
          이전
        </button>
        <button
          type="button"
          onClick={isLast ? submit : goNext}
          disabled={!canNext}
          className="h-12 flex-1 rounded-xl bg-primary text-base font-bold text-white disabled:bg-[#BDBDBD]"
        >
          {isLast ? '추천 받기' : '다음'}
        </button>
      </div>

      {/* 문구표 추천: 마법사 닫기 */}
      <Popup
        open={exitOpen}
        message={'추천 받기를 그만둘까요?\n고른 내용은 저장되지 않아요'}
        cancelLabel="계속하기"
        confirmLabel="그만두기"
        onCancel={() => setExitOpen(false)}
        onConfirm={() => navigate('/')}
      />
    </div>
  )
}
