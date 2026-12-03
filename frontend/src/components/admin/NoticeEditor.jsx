import { useState } from 'react'

// A5 공지 쓰기·고치기 칸 (새 공지와 고치기가 같은 모양)
// notice가 있으면 고치기(처음 값 = 그 공지), 없으면 새 공지
// onSave({ title, content, visible }) → 부모가 서버에 보내고 Promise를 돌려줌 (보내는 동안 버튼 막기)
const TITLE_MAX = 100 // 서버 NoticeCreateRequest와 같음
const CONTENT_MAX = 5000

export default function NoticeEditor({ notice, onSave, onCancel }) {
  const [title, setTitle] = useState(notice?.title ?? '')
  const [content, setContent] = useState(notice?.content ?? '')
  const [visible, setVisible] = useState(notice?.visible ?? true)
  const [saving, setSaving] = useState(false)

  const canSave = title.trim() !== '' && content.trim() !== '' && !saving

  const handleSubmit = (e) => {
    e.preventDefault()
    if (!canSave) return
    setSaving(true)
    onSave({ title: title.trim(), content: content.trim(), visible }).finally(() => setSaving(false))
  }

  return (
    <form onSubmit={handleSubmit} className="flex flex-col gap-3 rounded-lg border border-[#E0E0E0] bg-[#FAFAFA] p-4">
      <p className="text-sm font-bold">{notice ? `공지 고치기 (#${notice.id})` : '새 공지'}</p>
      <input
        value={title}
        onChange={(e) => setTitle(e.target.value)}
        maxLength={TITLE_MAX}
        placeholder="제목"
        aria-label="공지 제목"
        className="h-10 rounded-lg border border-[#D9D9D9] bg-white px-3 text-sm"
      />
      <div>
        {/* 줄바꿈은 그대로 저장되고 S16 공지 창에서도 줄이 바뀌어 보여요 */}
        <textarea
          value={content}
          onChange={(e) => setContent(e.target.value)}
          maxLength={CONTENT_MAX}
          rows={6}
          placeholder="내용"
          aria-label="공지 내용"
          className="w-full resize-y rounded-lg border border-[#D9D9D9] bg-white p-3 text-sm"
        />
        <p className="text-right text-xs text-[#9E9E9E]">
          {content.length}/{CONTENT_MAX}
        </p>
      </div>
      <label className="flex items-center gap-2 text-sm">
        <input type="checkbox" checked={visible} onChange={(e) => setVisible(e.target.checked)} />
        바로 보이기 (끄면 사용자 화면에 안 나와요)
      </label>
      <div className="flex justify-end gap-2">
        {onCancel && (
          <button type="button" onClick={onCancel} className="rounded-lg border border-[#D9D9D9] px-4 py-2 text-sm">
            취소
          </button>
        )}
        <button type="submit" disabled={!canSave} className="rounded-lg bg-primary px-4 py-2 text-sm text-white disabled:opacity-40">
          {saving ? '저장 중…' : '저장'}
        </button>
      </div>
    </form>
  )
}
