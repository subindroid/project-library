// 기와 줄: 그림 한 마디를 가로로 반복해서 화면 끝까지 깔아요 (8.8)
// size = 화면 높이(px). 홈 히어로 위 40, 현판 헤더 43 (12/1 승은)
export default function GiwaStrip({ size = 40, className = '' }) {
  return (
    <div
      aria-hidden="true"
      className={`bg-[url('/brand/giwa.webp')] bg-repeat-x ${className}`}
      style={{ height: size, backgroundSize: `auto ${size}px` }}
    />
  );
}
