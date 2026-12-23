import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { FaqSection } from './components/FaqSection';
import { GameLauncherSection } from './components/GameLauncherSection';
import { Header } from './components/Header';
import { HistorySection } from './components/HistorySection';
import { MobileBottomNav, type MobileTab } from './components/MobileBottomNav';
import { ResultsTable } from './components/ResultsTable';
import { SetupSection } from './components/SetupSection';
import { SnowOverlay } from './components/SnowOverlay';
import { DNS_PROVIDERS } from './data/dnsProviders';
import { useOnlineStatus } from './hooks/usePWAInstall';
import {
  benchmarkProvider,
  createEmptyResult,
  pickBestProvider,
} from './lib/dnsBenchmark';
import {
  MOBILE_GAMES,
  detectDevice,
  type DevicePlatform,
} from './lib/mobileProfiles';
import type { DnsResult, HistoryEntry, PriorityMode } from './types';

const HISTORY_STORAGE_KEY = 'pingdns-history-v1';
const THEME_STORAGE_KEY = 'pingdns-theme';
const BOOKMARK_STORAGE_KEY = 'pingdns-active-bookmark';
const MAX_HISTORY = 15;

function createInitialResults(): Record<string, DnsResult> {
  const map: Record<string, DnsResult> = {};
  for (const p of DNS_PROVIDERS) {
    map[p.id] = createEmptyResult(p.id);
  }
  return map;
}

