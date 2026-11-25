import { X } from 'lucide-react'

// 공통 바텀시트: 아래에서 올라오는 창. 바깥(어두운 곳)이나 ✕를 누르면 닫힘
// 앱 폭(max-w-md)에 맞춤. 토스트(z-50)가 시트(z-40) 위에 보이게
export default function BottomSheet({ open, title, onClose, children }) {
  if (!open) return null

  return (
    <div className="fixed inset-0 z-40 flex items-end bg-black/40" onClick={onClose}>
      <div
        role="dialog"
        aria-modal="true"
        aria-label={title}
        onClick={(e) => e.stopPropagation()} // 시트 안을 눌러도 닫히지 않게
        className="mx-auto flex max-h-[80vh] w-full max-w-md flex-col rounded-t-2xl bg-white"
      >
        <div className="flex items-center justify-between border-b border-[#EEEEEE] py-1 pl-4 pr-1">
          <h2 className="truncate text-base font-bold text-[#212121]">{title}</h2>
          <button
            type="button"
            onClick={onClose}
            aria-label="닫기"
            className="flex h-11 w-11 shrink-0 items-center justify-center text-[#212121]"
          >
            <X size={20} aria-hidden="true" />
          </button>
        </div>
        <div className="overflow-y-auto px-4 pb-6 pt-3">{children}</div>
      </div>
    </div>
  )
}
