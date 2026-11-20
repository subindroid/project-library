import { useState } from 'react'

// 공통 확인 팝업 (피그마 O-login · O-logout 등 같은 모양)
// 버튼이 하나인 팝업은 cancelLabel={null} 로 취소 버튼을 숨김
// checkboxLabel을 넘기면 체크박스가 생김 (예: 즐겨찾기 해제 "다시 묻지 않기")
// 확인을 누르면 onConfirm(체크했는지 true/false) 로 알려 줌
export default function Popup({
  open,
  icon,
  message,
  cancelLabel = '취소',
  confirmLabel = '확인',
  onCancel,
  onConfirm,
  checkboxLabel,
}) {
  const [checked, setChecked] = useState(false)

    // 닫힐 때 체크 초기화 (다음에 열면 빈 체크로 시작)
  const handleCancel = () => {
    setChecked(false)
    onCancel()
  }
  const handleConfirm = () => {
    const wasChecked = checked
    setChecked(false)
    onConfirm(wasChecked)
  }

  if (!open) return null

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40">
      <div className="flex w-[300px] flex-col gap-3 rounded-2xl border border-[#d9d9d9] bg-white px-4 py-[22px]">
        {icon && <span className="flex justify-center text-[#212121]">{icon}</span>}
        <p className="whitespace-pre-line text-sm font-medium text-[#212121]">{message}</p>
        {checkboxLabel && (
          <label className="flex items-center gap-2 text-sm text-[#616161]">
            <input
              type="checkbox"
              checked={checked}
              onChange={(e) => setChecked(e.target.checked)}
              className="h-4 w-4"
            />
            {checkboxLabel}
          </label>
        )}
        <div className="flex gap-2">
          {cancelLabel && (
            <button
              type="button"
              onClick={handleCancel}
              className="flex-1 rounded-lg border border-[#d9d9d9] bg-white py-3 text-sm font-medium text-[#212121]"
            >
              {cancelLabel}
            </button>
          )}
          <button
            type="button"
            onClick={handleConfirm}
            className="flex-1 rounded-lg bg-[#212121] py-3 text-sm font-medium text-white"
          >
            {confirmLabel}
          </button>
        </div>
      </div>
    </div>
  )
}
