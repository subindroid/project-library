import { useLayoutEffect, useRef, useState } from 'react'

// 긴 글: 처음엔 3줄까지, 실제로 넘칠 때만 [더보기] (S5 행사 안내 · S12 책 소개 공통)
export default function ExpandableText({ title, text }) {
  const boxRef = useRef(null)
  const [expanded, setExpanded] = useState(false)
  const [overflow, setOverflow] = useState(false)

  // 그린 직후(화면에 보이기 전) 한 번 잼: 전체 높이 > 보이는 높이면 3줄을 넘친 것
  useLayoutEffect(() => {
    const box = boxRef.current
    if (box) setOverflow(box.scrollHeight > box.clientHeight + 1)
  }, [text])

  return (
    <section>
      <h3 className="font-['Gowun_Batang'] text-base font-bold text-[#4A3424]">{title}</h3>
      <p
        ref={boxRef}
        className={`mt-2 whitespace-pre-line font-['Gowun_Dodum'] text-sm text-[#5C4A3A] ${expanded ? '' : 'line-clamp-3'}`}
      >
        {text}
      </p>
      {overflow && !expanded && (
        <button type="button" onClick={() => setExpanded(true)} className="mt-1 font-['Gowun_Batang'] text-sm text-[#8B6B4A] underline">
          더보기
        </button>
      )}
    </section>
  )
}
