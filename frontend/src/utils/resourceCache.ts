type CacheEntry<T> = {
  expiresAt: number
  value?: T
  promise?: Promise<T>
}

const cache = new Map<string, CacheEntry<unknown>>()

export function cachedResource<T>(
  key: string,
  loader: () => Promise<T>,
  ttlMs = 60_000,
): Promise<T> {
  const now = Date.now()
  const current = cache.get(key) as CacheEntry<T> | undefined
  if (current?.value !== undefined && current.expiresAt > now) {
    return Promise.resolve(current.value)
  }
  if (current?.promise && current.expiresAt > now) {
    return current.promise
  }

  const promise = loader()
    .then((value) => {
      cache.set(key, { value, expiresAt: Date.now() + ttlMs })
      return value
    })
    .catch((error) => {
      cache.delete(key)
      throw error
    })

  cache.set(key, { promise, expiresAt: now + ttlMs })
  return promise
}

export function invalidateResource(prefix: string) {
  for (const key of cache.keys()) {
    if (key.startsWith(prefix)) {
      cache.delete(key)
    }
  }
}

export function runWhenIdle(task: () => void, timeout = 1200) {
  if ('requestIdleCallback' in window) {
    window.requestIdleCallback(task, { timeout })
    return
  }
  globalThis.setTimeout(task, 120)
}
