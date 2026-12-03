// 현판 (8.8, 12/1 승은): 큰 구역 제목을 나무 현판 안에 흰 글씨로 (S2 · S4 · S8 · 홈 책 칸)
// 글자는 코드 (화면 읽기도 읽음, 그림 한 장으로 모든 제목, 퀴즈 3)
// as = 어떤 제목 태그로 그릴지 (화면 제목 h1, 홈 칸 제목 h2, 퀴즈 4)
// 그림(320×88, 양 끝 48px 장식 + 가운데 나무 결)이 오면 IMAGE만 채우면 됨
//   → border-image: 양 끝은 그대로, 가운데만 제목 길이만큼 늘어남 (퀴즈 2)
// 그림 오기 전엔 진한 나무색 판으로 자리만
const IMAGE = '/brand/signboard.webp' // 12/1 승은 그림 (붉은 테두리 + 단청 모서리, 가운데 진한 갈색)

// translate-y-[6px]: 헤더(56) 안에서 아래로 붙여서, 현판 밑으로 기와가 안 보이게 (12/3 승은. 기와 56px = 헤더 높이)
export default function Signboard({ as: Tag = 'h1', className = '', children }) {
  const style = IMAGE
    ? {
        borderStyle: 'solid',
        borderWidth: '0 24px', // 화면에서 양 끝 장식 폭 (그림 48px의 절반 = 2배로 그렸으니까)
        borderImage: `url(${IMAGE}) 0 48 fill / 0 24px stretch`,
      }
    : { background: '#5B3A26', borderRadius: 4, boxShadow: 'inset 0 0 0 2px #3E2718' }

  return (
    <Tag
      className={`relative inline-flex h-11 translate-y-[6px] items-center px-5 font-['Gowun_Batang'] text-[17px] font-bold tracking-[0.18em] whitespace-nowrap text-[#FFF8EE] ${className}`}
      style={style}
    >
      {children}
    </Tag>
  )
}
