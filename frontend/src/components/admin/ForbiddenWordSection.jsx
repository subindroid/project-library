import { useEffect, useState } from 'react'
import { addAdminForbiddenWord, deleteAdminForbiddenWord, getAdminForbiddenWords } from '../../api/adminApi'
import Popup from '../common/Popup'
import { useToast } from '../../context/ToastContext'

// A5 금칙어 관리 (API-ADM-21, REQ-ADM-06 ⑤ 필수)
// 닉네임·리뷰가 같은 목록을 씀. 고치기는 없음 → 지우고 다시 넣기
// 서버가 공백을 빼고 영어는 소문자로 바꿔 저장 → 목록에는 바뀐 모양으로 보임
const SIZE = 20

// "2026-12-03T14:00:00+09:00" → "2026.12.03"
const toDate = (iso) => (iso ? iso.slice(0, 10).replaceAll('-', '.') : '-')

export default function ForbiddenWordSection() {
  const showToast = useToast()
  const [keyword, setKeyword] = useState('') // 검색 칸 글자
  const [search, setSearch] = useState('') // [검색]을 눌렀을 때의 글자 (치는 동안 매번 부르지 않게)
  const [page, setPage] = useState(0)
  const [reload, setReload] = useState(0) // 추가·삭제 뒤 목록 다시 부르기
  const [result, setResult] = useState({ key: null, data: null, failed: false })
  const [newWord, setNewWord] = useState('')
  const [saving, setSaving] = useState(false) // 추가 버튼 두 번 눌림 막기
  const [confirm, setConfirm] = useState(null) // 지울 금칙어 { id, word }

  // 이름표: 검색어·쪽·다시 부르기가 바뀌면 이름표도 바뀜 → 결과 이름표와 다르면 "불러오는 중" (공지 표와 같은 방식)
  const requestKey = `${search}|${page}|${reload}`
  const loading = result.key !== requestKey

  useEffect(() => {
    let ignore = false
    getAdminForbiddenWords({ keyword: search || undefined, page, size: SIZE })
      .then((data) => {
        if (!ignore) setResult({ key: requestKey, data, failed: false })
      })
      .catch(() => {
        if (!ignore) setResult((prev) => ({ key: requestKey, data: prev.data, failed: true }))
      })
    return () => {
      ignore = true
    }
  }, [search, page, requestKey])

  const items = result.data?.items ?? []
  const totalCount = result.data?.totalCount ?? 0
  const totalPages = Math.max(1, Math.ceil(totalCount / SIZE))

  const handleSearch = (e) => {
    e.preventDefault() // form 제출로 화면이 새로 고쳐지지 않게
    setSearch(keyword.trim())
    setPage(0)
  }

  const handleAdd = (e) => {
    e.preventDefault()
    const word = newWord.trim()
    if (!word || saving) return
    setSaving(true)
    addAdminForbiddenWord(word)
      .then((saved) => {
        setNewWord('')
        setPage(0)
        setReload((n) => n + 1)
        showToast(`'${saved.word}'를 금칙어로 넣었어요`)
      })
      // 409 DUPLICATED = 이미 있음. 그 밖(400 등)은 서버 문구 그대로
      .catch((err) => showToast(err.status === 409 ? '이미 있는 금칙어예요' : err.message))
      .finally(() => setSaving(false))
  }

  const handleDelete = () => {
    const target = confirm
    setConfirm(null)
    deleteAdminForbiddenWord(target.id)
      .then(() => {
        // 이 쪽의 마지막 한 줄을 지웠으면 앞 쪽으로
        if (items.length === 1 && page > 0) setPage((p) => p - 1)
        setReload((n) => n + 1)
        showToast(`'${target.word}'를 지웠어요`)
      })
      .catch((err) => showToast(err.message))
  }

  return (
    <section className="rounded-xl border border-[#E0E0E0] bg-white p-5">
      <h2 className="mb-3 text-base font-bold">금칙어</h2>

      <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
        <form onSubmit={handleAdd} className="flex items-center gap-2">
          <input
            value={newWord}
            onChange={(e) => setNewWord(e.target.value)}
            maxLength={50}
            placeholder="넣을 금칙어"
            aria-label="넣을 금칙어"
            className="h-9 w-48 rounded-lg border border-[#D9D9D9] px-3 text-sm"
          />
          <button
            type="submit"
            disabled={!newWord.trim() || saving}
            className="rounded-lg bg-primary px-4 py-2 text-sm text-white disabled:opacity-40"
          >
            추가
          </button>
        </form>
        <form onSubmit={handleSearch} className="flex items-center gap-2">
          <input
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
            placeholder="금칙어 검색"
            aria-label="금칙어 검색"
            className="h-9 w-44 rounded-lg border border-[#D9D9D9] px-3 text-sm"
          />
          <button type="submit" className="rounded-lg border border-[#D9D9D9] px-4 py-2 text-sm">
            검색
          </button>
        </form>
      </div>

      {result.failed && !loading ? (
        <div className="flex flex-col items-center gap-3 py-10 text-sm text-[#616161]">
          <p>금칙어를 불러오지 못했어요.</p>
          <button type="button" onClick={() => setReload((n) => n + 1)} className="rounded-lg border border-[#D9D9D9] px-4 py-2">
            다시 시도
          </button>
        </div>
      ) : (
        <div className={loading ? 'opacity-50' : ''} aria-busy={loading}>
          <table className="w-full table-fixed text-left text-sm">
            <thead className="border-y border-[#E0E0E0] bg-[#FAFAFA] text-xs text-[#616161]">
              <tr>
                <th className="px-3 py-2 font-medium">금칙어</th>
                <th className="w-32 px-3 py-2 font-medium">넣은 사람</th>
                <th className="w-32 px-3 py-2 font-medium">넣은 날</th>
                <th className="w-24 px-3 py-2 font-medium">
                  <span className="sr-only">관리</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {items.map((w) => (
                <tr key={w.id} className="border-b border-[#F0F0F0]">
                  <td className="truncate px-3 py-2.5" title={w.word}>
                    {w.word}
                  </td>
                  {/* 처음 넣어 둔 목록(seed)은 넣은 관리자가 없음 */}
                  <td className="px-3 py-2.5 text-[#616161]">{w.createdBy == null ? '기본 목록' : `#${w.createdBy}`}</td>
                  <td className="px-3 py-2.5 text-[#616161]">{toDate(w.createdAt)}</td>
                  <td className="px-3 py-2.5 text-right">
                    <button
                      type="button"
                      onClick={() => setConfirm(w)}
                      className="rounded-md border border-[#D9D9D9] px-2.5 py-1 text-xs text-[#9E9E9E]"
                    >
                      지우기
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>

          {!loading && items.length === 0 && (
            <p className="py-10 text-center text-sm text-[#9E9E9E]">{search ? '찾는 금칙어가 없어요' : '아직 금칙어가 없어요'}</p>
          )}

          <div className="mt-4 flex items-center justify-between text-sm">
            <span className="text-[#616161]">총 {totalCount}개</span>
            <div className="flex items-center gap-3">
              <button
                type="button"
                onClick={() => setPage((p) => p - 1)}
                disabled={page === 0 || loading}
                className="rounded-md border border-[#D9D9D9] px-3 py-1 disabled:opacity-40"
              >
                이전
              </button>
              <span>
                {page + 1} / {totalPages}
              </span>
              <button
                type="button"
                onClick={() => setPage((p) => p + 1)}
                disabled={page + 1 >= totalPages || loading}
                className="rounded-md border border-[#D9D9D9] px-3 py-1 disabled:opacity-40"
              >
                다음
              </button>
            </div>
          </div>
        </div>
      )}

      <p className="mt-3 text-xs text-[#9E9E9E]">
        닉네임과 리뷰에 같이 쓰여요. 띄어쓰기는 빼고, 영어는 소문자로 바꿔 저장해요. 고치려면 지우고 다시 넣어 주세요.
      </p>

      <Popup
        open={confirm != null}
        message={`'${confirm?.word}'\n이 금칙어를 지울까요?`}
        confirmLabel="지우기"
        onCancel={() => setConfirm(null)}
        onConfirm={handleDelete}
      />
    </section>
  )
}
