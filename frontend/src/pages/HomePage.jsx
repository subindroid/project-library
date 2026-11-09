import HomeHeader from '../components/home/HomeHeader'
import NoticeBanner from '../components/home/NoticeBanner'

// TODO(API): 공지 API 생기면 진짜 최신 공지 제목으로 바꾸기
const notice = '서로 서비스 오픈 안내'

// S1 홈 (첫 버전: 비회원 화면 기준, 가짜 데이터)
export default function HomePage() {
  return (
    <div>
      <HomeHeader />
      <div className="flex flex-col gap-4 p-4">
        {/* 여기에 칸을 위에서부터 하나씩 추가 */}
        <NoticeBanner title={notice} />
      </div>
    </div>
  )
}
