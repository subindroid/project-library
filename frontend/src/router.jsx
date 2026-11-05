import { createBrowserRouter } from 'react-router-dom'
import App from './App'
import HomePage from './pages/HomePage'
import LibraryListPage from './pages/LibraryListPage'
import LibraryDetailPage from './pages/LibraryDetailPage'
import EventListPage from './pages/EventListPage'
import LoginPage from './pages/LoginPage'
import MyPage from './pages/MyPage'
import AdminPage from './pages/AdminPage'

const router = createBrowserRouter([
  {
    path: '/',
    element: <App />,
    children: [
      { index: true, element: <HomePage /> },
      { path: 'libraries', element: <LibraryListPage /> },
      { path: 'libraries/:id', element: <LibraryDetailPage /> },
      { path: 'events', element: <EventListPage /> },
      { path: 'login', element: <LoginPage /> },
      { path: 'me', element: <MyPage /> },
      { path: 'admin', element: <AdminPage /> },
    ],
  },
])

export default router
