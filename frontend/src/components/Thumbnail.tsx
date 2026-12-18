// YouTube 썸네일을 고치지 않고 그대로 보여준다 (NFR-17)
export default function Thumbnail({ url }: { url: string | null }) {
  return url ? <img className="thumb" src={url} alt="" /> : <div className="thumb" />
}
