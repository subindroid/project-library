import { Link } from 'react-router-dom'
import { Megaphone } from 'lucide-react'

// S1 홈 공지 한 줄 = 최신 공지. 누르면 S16에서 그 공지가 펼쳐진 채로 (?open=번호)
// 공지가 없으면(null) 칸을 숨김
export default function NoticeBanner({ notice }) {
  if (!notice) return null

  return (
    <Link
      to={`/notices?open=${notice.id}`}
      className="flex items-center gap-1.5 rounded-[3px] border border-[#B9A88F] bg-[#FFFDF8] px-4 py-3 font-['Gowun_Batang'] text-sm text-[#4A3424]"
    >
      <Megaphone size={16} className="shrink-0 text-[#8B6B4A]" aria-hidden="true" />
      <span className="truncate">공지 · {notice.title} ›</span>
    </Link>
  )
}
