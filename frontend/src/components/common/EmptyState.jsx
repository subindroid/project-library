import HorongiFigure from './HorongiFigure'

// 공통 빈 화면 (내용 없음·찾을 수 없음 — 호롱이 그림 + 안내 + 버튼)
// mood: 안 주면 문구로 정함 (12/3 승은: 전부 기본 호롱이라 심심해서)
//   '없어요'·'못했어요'(결과 없음·오류)·[다시 시도] → 우는 호롱이 / 그 밖(안내·준비 중·찾는 중) → 기본 호롱이
const SAD_WORDS = /없어요|못했어요/
export default function EmptyState({ message, actionLabel, onAction, mood }) {
  const face = mood ?? (actionLabel === '다시 시도' || SAD_WORDS.test(String(message ?? '')) ? 'sad' : 'default')
  return (
    <div className="flex flex-col items-center gap-4 px-4 py-14 text-center">
      {/* 12/3 승은: 빈 화면이 너무 비어 보여서 호롱이를 크게 */}
      <HorongiFigure size={160} mood={face} />
      <p className="whitespace-pre-line font-['Gowun_Batang'] text-[15px] leading-relaxed text-[#4A3424]">{message}</p>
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
