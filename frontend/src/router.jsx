import { createBrowserRouter } from 'react-router-dom'
import App from './App'
import RequireMember from './components/auth/RequireMember'
import AdminLayout from './components/admin/AdminLayout'

// 공통
import HomePage from './pages/home/HomePage'
import RouteError from './components/common/RouteError'

// 도서관 · 행사
import LibraryListPage from './pages/library/LibraryListPage'
import LibraryDetailPage from './pages/library/LibraryDetailPage'
import EventListPage from './pages/event/EventListPage'
import EventDetailPage from './pages/event/EventDetailPage'

// 로그인 · 가입
import LoginPage from './pages/auth/LoginPage'
import EmailLoginPage from './pages/auth/EmailLoginPage'
import EmailSignupPage from './pages/auth/EmailSignupPage'
import PasswordResetPage from './pages/auth/PasswordResetPage'
import SignupInfoPage from './pages/auth/SignupInfoPage'
import SignupWelcomePage from './pages/auth/SignupWelcomePage'

// 추천
import RecommendPage from './pages/recommend/RecommendPage'
import RecommendLoadingPage from './pages/recommend/RecommendLoadingPage'
import RecommendResultPage from './pages/recommend/RecommendResultPage'

// 책
import PopularBookPage from './pages/book/PopularBookPage'
import BookSearchPage from './pages/book/BookSearchPage'
import BookDetailPage from './pages/book/BookDetailPage'
import BookReviewsPage from './pages/book/BookReviewsPage'
import ReadingLogWritePage from './pages/book/ReadingLogWritePage'

// 마이페이지
import MyPage from './pages/my/MyPage'
import FavoriteLibrariesPage from './pages/my/FavoriteLibrariesPage'
import ReadingLogPage from './pages/book/ReadingLogPage'
import NotificationSettingPage from './pages/my/NotificationSettingPage'
import NoticeListPage from './pages/notice/NoticeListPage'
import ReauthPage from './pages/my/ReauthPage'
import MyEditPage from './pages/my/MyEditPage'

// 관리자 (PC 화면, App 밖)
import AdminDashboardPage from './pages/admin/AdminDashboardPage'
import AdminLibraryPage from './pages/admin/AdminLibraryPage'
import AdminEventPage from './pages/admin/AdminEventPage'
import AdminMemberPage from './pages/admin/AdminMemberPage'
import AdminContentPage from './pages/admin/AdminContentPage'
import AdminActionLogPage from './pages/admin/AdminActionLogPage'

const router = createBrowserRouter([
  // 사용자 화면 (휴대폰 폭, App 안)
  {
    path: '/',
    element: <App />,
    errorElement: <RouteError />, // 화면 오류 · 없는 주소 → 호롱이 안내 (라우터 기본 영어 화면 대신)
    children: [
      { index: true, element: <HomePage /> },                        // S1

      { path: 'libraries', element: <LibraryListPage /> },           // S2
      { path: 'libraries/:id', element: <LibraryDetailPage /> },     // S3
      { path: 'events', element: <EventListPage /> },                // S4
      { path: 'events/:id', element: <EventDetailPage /> },          // S5

      { path: 'login', element: <LoginPage /> },                     // S6
      { path: 'login/email', element: <EmailLoginPage /> },
      { path: 'login/password', element: <PasswordResetPage /> },    // S17-2·S17-3
      { path: 'signup/email', element: <EmailSignupPage /> },        // S17-1          // S17
      { path: 'signup/extra', element: <SignupInfoPage /> },         // S7 (카카오 서버가 이 주소로 보냄, #47)
      { path: 'signup/welcome', element: <SignupWelcomePage /> },    // S7-1

      { path: 'recommend', element: <RecommendPage /> },             // S9-0 · S9

      { path: 'books/popular', element: <PopularBookPage /> },       // S11
      { path: 'books/search', element: <BookSearchPage /> },         // S14
      { path: 'books/:isbn', element: <BookDetailPage /> },     // S12

      { path: 'notices', element: <NoticeListPage /> },              // S16

            // 회원 전용 (SB 노출 정책 ①): 비회원이 주소로 들어오면 홈으로. 회원 화면이 생기면 여기에 추가
      {
        element: <RequireMember />,
        children: [
          { path: 'recommend/loading', element: <RecommendLoadingPage /> }, // S10
          { path: 'recommend/result', element: <RecommendResultPage /> },   // S10-2
          { path: 'books/:isbn/reviews', element: <BookReviewsPage /> },    // S12-3
                    { path: 'books/:isbn/log', element: <ReadingLogWritePage /> },     // S13-1
          { path: 'me', element: <MyPage /> },
          { path: 'me/verify', element: <ReauthPage /> },               // S8-2 · S8-3 (?for=edit | withdraw)
          { path: 'me/edit', element: <MyEditPage /> },                 // S8-1
          { path: 'me/favorites', element: <FavoriteLibrariesPage /> },
          { path: 'me/reading-logs', element: <ReadingLogPage /> },         // S13
          { path: 'me/notifications', element: <NotificationSettingPage /> }, // S15
        ],
      },
    ],
  },

  // 관리자 화면 (PC, App 밖). AdminLayout = 사이드바 + 관리자만 들어오게 하는 문지기
  {
    path: '/admin',
    element: <AdminLayout />,
    errorElement: <RouteError />,
    children: [
      { index: true, element: <AdminDashboardPage /> },         // A1
      { path: 'libraries', element: <AdminLibraryPage /> },     // A2
      { path: 'events', element: <AdminEventPage /> },          // A3
      { path: 'members', element: <AdminMemberPage /> },        // A4
      { path: 'contents', element: <AdminContentPage /> },      // A5
      { path: 'action-logs', element: <AdminActionLogPage /> }, // A6
    ],
  },
])

export default router
