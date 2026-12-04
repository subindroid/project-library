// S10-1 호롱이 이야기 (SB: 장면 하나 = 그림 + 문장. 11/12 확정 문장 10개)
// 12/2 승은: 그림 작업을 줄이려고 두 문장씩 묶어 5장면으로 (문장은 그대로, 순서대로 둘씩)
// image = 장면 그림 (832×624, 승은 그림, 12/4 다섯 장 다 들어옴). null이면 호롱이 기본 그림
// 고르는 규칙 (SB S10-1): 지난번 k장면까지 봤으면 k+1 / 다 봤으면 랜덤(직전 장면은 연속 X)
//                         기록 없음(처음·시크릿) → 1장면 / 저장소 오류 → 랜덤
export const HORONGI_STORIES = [
  {
    lines: [
      '옛날 옛적, 가난한 선비의 방에 호롱불 하나가 살고 있었어요.',
      '호롱불은 밤마다 책을 읽는 선비를 말없이 지켜보았답니다.',
    ],
    image: '/story/story-1.webp',
  },
  {
    lines: [
      '넉넉지 않은 형편에도 호롱불은 한 줄이라도 더 빛을 건네고 싶었어요.',
      "밤을 밝히고 싶은 간절한 마음은 마침내 따뜻한 정령 '호롱이'로 피어났어요.",
    ],
    image: '/story/story-2.webp',
  },
  {
    lines: [
      '호롱이는 그 뒤로도 오래오래 선비의 밤을 밝혀 주었어요.',
      '세월이 흘러 홀로 남은 호롱이는 길가에서 낡은 책 한 권을 발견했어요.',
    ],
    image: '/story/story-3.webp',
  },
  {
    lines: [
      '반가운 마음에 책을 펼쳐 보려는데… 작은 불꽃이 책장을 태우고 말았어요.',
      '"내가 만지면 또 망가질 거야." 그날 이후 호롱이는 책을 만지지 않기로 했어요.',
    ],
    image: '/story/story-4.webp',
  },
  {
    lines: [
      '"직접 읽을 수는 없지만, 책을 펼치는 당신의 곁은 언제나 따뜻하게 비춰 줄게요."',
      '오늘도 호롱이는 책을 펼친 당신의 곁에서 조용히 빛을 밝히고 있어요.',
    ],
    image: '/story/story-5.webp',
  },
]

// 기기에 남기는 것: { last: 마지막으로 본 장면(0부터), allSeen: 다 봤나 }
// 이름을 바꿈(…V2): 10편 시절 기록(last가 5~9)이 남아 있어도 5장면 기준으로 처음부터 (12/2)
const STORY_KEY = 'horongiStoryLastV2'

// 0 ~ count-1 중에서 prev만 빼고 하나 (prev가 -1이면 아무거나)
function randomExcept(prev, count) {
  if (count <= 1) return 0
  let index = Math.floor(Math.random() * (count - 1))
  if (prev >= 0 && index >= prev) index += 1 // prev 자리를 건너뜀
  return index
}

// 이번에 볼 편 번호만 고름 (기기에 안 적음 → useState 초기값에서 불러도 안전)
export function pickStoryIndex() {
  const count = HORONGI_STORIES.length
  try {
    const saved = JSON.parse(localStorage.getItem(STORY_KEY)) // 없으면 null
    if (!saved) return 0 // 처음 → 1편
    if (!saved.allSeen && saved.last + 1 < count) return saved.last + 1 // 다음 편
    return randomExcept(saved.last, count) // 다 봤으면 랜덤, 직전 편은 빼고
  } catch {
    return randomExcept(-1, count) // 저장소를 못 쓰거나 글자가 깨졌으면 랜덤
  }
}

// 이 편을 봤다고 기기에 적음 (같은 값으로 여러 번 불러도 결과 같음)
export function markStorySeen(index) {
  const count = HORONGI_STORIES.length
  try {
    const saved = JSON.parse(localStorage.getItem(STORY_KEY))
    const allSeen = Boolean(saved?.allSeen) || index === count - 1
    localStorage.setItem(STORY_KEY, JSON.stringify({ last: index, allSeen }))
  } catch {
    // 저장 못 해도 화면은 그대로
  }
}

// 새로고침해도 같은 장면 (12/3): 이 탭에서 같은 추천 화면(주소 기록 한 칸 = location.key)이면 아까 고른 장면을 다시 씀
// sessionStorage = 탭을 닫으면 사라짐. 다른 추천을 시작하면 key가 달라서 다음 장면으로
const STORY_FOR_KEY = 'horongiStoryFor'
export const STORY_PREVIEW_KEY = 'horongiStoryPreview' // 개발 중 장면 미리 보기 (아래 storyIndexFor)
export function storyIndexFor(pageKey) {
  // 개발 중에만: 주소에 ?story=3 을 붙여 추천 표지로 들어오면 다음 추천에서 3번 장면 (그림 확인용, 배포 화면엔 없음)
  if (import.meta.env.DEV) {
    const preview = Number(sessionStorage.getItem(STORY_PREVIEW_KEY))
    if (preview >= 1 && preview <= HORONGI_STORIES.length) {
      sessionStorage.removeItem(STORY_PREVIEW_KEY)
      sessionStorage.setItem(STORY_FOR_KEY, JSON.stringify({ pageKey, index: preview - 1 }))
      return preview - 1
    }
  }
  try {
    const saved = JSON.parse(sessionStorage.getItem(STORY_FOR_KEY))
    if (saved?.pageKey === pageKey && Number.isInteger(saved.index) && saved.index < HORONGI_STORIES.length) {
      return saved.index
    }
  } catch {
    // 못 읽으면 새로 고름
  }
  const index = pickStoryIndex()
  try {
    sessionStorage.setItem(STORY_FOR_KEY, JSON.stringify({ pageKey, index }))
  } catch {
    // 못 쓰면 새로고침 때 다음 장면이 나올 뿐
  }
  return index
}
