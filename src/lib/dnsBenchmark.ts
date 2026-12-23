import type { DnsProvider, DnsResult, PriorityMode, ProbeMethod } from '../types';

const REQUEST_TIMEOUT_MS = 3500;

interface SingleProbeOutcome {
  ok: boolean;
  ms?: number;
  resolvedIp?: string | null;
  method?: ProbeMethod;
  corsFailed?: boolean;
}

function median(values: number[]): number {
  const sorted = [...values].sort((a, b) => a - b);
  const mid = Math.floor(sorted.length / 2);
  if (sorted.length % 2 === 0) {
    return (sorted[mid - 1] + sorted[mid]) / 2;
  }
  return sorted[mid];
}

function computeJitter(values: number[]): number {
  if (values.length < 2) return 0;
  let totalDiff = 0;
  for (let i = 1; i < values.length; i += 1) {
    totalDiff += Math.abs(values[i] - values[i - 1]);
  }
  return totalDiff / (values.length - 1);
}

function round1(val: number): number {
  return Math.round(val * 10) / 10;
}

async function fetchWithTimeout(
  url: string,
  options: RequestInit,
  externalSignal?: AbortSignal
): Promise<Response> {
  const controller = new AbortController();
  const timeoutId = window.setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);

  const onExternalAbort = () => controller.abort();
  externalSignal?.addEventListener('abort', onExternalAbort, { once: true });

  try {
    return await fetch(url, {
      ...options,
      cache: 'no-store',
      signal: controller.signal,
    });
  } finally {
    window.clearTimeout(timeoutId);
    externalSignal?.removeEventListener('abort', onExternalAbort);
  }
}

