// 공통 빈 화면 (내용 없음·찾을 수 없음 — 호롱이 그림 + 안내 + 버튼)
export default function EmptyState({ message, actionLabel, onAction }) {
  return (
    <div className="flex flex-col items-center gap-3 px-4 py-12 text-center">
      <div className="flex h-24 w-24 items-center justify-center rounded-full bg-[#eeeeee] text-xs text-[#999999]">
        호롱이 그림
      </div>
      <p className="whitespace-pre-line text-sm text-[#212121]">{message}</p>
      {actionLabel && (
        <button
          type="button"
          onClick={onAction}
          className="rounded-lg border border-[#d9d9d9] bg-white px-4 py-2 text-sm font-medium text-[#212121]"
        >
          {actionLabel}
        </button>
      )}
    </div>
  )
}
