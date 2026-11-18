import { hasLetterAndNumber, isLongEnough, PASSWORD_MAX } from '../utils/passwordRules'

const inputClass = 'h-11 w-full min-w-0 rounded-lg border border-[#D9D9D9] px-3 text-sm disabled:bg-[#F5F5F5]'
const labelClass = 'mt-2 text-sm font-medium text-[#212121]'

// 규칙 한 줄: 아직 안 쳤으면 회색, 맞으면 초록, 틀리면 빨강
function RuleText({ ok, empty, children }) {
  const color = empty ? 'text-[#9E9E9E]' : ok ? 'text-[#2E7D32]' : 'text-[#D32F2F]'
  return <span className={color}>✓ {children}</span>
}

// 비밀번호 + 규칙 + 확인 (S17-1 가입 · S17-3 새 비밀번호 공통)
export default function NewPasswordFields({ idPrefix, label, password, onPasswordChange, password2, onPassword2Change }) {
  return (
    <>
      <label className={labelClass} htmlFor={`${idPrefix}-password`}>
        {label}
      </label>
      <input
        id={`${idPrefix}-password`}
        type="password"
        autoComplete="new-password"
        maxLength={PASSWORD_MAX}
        placeholder="8자 이상, 영문+숫자"
        value={password}
        onChange={(e) => onPasswordChange(e.target.value)}
        className={inputClass}
      />
      <p className="flex gap-3 text-xs">
        <RuleText ok={isLongEnough(password)} empty={password === ''}>
          8자 이상
        </RuleText>
        <RuleText ok={hasLetterAndNumber(password)} empty={password === ''}>
          영문+숫자
        </RuleText>
      </p>

      <label className={labelClass} htmlFor={`${idPrefix}-password2`}>
        비밀번호 확인
      </label>
      <input
        id={`${idPrefix}-password2`}
        type="password"
        autoComplete="new-password"
        maxLength={PASSWORD_MAX}
        placeholder="비밀번호 다시 입력"
        value={password2}
        onChange={(e) => onPassword2Change(e.target.value)}
        className={inputClass}
      />
      <p className="min-h-4 text-xs text-[#D32F2F]">
        {password2 !== '' && password !== password2 ? '비밀번호가 서로 달라요' : ''}
      </p>
    </>
  )
}
