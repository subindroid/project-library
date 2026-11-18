const inputClass = 'h-11 w-full min-w-0 rounded-lg border border-[#D9D9D9] px-3 text-sm disabled:bg-[#F5F5F5]'
const sideButtonClass =
  'h-11 w-28 shrink-0 rounded-lg border border-[#212121] text-sm text-[#212121] disabled:border-[#D9D9D9] disabled:text-[#BDBDBD]'

// 인증 코드 6자리 칸 + [코드 받기]/[인증 완료] + 문구 자리 (S17-1 · S17-2 공통)
// emailCode = useEmailCode(...)가 돌려준 것 / canSend = [코드 받기]를 켜도 되나 / sentText = 보낸 뒤 안내
export default function EmailCodeField({ id, emailCode, canSend, sentText }) {
  const { codeSent, sending, secondsLeft, code, setCode, verifying, verified, codeError, send, verify } = emailCode
  const sendLabel = secondsLeft > 0 ? `${secondsLeft}초 뒤` : codeSent ? '코드 다시 받기' : '코드 받기'

  return (
    <>
      <div className="flex gap-2">
        <input
          id={id}
          inputMode="numeric"
          autoComplete="one-time-code"
          maxLength={6}
          value={code}
          disabled={!codeSent || verified}
          onChange={(e) => setCode(e.target.value)}
          className={inputClass}
        />
        {/* 6자리를 다 치면 같은 자리가 [인증 완료]로 바뀜 */}
        {codeSent && !verified && code.length === 6 ? (
          <button type="button" onClick={verify} disabled={verifying} className={sideButtonClass}>
            인증 완료
          </button>
        ) : (
          <button
            type="button"
            onClick={send}
            disabled={!canSend || verified || sending || secondsLeft > 0}
            className={sideButtonClass}
          >
            {sendLabel}
          </button>
        )}
      </div>
      {/* 문구 자리 고정. 순서: 인증됨 → 오류 → 6자리 다 침 → 보낸 안내 */}
      <p
        className={`min-h-4 text-xs ${
          verified ? 'text-[#2E7D32]' : codeError ? 'text-[#D32F2F]' : 'text-[#9E9E9E]'
        }`}
      >
        {verified
          ? '✓ 인증됐어요'
          : codeError || (code.length === 6 ? '[인증 완료]를 눌러 주세요' : codeSent ? sentText : '')}
      </p>
    </>
  )
}
