import { Link } from 'react-router-dom'

// S1 홈 공지 한 줄 = 최신 공지. 누르면 S16에서 그 공지가 펼쳐진 채로 (?open=번호)
// 공지가 없으면(null) 칸을 숨김
export default function NoticeBanner({ notice }) {
  if (!notice) return null

  return (
    <Link
      to={`/notices?open=${notice.id}`}
      className="flex items-center gap-2 rounded-[3px] border border-[#B9A88F] bg-[#FFFDF8] px-4 py-3 font-['Gowun_Batang'] text-sm text-[#4A3424]"
    >
      {/* 12/3 승은 그림 (128×128) */}
      <img src="/brand/megaphone.webp" alt="" className="h-6 w-6 shrink-0" />
      <span className="truncate">공지 · {notice.title} ›</span>
    </Link>
  )
}