async function probeOnce(
  provider: DnsProvider,
  domain: string,
  preferMethod: ProbeMethod | null,
  signal?: AbortSignal
): Promise<SingleProbeOutcome> {
  const nonce = `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;

  // 1. Try real DNS JSON query when supported and not already ruled out
  if (provider.jsonApiUrl && preferMethod !== 'https') {
    const jsonUrl = `${provider.jsonApiUrl}?name=${encodeURIComponent(domain)}&type=A&_=${nonce}`;
    const start = performance.now();
    try {
      const response = await fetchWithTimeout(
        jsonUrl,
        {
          method: 'GET',
          mode: 'cors',
          headers: {
            Accept: 'application/dns-json',
          },
        },
        signal
      );
      const elapsed = performance.now() - start;
      if (response.ok) {
        let resolvedIp: string | null = null;
        try {
          const data = (await response.json()) as {
            Answer?: Array<{ type: number; data: string }>;
          };
          const aRecord = data.Answer?.find((ans) => ans.type === 1);
          if (aRecord?.data) {
            resolvedIp = aRecord.data;
          }
        } catch {
          // Response timing is still valid even if JSON parsing fails
        }
        return {
          ok: true,
          ms: round1(elapsed),
          resolvedIp,
          method: 'doh-json',
        };
      }
    } catch {
      if (signal?.aborted) {
        return { ok: false };
      }
      // Fall through to HTTPS round-trip probe when CORS blocks JSON endpoint
    }
  }

  // 2. Real HTTPS round-trip timing probe (no-cors opaque fetch)
  // Measures actual TCP/TLS/HTTP latency to the DNS provider's anycast edge
  const urlSeparator = provider.dohUrl.includes('?') ? '&' : '?';
  const timingUrl = `${provider.dohUrl}${urlSeparator}name=${encodeURIComponent(domain)}&type=A&_=${nonce}`;
  const start = performance.now();
  try {
    await fetchWithTimeout(
      timingUrl,
      {
        method: 'GET',
        mode: 'no-cors',
      },
      signal
    );
    const elapsed = performance.now() - start;
    return {
      ok: true,
      ms: round1(elapsed),
      resolvedIp: null,
      method: 'https',
    };
  } catch {
    return { ok: false, corsFailed: true };
  }
}

export async function benchmarkProvider(
  provider: DnsProvider,
  domain: string,
  rounds: number,
  signal?: AbortSignal,
  onSample?: (partial: DnsResult) => void
): Promise<DnsResult> {
  const samples: number[] = [];
  let resolvedIp: string | null = null;
  let method: ProbeMethod | null = null;

  // Warmup pass so TLS handshake doesn't skew median latency unfairly
  const warmup = await probeOnce(provider, domain, null, signal);
  if (signal?.aborted) {
    return createEmptyResult(provider.id);
  }
  if (warmup.ok && warmup.method) {
    method = warmup.method;
    if (warmup.resolvedIp) {
      resolvedIp = warmup.resolvedIp;
    }
  }

  for (let i = 0; i < rounds; i += 1) {
    if (signal?.aborted) break;
    const outcome = await probeOnce(provider, domain, method, signal);
    if (signal?.aborted) break;

    if (outcome.ok && typeof outcome.ms === 'number') {
      samples.push(outcome.ms);
      if (outcome.method) method = outcome.method;
      if (outcome.resolvedIp && !resolvedIp) {
        resolvedIp = outcome.resolvedIp;
      }
    }

    if (onSample && samples.length > 0) {
      onSample({
        providerId: provider.id,
        status: 'testing',
        samples: [...samples],
        medianMs: round1(median(samples)),
        minMs: round1(Math.min(...samples)),
        maxMs: round1(Math.max(...samples)),
        jitterMs: round1(computeJitter(samples)),
        successRate: Math.round((samples.length / (i + 1)) * 100),
        resolvedIp,
        method,
        errorText: null,
      });
    }
  }

  if (samples.length === 0) {
    return {
      providerId: provider.id,
      status: 'unreachable',
      samples: [],
      medianMs: null,
      minMs: null,
      maxMs: null,
      jitterMs: null,
      successRate: 0,
      resolvedIp: null,
      method: null,
      errorText: 'Не отвечает из браузера',
    };
  }

  return {
    providerId: provider.id,
    status: 'ok',
    samples,
    medianMs: round1(median(samples)),
    minMs: round1(Math.min(...samples)),
    maxMs: round1(Math.max(...samples)),
    jitterMs: round1(computeJitter(samples)),
    successRate: Math.round((samples.length / rounds) * 100),
    resolvedIp,
    method,
    errorText: null,
  };
}

export function createEmptyResult(providerId: string): DnsResult {
  return {
    providerId,
    status: 'idle',
    samples: [],
    medianMs: null,
    minMs: null,
    maxMs: null,
    jitterMs: null,
    successRate: 0,
    resolvedIp: null,
    method: null,
    errorText: null,
  };
}

export function pickBestProvider(
  providers: DnsProvider[],
  results: Record<string, DnsResult>,
  priority: PriorityMode
): DnsProvider | null {
  const candidates = providers.filter((p) => {
    const r = results[p.id];
    if (!r || r.status !== 'ok' || r.medianMs === null) return false;
    if (priority === 'privacy' && !p.noLogs) return false;
    if (priority === 'adblock' && !p.hasAdBlock) return false;
    return true;
  });

  // Fallback to all reachable if strict filter yields none
  const pool =
    candidates.length > 0
      ? candidates
      : providers.filter((p) => {
          const r = results[p.id];
          return r && r.status === 'ok' && r.medianMs !== null;
        });

  if (pool.length === 0) return null;

  return [...pool].sort((a, b) => {
    const ra = results[a.id];
    const rb = results[b.id];
    const medA = ra.medianMs ?? Infinity;
    const medB = rb.medianMs ?? Infinity;
    const jitA = ra.jitterMs ?? 0;
    const jitB = rb.jitterMs ?? 0;

    if (priority === 'stability') {
      const scoreA = medA * 0.45 + jitA * 1.6;
      const scoreB = medB * 0.45 + jitB * 1.6;
      return scoreA - scoreB;
    }

    // Default speed / privacy / adblock sort: median + light jitter tiebreaker
    return medA + jitA * 0.25 - (medB + jitB * 0.25);
  })[0];
}
