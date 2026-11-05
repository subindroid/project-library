import { createBrowserRouter } from 'react-router-dom'
import App from './App'

// 공통
import SplashPage from './pages/SplashPage'
import HomePage from './pages/HomePage'

// 도서관 · 행사
import LibraryListPage from './pages/LibraryListPage'
import LibraryDetailPage from './pages/LibraryDetailPage'
import EventListPage from './pages/EventListPage'
import EventDetailPage from './pages/EventDetailPage'

// 로그인 · 가입
import LoginPage from './pages/LoginPage'
import EmailLoginPage from './pages/EmailLoginPage'
import SignupInfoPage from './pages/SignupInfoPage'

// 추천
import RecommendPage from './pages/RecommendPage'
import RecommendLoadingPage from './pages/RecommendLoadingPage'
import RecommendResultPage from './pages/RecommendResultPage'

// 책
import PopularBookPage from './pages/PopularBookPage'
import BookSearchPage from './pages/BookSearchPage'
import BookDetailPage from './pages/BookDetailPage'

// 마이페이지
import MyPage from './pages/MyPage'
import ReadingLogPage from './pages/ReadingLogPage'
import NotificationSettingPage from './pages/NotificationSettingPage'
import NoticeListPage from './pages/NoticeListPage'

// 관리자 (A1~A6은 다음 PR에서)
import AdminPage from './pages/AdminPage'

const router = createBrowserRouter([
  {
    path: '/',
    element: <App />,
    children: [
      { index: true, element: <HomePage /> },                        // S1
      { path: 'splash', element: <SplashPage /> },                   // S00

      { path: 'libraries', element: <LibraryListPage /> },           // S2
      { path: 'libraries/:id', element: <LibraryDetailPage /> },     // S3
      { path: 'events', element: <EventListPage /> },                // S4
      { path: 'events/:id', element: <EventDetailPage /> },          // S5

      { path: 'login', element: <LoginPage /> },                     // S6
      { path: 'login/email', element: <EmailLoginPage /> },          // S17
      { path: 'signup/info', element: <SignupInfoPage /> },          // S7

      { path: 'recommend', element: <RecommendPage /> },             // S9-0 · S9
      { path: 'recommend/loading', element: <RecommendLoadingPage /> }, // S10
      { path: 'recommend/result', element: <RecommendResultPage /> },   // S10-2

      { path: 'books/popular', element: <PopularBookPage /> },       // S11
      { path: 'books/search', element: <BookSearchPage /> },         // S14
      { path: 'books/:isbn', element: <BookDetailPage /> },          // S12

      { path: 'me', element: <MyPage /> },                           // S8
      { path: 'me/reading-logs', element: <ReadingLogPage /> },      // S13
      { path: 'me/notifications', element: <NotificationSettingPage /> }, // S15
      { path: 'notices', element: <NoticeListPage /> },              // S16

      { path: 'admin', element: <AdminPage /> },                     // A
    ],
  },
])

export default router