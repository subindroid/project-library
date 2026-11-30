// 호롱이 그림 (홈 히어로와 같은 조각 4장 겹치기). gray = 불 꺼진 호롱이 (실패 화면)
// 진짜 장면 그림(우는 호롱이 등)은 8.8 디자인 때 바꿈
const LAYERS = ['out', 'inn', 'face', 'eye']

export default function HorongiFigure({ size = 120, gray = false }) {
  return (
    <div className="relative shrink-0" style={{ width: size, height: size * (430 / 360) }} aria-hidden="true">
      {LAYERS.map((part) => (
        <img
          key={part}
          src={`/hero/horongi/${part}.webp`}
          alt=""
          className={`absolute inset-0 h-full w-full object-contain ${gray ? 'grayscale' : ''}`}
        />
      ))}
    </div>
  )
}
