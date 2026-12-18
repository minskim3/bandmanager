import { BrowserRouter, Route, Routes } from 'react-router'
import BandPage from './pages/BandPage'
import CreateBandPage from './pages/CreateBandPage'

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<CreateBandPage />} />
        <Route path="/b/:code" element={<BandPage />} />
      </Routes>
    </BrowserRouter>
  )
}
