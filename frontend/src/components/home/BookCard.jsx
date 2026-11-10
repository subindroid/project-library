import { Link } from 'react-router-dom'

// 책 한 권: 표지 + 순위·제목 + 저자. 누르면 S12 책 상세
export default function BookCard({ rank, book }) {
  return (
    <Link to={`/books/${book.isbn}`} className="flex flex-col gap-1">
      {/* TODO(디자인): 회색 상자를 진짜 표지 이미지로 */}
      <div className="h-36 w-full rounded-lg bg-[#eeeeee]" />
      <p className="truncate text-sm font-bold text-[#212121]">
        {rank}. {book.title}
      </p>
      <p className="truncate text-xs text-[#616161]">{book.author}</p>
    </Link>
  )
}
