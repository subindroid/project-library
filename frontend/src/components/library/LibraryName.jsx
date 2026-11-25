import { Fragment } from 'react'

// 도서관 이름 줄바꿈 (수빈 리뷰: seed 1338곳 중 1131곳이 띄어쓰기 없이 붙어 있음)
// 글자는 그대로 두고, 아래 조각 앞에서만 줄이 바뀔 수 있게 <wbr>(보이지 않는 표시)를 끼움
// 긴 조각을 먼저 써야 함: '어린이도서관'이 '도서관'보다 먼저 걸려야 "어린이 / 도서관"으로 안 갈라짐
const BREAK_BEFORE = /(작은도서관|어린이도서관|새마을문고|평생학습관|도서관|분관)/g
const PREFIX = '서울특별시교육청' // 23곳, 이 뒤에서도 끊을 수 있게
const MARK = '\u0001' // 끊을 자리 임시 표시 (이름에 절대 안 나오는 글자)

// TODO(디자인): 괄호 부분(31곳)을 작은 글씨 둘째 줄로 보여 줄지 (수빈 리뷰 제안)
export default function LibraryName({ name }) {
  // "서울특별시교육청서울시립어린이도서관" → "서울특별시교육청|서울시립|어린이도서관"
  const marked = name
    .replace(PREFIX, `${PREFIX} `) // 교육청 뒤는 진짜 띄어쓰기 (넓은 화면에서도 읽기 좋게, 승은 11/13)
    .replace(/(\S)\(/g, '$1 (') // 괄호 바로 앞이 붙어 있으면 띄어쓰기
    .replace(BREAK_BEFORE, `${MARK}$1`)
  // 표시 자리에서 잘라 조각 배열로 (맨 앞이 빈 조각이면 버림)
  const pieces = marked.split(MARK).filter(Boolean)

  return pieces.map((piece, i) => (
    // 조각 순서가 안 바뀌어서 i를 key로 써도 됨
    <Fragment key={i}>
      {i > 0 && <wbr />}
      {piece}
    </Fragment>
  ))
}
