// 공통 확인 팝업 (피그마 O-login · O-logout 등 같은 모양)
// 버튼이 하나인 팝업은 cancelLabel={null} 로 취소 버튼을 숨김
export default function Popup({
  open,
  icon,
  message,
  cancelLabel = '취소',
  confirmLabel = '확인',
  onCancel,
  onConfirm,
}) {
  if (!open) return null

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40">
      <div className="flex w-[300px] flex-col gap-3 rounded-2xl border border-[#d9d9d9] bg-white px-4 py-[22px]">
        {icon && <span className="text-center text-[28px]">{icon}</span>}
        <p className="whitespace-pre-line text-sm font-medium text-[#212121]">{message}</p>
        <div className="flex gap-2">
          {cancelLabel && (
            <button
              type="button"
              onClick={onCancel}
              className="flex-1 rounded-lg border border-[#d9d9d9] bg-white py-3 text-sm font-medium text-[#212121]"
            >
              {cancelLabel}
            </button>
          )}
          <button
            type="button"
            onClick={onConfirm}
            className="flex-1 rounded-lg bg-[#212121] py-3 text-sm font-medium text-white"
          >
            {confirmLabel}
          </button>
        </div>
      </div>
    </div>
  )
}
