// 외부 API(정보나루 등)가 주는 HTML 기호(&lt; &gt; &amp; &quot; &#39; …)를 보통 글자로 풀기
// 예: "&lt;급류&gt;" → "<급류>". <br> 같은 태그가 섞여 와도 글자만 남김 (11/25)
// DOMParser로 읽고 textContent(글자)만 꺼냄 → 화면엔 여전히 '글자'로만 넣으니 스크립트는 실행 안 됨
export function decodeHtmlText(text) {
  if (!text) return text
  if (!text.includes('&') && !text.includes('<')) return text // 풀 게 없으면 그대로 (빠르게)
  const doc = new DOMParser().parseFromString(text, 'text/html')
  return doc.documentElement.textContent
}
