// S10-1 호롱이 이야기 (SB: 장면 하나 = 그림 + 문장, 총 10편, 11/12 확정 문장)
// 고르는 규칙 (SB S10-1): 지난번 k편까지 봤으면 k+1편 / 10편 다 봤으면 랜덤(직전 편은 연속 X)
//                         기록 없음(처음·시크릿) → 1편 / 저장소 오류 → 랜덤
// 그림은 8.8 디자인 때
export const HORONGI_STORIES = [
  '옛날 옛적, 가난한 선비의 방에 호롱불 하나가 살고 있었어요.',
  '호롱불은 밤마다 책을 읽는 선비를 말없이 지켜보았답니다.',
  '넉넉지 않은 형편에도 호롱불은 한 줄이라도 더 빛을 건네고 싶었어요.',
  "밤을 밝히고 싶은 간절한 마음은 마침내 따뜻한 정령 '호롱이'로 피어났어요.",
  '호롱이는 그 뒤로도 오래오래 선비의 밤을 밝혀 주었어요.',
  '세월이 흘러 홀로 남은 호롱이는 길가에서 낡은 책 한 권을 발견했어요.',
  '반가운 마음에 책을 펼쳐 보려는데… 작은 불꽃이 책장을 태우고 말았어요.',
  '"내가 만지면 또 망가질 거야." 그날 이후 호롱이는 책을 만지지 않기로 했어요.',
  '"직접 읽을 수는 없지만, 책을 펼치는 당신의 곁은 언제나 따뜻하게 비춰 줄게요."',
  '오늘도 호롱이는 책을 펼친 당신의 곁에서 조용히 빛을 밝히고 있어요.',
]

// 기기에 남기는 것: { last: 마지막으로 본 편(0부터), allSeen: 10편 다 봤나 }
const STORY_KEY = 'horongiStoryLast'

// 0 ~ count-1 중에서 prev만 빼고 하나 (prev가 -1이면 아무거나)
function randomExcept(prev, count) {
  if (count <= 1) return 0
  let index = Math.floor(Math.random() * (count - 1))
  if (prev >= 0 && index >= prev) index += 1 // prev 자리를 건너뜀
  return index
}

// 이번에 볼 편 번호를 고르고 기기에 적어 둠 (한 추천에 한 번만 부름, 열자마자 읽음 처리)
export function takeStoryIndex() {
  const count = HORONGI_STORIES.length
  try {
    const saved = JSON.parse(localStorage.getItem(STORY_KEY)) // 없으면 null
    let index
    if (!saved) {
      index = 0 // 처음 → 1편
    } else if (!saved.allSeen && saved.last + 1 < count) {
      index = saved.last + 1 // 다음 편
    } else {
      index = randomExcept(saved.last, count) // 다 봤으면 랜덤, 직전 편은 빼고
    }
    const allSeen = Boolean(saved?.allSeen) || index === count - 1
    localStorage.setItem(STORY_KEY, JSON.stringify({ last: index, allSeen }))
    return index
  } catch {
    return randomExcept(-1, count) // 저장소를 못 쓰거나 글자가 깨졌으면 랜덤
  }
}
