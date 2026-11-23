import { Link } from 'react-router-dom'
import LibraryName from './LibraryName'
import { getStatusText } from '../utils/libraryStatus'

// 즐겨찾기 도서관 한 줄 (S8 ⑦ · S8-4 ②): 이름 + 운영 상태 → 누르면 S3
// 숨김 도서관(active: false)은 S3에서 404라서 링크 없이 "운영 정보 없음"만 (퀴즈 4·5)
export default function FavoriteLibraryRow({ library }) {
  if (!library.active) {
    return (
      <li className="border-b border-[#EEEEEE] py-3">
        <p className="text-sm font-medium text-[#9E9E9E]">
          <LibraryName name={library.name} />
        </p>
        <p className="mt-1 text-xs text-[#9E9E9E]">운영 정보 없음</p>
      </li>
    )
  }
  return (
    <li className="border-b border-[#EEEEEE]">
      <Link to={`/libraries/${library.libraryId}`} className="block py-3">
        <p className="text-sm font-medium text-[#212121]">
          <LibraryName name={library.name} />
        </p>
        <p className="mt-1 text-xs text-[#616161]">{getStatusText(library)}</p>
      </Link>
    </li>
  )
}
