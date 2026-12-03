import { useEffect, useState } from 'react'
import {
  createAdminNotice,
  deleteAdminNotice,
  getAdminNotices,
  getAdminNotifications,
  pushAdminNotice,
  updateAdminNotice,
} from '../../api/adminApi'
import ForbiddenWordSection from '../../components/admin/ForbiddenWordSection'
import GenreKeywordSection from '../../components/admin/GenreKeywordSection'
import NoticeEditor from '../../components/admin/NoticeEditor'
import Popup from '../../components/common/Popup'
import { useToast } from '../../context/ToastContext'

// A5 운영 내용 관리 (관리자)
// ① 공지 쓰기·고치기·숨기기·지우기 (ADM-15) ② 공지 전체 알림 (ADM-16) ③ 보낸 알림 기록 (ADM-17)
// ④ 장르·키워드 칩 (ADM-14·22, GenreKeywordSection) ⑤ 금칙어 (ADM-21, ForbiddenWordSection)
const NOTICE_SIZE = 20
const LOG_SIZE = 10
const TYPE_TEXT = { EVENT_NEW: '새 행사', POPULAR_MONTHLY: '이달 인기 도서', NOTICE: '공지', REVIEW_REMIND: '리뷰 알림' }

// "2026-12-03T14:00:00+09:00" → "2026.12.03 14:00"
const toDateTime = (iso) => (iso ? `${iso.slice(0, 10).replaceAll('-', '.')} ${iso.slice(11, 16)}` : '-')

