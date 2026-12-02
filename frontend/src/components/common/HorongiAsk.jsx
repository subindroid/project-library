import './HorongiAsk.css'

// 호롱이가 말풍선으로 묻기 (S9 추천 질문 1/5~5/5, 12/3 승은: 홈의 움직이는 호롱이가 질문)
// children = 질문 글자, hint = 말풍선 바로 밑 작은 안내 (예: 최대 3개까지 골라 주세요, 12/3 승은)
// 화면 읽기는 질문(h2)과 안내만 읽음 (호롱이 그림은 꾸밈)
// say = 질문이 아니라 호롱이가 하는 말(예: 책 상세의 추천 이유) → 보통 굵기 글, label = 말풍선 위 작은 제목
export default function HorongiAsk({ children, hint, say = false, label }) {
  return (
    <div className="horongi-ask">
      <span className="horongi-ask__figure" aria-hidden="true">
        {/* body = 좌우 반전 칸 (둥실 움직임은 바깥, 반전은 안쪽이라 서로 안 덮어씀) */}
        <span className="body">
          <img src="/hero/horongi/out.webp" alt="" className="flame-out" />
          <img src="/hero/horongi/inn.webp" alt="" className="flame-in" />
          <img src="/hero/horongi/face.webp" alt="" />
          <img src="/hero/horongi/eye.webp" alt="" className="eye" />
        </span>
      </span>
      <div className="flex min-w-0 flex-col gap-1.5">
        <div className="horongi-ask__bubble">
          {label && <p className="mb-1 font-['Gowun_Batang'] text-xs font-bold text-[#A8352A]">{label}</p>}
          {say ? (
            <p className="font-['Gowun_Dodum'] text-sm leading-relaxed text-[#4A3424]">{children}</p>
          ) : (
            <h2 className="font-['Gowun_Batang'] text-[17px] font-bold text-[#2A1E16]">{children}</h2>
          )}
        </div>
        {hint && <p className="-mt-2 pl-1 text-sm text-[#616161]">{hint}</p>}
      </div>
    </div>
  )
}
