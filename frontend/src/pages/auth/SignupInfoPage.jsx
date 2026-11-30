import { useState } from 'react'
import { Navigate, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { checkNickname, kakaoSignup, signup } from '../../api/authApi'
import PageHeader from '../../components/common/PageHeader'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { clearSignupDraft, getSignupDraft } from '../../utils/signupDraft'
import { peekReturnTo } from '../../utils/returnTo'
import BottomSheet from '../../components/common/BottomSheet'
import { AGREEMENT_TEXTS } from './agreementTexts'

// 연령대 글자 → API 값 (S2 DAY_PARAMS와 같은 방식, 퀴즈 5). 객체 순서 = 드롭다운 순서
const AGE_GROUPS = {
  '10대': 'TEENS',
  '20대': 'TWENTIES',
  '30대': 'THIRTIES',
  '40대': 'FORTIES',
  '50대 이상': 'FIFTIES_PLUS',
}

// 닉네임 규칙 (서버 NicknameService와 같음, #42). 화면에서 먼저 걸러서 요청을 아낌
const NICKNAME_RULE = /^[가-힣a-zA-Z0-9]{2,20}$/

// 닉네임 확인 결과 → 문구 (문구표 S7, 퀴즈 1)
const NICKNAME_TEXT = {
  AVAILABLE: '사용할 수 있는 닉네임이에요',
  DUPLICATE: '이미 쓰고 있는 닉네임이에요.',
  FORBIDDEN: '사용할 수 없는 단어가 들어가 있어요.',
  INVALID: '2~20자 한글·영문·숫자로 입력해 주세요',
  KAKAO_INVALID: '카카오 닉네임을 그대로 쓸 수 없어요. 2~20자 한글·영문·숫자로 바꿔 주세요', // 문구표 11/16
}

// 동의 항목 (SB S7 ⑥). doc = [보기]로 여는 글 (agreementTexts.js)
const AGREEMENTS = [
  { key: 'age14', label: '[필수] 만 14세 이상입니다' },
  { key: 'terms', label: '[필수] 서비스 이용약관', doc: 'terms' },
  { key: 'privacy', label: '[필수] 개인정보 수집·이용', doc: 'privacy' },
  { key: 'push', label: '[선택] 알림(푸시) 수신' },
]

const labelClass = 'mt-4 text-sm font-medium text-[#212121]'

// S7 추가 정보: 카카오(?nickname=) · 이메일(signupDraft) 둘 다 여기서 가입 마무리
export default function SignupInfoPage() {
  const [searchParams] = useSearchParams()
  const location = useLocation()
  const navigate = useNavigate()
  const { setMe } = useAuth()
  const showToast = useToast()

  // 어디서 왔나 (퀴즈 2): 주소에 nickname이 있으면 카카오, 메모리에 draft가 있으면 이메일
  const kakaoNickname = searchParams.get('nickname')
  const isKakao = kakaoNickname !== null
  const [draft] = useState(getSignupDraft) // { email, password } 또는 null
  const from = location.state?.from ?? peekReturnTo() ?? '/' // 카카오는 서버가 보내서 state가 없음 → 맡겨 둔 주소

  const [nickname, setNickname] = useState(kakaoNickname ?? '')
  // 카카오 닉네임이 규칙에 안 맞으면 처음부터 안내 (문구표 11/16)
  const [nicknameResult, setNicknameResult] = useState(() =>
    isKakao && !NICKNAME_RULE.test(kakaoNickname) ? 'KAKAO_INVALID' : null,
  )
  const [checking, setChecking] = useState(false)
  const [gender, setGender] = useState(null) // 'FEMALE' | 'MALE'
  const [ageLabel, setAgeLabel] = useState('')
  const [agree, setAgree] = useState({ age14: false, terms: false, privacy: false, push: false })
    const [openDoc, setOpenDoc] = useState(null) // [보기]로 연 글 ('terms' | 'privacy')
  const [submitting, setSubmitting] = useState(false)

  // 전체 동의는 저장하지 않고 계산 (퀴즈 4)
  const allAgreed = AGREEMENTS.every(({ key }) => agree[key])
  const requiredAgreed = agree.age14 && agree.terms && agree.privacy
  // ⑧ [가입 완료]: 닉네임 확인 + 성별 + 연령대 + 필수 동의
  const canSubmit = nicknameResult === 'AVAILABLE' && gender && ageLabel && requiredAgreed && !submitting

  // 둘 다 없으면 가입할 재료가 없음 → S6 (퀴즈 3). 새로고침했거나 주소를 직접 친 경우
  if (!isKakao && !draft) return <Navigate to="/login" replace />

  const handleNicknameChange = (value) => {
    setNickname(value)
    setNicknameResult(null) // 고치면 다시 '확인 안 됨'
  }

  // ③ [중복 확인] (API-AUTH-08)
  const handleCheckNickname = () => {
    const value = nickname.trim()
    if (!NICKNAME_RULE.test(value)) {
      setNicknameResult('INVALID')
      return
    }
    setChecking(true)
    checkNickname(value)
      .then(({ result }) => setNicknameResult(result))
      .catch((err) => showToast(err.message))
      .finally(() => setChecking(false))
  }

  const toggleAll = () => {
    const next = !allAgreed
    setAgree({ age14: next, terms: next, privacy: next, push: next })
  }

  // ⑧ [가입 완료] → 카카오 API-AUTH-03 / 이메일 API-AUTH-04
  const handleSubmit = (e) => {
    e.preventDefault()
    if (!canSubmit) return
    setSubmitting(true)
    const body = { nickname: nickname.trim(), gender, ageGroup: AGE_GROUPS[ageLabel], agreements: agree }
    const request = isKakao ? kakaoSignup(body) : signup({ ...body, email: draft.email, password: draft.password })
    request
      .then((me) => {
        clearSignupDraft() // 비밀번호를 메모리에서도 지움
        setMe(me) // 가입하면 바로 로그인 상태
        navigate('/signup/welcome', { replace: true, state: { from } }) // 뒤로가기로 S7에 안 오게 (퀴즈 6)
      })
      .catch((err) => {
        if (err.code === 'NICKNAME_DUPLICATED') setNicknameResult('DUPLICATE') // 확인 뒤 남이 먼저 가져감
        else if (err.code === 'FORBIDDEN_WORD') setNicknameResult('FORBIDDEN')
        else if (isKakao && err.status === 403) navigate('/login', { replace: true }) // 카카오 가입 대기가 끝남 (#47 리뷰 3)
        else if (!isKakao && err.code === 'EMAIL_NOT_VERIFIED') {
          showToast(err.message) // 이메일 인증이 끝남 (30분) → 처음부터
          navigate('/signup/email', { replace: true, state: { from } })
        } else showToast(err.message)
      })
      .finally(() => setSubmitting(false))
  }

  return (
    <div className="flex flex-col">
      <PageHeader title="추가 정보" />

      <form onSubmit={handleSubmit} className="flex flex-col gap-2 p-4">
        <div className="mb-2">
          <p className="text-lg font-bold text-[#212121]">거의 다 됐어요!</p>
          <p className="text-sm text-[#757575]">맞춤 추천에 쓸 정보를 알려 주세요</p>
        </div>

        {/* ② ③ 닉네임 + [중복 확인] */}
        <label className="text-sm font-medium text-[#212121]" htmlFor="signup-nickname">
          닉네임
        </label>
        <div className="flex gap-2">
          <input
            id="signup-nickname"
            value={nickname}
            maxLength={20}
            onChange={(e) => handleNicknameChange(e.target.value)}
            className="h-11 w-full min-w-0 rounded-lg border border-[#D9D9D9] px-3 text-sm"
          />
          <button
            type="button"
            onClick={handleCheckNickname}
            disabled={nickname.trim() === '' || checking}
            className="h-11 w-28 shrink-0 rounded-lg border border-[#212121] text-sm text-[#212121] disabled:border-[#D9D9D9] disabled:text-[#BDBDBD]"
          >
            중복 확인
          </button>
        </div>
        {/* 문구 자리 고정 (S17-1과 같음) */}
        <p className={`min-h-4 text-xs ${nicknameResult === 'AVAILABLE' ? 'text-[#2E7D32]' : 'text-[#D32F2F]'}`}>
          {nicknameResult ? NICKNAME_TEXT[nicknameResult] : ''}
        </p>

        {/* ④ 성별 칩 */}
        <p className={labelClass}>성별</p>
        <div className="flex gap-2">
          {[
            ['FEMALE', '여성'],
            ['MALE', '남성'],
          ].map(([value, label]) => (
            <button
              key={value}
              type="button"
              aria-pressed={gender === value}
              onClick={() => setGender(value)}
              className={`h-10 flex-1 rounded-full text-sm ${
                gender === value ? 'bg-[#212121] text-white' : 'border border-[#D9D9D9] bg-white text-[#212121]'
              }`}
            >
              {label}
            </button>
          ))}
        </div>

        {/* ⑤ 연령대 */}
        <label className={labelClass} htmlFor="signup-age">
          연령대
        </label>
        <select
          id="signup-age"
          value={ageLabel}
          onChange={(e) => setAgeLabel(e.target.value)}
          className="h-11 rounded-lg border border-[#D9D9D9] bg-white px-3 text-sm"
        >
          <option value="" disabled>
            연령대 선택
          </option>
          {Object.keys(AGE_GROUPS).map((label) => (
            <option key={label} value={label}>
              {label}
            </option>
          ))}
        </select>

        {/* ⑥ ⑦ 동의 */}
        <div className="mt-6 flex flex-col gap-3 rounded-lg border border-[#D9D9D9] p-4">
          <label className="flex items-center gap-2 text-sm font-bold text-[#212121]">
            <input type="checkbox" checked={allAgreed} onChange={toggleAll} className="h-5 w-5" />
            전체 동의
          </label>
          <hr className="border-[#EEEEEE]" />
          {AGREEMENTS.map(({ key, label, doc }) => (
            <div key={key} className="flex items-center">
              <label className="flex flex-1 items-center gap-2 text-sm text-[#212121]">
                <input
                  type="checkbox"
                  checked={agree[key]}
                  onChange={() => setAgree((prev) => ({ ...prev, [key]: !prev[key] }))}
                  className="h-5 w-5"
                />
                {label}
              </label>
              {doc && (
                <button
                  type="button"
                  onClick={() => setOpenDoc(doc)}
                  className="shrink-0 px-1 text-xs text-[#757575] underline"
                >
                  보기
                </button>
              )}
            </div>
          ))}
        </div>

        {/* ⑧ [가입 완료] */}
        <button
          type="submit"
          disabled={!canSubmit}
          className="mt-6 h-12 rounded-lg bg-[#212121] text-sm font-bold text-white disabled:bg-[#BDBDBD]"
        >
          {submitting ? '가입 중…' : '가입 완료'}
        </button>
      </form>
      
      {/* [보기]: 약관 글 (아래에서 올라오는 창) */}
      <BottomSheet
        open={openDoc != null}
        title={AGREEMENT_TEXTS[openDoc]?.title ?? ''}
        onClose={() => setOpenDoc(null)}
      >
        {openDoc &&
          AGREEMENT_TEXTS[openDoc].sections.map((section) => (
            <section key={section.heading} className="mb-4">
              <h3 className="text-sm font-bold text-[#212121]">{section.heading}</h3>
              <ul className="mt-1 flex list-disc flex-col gap-1 pl-4 text-sm text-[#424242]">
                {section.lines.map((line) => (
                  <li key={line} className="break-keep">
                    {line}
                  </li>
                ))}
              </ul>
            </section>
          ))}
      </BottomSheet>
    </div>
  )
}
