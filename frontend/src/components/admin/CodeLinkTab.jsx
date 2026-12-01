import { useEffect, useState } from 'react'
import { getAdminCodeLinks, handleAdminCodeLink } from '../../api/adminApi'
import { useToast } from '../../context/ToastContext'
import { KIND_TEXT, SOURCE_TEXT, doneText, kindOf } from '../../utils/codeLink'
import Dropdown from '../common/Dropdown'
import Popup from '../common/Popup'
import CodeLinkPanel from './CodeLinkPanel'

// A2 [코드 연결 확인] 탭 (API-ADM-10 목록 · ADM-11 처리)
// 사람이 확인한 연결만 씀 (DATA-07). 해제·무시(REJECT)는 확인 팝업 뒤 (ADM-03)
const SIZE = 20

const SOURCE_OPTIONS = [
  { value: '', label: '출처: 전체' },
  { value: 'SEOUL', label: '서울' },
  { value: 'D4L', label: '정보나루' },
  { value: 'NLK', label: '국립중앙' },
]
const REASON_OPTIONS = [
  { value: '', label: '사유: 전체' },
  { value: 'NEW_CODE', label: '새 코드' },
  { value: 'CHANGED', label: '이름·주소 변경' },
  { value: 'MISSING', label: '사라진 코드' },
]

