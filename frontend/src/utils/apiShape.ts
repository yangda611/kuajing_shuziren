export function asArray<T>(value: unknown): T[] {
  return Array.isArray(value) ? value : []
}

export function asNumber(value: unknown, fallback = 0): number {
  return typeof value === 'number' && Number.isFinite(value) ? value : fallback
}

export function unwrapPage<T>(value: unknown): { data: T[]; total: number; pageNo: number; pageSize: number } {
  const outer = value as Record<string, unknown> | null
  const candidate = outer && !Array.isArray(outer.data) && typeof outer.data === 'object'
    ? outer.data as Record<string, unknown>
    : outer

  return {
    data: asArray<T>(candidate?.data),
    total: asNumber(candidate?.total),
    pageNo: asNumber(candidate?.pageNo, 1),
    pageSize: asNumber(candidate?.pageSize, 20),
  }
}
