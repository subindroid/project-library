import { useEffect, useState } from 'react'
import {
  addAdminGenreKeyword,
  createAdminGenre,
  deleteAdminGenreKeyword,
  getAdminGenreKeywords,
  getAdminGenres,
  updateAdminGenre,
  updateAdminGenreKeyword,
} from '../../api/adminApi'
import Popup from '../common/Popup'
import { useToast } from '../../context/ToastContext'

// A5 장르 · 추천 마법사 키워드 칩 관리 (API-ADM-14 · 22, REQ-ADM-06 ① ②)
// 위: 장르 표 (추가 · 이름/KDC 고치기 · 순서 ↑↓)
// 아래: 고른 장르의 칩 (추가 · 글자 고치기 · 순서 ↑↓ · 지우기)
// 장르 지우기는 없음 (API에 없음: 지우면 칩·추천 기록이 같이 꼬여서)

// 서버 오류의 detail.field → 화면 문구 (서버 공통 문구 "입력값을 확인해 주세요."보다 알아보기 쉽게)
const FIELD_TEXT = {
  name: '장르 이름은 1~20자로 써 주세요 (줄바꿈 안 됨)',
  sortOrder: '순서는 1~999 숫자로 써 주세요',
  kdcPrefixes: 'KDC 앞자리는 숫자 1~3자리, 최대 10개예요 (쉼표로 나눠 주세요)',
  keyword: '칩은 1~30자로 써 주세요 (줄바꿈 안 됨)',
  lastKeyword: '장르마다 칩이 하나는 있어야 해요. 새 칩을 먼저 넣고 지워 주세요',
}
const DUPLICATED_TEXT = { name: '이미 있는 장르 이름이에요', keyword: '이 장르에 이미 있는 칩이에요' }

// 오류 → 토스트 문구
const errorText = (err) => {
  const field = err.detail?.field
  if (err.status === 409 && DUPLICATED_TEXT[field]) return DUPLICATED_TEXT[field]
  return FIELD_TEXT[field] ?? err.message
}

// "813, 823 ,  " → ["813", "823"] (빈 칸은 버림, 숫자 검사는 서버가 함)
const toKdcList = (text) =>
  text
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean)

// 순서 바꾸기: 목록에서 index를 위(-1)/아래(+1)로 옮긴 새 배열
const move = (list, index, dir) => {
  const next = [...list]
  ;[next[index], next[index + dir]] = [next[index + dir], next[index]]
  return next
}

// 옮긴 뒤 순서를 1, 2, 3…으로 다시 매김 → 바뀐 줄만 PATCH (sortOrder가 같은 줄이 있어도 확실히 바뀌게)
const renumber = (list, update) =>
  Promise.all(list.map((item, i) => (item.sortOrder === i + 1 ? null : update(item.id, { sortOrder: i + 1 }))))

// ── 장르 한 줄 고치기 칸 ──
function GenreEditRow({ genre, onSave, onCancel }) {
  const [name, setName] = useState(genre.name)
  const [kdc, setKdc] = useState(genre.kdcPrefixes.join(', '))

  const handleSubmit = (e) => {
    e.preventDefault()
    // 바뀐 칸만 보냄 (PATCH)
    const body = {}
    if (name.trim() !== genre.name) body.name = name.trim()
    const nextKdc = toKdcList(kdc)
    if (nextKdc.join(',') !== genre.kdcPrefixes.join(',')) body.kdcPrefixes = nextKdc
    onSave(body)
  }

  return (
    <tr className="border-b border-[#F0F0F0] bg-[#FFFBF5]">
      <td className="px-3 py-2 text-[#616161]">{genre.sortOrder}</td>
      <td className="px-3 py-2">
        <input
          value={name}
          onChange={(e) => setName(e.target.value)}
          maxLength={20}
          aria-label="장르 이름"
          className="h-8 w-full rounded-md border border-[#D9D9D9] px-2 text-sm"
        />
      </td>
      <td className="px-3 py-2">
        <input
          value={kdc}
          onChange={(e) => setKdc(e.target.value)}
          placeholder="예) 813, 823"
          aria-label="KDC 앞자리"
          className="h-8 w-full rounded-md border border-[#D9D9D9] px-2 text-sm"
        />
      </td>
      <td className="px-3 py-2 text-[#616161]">{genre.keywordCount}</td>
      <td className="px-3 py-2">
        <form onSubmit={handleSubmit} className="flex justify-end gap-1.5">
          <button type="submit" className="rounded-md bg-primary px-2.5 py-1 text-xs text-white">
            저장
          </button>
          <button type="button" onClick={onCancel} className="rounded-md border border-[#D9D9D9] px-2.5 py-1 text-xs">
            취소
          </button>
        </form>
      </td>
    </tr>
  )
}

