import { ArrowUpDown } from 'lucide-react';
import { useMemo, useState } from 'react';
import type { DnsProvider, DnsResult, PriorityMode } from '../types';
import { CopyButton } from './CopyButton';

type SortKey = 'recommended' | 'median' | 'jitter' | 'name';

interface ResultsTableProps {
  providers: DnsProvider[];
  results: Record<string, DnsResult>;
  bestProviderId: string | null;
  selectedProviderId: string;
  priority: PriorityMode;
  onSelectProvider: (providerId: string) => void;
}

export function ResultsTable({
  providers,
  results,
  bestProviderId,
  selectedProviderId,
  priority,
  onSelectProvider,
}: ResultsTableProps) {
  const [sortKey, setSortKey] = useState<SortKey>('recommended');

  const maxMedian = useMemo(() => {
    const vals = Object.values(results)
      .map((r) => r.medianMs)
      .filter((v): v is number => typeof v === 'number' && v > 0);
    return vals.length > 0 ? Math.max(...vals) : 1;
  }, [results]);

  const sortedProviders = useMemo(() => {
    const list = [...providers];
    return list.sort((a, b) => {
      const ra = results[a.id];
      const rb = results[b.id];

      const aOk = ra?.status === 'ok' && ra.medianMs !== null;
      const bOk = rb?.status === 'ok' && rb.medianMs !== null;

      if (sortKey === 'name') {
        return a.name.localeCompare(b.name, 'ru');
      }

      if (aOk && !bOk) return -1;
      if (!aOk && bOk) return 1;
      if (!aOk && !bOk) {
        if (ra?.status === 'testing' && rb?.status !== 'testing') return -1;
        if (rb?.status === 'testing' && ra?.status !== 'testing') return 1;
        return 0;
      }

      if (sortKey === 'jitter') {
        return (ra.jitterMs ?? 9999) - (rb.jitterMs ?? 9999);
      }

      if (sortKey === 'median') {
        return (ra.medianMs ?? 9999) - (rb.medianMs ?? 9999);
      }

      // Recommended order
      if (a.id === bestProviderId) return -1;
      if (b.id === bestProviderId) return 1;

      const medA = ra.medianMs ?? 9999;
      const medB = rb.medianMs ?? 9999;
      const jitA = ra.jitterMs ?? 0;
      const jitB = rb.jitterMs ?? 0;

      if (priority === 'stability') {
        return medA * 0.45 + jitA * 1.6 - (medB * 0.45 + jitB * 1.6);
      }
      if (priority === 'privacy') {
        if (a.noLogs !== b.noLogs) return a.noLogs ? -1 : 1;
      }
      if (priority === 'adblock') {
        if (a.hasAdBlock !== b.hasAdBlock) return a.hasAdBlock ? -1 : 1;
      }

      return medA + jitA * 0.25 - (medB + jitB * 0.25);
    });
  }, [providers, results, sortKey, bestProviderId, priority]);

  const getLatencyTone = (ms: number) => {
    if (ms <= 45) return 'text-emerald-700 dark:text-emerald-400';
    if (ms <= 95) return 'text-amber-700 dark:text-amber-400';
    return 'text-rose-700 dark:text-rose-400';
  };

  const getBarTone = (ms: number, isBest: boolean) => {
    if (isBest) return 'bg-emerald-600 dark:bg-emerald-400';
    if (ms <= 45) return 'bg-emerald-600/75 dark:bg-emerald-400/75';
    if (ms <= 95) return 'bg-amber-500/80 dark:bg-amber-400/80';
    return 'bg-rose-500/80 dark:bg-rose-400/80';
  };

  const toggleSort = (key: SortKey) => {
    setSortKey((prev) => (prev === key ? 'recommended' : key));
  };

  return (
    <section id="servers" className="py-8">
      <div className="mb-4 flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h2 className="text-xl font-semibold tracking-tight text-slate-900 dark:text-white">
            Сравнение DNS-серверов
          </h2>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
            Нажмите на любую строку, чтобы подставить её адреса в инструкцию настройки ниже.
          </p>
        </div>

        <div className="flex items-center gap-1 rounded-lg bg-slate-100 p-1 dark:bg-[#121826]">
          {(
            [
              ['recommended', 'Лучшие'],
              ['median', 'Пинг'],
              ['jitter', 'Джиттер'],
              ['name', 'Имя'],
            ] as Array<[SortKey, string]>
          ).map(([key, label]) => (
            <button
              key={key}
              type="button"
              onClick={() => setSortKey(key)}
              className={`rounded-md px-2.5 py-1 text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
                sortKey === key
                  ? 'bg-white text-slate-900 shadow-sm dark:bg-[#1E293B] dark:text-white'
                  : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-200'
              }`}
            >
              {label}
            </button>
          ))}
        </div>
      </div>

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white dark:border-white/[0.08] dark:bg-[#121826]">
        <div className="overflow-x-auto">
          <table className="w-full min-w-[780px] border-collapse text-left">
            <thead>
              <tr className="border-b border-slate-200 text-xs font-medium text-slate-500 dark:border-white/[0.08] dark:text-slate-400">
                <th className="py-3 pl-5 pr-3">Провайдер</th>
                <th className="px-3 py-3">IPv4 (основной / запасной)</th>
                <th className="px-3 py-3 text-right">
                  <button
                    type="button"
                    onClick={() => toggleSort('median')}
                    className="inline-flex items-center gap-1 hover:text-slate-900 dark:hover:text-slate-200"
                  >
                    <span>Медиана</span>
                    <ArrowUpDown className="h-3 w-3" />
                  </button>
                </th>
                <th className="w-[150px] px-3 py-3">Сравнение</th>
                <th className="px-3 py-3 text-right">
                  <button
                    type="button"
                    onClick={() => toggleSort('jitter')}
                    className="inline-flex items-center gap-1 hover:text-slate-900 dark:hover:text-slate-200"
                  >
                    <span>Джиттер</span>
                    <ArrowUpDown className="h-3 w-3" />
                  </button>
                </th>
                <th className="px-3 py-3 text-right">Мин / Макс</th>
                <th className="py-3 pl-3 pr-5 text-right">Метод</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-200/70 dark:divide-white/[0.06]">
              {sortedProviders.map((provider) => {
                const res = results[provider.id];
                const isBest = provider.id === bestProviderId && res?.status === 'ok';
                const isSelected = provider.id === selectedProviderId;

                const traits: string[] = [];
                if (isBest) traits.push('Рекомендуем');
                if (provider.noLogs) traits.push('Без логов');
                if (provider.hasAdBlock) traits.push('Блок рекламы');
                else if (provider.hasSecurityFilter) traits.push('Защита от угроз');
                if (provider.supportsEdns) traits.push('EDNS');

                const ratio =
                  res?.medianMs && maxMedian > 0
                    ? Math.max(0.06, Math.min(1, res.medianMs / maxMedian))
                    : 0;

                return (
                  <tr
                    key={provider.id}
                    onClick={() => onSelectProvider(provider.id)}
                    className={`cursor-pointer transition-colors hover:bg-slate-50 dark:hover:bg-white/[0.03] ${
                      isSelected ? 'bg-emerald-50/60 dark:bg-emerald-500/[0.07]' : ''
                    }`}
                  >
                    <td className="py-3.5 pl-5 pr-3">
                      <div className="flex flex-col">
                        <span className="text-sm font-semibold text-slate-900 dark:text-slate-100">
                          {provider.name}
                        </span>
                        <span className="mt-0.5 text-xs text-slate-500 dark:text-slate-400">
                          {traits.join(' · ')}
                        </span>
                      </div>
                    </td>

                    <td className="px-3 py-3.5">
                      <div className="flex items-center gap-2">
                        <span className="font-mono text-xs tabular-nums text-slate-700 dark:text-slate-300">
                          {provider.ipv4[0]} / {provider.ipv4[1]}
                        </span>
                        <CopyButton
                          text={`${provider.ipv4[0]}, ${provider.ipv4[1]}`}
                          label={`Копировать IPv4 ${provider.name}`}
                          iconOnly
                          className="!border-transparent !bg-transparent !px-1 !py-1 hover:!bg-slate-200/70 dark:hover:!bg-white/10"
                        />
                      </div>
                    </td>

                    <td className="px-3 py-3.5 text-right font-mono text-sm font-semibold tabular-nums">
                      {res?.status === 'ok' && res.medianMs !== null ? (
                        <span className={getLatencyTone(res.medianMs)}>
                          {res.medianMs.toFixed(1)} мс
                        </span>
                      ) : res?.status === 'testing' ? (
                        <span className="text-xs font-normal text-slate-500 dark:text-slate-400">
                          {res.medianMs !== null ? `${res.medianMs.toFixed(1)} мс…` : 'Замер…'}
                        </span>
                      ) : res?.status === 'unreachable' ? (
                        <span className="text-xs font-normal text-slate-500 dark:text-slate-400">
                          Нет ответа
                        </span>
                      ) : (
                        <span className="text-xs font-normal text-slate-400 dark:text-slate-500">
                          —
                        </span>
                      )}
                    </td>

                    <td className="px-3 py-3.5">
                      <div className="h-2 w-full overflow-hidden rounded-full bg-slate-100 dark:bg-white/[0.06]">
                        {res?.status === 'ok' && res.medianMs !== null && (
                          <div
                            className={`h-full rounded-full transition-transform duration-200 ${getBarTone(res.medianMs, isBest)}`}
                            style={{
                              transformOrigin: 'left center',
                              transform: `scaleX(${ratio})`,
                            }}
                          />
                        )}
                      </div>
                    </td>

                    <td className="px-3 py-3.5 text-right font-mono text-xs tabular-nums text-slate-700 dark:text-slate-300">
                      {res?.status === 'ok' && res.jitterMs !== null
                        ? `${res.jitterMs.toFixed(1)} мс`
                        : '—'}
                    </td>

                    <td className="px-3 py-3.5 text-right font-mono text-xs tabular-nums text-slate-500 dark:text-slate-400">
                      {res?.status === 'ok' && res.minMs !== null && res.maxMs !== null
                        ? `${res.minMs.toFixed(0)} / ${res.maxMs.toFixed(0)}`
                        : '—'}
                    </td>

                    <td className="py-3.5 pl-3 pr-5 text-right text-xs text-slate-500 dark:text-slate-400">
                      {res?.status === 'ok' ? (
                        <span
                          title={
                            res.resolvedIp
                              ? `Ответ DNS получен: ${res.resolvedIp}`
                              : 'Измерен HTTPS round-trip до узла провайдера'
                          }
                        >
                          {res.method === 'doh-json' ? 'DoH JSON' : 'HTTPS'}
                        </span>
                      ) : res?.status === 'unreachable' ? (
                        <span>CORS / сеть</span>
                      ) : (
                        <span>—</span>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2 border-t border-slate-200/80 px-5 py-3 text-xs text-slate-500 dark:border-white/[0.06] dark:text-slate-400">
          <span>
            Цветовая шкала: до 45 мс — быстро · 45–95 мс — средне · выше 95 мс — медленно
          </span>
          <span>Браузер измеряет HTTPS/DoH отклик (UDP 53 обычно еще на 5–20 мс быстрее)</span>
        </div>
      </div>
    </section>
  );
}
