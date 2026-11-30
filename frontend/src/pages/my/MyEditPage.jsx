import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { checkNickname, updateMe } from '../../api/authApi'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import Dropdown from '../../components/common/Dropdown'
import PageHeader from '../../components/common/PageHeader'
import Popup from '../../components/common/Popup'
import ProfileAvatar from '../../components/common/ProfileAvatar'

// S8-1 내 정보 수정 (SB v1.2, API-ME-02). 본인 확인(S8-2)을 통과해야 들어옴 (10분)
// 바뀐 칸만 보냄 (퀴즈 1). [내 사진](PHOTO)은 사진 올리기 API(ME-04·05) 뒤에
const COLORS = [
  { value: '#F8C8C8', name: '빨강' },
  { value: '#FAD9B8', name: '주황' },
  { value: '#FAF0B5', name: '노랑' },
  { value: '#CDEBC6', name: '초록' },
  { value: '#BFDDF5', name: '파랑' },
  { value: '#C5CBEF', name: '남색' },
  { value: '#DCCBEF', name: '보라' },
  { value: '#FFFFFF', name: '흰색' },
  { value: '#4A4A4A', name: '검정' },
] // 서버 ProfileColor 9개와 같음 (이 밖의 값은 400)
const AGE_OPTIONS = [
  { value: 'TEENS', label: '10대' },
  { value: 'TWENTIES', label: '20대' },
  { value: 'THIRTIES', label: '30대' },
  { value: 'FORTIES', label: '40대' },
  { value: 'FIFTIES_PLUS', label: '50대 이상' },
]
const GENDERS = [
  ['FEMALE', '여성'],
  ['MALE', '남성'],
]

// 닉네임 규칙·문구 (S7 SignupInfoPage와 같음)
const NICKNAME_RULE = /^[가-힣a-zA-Z0-9]{2,20}$/
const NICKNAME_TEXT = {
  AVAILABLE: '사용할 수 있는 닉네임이에요',
  DUPLICATE: '이미 쓰고 있는 닉네임이에요.',
  FORBIDDEN: '사용할 수 없는 단어가 들어가 있어요.',
  INVALID: '2~20자 한글·영문·숫자로 입력해 주세요',
}

const labelClass = 'mt-5 text-sm font-medium text-[#212121]'
const chipClass = (on) =>
  `h-9 rounded-full px-4 text-sm ${on ? 'bg-[#212121] text-white' : 'border border-[#D9D9D9] bg-white text-[#212121]'}`

