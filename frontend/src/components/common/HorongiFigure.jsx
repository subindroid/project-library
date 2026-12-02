// 호롱이 그림 (12/3 승은 그림 512×512 세 표정). 세 장이 같은 크기·같은 자리라 표정만 바뀌어 보임
// mood = default(기본) | happy(기쁜: 가입 완료·성공) | sad(우는: 빈 결과·오류·실패)
// gray = 불 꺼진 느낌 (예전 실패 화면용, 지금은 sad를 씀)
const SRC = {
  default: '/horongi/default.webp',
  happy: '/horongi/happy.webp',
  sad: '/horongi/sad.webp',
}

export default function HorongiFigure({ size = 120, mood = 'default', gray = false }) {
  return (
    <img
      src={SRC[mood] ?? SRC.default}
      alt=""
      aria-hidden="true"
      className={`block shrink-0 object-contain ${gray ? 'grayscale' : ''}`}
      style={{ width: size, height: size }}
    />
  )
}
