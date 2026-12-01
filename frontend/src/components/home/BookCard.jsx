import { Link } from 'react-router-dom'
import RankBadge from '../common/RankBadge'
import BookCover from '../common/BookCover'

// 책 한 권: 표지 + 순위·제목 + 저자. 누르면 S12 책 상세
// medal = 이달의 인기 탭일 때만 1~3위 빨간 도장 (11/25 → 12/1 밤 도장으로)
// 액자 밑 '작품 설명표'처럼: 도장 + 제목(고운바탕 굵게) / 저자(고운돋움, 연갈색) (12/1 밤 승은)
export default function BookCard({ rank, book, medal = false, tied = false }) {
  return (
    <Link to={`/books/${book.isbn13}`} className="flex flex-col gap-1">
      {/* 표지 + 액자 (8.8, 12/1 승은 그림) */}
      <BookCover src={book.coverUrl} width="fill" framed />
      <p className="mt-0.5 flex min-w-0 items-center gap-1.5 font-['Gowun_Batang'] text-sm font-bold text-[#4A3424]">
        <RankBadge rank={rank} medal={medal} size={20} tied={tied} />
        {/* 카카오에서 못 찾은 책은 제목이 null로 옴 (#75 리뷰 3) */}
        <span className="truncate">{book.title ?? '정보 없음'}</span>
      </p>
      <p className="truncate pl-[26px] font-['Gowun_Dodum'] text-xs text-[#8B6B4A]">{book.author}</p>
    </Link>
  )
}
