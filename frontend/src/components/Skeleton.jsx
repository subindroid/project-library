// 공통 스켈레톤 (로딩 0.5초 넘으면 글자 대신 보이는 회색 상자, 문구표 공통)
export default function Skeleton({ className = '' }) {
  return <div className={`animate-pulse rounded-md bg-[#eeeeee] ${className}`} />
}
