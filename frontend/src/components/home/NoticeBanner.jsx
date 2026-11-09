import { Link } from 'react-router-dom'

// S1 홈 공지 한 줄. 누르면 S16 공지사항. 공지가 없으면 칸을 숨김
export default function NoticeBanner({ title }) {
  if (!title) return null

  return (
    <Link
      to="/notices"
      className="block rounded-xl border border-[#d9d9d9] bg-[#f5f5f5] px-4 py-3 text-sm text-[#212121]"
    >
      📢 공지 · {title} ›
    </Link>
  )
}
