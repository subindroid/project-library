import { Link } from 'react-router-dom'
// 별점 숫자 → 별 글자 (4 → ★★★★☆)
function toStars(rating) {
  return '★'.repeat(rating) + '☆'.repeat(5 - rating)
}

// S1 홈 방금 올라온 리뷰 (회원만 보임). 리뷰가 없으면 칸을 숨김
export default function RecentReviews({ reviews }) {
  if (reviews.length === 0) return null

  return (
    <section className="flex flex-col gap-2">
      <h2 className="text-base font-bold text-[#212121]">방금 올라온 리뷰</h2>
            {reviews.map((review) => (
        <Link
          key={review.id}
          to={`/books/${review.isbn}/reviews`}
          className="flex flex-col gap-1 rounded-xl border border-[#d9d9d9] bg-white px-4 py-3"
        >
          {/* TODO(디자인): 날짜 넣을지 */}
          <p className="text-sm font-bold text-[#212121]">
            {review.nickname} {toStars(review.rating)}
          </p>
          <p className="truncate text-sm text-[#616161]">
            『{review.bookTitle}』 · {review.content}
          </p>
        </Link>
      ))}
    </section>
  )
}
