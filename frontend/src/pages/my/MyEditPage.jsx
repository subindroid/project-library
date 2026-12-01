import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { checkNickname, updateMe, uploadProfileImage } from '../../api/authApi'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { prepareProfileImage } from '../../utils/prepareProfileImage'
import { clearReauthPassed } from '../../utils/reauthPurpose'
import Dropdown from '../../components/common/Dropdown'
import PageHeader from '../../components/common/PageHeader'
import Popup from '../../components/common/Popup'
import ProfileAvatar from '../../components/common/ProfileAvatar'

// S8-1 내 정보 수정 (SB v1.2, API-ME-02 · ME-04). 본인 확인(S8-2)을 통과해야 들어옴 (10분)
// 바뀐 칸만 보냄. [내 사진]은 고르면 미리보기만, [저장]을 눌러야 올림 (11/30: 미리보기가 별로일 수 있어서)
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

// 내 사진 (ME-04) 문구 (SB S8-1 11/13 문구표)
// 아이패드 등은 HEIC를 그대로 줌 → 받아서 jpg로 바꿈. 종류가 빈 칸으로 오는 기기도 있어서 이름 끝도 봄 (#102 수빈 확인)
const PHOTO_TYPES = ['image/jpeg', 'image/png', 'image/webp', 'image/heic', 'image/heif']
const isPhotoFile = (file) => PHOTO_TYPES.includes(file.type) || /\.(heic|heif)$/i.test(file.name)
const PHOTO_TEXT = {
  INVALID: 'jpg·png·webp, 5MB 이하만 올릴 수 있어요',
  REJECTED: '이 사진은 프로필로 쓸 수 없어요.\n다른 사진을 골라 주세요.',
  CHECK_FAILED: '지금은 사진을 확인할 수 없어요. 잠시 뒤에 다시 시도해 주세요.',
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

  // 고른 사진 (아직 안 올림): { file, url }. url = 미리보기용 내 기기 주소
  const fileInputRef = useRef(null)
  const [pendingPhoto, setPendingPhoto] = useState(null)
  const [preparing, setPreparing] = useState(false)
  const [rejectOpen, setRejectOpen] = useState(false)

  // 미리보기 주소는 다 쓰면 지움 (메모리 정리)
  useEffect(() => () => pendingPhoto && URL.revokeObjectURL(pendingPhoto.url), [pendingPhoto])

  const set = (changes) => setForm((prev) => ({ ...prev, ...changes }))

  // ③ 종류 칩: 카카오 사진은 카카오 회원만
  const typeOptions = [
    ['HORONGI', '기본'],
    ['NONE', '호롱이 없이'],
    ...(me.provider === 'KAKAO' ? [['KAKAO', '카카오 프로필 사진']] : []),
    ['PHOTO', '내 사진'],
  ]
  const photoLike = form.profileType === 'KAKAO' || form.profileType === 'PHOTO' // 배경색이 안 보임
  const photoPending = form.profileType === 'PHOTO' && pendingPhoto != null // 저장할 때 올릴 사진

  // [내 사진]: 고른 사진이나 이미 올린 사진이 있으면 그걸로, 없으면 사진 고르기 창
  const choosePhoto = () => {
    if (pendingPhoto || originalType === 'PHOTO') set({ profileType: 'PHOTO' })
    else fileInputRef.current?.click()
  }

  // 사진을 고르면 다듬어서 미리보기만 (올리는 건 [저장] 때)
  const handleFile = (e) => {
    const file = e.target.files?.[0]
    e.target.value = '' // 같은 사진을 다시 골라도 바뀐 걸로 알게
    if (!file) return
    if (!isPhotoFile(file)) {
      showToast(PHOTO_TEXT.INVALID)
      return
    }
    setPreparing(true)
    prepareProfileImage(file)
      .then((prepared) => {
        setPendingPhoto({ file: prepared, url: URL.createObjectURL(prepared) })
        set({ profileType: 'PHOTO' })
      })
      .catch(() => showToast(PHOTO_TEXT.INVALID)) // 못 읽는 사진
      .finally(() => setPreparing(false))
  }

  // 바뀐 칸만 모으기 (사진은 따로 올려서 profileType은 빼고 보냄)
  const nickname = form.nickname.trim()
  const nicknameChanged = nickname !== me.nickname
  const body = {}
  if (nicknameChanged) body.nickname = nickname
  if (form.gender !== me.gender) body.gender = form.gender
  if (form.ageGroup !== me.ageGroup) body.ageGroup = form.ageGroup
  if (form.profileType !== originalType && !photoPending) body.profileType = form.profileType
  if (form.profileColor !== originalColor) body.profileColor = form.profileColor
  const dirty = Object.keys(body).length > 0 || photoPending

  // 닉네임을 바꿨을 때만 [중복 확인] 통과가 필요
  const nicknameOk = !nicknameChanged || nicknameResult === 'AVAILABLE'
  const canSave = dirty && nicknameOk && !saving && !preparing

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

  // ⑨ [저장]: ① 고른 사진이 있으면 먼저 올림(ME-04, 검사) ② 나머지 칸 ME-02 ③ me 바꾸고 마이페이지로
  const handleSave = async () => {
    setSaving(true)
    try {
      if (photoPending) {
        const { profile } = await uploadProfileImage(pendingPhoto.file)
        // 사진은 이제 서버에 바뀜 → 화면도 바로 반영 (뒤의 ME-02가 실패해도, 다시 [저장]하면 사진은 안 올리고 남은 칸만, 수빈 리뷰 제안3)
        setMe({ ...me, profile })
        setPendingPhoto(null)
      }
      if (Object.keys(body).length > 0) setMe(await updateMe(body)) // 서버의 새 정보(사진 포함)
      showToast('저장했어요')
      navigate('/me', { replace: true })
    } catch (err) {
      setSaving(false)
      if (err.code === 'REAUTH_REQUIRED') {
        clearReauthPassed() // 화면 기록도 지움 (다음 [수정] 때 확인 화면으로)
        showToast(err.message) // 본인 확인 10분이 지남 → 다시 확인
        navigate('/me/verify?for=edit', { replace: true })
      } else if (err.code === 'IMAGE_REJECTED') {
        setRejectOpen(true)
      } else if (err.code === 'IMAGE_INVALID') {
        showToast(PHOTO_TEXT.INVALID)
      } else if (err.code === 'EXTERNAL_API_ERROR') {
        showToast(PHOTO_TEXT.CHECK_FAILED)
      } else if (err.code === 'NICKNAME_DUPLICATED') {
        setNicknameResult('DUPLICATE') // 확인한 뒤 남이 먼저 가져감
      } else if (err.code === 'FORBIDDEN_WORD') {
        setNicknameResult('FORBIDDEN')
      } else {
        showToast(err.message)
      }
    }
  }

  // ① ←: 고친 게 있으면 팝업
  const leave = () => (window.history.state?.idx > 0 ? navigate(-1) : navigate('/me', { replace: true }))
  const handleBack = () => (dirty ? setLeaveOpen(true) : leave())

  return (
    <div className="flex flex-col">
      <PageHeader title="내 정보 수정" onBack={handleBack} />

      <div className="flex flex-col px-4 pb-6">
        {/* ② 미리보기 + ③ 종류 (칩은 항상 같은 4개라 줄 수가 안 바뀜) */}
        <p className={labelClass}>프로필</p>
        <div className="mt-2 flex items-center justify-between gap-4">
          <div className="flex flex-wrap gap-2">
            {typeOptions.map(([value, label]) => (
              <button
                key={value}
                type="button"
                aria-pressed={form.profileType === value}
                onClick={() => (value === 'PHOTO' ? choosePhoto() : set({ profileType: value }))}
                disabled={preparing || saving}
                className={`${chipClass(form.profileType === value)} disabled:opacity-40`}
              >
                {label}
              </button>
            ))}
          </div>
          {/* 미리보기: 오른쪽 끝에 딱 붙지 않게 조금 안쪽으로 (mr-4) */}
          <div className="mr-6 flex shrink-0 flex-col items-center gap-1">
            <ProfileAvatar
              profile={{
                type: form.profileType,
                color: form.profileColor,
                imageUrl: photoPending ? pendingPhoto.url : me.profile?.imageUrl,
              }}
              size={88}
            />
            <span className="text-xs text-[#9E9E9E]">미리보기</span>
          </div>
        </div>
        {/* 사진 고르기 창 (화면엔 안 보임). accept로 아이폰 사진(HEIC)도 jpg로 바꿔서 줌 */}
        <input
          ref={fileInputRef}
          type="file"
          accept="image/jpeg,image/png,image/webp,image/heic,image/heif"
          onChange={handleFile}
          className="hidden"
        />
        {/* 사진 안내 + [다른 사진 고르기] 한 줄. 높이를 고정해서 생겼다 없어져도 아래 칸이 안 밀림 */}
        <div className="mt-2 flex h-5 items-center gap-2 text-xs text-[#616161]" aria-live="polite">
          {preparing ? (
            <span>사진을 불러오는 중…</span>
          ) : (
            form.profileType === 'PHOTO' && (
              <>
                <span className="truncate">{photoPending ? '[저장]하면 사진을 확인하고 바꿔요' : '지금 쓰는 내 사진'}</span>
                <button
                  type="button"
                  onClick={() => fileInputRef.current?.click()}
                  disabled={saving}
                  className="shrink-0 underline disabled:opacity-40"
                >
                  다른 사진 고르기
                </button>
              </>
            )
          )}
        </div>

        {/* ④ 배경색 9개 (사진일 땐 흐리게, 누르면 기본으로 돌아감 - SB ③) */}
        <div className="mt-2 flex flex-wrap gap-2">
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
          {saving ? (photoPending ? '사진을 확인하고 있어요…' : '저장하는 중…') : '저장'}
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

      {/* 부적절한 사진 (IMAGE_REJECTED). 왜 막혔는지는 안 보여 줌 (SB) */}
      <Popup
        open={rejectOpen}
        message={PHOTO_TEXT.REJECTED}
        cancelLabel="닫기"
        confirmLabel="다른 사진 고르기"
        onCancel={() => setRejectOpen(false)}
        onConfirm={() => {
          setRejectOpen(false)
          fileInputRef.current?.click()
        }}
      />
    </div>
  )
}