// ── 고른 장르의 칩 ──
function KeywordPanel({ genre, onChanged }) {
  const showToast = useToast()
  const [reload, setReload] = useState(0)
  const [result, setResult] = useState({ key: null, items: [], failed: false })
  const [newKeyword, setNewKeyword] = useState('')
  const [editing, setEditing] = useState(null) // { id, text } 고치는 중인 칩
  const [busy, setBusy] = useState(false) // 저장 중에는 버튼 막기 (순서 바꾸기는 PATCH 여러 번)
  const [confirm, setConfirm] = useState(null) // 지울 칩

  const requestKey = `${genre.id}|${reload}`
  const loading = result.key !== requestKey

  useEffect(() => {
    let ignore = false
    getAdminGenreKeywords(genre.id)
      .then((items) => {
        if (!ignore) setResult({ key: requestKey, items, failed: false })
      })
      .catch(() => {
        if (!ignore) setResult({ key: requestKey, items: [], failed: true })
      })
    return () => {
      ignore = true
    }
  }, [genre.id, requestKey])

  const items = result.items

  // 칩이 바뀌면 칩 목록 + 위 장르 표(칩 수)도 새로
  const run = (promise, message) => {
    setBusy(true)
    promise
      .then(() => {
        setReload((n) => n + 1)
        onChanged()
        if (message) showToast(message)
      })
      .catch((err) => {
        setReload((n) => n + 1) // 순서 바꾸기가 중간에 실패해도 서버 상태로 다시 그림
        showToast(errorText(err))
      })
      .finally(() => setBusy(false))
  }

  const handleAdd = (e) => {
    e.preventDefault()
    const keyword = newKeyword.trim()
    if (!keyword || busy) return
    setBusy(true)
    addAdminGenreKeyword(genre.id, { keyword }) // 순서를 안 보내면 맨 뒤
      .then(() => {
        setNewKeyword('')
        setReload((n) => n + 1)
        onChanged()
        showToast(`'${keyword}' 칩을 넣었어요`)
      })
      .catch((err) => showToast(errorText(err)))
      .finally(() => setBusy(false))
  }

  const handleEditSave = (e) => {
    e.preventDefault()
    const text = editing.text.trim()
    const chip = items.find((k) => k.id === editing.id)
    setEditing(null)
    if (!chip || text === chip.keyword) return // 안 바뀌었으면 보내지 않음
    run(updateAdminGenreKeyword(chip.id, { keyword: text }), '칩을 고쳤어요')
  }

  const handleDelete = () => {
    const chip = confirm
    setConfirm(null)
    run(deleteAdminGenreKeyword(chip.id), `'${chip.keyword}' 칩을 지웠어요`)
  }

  return (
    <div className="mt-5 rounded-lg border border-[#E0E0E0] p-4">
      <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
        <h3 className="text-sm font-bold">‘{genre.name}’ 키워드 칩 (추천 마법사 2/5)</h3>
        <form onSubmit={handleAdd} className="flex items-center gap-2">
          <input
            value={newKeyword}
            onChange={(e) => setNewKeyword(e.target.value)}
            maxLength={30}
            placeholder="넣을 칩"
            aria-label="넣을 칩"
            className="h-9 w-40 rounded-lg border border-[#D9D9D9] px-3 text-sm"
          />
          <button
            type="submit"
            disabled={!newKeyword.trim() || busy}
            className="rounded-lg bg-primary px-4 py-2 text-sm text-white disabled:opacity-40"
          >
            칩 추가
          </button>
        </form>
      </div>

      {result.failed && !loading ? (
        <p className="py-6 text-center text-sm text-[#616161]">칩을 불러오지 못했어요.</p>
      ) : (
        <ul className={`flex flex-col gap-1.5 ${loading || busy ? 'opacity-50' : ''}`} aria-busy={loading || busy}>
          {items.map((k, i) => (
            <li key={k.id} className="flex items-center gap-2 rounded-md border border-[#F0F0F0] px-3 py-1.5 text-sm">
              <span className="w-6 text-[#9E9E9E]">{i + 1}</span>
              {editing?.id === k.id ? (
                <form onSubmit={handleEditSave} className="flex flex-1 items-center gap-1.5">
                  <input
                    value={editing.text}
                    onChange={(e) => setEditing({ id: k.id, text: e.target.value })}
                    maxLength={30}
                    aria-label="칩 글자"
                    className="h-8 flex-1 rounded-md border border-[#D9D9D9] px-2 text-sm"
                  />
                  <button type="submit" className="rounded-md bg-primary px-2.5 py-1 text-xs text-white">
                    저장
                  </button>
                  <button type="button" onClick={() => setEditing(null)} className="rounded-md border border-[#D9D9D9] px-2.5 py-1 text-xs">
                    취소
                  </button>
                </form>
              ) : (
                <>
                  <span className="flex-1 truncate" title={k.keyword}>
                    {k.keyword}
                  </span>
                  <button
                    type="button"
                    aria-label={`${k.keyword} 위로`}
                    disabled={i === 0 || busy || loading}
                    onClick={() => run(renumber(move(items, i, -1), updateAdminGenreKeyword))}
                    className="rounded-md border border-[#D9D9D9] px-2 py-1 text-xs disabled:opacity-30"
                  >
                    ↑
                  </button>
                  <button
                    type="button"
                    aria-label={`${k.keyword} 아래로`}
                    disabled={i === items.length - 1 || busy || loading}
                    onClick={() => run(renumber(move(items, i, 1), updateAdminGenreKeyword))}
                    className="rounded-md border border-[#D9D9D9] px-2 py-1 text-xs disabled:opacity-30"
                  >
                    ↓
                  </button>
                  <button
                    type="button"
                    disabled={busy}
                    onClick={() => setEditing({ id: k.id, text: k.keyword })}
                    className="rounded-md border border-[#D9D9D9] px-2.5 py-1 text-xs"
                  >
                    고치기
                  </button>
                  {/* 마지막 칩은 서버가 400으로 막음 → 버튼도 막아 둠 */}
                  <button
                    type="button"
                    disabled={busy || items.length <= 1}
                    title={items.length <= 1 ? '장르마다 칩이 하나는 있어야 해요' : undefined}
                    onClick={() => setConfirm(k)}
                    className="rounded-md border border-[#D9D9D9] px-2.5 py-1 text-xs text-[#9E9E9E] disabled:opacity-40"
                  >
                    지우기
                  </button>
                </>
              )}
            </li>
          ))}
        </ul>
      )}
      {!loading && !result.failed && items.length === 0 && (
        <p className="py-6 text-center text-sm text-[#A8352A]">칩이 없어요. 칩을 하나 이상 넣어야 마법사에서 이 장르를 고를 수 있어요.</p>
      )}

      <Popup
        open={confirm != null}
        message={`'${confirm?.keyword}'\n이 칩을 지울까요?`}
        confirmLabel="지우기"
        onCancel={() => setConfirm(null)}
        onConfirm={handleDelete}
      />
    </div>
  )
}

