// S00 스플래시: 앱 켤 때 화면 전체를 덮는 덮개. 탭하면 바로 걷힘
export default function Splash({ onClose }) {
  return (
    <button
      type="button"
      onClick={onClose}
      className="fixed inset-0 z-50 flex flex-col items-center justify-center gap-3 bg-white"
    >
      {/* TODO(디자인): 회색 동그라미를 창문 밖 하늘 그림으로 */}
      <div className="h-60 w-60 rounded-full bg-[#eeeeee]" />
      <p className="mt-4 text-3xl font-bold text-[#212121]">서로(書路)</p>
      <p className="text-base text-[#616161]">책으로 가는 길</p>
    </button>
  )
}
