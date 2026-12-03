// 기와 줄: 그림 한 마디를 가로로 반복해서 화면 끝까지 깔아요 (8.8)
// pointer-events-none: 꾸밈 그림이라 클릭을 막지 않게 (헤더 버튼이 기와 위에 있어도 눌리게, #115 수빈 리뷰)
// size = 화면 높이(px). 홈 히어로 위 40, 현판 헤더 56(헤더 높이와 같음) (12/1 승은)
export default function GiwaStrip({ size = 40, className = '' }) {
  return (
    <div
      aria-hidden="true"
      className={`pointer-events-none bg-[url('/brand/giwa.webp')] bg-repeat-x ${className}`}
      style={{ height: size, backgroundSize: `auto ${size}px` }}
    />
  );
}
