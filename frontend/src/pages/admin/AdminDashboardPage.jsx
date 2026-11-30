import { Fragment, useEffect, useState } from 'react'
import { getSyncIssues, getSyncLogs, requestSyncJob } from '../../api/adminApi'
import { useToast } from '../../context/ToastContext'
import Popup from '../../components/common/Popup'

// A1 수집 기록 (관리자)
// 지금 하는 것: ③ 수동 실행 ④ 최근 30일 수집 기록 (API-ADM-02) + 기록별 제외·보정 보기 (ADM-03)
// 아직 안 하는 것: 맨 위 요약 카드 · ② 외부 API 호출량(ADM-01), ⑤ 파싱 실패 · ⑥ 미매칭 행사
const JOBS = [
  { type: 'LIBRARY', label: '도서관' },
  { type: 'EVENT', label: '행사' },
  { type: 'POPULAR', label: '인기 도서' },
  { type: 'TRENDING', label: '급상승' },
  { type: 'HOLIDAY', label: '공휴일' },
]

const SYNC_TYPE_TEXT = {
  LIBRARY_PUBLIC: '공공도서관',
  LIBRARY_SMALL: '작은도서관',
  LIBRARY_D4L: '도서관(정보나루)',
  EVENT: '행사',
  POPULAR: '인기 도서',
  TRENDING: '급상승',
  BOOK_D4L: '책 정보',
  HOLIDAY: '공휴일',
  TODAY_BOOK: '오늘의 책',
}

const ISSUE_TYPE_TEXT = { EXCLUDED: '제외', FIXED: '보정' }

// "2026-11-25T05:00:00+09:00" → "11.25 05:00"
const toTime = (iso) => (iso ? `${iso.slice(5, 10).replace('-', '.')} ${iso.slice(11, 16)}` : '-')

