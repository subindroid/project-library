import { useState } from 'react'
import { Link } from 'react-router-dom'
import { removeFavorite } from '../../api/favoriteApi'
import { useToast } from '../../context/ToastContext'
import LibraryName from './LibraryName'
import Popup from '../common/Popup'
import { getStatusText } from '../../utils/libraryStatus'

// 즐겨찾기 도서관 한 줄 (S8 ⑦ · S8-4 ②): 이름 + 운영 상태 → 누르면 S3
// 숨김 도서관(active: false)은 S3에서 404라서 링크 없이 "운영 정보 없음" + 이 줄에서만 [해제] (#63 리뷰, 11/23)
//   보이는 도서관의 해제는 지금처럼 S3에서만 (SB 그대로)
// onRemoved(libraryId) = 해제 성공 뒤 부모(S8·S8-4)가 목록에서 그 줄을 빼게 알려 줌
export default function FavoriteLibraryRow({ library, onRemoved }) {
  const showToast = useToast()
  const [popupOpen, setPopupOpen] = useState(false)
  const [removing, setRemoving] = useState(false)

  if (library.active) {
    return (
      <li className="border-b border-[#EEEEEE]">
        {/* 대문 주춧돌이 아래 구분선에 딱 닿게 세움 (12/3 승은): 줄 아래 여백은 글씨 쪽에만 */}
        <Link to={`/libraries/${library.libraryId}`} className="flex items-end gap-3 pt-2">
          <img src="/brand/library-gate.webp" alt="" className="block h-12 w-12 shrink-0" />
          <div className="min-w-0 self-center pt-1">
            <p className="text-sm font-medium text-[#212121]">
              <LibraryName name={library.name} />
            </p>
            <p className="mt-1 text-xs text-[#616161]">{getStatusText(library)}</p>
          </div>
        </Link>
      </li>
    )
  }

  // 숨김 도서관 해제 (API-FAV-03). 서버는 숨김 여부를 안 보고 지움, 없는 걸 지워도 200
  const handleRemove = () => {
    setPopupOpen(false)
    setRemoving(true)
    removeFavorite(library.libraryId)
      .then(() => onRemoved?.(library.libraryId))
      .catch((err) => showToast(err.message))
      .finally(() => setRemoving(false))
  }

  return (
    <li className="flex items-end justify-between gap-3 border-b border-[#EEEEEE] pt-2">
      {/* 운영 정보 없는 도서관은 대문도 흐리게 */}
      <img src="/brand/library-gate.webp" alt="" className="block h-12 w-12 shrink-0 opacity-40 grayscale" />
      <div className="min-w-0 flex-1 self-center pt-1">
        <p className="text-sm font-medium text-[#9E9E9E]">
          <LibraryName name={library.name} />
        </p>
        <p className="mt-1 text-xs text-[#9E9E9E]">운영 정보 없음</p>
      </div>
      <button
        type="button"
        onClick={() => setPopupOpen(true)}
        disabled={removing}
        className="h-8 shrink-0 self-center rounded-full border border-[#D9D9D9] bg-white px-3 text-xs text-[#616161] disabled:opacity-40"
      >
        해제
      </button>
      {/* 숨김 도서관은 다시 추가할 수 없어서(추가 API가 404) 한 번 더 확인 */}
      <Popup
        open={popupOpen}
        message={'즐겨찾기를 해제할까요?\n지금은 운영 정보가 없는 도서관이라 다시 추가할 수 없어요'}
        cancelLabel="취소"
        confirmLabel="해제"
        onCancel={() => setPopupOpen(false)}
        onConfirm={handleRemove}
      />
    </li>
  )
}
