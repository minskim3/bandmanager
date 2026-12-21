// 첫 화면 마스코트: 선글라스 낀 기타 피크. 선 색은 currentColor
export default function Mascot() {
  return (
    <svg
      className="mascot"
      viewBox="0 0 200 170"
      fill="none"
      stroke="currentColor"
      strokeWidth="3.2"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d="M62 30 Q100 14 138 30 Q150 36 144 56 Q128 112 100 132 Q72 112 56 56 Q50 36 62 30Z" />
      <path d="M72 58 h22 v10 q-11 6 -22 0z M106 58 h22 v10 q-11 6 -22 0z M94 61 h12" fill="currentColor" />
      <path d="M88 88 q12 10 24 0" />
      <path d="M58 70 q-20 6 -28 -14" />
      <path d="M22 40 l14 24" />
      <path d="M142 70 q22 8 30 -10" />
      <path d="M178 38 l-10 26" />
      <path d="M90 126 l-10 26 h-10" />
      <path d="M110 126 l12 24 h10" />
      <path d="M30 120 v-16 l12 -3 v16" />
      <circle cx="27" cy="121" r="3.5" fill="currentColor" />
      <circle cx="39" cy="118" r="3.5" fill="currentColor" />
      <path d="M168 104 v-14" />
      <circle cx="165" cy="105" r="3.5" fill="currentColor" />
      <path d="M168 90 q8 3 6 10" />
    </svg>
  )
}