export default function AdminDashboardPage() {
  const showToast = useToast()
  const [job, setJob] = useState(null) // 확인 팝업에 띄울 종류
  const [sending, setSending] = useState(null) // 지금 보내는 중인 종류 (연타 막기)

  const [retry, setRetry] = useState(0)
  const [result, setResult] = useState({ key: null, data: null, failed: false })
  const loading = result.key !== retry

  // 펼친 기록의 제외·보정 목록. id = 펼친 기록 (이름표 역할도: 다른 걸 펼치면 늦게 온 답은 버림)
  const [issues, setIssues] = useState({ id: null, items: null, failed: false })

  useEffect(() => {
    let ignore = false
    getSyncLogs()
      .then((data) => {
        if (!ignore) setResult({ key: retry, data, failed: false })
      })
      .catch(() => {
        if (!ignore) setResult((prev) => ({ key: retry, data: prev.data, failed: true }))
      })
    return () => {
      ignore = true
    }
  }, [retry])

  const handleConfirm = () => {
    const target = job
    setJob(null)
    setSending(target.type)
    requestSyncJob(target.type)
      .then(() => showToast(`${target.label} 수집을 시작했어요. 끝나면 수집 기록에 남아요`))
      .catch((err) => showToast(err.message)) // 409면 "같은 수집이 이미 실행 중이에요."
      .finally(() => setSending(null))
  }

  // [보기]: 누를 때 그 기록 하나만 불러옴. 같은 걸 다시 누르면 접음
  const toggleIssues = (id) => {
    if (issues.id === id) {
      setIssues({ id: null, items: null, failed: false })
      return
    }
    setIssues({ id, items: null, failed: false })
    getSyncIssues(id)
      .then((list) => setIssues((prev) => (prev.id === id ? { id, items: list, failed: false } : prev)))
      .catch(() => setIssues((prev) => (prev.id === id ? { id, items: null, failed: true } : prev)))
  }

  // 펼친 줄 아래 내용 (불러오는 중 / 실패 / 0건 / 목록)
  const renderIssues = () => {
    if (issues.failed) return <p className="text-[#D32F2F]">목록을 불러오지 못했어요. [보기]를 다시 눌러 주세요</p>
    if (issues.items == null) return <p className="text-[#9E9E9E]">불러오는 중…</p>
    if (issues.items.length === 0) return <p className="text-[#9E9E9E]">제외·보정한 것이 없어요</p>
    return (
      <ul className="flex flex-col gap-1">
        {issues.items.map((issue) => (
          <li key={issue.id} className="break-all">
            <span className={issue.issueType === 'EXCLUDED' ? 'text-[#D32F2F]' : 'text-[#B26A00]'}>
              {ISSUE_TYPE_TEXT[issue.issueType] ?? issue.issueType}
            </span>
            {' · '}
            {issue.ruleCode} · {issue.targetKey ?? '-'} · {issue.reason}
          </li>
        ))}
      </ul>
    )
  }

  const items = result.data?.items ?? []

  return (
    <div className="flex flex-col gap-5">
      <h1 className="text-2xl font-bold">수집 기록</h1>

      {/* ③ 수동 실행 */}
      <section className="rounded-xl border border-[#E0E0E0] bg-white p-5">
        <h2 className="mb-3 text-base font-bold">수동 실행</h2>
        <div className="flex flex-wrap gap-2">
          {JOBS.map((j) => (
            <button
              key={j.type}
              type="button"
              onClick={() => setJob(j)}
              disabled={sending === j.type}
              className="rounded-lg border border-[#D9D9D9] px-4 py-2 text-sm hover:bg-[#F5F5F5] disabled:opacity-40"
            >
              {j.label} 수집
            </button>
          ))}
        </div>
        <p className="mt-3 text-xs text-[#9E9E9E]">
          자동 수집이 실패했을 때 누르세요. 같은 종류가 이미 도는 중이면 서버가 막아요.
        </p>
      </section>

      {/* ④ 최근 30일 수집 기록 */}
      <section className="rounded-xl border border-[#E0E0E0] bg-white p-5">
        <div className="mb-3 flex items-center gap-2">
          <h2 className="text-base font-bold">최근 30일 수집 기록</h2>
          <button
            type="button"
            onClick={() => setRetry((n) => n + 1)}
            disabled={loading}
            className="ml-auto rounded-md border border-[#D9D9D9] px-3 py-1 text-xs disabled:opacity-40"
          >
            새로고침
          </button>
        </div>

        {result.failed && !loading ? (
          <div className="flex flex-col items-center gap-3 py-12 text-sm text-[#616161]">
            <p>수집 기록을 불러오지 못했어요.</p>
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
                  <th className="px-3 py-2 font-medium">종류</th>
                  <th className="px-3 py-2 font-medium">시작</th>
                  <th className="px-3 py-2 font-medium">종료</th>
                  <th className="px-3 py-2 text-right font-medium">받음</th>
                  <th className="px-3 py-2 text-right font-medium">저장</th>
                  <th className="px-3 py-2 text-right font-medium">제외</th>
                  <th className="w-[30%] px-3 py-2 font-medium">결과</th>
                </tr>
              </thead>
              <tbody>
                {items.map((log) => {
                  const stuck = log.stale // 2시간 넘게 RUNNING (서버가 계산)
                  const bad = log.status === 'FAILED' || stuck
                  const done = log.status === 'SUCCESS'
                  const issueCount = log.excludedCount + log.fixedCount
                  const open = issues.id === log.id
                  return (
                    <Fragment key={log.id}>
                      <tr className={`border-b border-[#F0F0F0] ${bad ? 'bg-[#FFF4E5]' : ''}`}>
                        <td className="px-3 py-3">
                          {SYNC_TYPE_TEXT[log.syncType] ?? log.syncType}
                          {log.triggerType === 'MANUAL' && (
                            <span className="ml-1 text-xs text-[#9E9E9E]">(수동)</span>
                          )}
                        </td>
                        <td className="px-3 py-3">{toTime(log.startedAt)}</td>
                        <td className="px-3 py-3">{toTime(log.endedAt)}</td>
                        <td className="px-3 py-3 text-right">{done ? log.receivedCount.toLocaleString() : '-'}</td>
                        <td className="px-3 py-3 text-right">{done ? log.savedCount.toLocaleString() : '-'}</td>
                        <td className="px-3 py-3 text-right">{done ? log.excludedCount.toLocaleString() : '-'}</td>
                        <td className={`px-3 py-3 ${bad ? 'text-[#D32F2F]' : ''}`}>
                          {done && '성공'}
                          {log.status === 'FAILED' && `실패 · ${log.errorMessage ?? '원인 없음'}`}
                          {log.status === 'RUNNING' && (stuck ? '실행 중 (2시간 넘음 · 확인 필요)' : '실행 중')}
                          {/* 제외·보정이 있을 때만 [보기] */}
                          {issueCount > 0 && (
                            <button
                              type="button"
                              onClick={() => toggleIssues(log.id)}
                              aria-expanded={open}
                              className="ml-2 text-xs text-[#1565C0] underline"
                            >
                              {open ? '접기' : `보기 (${issueCount})`}
                            </button>
                          )}
                        </td>
                      </tr>
                      {open && (
                        <tr className="border-b border-[#F0F0F0] bg-[#FAFAFA]">
                          <td colSpan={7} className="px-3 py-3 text-xs">
                            {renderIssues()}
                          </td>
                        </tr>
                      )}
                    </Fragment>
                  )
                })}
              </tbody>
            </table>
            {!loading && items.length === 0 && (
              <p className="py-12 text-center text-sm text-[#9E9E9E]">최근 30일 수집 기록이 없어요</p>
            )}
          </div>
        )}
      </section>

      <p className="text-xs text-[#9E9E9E]">
        요약 카드 · 외부 API 호출량 · 파싱 실패 도서관 · 미매칭 행사는 서버 기능이 생기면 붙일 예정이에요.
      </p>

      <Popup
        open={job != null}
        message={`${job?.label} 수집을 지금 시작할까요?\n끝나기까지 몇 분 걸릴 수 있어요.`}
        confirmLabel="시작"
        onCancel={() => setJob(null)}
        onConfirm={handleConfirm}
      />
    </div>
  )
}
