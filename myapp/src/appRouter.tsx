import { createBrowserRouter } from 'react-router-dom'
import AppShell from './AppShell.tsx'
import {
  CommunityComposeRoute,
  CommunityPostDetailRoute,
  CommunityRoute,
  DevEmotionMotionPreviewRoute,
  HomeRoute,
  MypageRoute,
  NotFoundRoute,
} from './appRouteElements.tsx'

const devRoutes = import.meta.env.DEV
  ? [
      {
        path: 'dev/emotion-motion-preview',
        element: <DevEmotionMotionPreviewRoute />,
      },
    ]
  : []

export const appRouter = createBrowserRouter([
  {
    path: '/',
    element: <AppShell />,
    children: [
      { index: true, element: <HomeRoute /> },
      { path: 'mypage', element: <MypageRoute /> },
      { path: 'community', element: <CommunityRoute /> },
      { path: 'community/posts/new', element: <CommunityComposeRoute /> },
      { path: 'community/posts/:postId', element: <CommunityPostDetailRoute /> },
      ...devRoutes,
      { path: '*', element: <NotFoundRoute /> },
    ],
  },
])