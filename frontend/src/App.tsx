import { BrowserRouter, Route, Routes } from 'react-router'
import AddSongPage from './pages/AddSongPage'
import BandPage from './pages/BandPage'
import CreateBandPage from './pages/CreateBandPage'
import LoginPage from './pages/LoginPage'
import SongPage from './pages/SongPage'

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<CreateBandPage />} />
        <Route path="/b/:code" element={<BandPage />} />
        <Route path="/b/:code/songs/new" element={<AddSongPage />} />
        <Route path="/b/:code/songs/:songId" element={<SongPage />} />
        <Route path="/login" element={<LoginPage />} />
      </Routes>
    </BrowserRouter>
  )
}
