import { RouterProvider } from 'react-router-dom'
import { appRouter } from './appRouter.tsx'

export default function App() {
  return <RouterProvider router={appRouter} />
}