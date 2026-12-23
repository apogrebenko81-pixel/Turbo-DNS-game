import { Trash2 } from 'lucide-react';
import type { HistoryEntry, PriorityMode } from '../types';

interface HistorySectionProps {
  entries: HistoryEntry[];
  onApplyProvider: (providerId: string) => void;
  onDeleteEntry: (id: string) => void;
  onClearAll: () => void;
  onStartTest: () => void;
}

const PRIORITY_LABELS: Record<PriorityMode, string> = {
  speed: 'Скорость',
  stability: 'Стабильность',
  privacy: 'Приватность',
  adblock: 'Без рекламы',
};

function formatDateTime(iso: string): string {
  try {
    return new Intl.DateTimeFormat('ru-RU', {
      day: '2-digit',
      month: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
    }).format(new Date(iso));
  } catch {
    return iso;
  }
}

export function HistorySection({
  entries,
  onApplyProvider,
  onDeleteEntry,
  onClearAll,
  onStartTest,
}: HistorySectionProps) {
  return (
    <section id="history" className="py-10">
      <div className="mb-4 flex flex-wrap items-end justify-between gap-3">
        <div>
          <h2 className="text-xl font-semibold tracking-tight text-slate-900 dark:text-white">
            История замеров
          </h2>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
            Сохраняется локально в браузере — удобно сравнивать Wi-Fi и кабель или утро и вечер.
          </p>
        </div>

        {entries.length > 0 && (
          <button
            type="button"
            onClick={onClearAll}
            className="text-xs font-medium text-slate-500 transition-colors hover:text-rose-600 dark:text-slate-400 dark:hover:text-rose-400 whitespace-nowrap shrink-0"
          >
            Очистить историю
          </button>
        )}
      </div>

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white dark:border-white/[0.08] dark:bg-[#121826]">
        {entries.length === 0 ? (
          <div className="flex flex-col items-start justify-between gap-4 p-8 sm:flex-row sm:items-center">
            <div>
              <p className="text-sm font-medium text-slate-900 dark:text-slate-100">
                Пока нет сохраненных тестов
              </p>
              <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                После первого замера здесь появится победитель, пинг, джиттер и тройка лидеров.
              </p>
            </div>
            <button
              type="button"
              onClick={onStartTest}
              className="rounded-lg border border-slate-200 bg-slate-50 px-4 py-2 text-xs font-semibold text-slate-800 transition-colors hover:bg-slate-100 dark:border-white/10 dark:bg-white/[0.05] dark:text-slate-100 dark:hover:bg-white/[0.1] whitespace-nowrap shrink-0"
            >
              Запустить первый тест
            </button>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[680px] border-collapse text-left">
              <thead>
                <tr className="border-b border-slate-200 text-xs font-medium text-slate-500 dark:border-white/[0.08] dark:text-slate-400">
                  <th className="py-3 pl-5 pr-3">Дата</th>
                  <th className="px-3 py-3">Домен · Режим</th>
                  <th className="px-3 py-3">Лучший DNS</th>
                  <th className="px-3 py-3 text-right">Пинг</th>
                  <th className="px-3 py-3 text-right">Джиттер</th>
                  <th className="px-3 py-3">Топ-3</th>
                  <th className="py-3 pl-3 pr-5 text-right">Действие</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200/70 dark:divide-white/[0.06]">
                {entries.map((entry) => (
                  <tr
                    key={entry.id}
                    className="transition-colors hover:bg-slate-50 dark:hover:bg-white/[0.03]"
                  >
                    <td className="py-3 pl-5 pr-3 font-mono text-xs tabular-nums text-slate-600 dark:text-slate-400">
                      {formatDateTime(entry.timestamp)}
                    </td>
                    <td className="px-3 py-3 text-xs text-slate-600 dark:text-slate-300">
                      <span className="font-mono text-slate-800 dark:text-slate-200">
                        {entry.domain}
                      </span>
                      <span aria-hidden="true" className="mx-1.5 text-slate-400">
                        ·
                      </span>
                      <span>
                        {PRIORITY_LABELS[entry.priority]} · {entry.rounds} запр.
                      </span>
                    </td>
                    <td className="px-3 py-3 text-sm font-semibold text-slate-900 dark:text-slate-100">
                      <button
                        type="button"
                        onClick={() => onApplyProvider(entry.bestProviderId)}
                        className="hover:text-emerald-700 hover:underline dark:hover:text-emerald-400"
                      >
                        {entry.bestProviderName}
                      </button>
                    </td>
                    <td className="px-3 py-3 text-right font-mono text-xs font-semibold tabular-nums text-emerald-700 dark:text-emerald-400">
                      {entry.bestMedianMs.toFixed(1)} мс
                    </td>
                    <td className="px-3 py-3 text-right font-mono text-xs tabular-nums text-slate-600 dark:text-slate-300">
                      {entry.bestJitterMs.toFixed(1)} мс
                    </td>
                    <td className="px-3 py-3 text-xs text-slate-500 dark:text-slate-400">
                      {entry.topThree
                        .map((item) => `${item.name} ${item.medianMs.toFixed(0)} мс`)
                        .join(' · ')}
                    </td>
                    <td className="py-3 pl-3 pr-5 text-right">
                      <button
                        type="button"
                        onClick={() => onDeleteEntry(entry.id)}
                        aria-label="Удалить запись"
                        title="Удалить запись"
                        className="inline-flex h-7 w-7 items-center justify-center rounded-md text-slate-400 transition-colors hover:bg-slate-100 hover:text-rose-600 dark:hover:bg-white/[0.08] dark:hover:text-rose-400"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </section>
  );
}
