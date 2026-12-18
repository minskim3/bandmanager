import { Drum, Guitar, GuitarElectric, MicVocal, Music, Piano } from 'lucide-react'
import type { Session } from '../api'

// FR-3: 세션별 아이콘. 베이스는 따로 아이콘이 없어 일렉 기타 모양을 쓴다
const ICONS = {
  VOCAL: MicVocal,
  GUITAR: Guitar,
  BASS: GuitarElectric,
  DRUM: Drum,
  KEYBOARD: Piano,
  ETC: Music,
} satisfies Record<Session, unknown>

export default function SessionIcon({ session, size }: { session: Session; size: number }) {
  const Icon = ICONS[session]
  return <Icon size={size} strokeWidth={1.75} aria-hidden="true" />
}
