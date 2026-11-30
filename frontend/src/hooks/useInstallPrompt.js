import { useSyncExternalStore } from 'react'
import { getInstallPrompt, subscribeInstallPrompt } from '../utils/installPrompt'

// 화면에서 설치 신호를 state처럼 씀: 신호가 생기면 화면이 다시 그려짐
// useSyncExternalStore = 리액트 밖 값(여기선 installPrompt.js 보관함)을 구독하는 리액트 기본 도구
export default function useInstallPrompt() {
  return useSyncExternalStore(subscribeInstallPrompt, getInstallPrompt)
}
