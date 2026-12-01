// 내 사진 올리기 전에 화면에서 한 번 그려서 다시 만들기 (수빈 #PR 제안)
// - 휴대폰 사진의 방향 정보(EXIF)대로 바로 세워서 그림 → 옆으로 누운 사진 방지
// - 긴 변을 1024px까지 줄이고 jpg로 → 5MB 제한에 거의 안 걸림 (서버가 다시 512로 줄임)
// - HEIC 등 createImageBitmap이 못 읽으면 <img>로 한 번 더 (사파리는 img로는 HEIC를 그림, #102)
// 둘 다 못 읽는 사진이면 오류 → 부르는 쪽이 "jpg·png·webp만" 안내
const MAX_SIDE = 1024

// 그릴 수 있는 그림 + 크기 + 다 쓰면 정리할 일
async function loadDrawable(file) {
  try {
    const bitmap = await createImageBitmap(file, { imageOrientation: 'from-image' })
    return { source: bitmap, width: bitmap.width, height: bitmap.height, done: () => bitmap.close?.() }
  } catch {
    const url = URL.createObjectURL(file)
    try {
      const img = new Image()
      img.src = url
      await img.decode() // 못 읽으면 여기서 오류
      return {
        source: img,
        width: img.naturalWidth,
        height: img.naturalHeight,
        done: () => URL.revokeObjectURL(url),
      }
    } catch (err) {
      URL.revokeObjectURL(url)
      throw err
    }
  }
}

export async function prepareProfileImage(file) {
  const picture = await loadDrawable(file)
  const scale = Math.min(1, MAX_SIDE / Math.max(picture.width, picture.height))
  const canvas = document.createElement('canvas')
  canvas.width = Math.round(picture.width * scale)
  canvas.height = Math.round(picture.height * scale)
  const ctx = canvas.getContext('2d')
  // jpg엔 투명이 없어서 그냥 그리면 투명한 곳이 검게 됨 → 먼저 흰색으로 칠함 (수빈 리뷰 제안1)
  ctx.fillStyle = '#fff'
  ctx.fillRect(0, 0, canvas.width, canvas.height)
  ctx.drawImage(picture.source, 0, 0, canvas.width, canvas.height)
  picture.done()
  const blob = await new Promise((resolve, reject) =>
    canvas.toBlob((b) => (b ? resolve(b) : reject(new Error('사진을 만들지 못했어요'))), 'image/jpeg', 0.9),
  )
  return new File([blob], 'profile.jpg', { type: 'image/jpeg' })
}
