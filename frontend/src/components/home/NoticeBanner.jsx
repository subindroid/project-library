import { Link } from 'react-router-dom'
import { Megaphone } from 'lucide-react'

// S1 홈 공지 한 줄 = 최신 공지. 누르면 S16에서 그 공지가 펼쳐진 채로 (?open=번호)
// 공지가 없으면(null) 칸을 숨김
export default function NoticeBanner({ notice }) {
  if (!notice) return null

  return (
    <Link
      to={`/notices?open=${notice.id}`}
      className="flex items-center gap-1.5 rounded-xl border border-[#d9d9d9] bg-white px-4 py-3 text-sm text-[#212121]"
    >
      <Megaphone size={16} className="shrink-0 text-[#616161]" aria-hidden="true" />
      <span className="truncate">공지 · {notice.title} ›</span>
    </Link>
  )
}
