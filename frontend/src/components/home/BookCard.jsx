import { Link } from 'react-router-dom'
import RankBadge from '../common/RankBadge'

// 책 한 권: 표지 + 순위·제목 + 저자. 누르면 S12 책 상세
// medal = 이달의 인기 탭일 때만 1~3위 금·은·동 (11/25)
export default function BookCard({ rank, book, medal = false }) {
  return (
    <Link to={`/books/${book.isbn}`} className="flex flex-col gap-1">
      {/* TODO(디자인): 회색 상자를 진짜 표지 이미지로 */}
      <div className="h-36 w-full rounded-lg bg-[#eeeeee]" />
      <p className="flex min-w-0 items-center gap-1.5 text-sm font-bold text-[#212121]">
        <RankBadge rank={rank} medal={medal} size={20} />
        <span className="truncate">{book.title}</span>
      </p>
      <p className="truncate text-xs text-[#616161]">{book.author}</p>
    </Link>
  )
}
