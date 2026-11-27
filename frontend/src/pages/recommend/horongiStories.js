// S10-1 호롱이 이야기 (SB: 장면 하나 = 그림 + 문장, 총 10편)
// 지난번에 k편까지 봤으면 k+1편, 다 봤으면 처음부터. 그림은 8.8 디자인 때
// TODO(승은): 나머지 이야기 문장 채우기 (지금은 SB에 있던 1편만)
export const HORONGI_STORIES = [
  "밤을 밝히고 싶은 간절한 마음이 마침내 따뜻한 정령 '호롱이'로 피어났어요.",
]

const STORY_KEY = 'horongiStoryNext'

// 이번에 볼 편 번호를 꺼내고, 다음 번호를 적어 둠 (한 추천에 한 번만 부름)
export function takeStoryIndex() {
  let index = 0
  try {
    index = Number(localStorage.getItem(STORY_KEY)) || 0
    localStorage.setItem(STORY_KEY, String((index + 1) % HORONGI_STORIES.length))
  } catch {
    index = 0
  }
  return index % HORONGI_STORIES.length
}