// ── ① ② 공지 ──
function NoticeSection({ onPushed }) {
  const showToast = useToast()
  const [page, setPage] = useState(0)
  const [reload, setReload] = useState(0) // 저장·삭제 뒤 목록 다시 부르기
  const [result, setResult] = useState({ key: null, data: null, failed: false })
  const [editing, setEditing] = useState(null) // null = 닫힘, 'new' = 새 공지, 공지 객체 = 고치기
  const [confirm, setConfirm] = useState(null) // { kind: 'delete' | 'push', notice }

  // 이름표: 쪽·다시 부르기가 바뀌면 이름표도 바뀜 → 결과 이름표와 다르면 "불러오는 중"
  const requestKey = `${page}|${reload}`
  const loading = result.key !== requestKey

  useEffect(() => {
    let ignore = false
    getAdminNotices({ page, size: NOTICE_SIZE })
      .then((data) => {
        if (!ignore) setResult({ key: requestKey, data, failed: false })
      })
      .catch(() => {
        if (!ignore) setResult((prev) => ({ key: requestKey, data: prev.data, failed: true }))
      })
    return () => {
      ignore = true
    }
  }, [page, requestKey])

  const items = result.data?.items ?? []
  const totalCount = result.data?.totalCount ?? 0
  const totalPages = Math.max(1, Math.ceil(totalCount / NOTICE_SIZE))

  const afterChange = (message) => {
    setEditing(null)
    setReload((n) => n + 1)
    showToast(message)
  }

  // 새 공지는 POST, 고치기는 바뀐 칸만 PATCH
  const handleSave = (body) => {
    if (editing === 'new') {
      return createAdminNotice(body)
        .then(() => {
          setPage(0) // 새 공지는 맨 위에 생김
          afterChange('공지를 올렸어요')
        })
        .catch((err) => showToast(err.message))
    }
    const changed = Object.fromEntries(Object.entries(body).filter(([k, v]) => editing[k] !== v))
    if (Object.keys(changed).length === 0) {
      setEditing(null)
      return Promise.resolve()
    }
    return updateAdminNotice(editing.id, changed)
      .then(() => afterChange('공지를 고쳤어요'))
      .catch((err) => showToast(err.message))
  }

  const toggleVisible = (notice) => {
    updateAdminNotice(notice.id, { visible: !notice.visible })
      .then(() => afterChange(notice.visible ? '공지를 숨겼어요' : '공지를 다시 보이게 했어요'))
      .catch((err) => showToast(err.message))
  }

  const handleConfirm = () => {
    const { kind, notice } = confirm
    setConfirm(null)
    if (kind === 'delete') {
      deleteAdminNotice(notice.id)
        .then(() => afterChange('공지를 지웠어요'))
        .catch((err) => showToast(err.message))
      return
    }
    // 전체 알림: 밤 시간·오늘 이미 보냄·알림 키 없음은 서버 문구 그대로 (ADM-16)
    pushAdminNotice(notice.id)
      .then((log) => {
        showToast(`알림을 보냈어요 · 받음 ${log.successCount} / 실패 ${log.failCount}`)
        onPushed()
      })
      .catch((err) => showToast(err.message))
  }

  return (
    <section className="rounded-xl border border-[#E0E0E0] bg-white p-5">
      <div className="mb-3 flex items-center justify-between">
        <h2 className="text-base font-bold">공지</h2>
        {editing == null && (
          <button type="button" onClick={() => setEditing('new')} className="rounded-lg bg-primary px-4 py-2 text-sm text-white">
            새 공지 쓰기
          </button>
        )}
      </div>

      {editing != null && (
        <div className="mb-4">
          {/* key: 다른 공지를 고치면 칸을 새로 채움 */}
          <NoticeEditor
            key={editing === 'new' ? 'new' : editing.id}
            notice={editing === 'new' ? null : editing}
            onSave={handleSave}
            onCancel={() => setEditing(null)}
          />
        </div>
      )}

      {result.failed && !loading ? (
        <div className="flex flex-col items-center gap-3 py-10 text-sm text-[#616161]">
          <p>공지를 불러오지 못했어요.</p>
          <button type="button" onClick={() => setReload((n) => n + 1)} className="rounded-lg border border-[#D9D9D9] px-4 py-2">
            다시 시도
          </button>
        </div>
      ) : (
        <div className={loading ? 'opacity-50' : ''} aria-busy={loading}>
          <table className="w-full table-fixed text-left text-sm">
            <thead className="border-y border-[#E0E0E0] bg-[#FAFAFA] text-xs text-[#616161]">
              <tr>
                <th className="px-3 py-2 font-medium">제목</th>
                <th className="w-20 px-3 py-2 font-medium">상태</th>
                <th className="w-40 px-3 py-2 font-medium">올린 때</th>
                <th className="w-[320px] px-3 py-2 font-medium">
                  <span className="sr-only">관리</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {items.map((n) => (
                <tr key={n.id} className="border-b border-[#F0F0F0]">
                  <td className="truncate px-3 py-3" title={n.title}>
                    {n.title}
                  </td>
                  <td className={`px-3 py-3 ${n.visible ? '' : 'text-[#9E9E9E]'}`}>{n.visible ? '보임' : '숨김'}</td>
                  <td className="px-3 py-3 text-[#616161]">{toDateTime(n.createdAt)}</td>
                  <td className="px-3 py-3">
                    <div className="flex justify-end gap-1.5">
                      <button type="button" onClick={() => setEditing(n)} className="rounded-md border border-[#D9D9D9] px-2.5 py-1 text-xs">
                        고치기
                      </button>
                      <button type="button" onClick={() => toggleVisible(n)} className="rounded-md border border-[#D9D9D9] px-2.5 py-1 text-xs">
                        {n.visible ? '숨기기' : '보이기'}
                      </button>
                      {/* 숨긴 공지는 알림을 눌러도 안 보여서 서버가 막음 → 버튼도 막음 */}
                      <button
                        type="button"
                        onClick={() => setConfirm({ kind: 'push', notice: n })}
                        disabled={!n.visible}
                        className="rounded-md border border-[#A8352A] px-2.5 py-1 text-xs text-[#A8352A] disabled:opacity-40"
                      >
                        전체 알림
                      </button>
                      <button
                        type="button"
                        onClick={() => setConfirm({ kind: 'delete', notice: n })}
                        className="rounded-md border border-[#D9D9D9] px-2.5 py-1 text-xs text-[#9E9E9E]"
                      >
                        지우기
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>

          {!loading && items.length === 0 && <p className="py-10 text-center text-sm text-[#9E9E9E]">아직 공지가 없어요</p>}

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
        전체 알림은 하루에 한 번, 아침 9시~밤 9시에만 보낼 수 있어요. 알림을 켠 모든 사람에게 가요.
      </p>

      {/* 확인 창 (ADM-06: 전체 알림·삭제는 한 번 더 묻기) */}
      <Popup
        open={confirm != null}
        message={
          confirm?.kind === 'push'
            ? `'${confirm.notice.title}'\n이 공지를 알림을 켠 모든 사람에게 보낼까요?\n오늘은 더 보낼 수 없어요.`
            : `'${confirm?.notice.title}'\n이 공지를 지울까요? 되돌릴 수 없어요.\n잠깐 내리기만 하려면 [숨기기]를 써 주세요.`
        }
        confirmLabel={confirm?.kind === 'push' ? '보내기' : '지우기'}
        onCancel={() => setConfirm(null)}
        onConfirm={handleConfirm}
      />
    </section>
  )
}

// ── ③ 보낸 알림 기록 (자동 알림 포함) ──
function NotificationLogSection({ reload }) {
  const [type, setType] = useState('') // '' = 전부
  const [page, setPage] = useState(0)
  const [result, setResult] = useState({ key: null, data: null, failed: false })

  const requestKey = `${type}|${page}|${reload}`
  const loading = result.key !== requestKey

  useEffect(() => {
    let ignore = false
    getAdminNotifications({ type: type || undefined, page, size: LOG_SIZE })
      .then((data) => {
        if (!ignore) setResult({ key: requestKey, data, failed: false })
      })
      .catch(() => {
        if (!ignore) setResult((prev) => ({ key: requestKey, data: prev.data, failed: true }))
      })
    return () => {
      ignore = true
    }
  }, [type, page, requestKey])

  const items = result.data?.items ?? []
  const totalCount = result.data?.totalCount ?? 0
  const totalPages = Math.max(1, Math.ceil(totalCount / LOG_SIZE))

  return (
    <section className="rounded-xl border border-[#E0E0E0] bg-white p-5">
      <div className="mb-3 flex items-center justify-between">
        <h2 className="text-base font-bold">보낸 알림 기록</h2>
        <select
          value={type}
          onChange={(e) => {
            setType(e.target.value)
            setPage(0)
          }}
          aria-label="알림 종류"
          className="h-9 rounded-lg border border-[#D9D9D9] px-2 text-sm"
        >
          <option value="">종류: 전체</option>
          {Object.entries(TYPE_TEXT).map(([value, label]) => (
            <option key={value} value={value}>
              {label}
            </option>
          ))}
        </select>
      </div>

      {result.failed && !loading ? (
        <p className="py-8 text-center text-sm text-[#616161]">기록을 불러오지 못했어요.</p>
      ) : (
        <div className={loading ? 'opacity-50' : ''} aria-busy={loading}>
          <table className="w-full table-fixed text-left text-sm">
            <thead className="border-y border-[#E0E0E0] bg-[#FAFAFA] text-xs text-[#616161]">
              <tr>
                <th className="w-40 px-3 py-2 font-medium">보낸 때</th>
                <th className="w-28 px-3 py-2 font-medium">종류</th>
                <th className="px-3 py-2 font-medium">제목</th>
                <th className="w-44 px-3 py-2 font-medium">대상 / 받음 / 실패</th>
                <th className="w-20 px-3 py-2 font-medium">보낸 사람</th>
              </tr>
            </thead>
            <tbody>
              {items.map((l) => (
                <tr key={l.id} className="border-b border-[#F0F0F0]">
                  <td className="px-3 py-3 text-[#616161]">{toDateTime(l.createdAt)}</td>
                  <td className="px-3 py-3">{TYPE_TEXT[l.notificationType] ?? l.notificationType}</td>
                  <td className="truncate px-3 py-3" title={l.body ?? ''}>
                    {l.title}
                  </td>
                  <td className="px-3 py-3">
                    {l.targetCount} / {l.successCount} / <span className={l.failCount > 0 ? 'text-[#A8352A]' : ''}>{l.failCount}</span>
                  </td>
                  {/* 자동 알림(매일 새 행사·매달 인기 도서)은 보낸 관리자가 없음 */}
                  <td className="px-3 py-3 text-[#616161]">{l.sentBy == null ? '자동' : `#${l.sentBy}`}</td>
                </tr>
              ))}
            </tbody>
          </table>

          {!loading && items.length === 0 && <p className="py-8 text-center text-sm text-[#9E9E9E]">보낸 알림이 없어요</p>}

          <div className="mt-4 flex items-center justify-end gap-3 text-sm">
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
      )}
      <p className="mt-3 text-xs text-[#9E9E9E]">실패에는 알림을 끈 지 오래된 기기(끝난 구독)도 들어가요. 그런 기기는 서버가 정리해요.</p>
    </section>
  )
}

export default function AdminContentPage() {
  const [logReload, setLogReload] = useState(0) // 공지 알림을 보내면 기록 표도 새로

  return (
    <div className="flex flex-col gap-5">
      <h1 className="text-2xl font-bold">운영 내용 관리</h1>
      <NoticeSection onPushed={() => setLogReload((n) => n + 1)} />
      <NotificationLogSection reload={logReload} />
      <GenreKeywordSection />
      <ForbiddenWordSection />
    </div>
  )
}
