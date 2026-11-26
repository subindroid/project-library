import { isRouteErrorResponse, useRouteError } from 'react-router-dom'

// 화면 오류 · 없는 주소 (router의 errorElement). 라우터 기본 영어 빨간 화면 대신
// App 밖에서 그려지니까 앱 폭·바탕을 여기서 직접 줌 (하단 탭은 없음)
// [홈으로]는 <a>: 오류 난 상태를 지우려고 페이지를 새로 불러옴
const HORONGI_LAYERS = ['out', 'inn', 'face', 'eye'] // 홈 히어로와 같은 호롱이 그림 겹치기

export default function RouteError() {
  const error = useRouteError()
  const notFound = isRouteErrorResponse(error) && error.status === 404

  return (
    <div className="mx-auto flex min-h-screen max-w-md flex-col items-center justify-center gap-4 bg-paper px-6 text-center">
      <div className="relative h-[120px] w-[100px]" aria-hidden="true">
        {HORONGI_LAYERS.map((layer) => (
          <img
            key={layer}
            src={`/hero/horongi/${layer}.webp`}
            alt=""
            className={`absolute inset-0 h-full w-full object-contain ${notFound ? '' : 'grayscale'}`}
          />
        ))}
      </div>

      <h1 className="text-lg font-bold text-[#212121]">
        {notFound ? '찾는 화면이 없어요' : '문제가 생겼어요'}
      </h1>
      <p className="text-sm text-[#616161]">
        {notFound ? '주소가 바뀌었거나 없어진 화면이에요.' : '잠시 뒤에 다시 시도해 주세요.'}
      </p>

      {/* 개발 중에만 원인 한 줄 (배포 화면에선 안 보임) */}
      {import.meta.env.DEV && !notFound && (
        <p className="max-w-full break-all rounded-lg bg-tint px-3 py-2 text-left text-xs text-[#9E9E9E]">
          {error?.message ?? String(error)}
        </p>
      )}

      <div className="flex gap-2">
        {!notFound && (
          <button
            type="button"
            onClick={() => window.location.reload()}
            className="rounded-lg border border-[#D9D9D9] bg-white px-4 py-2 text-sm font-medium text-[#212121]"
          >
            다시 시도
          </button>
        )}
        <a href="/" className="rounded-lg bg-[#212121] px-4 py-2 text-sm font-medium text-white">
          홈으로
        </a>
      </div>
    </div>
  )
}
