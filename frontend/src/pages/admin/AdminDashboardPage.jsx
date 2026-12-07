import { Fragment, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { getAdminDashboard, getSyncIssues, getSyncLogs, requestSyncJob } from '../../api/adminApi'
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


// 외부 API 이름 → 화면 글자 (서버 ApiName)
const API_NAME_TEXT = {
  NARU_HOLDING: '정보나루 · 소장 조회',
  NARU_DETAIL: '정보나루 · 책 상세',
  NARU_BATCH: '정보나루 · 새벽 수집',
  NARU_SPARE: '정보나루 · 여유',
  NLK: '국립중앙도서관',
  KAKAO_BOOK: '카카오 책 검색',
  KAKAO_LOCAL: '카카오 주소 검색',
  AI: 'AI (OpenAI)',
  MODERATION: '사진 검사 (OpenAI)',
  HOLIDAY: '공휴일',
  SEOUL: '서울 열린데이터',
}

// 오늘 날짜 "2026-11-30" (서울). 행사 목록 from=오늘 용
const todayText = () => {
  const d = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

// 요약 카드 한 칸
function SummaryCard({ title, value, sub, warn }) {
  return (
    <div className={`flex-1 rounded-xl border bg-white p-4 ${warn ? 'border-[#F5C26B]' : 'border-[#E0E0E0]'}`}>
      <p className="text-xs text-[#616161]">{title}</p>
      <p className={`mt-1 text-2xl font-bold ${warn ? 'text-[#B26A00]' : ''}`}>{value}</p>
      <div className="mt-1 text-xs text-[#616161]">{sub}</div>
    </div>
  )
}

// ① 요약 카드 3개 + ② 외부 API 오늘 호출량 (ADM-01). 숫자를 누르면 같은 기준으로 그 목록 화면으로
// "AI 오늘" 카드(SB)는 선택 기능 ADM-09라 API 없음 → 뺌
function DashboardSummary({ data, failed, onRetry, today }) {
  if (failed) {
    return (
      <section className="flex items-center gap-3 rounded-xl border border-[#E0E0E0] bg-white p-5 text-sm text-[#616161]">
        요약을 불러오지 못했어요.
        <button type="button" onClick={onRetry} className="rounded-lg border border-[#D9D9D9] px-3 py-1">
          다시 시도
        </button>
      </section>
    )
  }
  if (!data) {
    return <section className="rounded-xl border border-[#E0E0E0] bg-white p-5 text-sm text-[#9E9E9E]">불러오는 중…</section>
  }

  const warned = data.apiUsage.filter((u) => u.warning) // 서버 계산
  const stopped = data.apiUsage.filter((u) => u.stoppedAt)
  const t = data.todo
  const todoTotal = t.parseFail + t.unmatchedEvents + t.feeUnknownEvents + t.codeLinkReview
  const linkClass = 'underline hover:text-[#212121]'

  return (
    <>
      <div className="flex gap-3">
        <SummaryCard
          title="80% 넘은 API"
          value={`${warned.length}개`}
          warn={warned.length > 0}
          sub={warned.map((u) => API_NAME_TEXT[u.apiName] ?? u.apiName).join(' · ') || '없음'}
        />
        <SummaryCard
          title="오늘 중단된 API"
          value={`${stopped.length}개`}
          warn={stopped.length > 0}
          sub={
            stopped.map((u) => `${API_NAME_TEXT[u.apiName] ?? u.apiName} · ${u.stoppedAt.slice(11, 16)}부터`).join(' / ') ||
            '없음'
          }
        />
        <SummaryCard
          title="처리할 일"
          value={`${todoTotal}건`}
          warn={todoTotal > 0}
          sub={
            <>
              <Link to="/admin/libraries?parseFail=true" className={linkClass}>
                파싱 실패 {t.parseFail}
              </Link>
              {' · '}
              <Link to={`/admin/events?matchStatus=UNMATCHED&hidden=false&from=${today}`} className={linkClass}>
                미매칭 행사 {t.unmatchedEvents}
              </Link>
              {' · '}
              <Link to={`/admin/events?feeUnknown=true&hidden=false&from=${today}`} className={linkClass}>
                요금 빈칸 {t.feeUnknownEvents}
              </Link>
              {' · '}
              <Link to="/admin/libraries?view=code-links" className={linkClass}>
                코드 연결 확인 {t.codeLinkReview}
              </Link>
            </>
          }
        />
      </div>

      <section className="rounded-xl border border-[#E0E0E0] bg-white p-5">
        <h2 className="mb-3 text-base font-bold">외부 API 오늘 호출량</h2>
        {data.apiUsage.length === 0 ? (
          <p className="py-6 text-center text-sm text-[#9E9E9E]">오늘 부른 외부 API가 아직 없어요</p>
        ) : (
          <table className="w-full table-fixed text-left text-sm">
            <thead className="border-y border-[#E0E0E0] bg-[#FAFAFA] text-xs text-[#616161]">
              <tr>
                <th className="w-[40%] px-3 py-2 font-medium">API</th>
                <th className="px-3 py-2 text-right font-medium">오늘</th>
                <th className="px-3 py-2 text-right font-medium">한도</th>
                <th className="px-3 py-2 text-right font-medium">비율</th>
              </tr>
            </thead>
            <tbody>
              {data.apiUsage.map((u) => (
                <tr key={u.apiName} className={`border-b border-[#F0F0F0] ${u.warning || u.stoppedAt ? 'bg-[#FFF4E5]' : ''}`}>
                  <td className="px-3 py-2">{API_NAME_TEXT[u.apiName] ?? u.apiName}</td>
                  <td className="px-3 py-2 text-right">{u.callCount.toLocaleString()}</td>
                  <td className="px-3 py-2 text-right">{u.dailyLimit?.toLocaleString() ?? '-'}</td>
                  <td className={`px-3 py-2 text-right ${u.warning || u.stoppedAt ? 'text-[#B26A00]' : ''}`}>
                    {u.stoppedAt
                      ? `오늘 중단됨 ${u.stoppedAt.slice(11, 16)}`
                      : u.dailyLimit
                        ? `${Math.round((u.callCount / u.dailyLimit) * 100)}%${u.warning ? ' ⚠' : ''}`
                        : '-'}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
        {/* 정보나루 합계 (용도별 몫을 다 더한 것, NFR-10) */}
        <p className={`mt-3 text-xs ${data.naruTotal.warning ? 'text-[#B26A00]' : 'text-[#9E9E9E]'}`}>
          정보나루 오늘 합계 {data.naruTotal.callCount.toLocaleString()}회 · 경고 {data.naruTotal.warnAt.toLocaleString()} ·
          멈춤 {data.naruTotal.stopAt.toLocaleString()}
          {data.naruTotal.warning && ' ⚠'}
        </p>
      </section>
    </>
  )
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
  // 수집 기록 거르기: '' = 전체, 'FAILED' = 실패만. 서버 기본 30줄이라 최신 30줄만 보이던 것 → 한 번에 100줄(서버 최대) (12/7 QA TC-ADM01-04)
  const [logStatus, setLogStatus] = useState('')
  const logKey = `${retry}|${logStatus}`
  const loading = result.key !== logKey

  // 펼친 기록의 제외·보정 목록. id = 펼친 기록 (이름표 역할도: 다른 걸 펼치면 늦게 온 답은 버림)
  const [issues, setIssues] = useState({ id: null, items: null, failed: false })

  // ① 요약 (ADM-01). [새로고침]을 누르면 기록이랑 같이 다시 받음
  const [dash, setDash] = useState({ key: null, data: null, failed: false })
  const [today] = useState(todayText) // 화면 열린 날 (그리는 중에 new Date() 안 부르게)

  useEffect(() => {
    let ignore = false
    getAdminDashboard()
      .then((data) => {
        if (!ignore) setDash({ key: retry, data, failed: false })
      })
      .catch(() => {
        if (!ignore) setDash((prev) => ({ key: retry, data: prev.data, failed: true }))
      })
    return () => {
      ignore = true
    }
  }, [retry])

  useEffect(() => {
    let ignore = false
    getSyncLogs({ status: logStatus || undefined, size: 100 })
      .then((data) => {
        if (!ignore) setResult({ key: logKey, data, failed: false })
      })
      .catch(() => {
        if (!ignore) setResult((prev) => ({ key: logKey, data: prev.data, failed: true }))
      })
    return () => {
      ignore = true
    }
  }, [logKey, logStatus])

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

      <DashboardSummary
        data={dash.data}
        failed={dash.failed && dash.key === retry}
        onRetry={() => setRetry((n) => n + 1)}
        today={today}
      />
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
          {/* 전체 / 실패만 */}
          {[
            { value: '', label: '전체' },
            { value: 'FAILED', label: '실패만' },
          ].map((f) => (
            <button
              key={f.label}
              type="button"
              onClick={() => setLogStatus(f.value)}
              aria-pressed={logStatus === f.value}
              className={`rounded-full border px-3 py-1 text-xs ${
                logStatus === f.value ? 'border-[#212121] bg-[#212121] text-white' : 'border-[#D9D9D9] text-[#616161]'
              }`}
            >
              {f.label}
            </button>
          ))}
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
                        {/* break-keep: 칸이 좁아 '행/사/(수/동)'처럼 한 글자씩 꺾이던 것 (12/7 QA) */}
                        <td className="break-keep px-3 py-3">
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
                          {/* 서버가 만든 한 줄 요약 (행사: '저장 n건 / 도서관 연결 n건 / 연결 안 됨 n건', 12/7 QA TC-PGM04-02) */}
                          {done && log.detail && <p className="mt-1 break-keep text-xs text-[#616161]">{log.detail}</p>}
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
              <p className="py-12 text-center text-sm text-[#9E9E9E]">
                {logStatus === 'FAILED' ? '최근 30일 실패한 수집이 없어요' : '최근 30일 수집 기록이 없어요'}
              </p>
            )}
            {/* 100줄 넘으면 최신 100줄만 보인다고 알림 */}
            {!loading && result.data?.totalCount > items.length && (
              <p className="pt-3 text-xs text-[#9E9E9E]">
                최근 30일 {result.data.totalCount}건 중 최신 {items.length}건만 보여요. [실패만]으로 거르면 실패한 기록만 볼 수 있어요
              </p>
            )}
          </div>
        )}
      </section>

      <p className="text-xs text-[#9E9E9E]">
        AI 사용 현황(선택 기능)은 서버 기능이 생기면 붙일 예정이에요.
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