export default function GenreKeywordSection() {
  const showToast = useToast()
  const [reload, setReload] = useState(0)
  const [result, setResult] = useState({ key: null, items: [], failed: false })
  const [editingId, setEditingId] = useState(null) // 이름·KDC 고치는 장르
  const [selectedId, setSelectedId] = useState(null) // 칩을 보는 장르
  const [busy, setBusy] = useState(false)
  const [newName, setNewName] = useState('')
  const [newKdc, setNewKdc] = useState('')

  const loading = result.key !== reload

  useEffect(() => {
    let ignore = false
    getAdminGenres()
      .then((items) => {
        if (!ignore) setResult({ key: reload, items, failed: false })
      })
      .catch(() => {
        if (!ignore) setResult((prev) => ({ key: reload, items: prev.items, failed: true }))
      })
    return () => {
      ignore = true
    }
  }, [reload])

  const genres = result.items
  const selected = genres.find((g) => g.id === selectedId) ?? null

  const run = (promise, message, after) => {
    setBusy(true)
    promise
      .then(() => {
        after?.()
        setReload((n) => n + 1)
        if (message) showToast(message)
      })
      .catch((err) => {
        setReload((n) => n + 1)
        showToast(errorText(err))
      })
      .finally(() => setBusy(false))
  }

  const handleCreate = (e) => {
    e.preventDefault()
    const name = newName.trim()
    if (!name || busy) return
    run(createAdminGenre({ name, kdcPrefixes: toKdcList(newKdc) }), `'${name}' 장르를 넣었어요. 칩도 넣어 주세요`, () => {
      setNewName('')
      setNewKdc('')
    })
  }

  const handleEditSave = (genre, body) => {
    if (Object.keys(body).length === 0) {
      setEditingId(null) // 바뀐 게 없으면 그냥 닫기 (빈 PATCH는 서버가 400)
      return
    }
    run(updateAdminGenre(genre.id, body), '장르를 고쳤어요', () => setEditingId(null))
  }

  return (
    <section className="rounded-xl border border-[#E0E0E0] bg-white p-5">
      <h2 className="mb-3 text-base font-bold">장르 · 키워드 칩</h2>

      <form onSubmit={handleCreate} className="mb-4 flex flex-wrap items-center gap-2">
        <input
          value={newName}
          onChange={(e) => setNewName(e.target.value)}
          maxLength={20}
          placeholder="새 장르 이름"
          aria-label="새 장르 이름"
          className="h-9 w-40 rounded-lg border border-[#D9D9D9] px-3 text-sm"
        />
        <input
          value={newKdc}
          onChange={(e) => setNewKdc(e.target.value)}
          placeholder="KDC 앞자리 (예: 813, 823)"
          aria-label="새 장르 KDC 앞자리"
          className="h-9 w-56 rounded-lg border border-[#D9D9D9] px-3 text-sm"
        />
        <button type="submit" disabled={!newName.trim() || busy} className="rounded-lg bg-primary px-4 py-2 text-sm text-white disabled:opacity-40">
          장르 추가
        </button>
      </form>

      {result.failed && !loading && genres.length === 0 ? (
        <div className="flex flex-col items-center gap-3 py-10 text-sm text-[#616161]">
          <p>장르를 불러오지 못했어요.</p>
          <button type="button" onClick={() => setReload((n) => n + 1)} className="rounded-lg border border-[#D9D9D9] px-4 py-2">
            다시 시도
          </button>
        </div>
      ) : (
        <div className={loading || busy ? 'opacity-50' : ''} aria-busy={loading || busy}>
          <table className="w-full table-fixed text-left text-sm">
            <thead className="border-y border-[#E0E0E0] bg-[#FAFAFA] text-xs text-[#616161]">
              <tr>
                <th className="w-14 px-3 py-2 font-medium">순서</th>
                <th className="px-3 py-2 font-medium">장르</th>
                <th className="px-3 py-2 font-medium">KDC 앞자리</th>
                <th className="w-16 px-3 py-2 font-medium">칩 수</th>
                <th className="w-[260px] px-3 py-2 font-medium">
                  <span className="sr-only">관리</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {genres.map((g, i) =>
                editingId === g.id ? (
                  <GenreEditRow key={g.id} genre={g} onSave={(body) => handleEditSave(g, body)} onCancel={() => setEditingId(null)} />
                ) : (
                  <tr key={g.id} className={`border-b border-[#F0F0F0] ${selectedId === g.id ? 'bg-[#FFF3E6]' : ''}`}>
                    <td className="px-3 py-2.5 text-[#616161]">{g.sortOrder}</td>
                    <td className="truncate px-3 py-2.5" title={g.name}>
                      {g.name}
                    </td>
                    <td className="truncate px-3 py-2.5 text-[#616161]">{g.kdcPrefixes.length ? g.kdcPrefixes.join(', ') : '-'}</td>
                    {/* 칩 0개 장르는 마법사 2/5를 못 넘어감 → 빨갛게 */}
                    <td className={`px-3 py-2.5 ${g.keywordCount === 0 ? 'font-bold text-[#A8352A]' : ''}`}>{g.keywordCount}</td>
                    <td className="px-3 py-2.5">
                      <div className="flex justify-end gap-1.5">
                        <button
                          type="button"
                          aria-label={`${g.name} 위로`}
                          disabled={i === 0 || busy || loading}
                          onClick={() => run(renumber(move(genres, i, -1), updateAdminGenre))}
                          className="rounded-md border border-[#D9D9D9] px-2 py-1 text-xs disabled:opacity-30"
                        >
                          ↑
                        </button>
                        <button
                          type="button"
                          aria-label={`${g.name} 아래로`}
                          disabled={i === genres.length - 1 || busy || loading}
                          onClick={() => run(renumber(move(genres, i, 1), updateAdminGenre))}
                          className="rounded-md border border-[#D9D9D9] px-2 py-1 text-xs disabled:opacity-30"
                        >
                          ↓
                        </button>
                        <button
                          type="button"
                          disabled={busy}
                          onClick={() => setEditingId(g.id)}
                          className="rounded-md border border-[#D9D9D9] px-2.5 py-1 text-xs"
                        >
                          고치기
                        </button>
                        <button
                          type="button"
                          onClick={() => setSelectedId(selectedId === g.id ? null : g.id)}
                          className="rounded-md border border-[#A8352A] px-2.5 py-1 text-xs text-[#A8352A]"
                        >
                          {selectedId === g.id ? '칩 닫기' : '칩 보기'}
                        </button>
                      </div>
                    </td>
                  </tr>
                ),
              )}
            </tbody>
          </table>
          {!loading && genres.length === 0 && <p className="py-10 text-center text-sm text-[#9E9E9E]">장르가 없어요</p>}
        </div>
      )}

      {/* key: 다른 장르를 고르면 칩 칸을 새로 */}
      {selected && <KeywordPanel key={selected.id} genre={selected} onChanged={() => setReload((n) => n + 1)} />}

      <p className="mt-3 text-xs text-[#9E9E9E]">
        순서는 추천 마법사 1/5(장르)·2/5(칩)에 보이는 순서예요. KDC 앞자리는 인기 도서를 장르로 나눌 때 써요. 장르는 지울 수 없어요.
      </p>
    </section>
  )
}
