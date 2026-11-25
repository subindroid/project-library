// 목록에서 이 순위가 두 권 이상이면 공동 (인기 대출, 11/25)
export const isTied = (items, rank) => items.filter((b) => b.ranking === rank).length > 1
