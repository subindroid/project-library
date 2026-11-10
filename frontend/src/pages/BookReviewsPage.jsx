import { Link, useParams } from 'react-router-dom'

// S12-3 서로의 책 이야기 (그 책의 리뷰 전체). 화면 내용은 6주차 6.10에서 채움
export default function BookReviewsPage() {
  const { isbn } = useParams()

  return (
    <div className="p-4">
      <h1 className="text-xl font-bold text-[#212121]">서로의 책 이야기</h1>
      <p className="mt-2 text-sm text-[#616161]">책 번호: {isbn}</p>
      <Link to={`/books/${isbn}`} className="mt-2 inline-block text-sm text-[#616161]">
        책 자세히 ›
      </Link>
    </div>
  )
}
