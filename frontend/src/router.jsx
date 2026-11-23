import { createBrowserRouter } from 'react-router-dom'
import App from './App'
import RequireMember from './components/RequireMember'

// 공통
import HomePage from './pages/HomePage'

// 도서관 · 행사
import LibraryListPage from './pages/LibraryListPage'
import LibraryDetailPage from './pages/LibraryDetailPage'
import EventListPage from './pages/EventListPage'
import EventDetailPage from './pages/EventDetailPage'

// 로그인 · 가입
import LoginPage from './pages/LoginPage'
import EmailLoginPage from './pages/EmailLoginPage'
import EmailSignupPage from './pages/EmailSignupPage'
import PasswordResetPage from './pages/PasswordResetPage'
import SignupInfoPage from './pages/SignupInfoPage'
import SignupWelcomePage from './pages/SignupWelcomePage'

// 추천
import RecommendPage from './pages/RecommendPage'
import RecommendLoadingPage from './pages/RecommendLoadingPage'
import RecommendResultPage from './pages/RecommendResultPage'

// 책
import PopularBookPage from './pages/PopularBookPage'
import BookSearchPage from './pages/BookSearchPage'
import BookDetailPage from './pages/BookDetailPage'
import BookReviewsPage from './pages/BookReviewsPage'
import ReadingLogWritePage from './pages/ReadingLogWritePage'

// 마이페이지
import MyPage from './pages/MyPage'
import FavoriteLibrariesPage from './pages/FavoriteLibrariesPage'
import ReadingLogPage from './pages/ReadingLogPage'
import NotificationSettingPage from './pages/NotificationSettingPage'
import NoticeListPage from './pages/NoticeListPage'

// 관리자 (PC 화면, App 밖)
import AdminDashboardPage from './pages/AdminDashboardPage'
import AdminLibraryPage from './pages/AdminLibraryPage'
import AdminEventPage from './pages/AdminEventPage'
import AdminMemberPage from './pages/AdminMemberPage'
import AdminContentPage from './pages/AdminContentPage'
import AdminActionLogPage from './pages/AdminActionLogPage'

const router = createBrowserRouter([
  // 사용자 화면 (휴대폰 폭, App 안)
  {
    path: '/',
    element: <App />,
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
          { path: 'me/favorites', element: <FavoriteLibrariesPage /> },     // S8-4                              // S8
          { path: 'me/reading-logs', element: <ReadingLogPage /> },         // S13
          { path: 'me/notifications', element: <NotificationSettingPage /> }, // S15
        ],
      },
    ],
  },

  // 관리자 화면 (PC, App 밖 — 나중에 AdminLayout 넣을 자리)
  {
    path: '/admin',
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
