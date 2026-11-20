import { Link } from 'react-router-dom'
import { Megaphone } from 'lucide-react'

// S1 홈 공지 한 줄. 누르면 S16 공지사항. 공지가 없으면 칸을 숨김
export default function NoticeBanner({ title }) {
  if (!title) return null

  return (
    <Link
      to="/notices"
      className="flex items-center gap-1.5 rounded-xl border border-[#d9d9d9] bg-white px-4 py-3 text-sm text-[#212121]"
    >
      <Megaphone size={16} className="shrink-0 text-[#616161]" aria-hidden="true" />
      <span className="truncate">공지 · {title} ›</span>
    </Link>
  )
}