function loadHistory(): HistoryEntry[] {
  try {
    const raw = localStorage.getItem(HISTORY_STORAGE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

function loadBookmark(): string | null {
  try {
    return localStorage.getItem(BOOKMARK_STORAGE_KEY);
  } catch {
    return null;
  }
}

export default function App() {
  const isOnline = useOnlineStatus();

  const [theme, setTheme] = useState<'dark' | 'light'>(() => {
    try {
      return localStorage.getItem(THEME_STORAGE_KEY) === 'light'
        ? 'light'
        : 'dark';
    } catch {
      return 'dark';
    }
  });

  const [device, setDevice] = useState<DevicePlatform>(() => detectDevice());
  const [mobileTab, setMobileTab] = useState<MobileTab>('play');

  const [selectedGameId, setSelectedGameId] = useState<string>(
    MOBILE_GAMES[0].id
  );
  const [activeDomain, setActiveDomain] = useState<string>(
    MOBILE_GAMES[0].domain
  );
  const [rounds, setRounds] = useState<number>(5);
  const [priority, setPriority] = useState<PriorityMode>('speed');

  const [results, setResults] = useState<Record<string, DnsResult>>(
    createInitialResults
  );
  const [isRunning, setIsRunning] = useState<boolean>(false);
  const [isQuickTesting, setIsQuickTesting] = useState<boolean>(false);
  const [santaTrigger, setSantaTrigger] = useState<number>(0);
  const [completedCount, setCompletedCount] = useState<number>(0);
  const [currentProviderName, setCurrentProviderName] = useState<string | null>(
    null
  );
  const [selectedProviderId, setSelectedProviderId] = useState<string>(
    () => loadBookmark() ?? DNS_PROVIDERS[0].id
  );
  const [activeBookmarkId, setActiveBookmarkId] = useState<string | null>(
    loadBookmark
  );
  const [history, setHistory] = useState<HistoryEntry[]>(loadHistory);

  const abortRef = useRef<AbortController | null>(null);

  useEffect(() => {
    const root = document.documentElement;
    if (theme === 'dark') {
      root.classList.add('dark');
    } else {
      root.classList.remove('dark');
    }
    try {
      localStorage.setItem(THEME_STORAGE_KEY, theme);
    } catch {
      // ignore storage errors
    }
  }, [theme]);

  useEffect(() => {
    try {
      localStorage.setItem(HISTORY_STORAGE_KEY, JSON.stringify(history));
    } catch {
      // ignore storage errors
    }
  }, [history]);

  useEffect(() => {
    try {
      if (activeBookmarkId) {
        localStorage.setItem(BOOKMARK_STORAGE_KEY, activeBookmarkId);
      } else {
        localStorage.removeItem(BOOKMARK_STORAGE_KEY);
      }
    } catch {
      // ignore storage errors
    }
  }, [activeBookmarkId]);

  useEffect(() => {
    return () => {
      abortRef.current?.abort();
    };
  }, []);

  const bestProvider = useMemo(
    () => pickBestProvider(DNS_PROVIDERS, results, priority),
    [results, priority]
  );

  const hasResults = useMemo(
    () =>
      Object.values(results).some(
        (r) => r.status === 'ok' || r.status === 'unreachable'
      ),
    [results]
  );

  const handleStopTest = useCallback(() => {
    abortRef.current?.abort();
    abortRef.current = null;
    setIsRunning(false);
    setIsQuickTesting(false);
    setCurrentProviderName(null);
    setResults((prev) => {
      const next = { ...prev };
      for (const id of Object.keys(next)) {
        if (next[id].status === 'testing') {
          next[id] =
            next[id].samples.length > 0
              ? { ...next[id], status: 'ok' }
              : createEmptyResult(id);
        }
      }
      return next;
    });
  }, []);

  const handleQuickTestSelected = useCallback(async () => {
    setSantaTrigger((n) => n + 1);
    const provider =
      DNS_PROVIDERS.find((p) => p.id === selectedProviderId) ?? DNS_PROVIDERS[0];

    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;

    setIsQuickTesting(true);
    setResults((prev) => ({
      ...prev,
      [provider.id]: {
        ...createEmptyResult(provider.id),
        status: 'testing',
      },
    }));

    const res = await benchmarkProvider(
      provider,
      activeDomain,
      3,
      controller.signal,
      (partial) => {
        if (controller.signal.aborted) return;
        setResults((prev) => ({ ...prev, [provider.id]: partial }));
      }
    );

    if (!controller.signal.aborted) {
      setResults((prev) => ({ ...prev, [provider.id]: res }));
      setIsQuickTesting(false);
      abortRef.current = null;
    }
  }, [selectedProviderId, activeDomain]);

  const handleStartTest = useCallback(async () => {
    setSantaTrigger((n) => n + 1);
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;

    setResults(createInitialResults());
    setIsRunning(true);
    setIsQuickTesting(false);
    setCompletedCount(0);
    setCurrentProviderName(null);

    const collected: Record<string, DnsResult> = {};

    for (let i = 0; i < DNS_PROVIDERS.length; i += 1) {
      if (controller.signal.aborted) break;
      const provider = DNS_PROVIDERS[i];
      setCurrentProviderName(provider.name);

      setResults((prev) => ({
        ...prev,
        [provider.id]: {
          ...createEmptyResult(provider.id),
          status: 'testing',
        },
      }));

      const finalResult = await benchmarkProvider(
        provider,
        activeDomain,
        rounds,
        controller.signal,
        (partial) => {
          if (controller.signal.aborted) return;
          setResults((prev) => ({
            ...prev,
            [provider.id]: partial,
          }));
        }
      );

      if (controller.signal.aborted) break;

      collected[provider.id] = finalResult;
      setResults((prev) => ({
        ...prev,
        [provider.id]: finalResult,
      }));
      setCompletedCount(i + 1);
    }

    if (!controller.signal.aborted) {
      const winner = pickBestProvider(DNS_PROVIDERS, collected, priority);
      if (winner) {
        setSelectedProviderId(winner.id);
        const winnerRes = collected[winner.id];
        if (winnerRes && winnerRes.medianMs !== null) {
          const topThree = DNS_PROVIDERS.filter(
            (p) =>
              collected[p.id]?.status === 'ok' &&
              collected[p.id].medianMs !== null
          )
            .sort(
              (a, b) =>
                (collected[a.id].medianMs ?? 9999) -
                (collected[b.id].medianMs ?? 9999)
            )
            .slice(0, 3)
            .map((p) => ({
              id: p.id,
              name: p.name,
              medianMs: collected[p.id].medianMs ?? 0,
              jitterMs: collected[p.id].jitterMs ?? 0,
            }));

          const entry: HistoryEntry = {
            id: `${Date.now()}`,
            timestamp: new Date().toISOString(),
            domain: activeDomain,
            rounds,
            priority,
            bestProviderId: winner.id,
            bestProviderName: winner.name,
            bestMedianMs: winnerRes.medianMs,
            bestJitterMs: winnerRes.jitterMs ?? 0,
            reachableCount: Object.values(collected).filter(
              (r) => r.status === 'ok'
            ).length,
            totalCount: DNS_PROVIDERS.length,
            topThree,
          };

          setHistory((prev) => [entry, ...prev].slice(0, MAX_HISTORY));
        }
      }
      setIsRunning(false);
      setCurrentProviderName(null);
      abortRef.current = null;
    }
  }, [activeDomain, rounds, priority]);

  const handleSelectGame = useCallback((gameId: string, domain: string) => {
    setSelectedGameId(gameId);
    setActiveDomain(domain);
  }, []);

  const handleToggleBookmark = useCallback((providerId: string) => {
    setActiveBookmarkId((prev) => (prev === providerId ? null : providerId));
  }, []);

  const handleSelectForSetup = useCallback((providerId: string) => {
    setSelectedProviderId(providerId);
    setMobileTab('setup');
    const el = document.getElementById('setup');
    if (el) {
      el.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  }, []);

  const handleDeleteHistory = useCallback((id: string) => {
    setHistory((prev) => prev.filter((item) => item.id !== id));
  }, []);

  const handleClearHistory = useCallback(() => {
    setHistory([]);
  }, []);

  return (
    <div
      id="top"
      className="min-h-screen bg-slate-50 pb-20 text-slate-900 dark:bg-[#0B0F17] dark:text-slate-100 md:pb-0"
    >
      <SnowOverlay theme={theme} />
      <Header
        isRunning={isRunning}
        onStartTest={handleStartTest}
        onStopTest={handleStopTest}
      />

      {!isOnline && (
        <div className="border-b border-amber-500/30 bg-amber-500/10 px-4 py-2 text-center text-xs font-medium text-amber-800 dark:text-amber-300">
          Нет подключения к интернету — доступны сохранённые профили, настройки и история.
        </div>
      )}

      <main className="mx-auto max-w-[1160px] px-4 sm:px-6">
        <GameLauncherSection
          providers={DNS_PROVIDERS}
          results={results}
          selectedProviderId={selectedProviderId}
          activeBookmarkId={activeBookmarkId}
          device={device}
          selectedGameId={selectedGameId}
          isRunningAll={isRunning}
          isQuickTesting={isQuickTesting}
          hasResults={hasResults}
          completedCount={completedCount}
          currentProviderName={currentProviderName}
          theme={theme}
          santaTrigger={santaTrigger}
          onDeviceChange={setDevice}
          onSelectGame={handleSelectGame}
          onSelectProvider={(id) => setSelectedProviderId(id)}
          onToggleBookmark={handleToggleBookmark}
          onQuickTestSelected={handleQuickTestSelected}
          onStartAllTests={handleStartTest}
          onStopTest={handleStopTest}
          onToggleTheme={() =>
            setTheme((prev) => (prev === 'dark' ? 'light' : 'dark'))
          }
        />

        {/* Compact Test Settings Row for Priority & Rounds */}
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 bg-white px-4 py-3 dark:border-white/[0.08] dark:bg-[#121826]">
          <div className="flex items-center gap-2 overflow-x-auto">
            <span className="text-xs font-medium text-slate-500 dark:text-slate-400 whitespace-nowrap shrink-0">
              Приоритет
            </span>
            <div className="flex items-center gap-1 rounded-lg bg-slate-100 p-1 dark:bg-[#0B0F17]">
              {(
                [
                  ['speed', 'Скорость'],
                  ['stability', 'Стабильность'],
                  ['privacy', 'Приватность'],
                  ['adblock', 'Без рекламы'],
                ] as Array<[PriorityMode, string]>
              ).map(([id, label]) => (
                <button
                  key={id}
                  type="button"
                  onClick={() => setPriority(id)}
                  className={`rounded-md px-2.5 py-1 text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
                    priority === id
                      ? 'bg-white text-slate-900 shadow-sm dark:bg-[#1E293B] dark:text-white'
                      : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-200'
                  }`}
                >
                  {label}
                </button>
              ))}
            </div>
          </div>

          <div className="flex items-center gap-2">
            <span className="text-xs font-medium text-slate-500 dark:text-slate-400 whitespace-nowrap shrink-0">
              Запросов
            </span>
            <div className="flex items-center gap-1 rounded-lg bg-slate-100 p-1 dark:bg-[#0B0F17]">
              {[3, 5, 8].map((count) => (
                <button
                  key={count}
                  type="button"
                  disabled={isRunning}
                  onClick={() => setRounds(count)}
                  className={`min-w-[34px] rounded-md px-2.5 py-1 font-mono text-xs font-medium tabular-nums transition-colors disabled:opacity-60 whitespace-nowrap shrink-0 ${
                    rounds === count
                      ? 'bg-white text-slate-900 shadow-sm dark:bg-[#1E293B] dark:text-white'
                      : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-200'
                  }`}
                >
                  {count}
                </button>
              ))}
            </div>
          </div>
        </div>

        <ResultsTable
          providers={DNS_PROVIDERS}
          results={results}
          bestProviderId={bestProvider?.id ?? null}
          selectedProviderId={selectedProviderId}
          priority={priority}
          onSelectProvider={(id) => setSelectedProviderId(id)}
        />

        <SetupSection
          providers={DNS_PROVIDERS}
          selectedProviderId={selectedProviderId}
          onSelectProvider={(id) => setSelectedProviderId(id)}
        />

        <HistorySection
          entries={history}
          onApplyProvider={handleSelectForSetup}
          onDeleteEntry={handleDeleteHistory}
          onClearAll={handleClearHistory}
          onStartTest={handleStartTest}
        />

        <FaqSection />
      </main>

      <footer className="border-t border-slate-200/80 py-6 dark:border-white/[0.08]">
        <div className="mx-auto flex max-w-[1160px] flex-wrap items-center justify-between gap-4 px-4 text-xs text-slate-500 dark:text-slate-400 sm:px-6">
          <span>PingDNS · Мобильный DNS для игр</span>
          <a
            href="#top"
            className="transition-colors hover:text-slate-900 dark:hover:text-slate-200"
          >
            Наверх ↑
          </a>
        </div>
      </footer>

      <MobileBottomNav activeTab={mobileTab} onSelectTab={setMobileTab} />
    </div>
  );
}