export default function CodeLinkTab() {
  const showToast = useToast()
  const [query, setQuery] = useState({ source: '', reason: '', page: 0 })
  const [retry, setRetry] = useState(0)
  const [result, setResult] = useState({ key: null, data: null, failed: false })
  const [selectedId, setSelectedId] = useState(null) // 오른쪽 칸에 연 줄
  const [rejectTarget, setRejectTarget] = useState(null) // 해제·무시 팝업에 띄울 줄
  const [busy, setBusy] = useState(false)

  // 이름표 방식 (A2 도서관 목록과 같음): 결과 이름표가 다르면 "불러오는 중"
  const requestKey = `${query.source}|${query.reason}|${query.page}|${retry}`
  const loading = result.key !== requestKey

  useEffect(() => {
    let ignore = false
    getAdminCodeLinks({
      source: query.source || undefined,
      reason: query.reason || undefined,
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

  const items = result.data?.items ?? []
  const totalCount = result.data?.totalCount ?? 0
  const totalPages = Math.max(1, Math.ceil(totalCount / SIZE))
  const hasNext = (query.page + 1) * SIZE < totalCount
  const selected = items.find((link) => link.id === selectedId) ?? null

  const changeFilter = (field) => (value) => {
    setSelectedId(null)
    setQuery((q) => ({ ...q, [field]: value, page: 0 }))
  }
  const goPage = (page) => {
    setSelectedId(null)
    setQuery((q) => ({ ...q, page }))
  }

  // 처리한 줄은 "확인 필요"가 아니니 목록에서 뺌 (다시 안 불러도 됨, 퀴즈 4)
  const removeRow = (id) =>
    setResult((prev) => ({
      ...prev,
      data: {
        ...prev.data,
        items: prev.data.items.filter((link) => link.id !== id),
        totalCount: prev.data.totalCount - 1,
      },
    }))

  const runAction = (link, body) => {
    setBusy(true)
    handleAdminCodeLink(link.id, body)
      .then(() => {
        removeRow(link.id)
        setSelectedId(null)
        showToast(doneText(link, body.action))
      })
      .catch((err) => showToast(err.message)) // 409 CODE_LINK_TAKEN도 서버 문구 그대로, 줄은 남김
      .finally(() => setBusy(false))
  }

  // 해제·무시는 팝업 먼저, 나머지는 바로
  const handleAction = (link, body) => {
    if (body.action === 'REJECT') setRejectTarget(link)
    else runAction(link, body)
  }

  const rejectIsNew = rejectTarget != null && kindOf(rejectTarget) === 'NEW'

  return (
    <div className="flex items-start gap-5">
      <section className="min-w-0 flex-1 rounded-xl border border-[#E0E0E0] bg-white p-5">
        <div className="mb-4 flex flex-wrap items-center gap-2">
          <div className="w-36">
            <Dropdown label="출처" value={query.source} options={SOURCE_OPTIONS} onChange={changeFilter('source')} />
          </div>
          <div className="w-40">
            <Dropdown label="사유" value={query.reason} options={REASON_OPTIONS} onChange={changeFilter('reason')} />
          </div>
        </div>

        {result.failed && !loading ? (
          <div className="flex flex-col items-center gap-3 py-12 text-sm text-[#616161]">
            <p>코드 연결 목록을 불러오지 못했어요.</p>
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
            <p className="mb-2 text-xs text-[#9E9E9E]">확인 필요 {totalCount.toLocaleString()}건</p>
            <table className="w-full table-fixed text-left text-sm">
              <thead className="border-y border-[#E0E0E0] bg-[#FAFAFA] text-xs text-[#616161]">
                <tr>
                  <th className="w-[28%] px-3 py-2 font-medium">우리 도서관</th>
                  <th className="w-[28%] px-3 py-2 font-medium">외부 이름</th>
                  <th className="px-3 py-2 font-medium">출처</th>
                  <th className="px-3 py-2 font-medium">코드</th>
                  <th className="px-3 py-2 font-medium">사유</th>
                  <th className="px-3 py-2 font-medium" />
                </tr>
              </thead>
              <tbody>
                {items.map((link) => (
                  <tr
                    key={link.id}
                    className={`border-b border-[#F0F0F0] ${selectedId === link.id ? 'bg-[#F5F5F5]' : ''}`}
                  >
                    <td className="truncate px-3 py-3" title={link.library?.name ?? ''}>
                      {link.library?.name ?? <span className="text-[#9E9E9E]">(없음)</span>}
                    </td>
                    <td className="truncate px-3 py-3" title={link.extName ?? ''}>
                      {link.extName ?? '-'}
                    </td>
                    <td className="px-3 py-3">{SOURCE_TEXT[link.source] ?? link.source}</td>
                    <td className="truncate px-3 py-3">{link.sourceCode}</td>
                    <td className="px-3 py-3">{KIND_TEXT[kindOf(link)] ?? '-'}</td>
                    <td className="px-3 py-3 text-right">
                      <button
                        type="button"
                        onClick={() => setSelectedId(link.id)}
                        className="rounded-md border border-[#D9D9D9] px-3 py-1 text-xs text-[#212121]"
                      >
                        확인
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {!loading && items.length === 0 && (
              <p className="py-12 text-center text-sm text-[#9E9E9E]">확인할 코드 연결이 없어요</p>
            )}

            {/* 쪽 넘기기 */}
            {totalCount > SIZE && (
              <div className="mt-4 flex items-center justify-center gap-3 text-sm">
                <button
                  type="button"
                  onClick={() => goPage(query.page - 1)}
                  disabled={query.page === 0 || loading}
                  className="rounded-md border border-[#D9D9D9] px-3 py-1 disabled:opacity-40"
                >
                  이전
                </button>
                <span className="text-[#616161]">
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
            )}
          </div>
        )}
      </section>

      {selected && (
        <CodeLinkPanel
          key={selected.id}
          link={selected}
          busy={busy}
          onClose={() => setSelectedId(null)}
          onAction={(body) => handleAction(selected, body)}
        />
      )}

      <Popup
        open={rejectTarget != null}
        message={
          rejectIsNew
            ? '이 코드를 무시할까요?\n어느 도서관과도 연결하지 않아요'
            : `이 연결을 해제할까요?\n${rejectTarget?.library?.name ?? '이 도서관'}과(와) 이 코드의 연결이 끊어져요`
        }
        confirmLabel={rejectIsNew ? '무시' : '해제'}
        onCancel={() => setRejectTarget(null)}
        onConfirm={() => {
          const link = rejectTarget
          setRejectTarget(null)
          runAction(link, { action: 'REJECT' })
        }}
      />
    </div>
  )
}
