export type PriorityMode = 'speed' | 'stability' | 'privacy' | 'adblock';

export type SetupPlatform =
  | 'windows'
  | 'console'
  | 'macos'
  | 'android'
  | 'ios'
  | 'linux'
  | 'router';

export type ProbeMethod = 'doh-json' | 'https';

export interface DnsProvider {
  id: string;
  name: string;
  operator: string;
  ipv4: [string, string];
  ipv6: [string, string];
  dotHost: string | null;
  dohUrl: string;
  jsonApiUrl?: string;
  summary: string;
  bestFor: string;
  hasAdBlock: boolean;
  hasSecurityFilter: boolean;
  noLogs: boolean;
  supportsEdns: boolean;
  regionHint: string;
}

export interface TargetDomain {
  id: string;
  label: string;
  domain: string;
  category: string;
}

export interface DnsResult {
  providerId: string;
  status: 'idle' | 'testing' | 'ok' | 'unreachable';
  samples: number[];
  medianMs: number | null;
  minMs: number | null;
  maxMs: number | null;
  jitterMs: number | null;
  successRate: number;
  resolvedIp: string | null;
  method: ProbeMethod | null;
  errorText: string | null;
}

export interface HistoryEntry {
  id: string;
  timestamp: string;
  domain: string;
  rounds: number;
  priority: PriorityMode;
  bestProviderId: string;
  bestProviderName: string;
  bestMedianMs: number;
  bestJitterMs: number;
  reachableCount: number;
  totalCount: number;
  topThree: Array<{
    id: string;
    name: string;
    medianMs: number;
    jitterMs: number;
  }>;
}
