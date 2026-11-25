import { useEffect, useState } from 'react'
import { Search } from 'lucide-react'
import { changeMemberRole, getAdminMembers } from '../../api/adminApi'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import Dropdown from '../../components/common/Dropdown'
import Popup from '../../components/common/Popup'

// A4 회원 · 리뷰 (관리자)
// 지금 하는 것: ① 회원 검색(닉네임·이메일, 역할) ② 회원 표 + 역할 바꾸기
// 아직 안 하는 것(서버 API 없음): 정지, 가입 방법·가입일 필터, ③ 리뷰 숨김, ④ 프로필 사진 되돌리기
const SIZE = 20
const ROLE_OPTIONS = [
  { value: '', label: '역할: 전체' },
  { value: 'USER', label: 'USER' },
  { value: 'ADMIN', label: 'ADMIN' },
]
const PROVIDER_TEXT = { LOCAL: '이메일', KAKAO: '카카오' }

// "2026-11-18T14:00:00+09:00" → "2026.11.18"
const toDate = (iso) => (iso ? iso.slice(0, 10).replaceAll('-', '.') : '-')

export default function AdminMemberPage() {
  const { me } = useAuth()
  const showToast = useToast()

  const [draft, setDraft] = useState('') // 검색창에 치는 중인 글자
  const [query, setQuery] = useState({ keyword: '', role: '', page: 0 }) // 실제로 서버에 물어볼 조건
  const [retry, setRetry] = useState(0) // [다시 시도] 누를 때마다 +1
  const [result, setResult] = useState({ key: null, data: null, failed: false })
  const [target, setTarget] = useState(null) // 역할 바꾸기 팝업에 띄울 회원

  // 이름표: 조건이 바뀌면 이름표도 바뀜 → 결과 이름표와 다르면 "불러오는 중"
  const requestKey = `${query.keyword}|${query.role}|${query.page}|${retry}`
  const loading = result.key !== requestKey

  useEffect(() => {
    let ignore = false
    getAdminMembers({
      keyword: query.keyword || undefined, // 빈 칸이면 아예 안 보냄
      role: query.role || undefined,
      page: query.page,
      size: SIZE,
    })
      .then((data) => {
        if (!ignore) setResult({ key: requestKey, data, failed: false })
      })
      .catch(() => {
        if (!ignore) setResult((prev) => ({ key: requestKey, data: prev.data, failed: true }))
      })
    return () => {
      ignore = true
    }
  }, [query, requestKey])

  const data = result.data
  const items = data?.items ?? []
  const totalCount = data?.totalCount ?? 0
  const totalPages = Math.max(1, Math.ceil(totalCount / SIZE))
  const hasNext = (query.page + 1) * SIZE < totalCount // 지금까지 본 사람 수 < 전체면 다음 쪽 있음

  const handleSearch = (e) => {
    e.preventDefault() // 폼 기본 동작(새로고침) 막기
    setQuery((q) => ({ ...q, keyword: draft.trim(), page: 0 }))
  }

  const handleRole = (role) => setQuery((q) => ({ ...q, role, page: 0 }))
  const goPage = (page) => setQuery((q) => ({ ...q, page }))

  const nextRole = target?.role === 'ADMIN' ? 'USER' : 'ADMIN'

  const handleConfirm = () => {
    const member = target
    const role = nextRole
    setTarget(null)
    changeMemberRole(member.id, role)
      .then((updated) => {
        // 표에서 그 줄만 바꿔 끼움 (목록을 다시 안 불러도 됨)
        setResult((prev) => ({
          ...prev,
          data: { ...prev.data, items: prev.data.items.map((m) => (m.id === updated.id ? updated : m)) },
        }))
        showToast(`${updated.nickname} 님을 ${role}(으)로 바꿨어요`)
      })
      .catch((err) => showToast(err.message))
  }

  return (
    <div className="flex flex-col gap-5">
      <h1 className="text-2xl font-bold">회원 · 리뷰</h1>

      <section className="rounded-xl border border-[#E0E0E0] bg-white p-5">
        <h2 className="mb-3 text-base font-bold">회원</h2>

        {/* ① 검색 */}
        <div className="mb-4 flex items-center gap-2">
          <form onSubmit={handleSearch} className="flex w-80 items-center gap-2">
            <div className="relative flex-1">
              <input
                type="search"
                value={draft}
                onChange={(e) => setDraft(e.target.value)}
                maxLength={50}
                placeholder="닉네임 · 이메일 검색"
                aria-label="닉네임 또는 이메일 검색"
                className="h-10 w-full rounded-lg border border-[#D9D9D9] pr-3 pl-9 text-sm"
              />
              <Search
                size={16}
                className="pointer-events-none absolute top-1/2 left-3 -translate-y-1/2 text-[#9E9E9E]"
                aria-hidden="true"
              />
            </div>
            <button type="submit" className="h-10 rounded-lg bg-[#212121] px-4 text-sm text-white">
              검색
            </button>
          </form>
          <div className="w-36">
            <Dropdown label="역할" value={query.role} options={ROLE_OPTIONS} onChange={handleRole} />
          </div>
          <p className="ml-auto text-xs text-[#9E9E9E]">탈퇴한 회원은 목록에 나오지 않아요</p>
        </div>

        {/* ② 표 */}
        {result.failed && !loading ? (
          <div className="flex flex-col items-center gap-3 py-12 text-sm text-[#616161]">
            <p>회원 목록을 불러오지 못했어요.</p>
            <button
              type="button"
              onClick={() => setRetry((n) => n + 1)}
              className="rounded-lg border border-[#D9D9D9] px-4 py-2"
            >
              다시 시도
            </button>
          </div>
        ) : (
          <div className={loading ? 'opacity-50' : ''} aria-busy={loading}>
            <table className="w-full table-fixed text-left text-sm">
              <thead className="border-y border-[#E0E0E0] bg-[#FAFAFA] text-xs text-[#616161]">
                <tr>
                  <th className="px-3 py-2 font-medium">닉네임</th>
                  <th className="w-[28%] px-3 py-2 font-medium">이메일</th>
                  <th className="px-3 py-2 font-medium">가입 방법</th>
                  <th className="px-3 py-2 font-medium">가입일</th>
                  <th className="px-3 py-2 font-medium">역할</th>
                  <th className="px-3 py-2 font-medium">
                    <span className="sr-only">역할 바꾸기</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {items.map((m) => (
                  <tr key={m.id} className="border-b border-[#F0F0F0]">
                    <td className="truncate px-3 py-3">{m.nickname}</td>
                    <td className="truncate px-3 py-3 text-[#616161]">{m.email ?? '-'}</td>
                    <td className="px-3 py-3">{PROVIDER_TEXT[m.provider] ?? m.provider}</td>
                    <td className="px-3 py-3">{toDate(m.createdAt)}</td>
                    <td className={`px-3 py-3 ${m.role === 'ADMIN' ? 'font-bold' : ''}`}>{m.role}</td>
                    <td className="px-3 py-3 text-right">
                      {m.id === me.id ? (
                        <span className="text-xs text-[#9E9E9E]">(본인 · 변경 불가)</span>
                      ) : (
                        <button
                          type="button"
                          onClick={() => setTarget(m)}
                          disabled={loading}
                          className="rounded-md border border-[#D9D9D9] px-3 py-1 text-xs hover:bg-[#F5F5F5]"
                        >
                          {m.role === 'ADMIN' ? 'USER로 바꾸기' : 'ADMIN으로 바꾸기'}
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>

            {!loading && items.length === 0 && (
              <p className="py-12 text-center text-sm text-[#9E9E9E]">
                {query.keyword || query.role ? '조건에 맞는 회원이 없어요' : '아직 회원이 없어요'}
              </p>
            )}

            {/* 페이지 넘기기 */}
            <div className="mt-4 flex items-center justify-between text-sm">
              <span className="text-[#616161]">총 {totalCount}명</span>
              <div className="flex items-center gap-3">
                <button
                  type="button"
                  onClick={() => goPage(query.page - 1)}
                  disabled={query.page === 0 || loading}
                  className="rounded-md border border-[#D9D9D9] px-3 py-1 disabled:opacity-40"
                >
                  이전
                </button>
                <span>
                  {query.page + 1} / {totalPages}
                </span>
                <button
                  type="button"
                  onClick={() => goPage(query.page + 1)}
                  disabled={!hasNext || loading}
                  className="rounded-md border border-[#D9D9D9] px-3 py-1 disabled:opacity-40"
                >
                  다음
                </button>
              </div>
            </div>
          </div>
        )}
      </section>

      <p className="text-xs text-[#9E9E9E]">
        정지, 최근 리뷰 숨김, 프로필 사진 되돌리기는 서버 기능이 생기면 붙일 예정이에요.
      </p>

      <Popup
        open={target != null}
        message={`${target?.nickname} 님을 ${nextRole}(으)로 바꿀까요?\n바뀐 역할은 그 회원이 다시 로그인해야 적용돼요.`}
        confirmLabel="바꾸기"
        onCancel={() => setTarget(null)}
        onConfirm={handleConfirm}
      />
    </div>
  )
}
