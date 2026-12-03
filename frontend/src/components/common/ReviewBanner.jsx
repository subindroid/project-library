// '서로의 책 이야기' 제목 띠 (12/3 승은 그림 832×160). 홈 S1 리뷰 칸 · 책 상세 S12 리뷰 칸
// framed = 액자 버전(책 상세), 아니면 포스트잇만(홈, 12/3 승은)
const FRAMED = '/brand/review-banner.webp'
const PLAIN = '/brand/review-banner-plain.webp'

export default function ReviewBanner({ as: Heading = 'h2', framed = false }) {
  return (
    <div
      className="flex aspect-[832/160] items-center justify-center bg-contain bg-center bg-no-repeat"
      style={{ backgroundImage: `url(${framed ? FRAMED : PLAIN})` }}
    >
      <Heading className="font-['Gowun_Batang'] text-[17px] font-bold tracking-[0.06em] text-[#4A3424]">서로의 책 이야기</Heading>
    </div>
  )
}