export default function MyEditPage() {
  const navigate = useNavigate()
  const { me, setMe } = useAuth()
  const showToast = useToast()

  const originalType = me.profile?.type ?? 'HORONGI'
  const originalColor = me.profile?.color ?? null

  const [form, setForm] = useState(() => ({
    nickname: me.nickname,
    gender: me.gender,
    ageGroup: me.ageGroup,
    profileType: originalType,
    profileColor: originalColor,
  }))
  const [nicknameResult, setNicknameResult] = useState(null) // AVAILABLE · DUPLICATE · FORBIDDEN · INVALID
  const [checking, setChecking] = useState(false)
  const [saving, setSaving] = useState(false)
  const [leaveOpen, setLeaveOpen] = useState(false)

  const set = (changes) => setForm((prev) => ({ ...prev, ...changes }))

  // ③ 종류 칩: 카카오 사진은 카카오 회원만, 지금 '내 사진'이면 그 칩도 보여 줌 (바꾸기만 가능)
  const typeOptions = [
    ['HORONGI', '기본'],
    ['NONE', '호롱이 없이'],
    ...(me.provider === 'KAKAO' ? [['KAKAO', '카카오 프로필 사진']] : []),
    ...(originalType === 'PHOTO' ? [['PHOTO', '내 사진']] : []),
  ]
  const photoLike = form.profileType === 'KAKAO' || form.profileType === 'PHOTO' // 배경색이 안 보임

  // 바뀐 칸만 모으기 (퀴즈 1)
  const nickname = form.nickname.trim()
  const nicknameChanged = nickname !== me.nickname
  const body = {}
  if (nicknameChanged) body.nickname = nickname
  if (form.gender !== me.gender) body.gender = form.gender
  if (form.ageGroup !== me.ageGroup) body.ageGroup = form.ageGroup
  if (form.profileType !== originalType) body.profileType = form.profileType
  if (form.profileColor !== originalColor) body.profileColor = form.profileColor
  const dirty = Object.keys(body).length > 0

  // 닉네임을 바꿨을 때만 [중복 확인] 통과가 필요 (퀴즈 2)
  const nicknameOk = !nicknameChanged || nicknameResult === 'AVAILABLE'
  const canSave = dirty && nicknameOk && !saving

  const handleNicknameChange = (value) => {
    set({ nickname: value })
    setNicknameResult(null) // 글자가 바뀌면 다시 확인
  }

  // ⑥ [중복 확인] (API-AUTH-08)
  const handleCheckNickname = () => {
    if (!NICKNAME_RULE.test(nickname)) {
      setNicknameResult('INVALID')
      return
    }
    setChecking(true)
    checkNickname(nickname)
      .then(({ result }) => setNicknameResult(result))
      .catch((err) => showToast(err.message))
      .finally(() => setChecking(false))
  }

  // ⑨ [저장] (API-ME-02)
  const handleSave = () => {
    setSaving(true)
    updateMe(body)
      .then((newMe) => {
        setMe(newMe) // 응답 = /api/me 모양 → 마이페이지에 바로 반영 (퀴즈 4)
        showToast('저장했어요')
        navigate('/me', { replace: true })
      })
      .catch((err) => {
        setSaving(false)
        if (err.code === 'REAUTH_REQUIRED') {
          // 본인 확인 10분이 지남 → 다시 확인 (퀴즈 3)
          showToast(err.message)
          navigate('/me/verify?for=edit', { replace: true })
        } else if (err.code === 'NICKNAME_DUPLICATED') {
          setNicknameResult('DUPLICATE') // 확인한 뒤 남이 먼저 가져감
        } else if (err.code === 'FORBIDDEN_WORD') {
          setNicknameResult('FORBIDDEN')
        } else {
          showToast(err.message)
        }
      })
  }

  // ① ←: 고친 게 있으면 팝업
  const leave = () => (window.history.state?.idx > 0 ? navigate(-1) : navigate('/me', { replace: true }))
  const handleBack = () => (dirty ? setLeaveOpen(true) : leave())

  return (
    <div className="flex flex-col">
      <PageHeader title="내 정보 수정" onBack={handleBack} />

      <div className="flex flex-col px-4 pb-6">
        {/* ② 미리보기 + ③ 종류 */}
        <p className={labelClass}>프로필</p>
        <div className="mt-2 flex items-center justify-between gap-4">
          <div className="flex flex-wrap gap-2">
            {typeOptions.map(([value, label]) => (
              <button
                key={value}
                type="button"
                aria-pressed={form.profileType === value}
                onClick={() => set({ profileType: value })}
                className={chipClass(form.profileType === value)}
              >
                {label}
              </button>
            ))}
          </div>
          <div className="flex shrink-0 flex-col items-center gap-1">
            <ProfileAvatar
              profile={{ type: form.profileType, color: form.profileColor, imageUrl: me.profile?.imageUrl }}
              size={88}
            />
            <span className="text-xs text-[#9E9E9E]">미리보기</span>
          </div>
        </div>

        {/* ④ 배경색 9개 (사진일 땐 흐리게, 누르면 기본으로 돌아감 - SB ③) */}
        <div className="mt-4 flex flex-wrap gap-2">
          {COLORS.map((c) => {
            const on = form.profileColor === c.value
            return (
              <button
                key={c.value}
                type="button"
                aria-label={`${c.name} 배경`}
                aria-pressed={on}
                onClick={() => set({ profileColor: c.value, ...(photoLike ? { profileType: 'HORONGI' } : {}) })}
                className={`h-8 w-8 rounded-full border ${on ? 'ring-2 ring-[#212121] ring-offset-2' : ''} ${
                  c.value === '#FFFFFF' ? 'border-[#D9D9D9]' : 'border-transparent'
                } ${photoLike ? 'opacity-40' : ''}`}
                style={{ backgroundColor: c.value }}
              />
            )
          })}
        </div>

        {/* ⑤ ⑥ 닉네임 + [중복 확인] */}
        <label className={labelClass} htmlFor="edit-nickname">
          닉네임
        </label>
        <div className="mt-2 flex gap-2">
          <input
            id="edit-nickname"
            value={form.nickname}
            maxLength={20}
            onChange={(e) => handleNicknameChange(e.target.value)}
            className="h-11 w-full min-w-0 rounded-lg border border-[#D9D9D9] px-3 text-sm"
          />
          <button
            type="button"
            onClick={handleCheckNickname}
            disabled={!nicknameChanged || nickname === '' || checking}
            className="h-11 w-28 shrink-0 rounded-lg border border-[#212121] text-sm text-[#212121] disabled:border-[#D9D9D9] disabled:text-[#BDBDBD]"
          >
            중복 확인
          </button>
        </div>
        <p className={`mt-1 min-h-4 text-xs ${nicknameResult === 'AVAILABLE' ? 'text-[#2E7D32]' : 'text-[#D32F2F]'}`}>
          {nicknameResult ? NICKNAME_TEXT[nicknameResult] : ''}
        </p>

        {/* ⑦ 성별 */}
        <p className={labelClass}>성별</p>
        <div className="mt-2 flex gap-2">
          {GENDERS.map(([value, label]) => (
            <button
              key={value}
              type="button"
              aria-pressed={form.gender === value}
              onClick={() => set({ gender: value })}
              className={`flex-1 ${chipClass(form.gender === value)}`}
            >
              {label}
            </button>
          ))}
        </div>

        {/* ⑧ 연령대 */}
        <p className={labelClass}>연령대</p>
        <div className="mt-2 flex">
          <Dropdown label="연령대" value={form.ageGroup} options={AGE_OPTIONS} onChange={(value) => set({ ageGroup: value })} />
        </div>

        {/* ⑨ [저장] */}
        <button
          type="button"
          onClick={handleSave}
          disabled={!canSave}
          className="mt-8 h-12 rounded-xl bg-[#212121] text-base font-bold text-white disabled:bg-[#BDBDBD]"
        >
          {saving ? '저장하는 중…' : '저장'}
        </button>
      </div>

      <Popup
        open={leaveOpen}
        message="수정한 내용이 저장되지 않아요"
        cancelLabel="계속 수정"
        confirmLabel="나가기"
        onCancel={() => setLeaveOpen(false)}
        onConfirm={leave}
      />
    </div>
  )
}
