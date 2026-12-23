import { Download } from 'lucide-react';
import { useState } from 'react';
import { downloadAppleMobileConfig } from '../lib/mobileProfiles';
import { buildPlatformGuide, downloadTextFile } from '../lib/setupScripts';
import type { DnsProvider, SetupPlatform } from '../types';
import { CopyButton } from './CopyButton';

interface SetupSectionProps {
  providers: DnsProvider[];
  selectedProviderId: string;
  onSelectProvider: (providerId: string) => void;
}

const PLATFORMS: Array<{ id: SetupPlatform; label: string }> = [
  { id: 'windows', label: 'Windows 11/10' },
  { id: 'console', label: 'PS5 / Xbox' },
  { id: 'macos', label: 'macOS' },
  { id: 'android', label: 'Android' },
  { id: 'ios', label: 'iOS' },
  { id: 'linux', label: 'Linux' },
  { id: 'router', label: 'Роутер' },
];

export function SetupSection({
  providers,
  selectedProviderId,
  onSelectProvider,
}: SetupSectionProps) {
  const [platform, setPlatform] = useState<SetupPlatform>('windows');
  const [showReset, setShowReset] = useState(false);

  const provider =
    providers.find((p) => p.id === selectedProviderId) ?? providers[0];
  const guide = buildPlatformGuide(provider, platform);

  const addressRows: Array<{ label: string; value: string }> = [
    { label: 'IPv4 основной', value: provider.ipv4[0] },
    { label: 'IPv4 запасной', value: provider.ipv4[1] },
    { label: 'IPv6 основной', value: provider.ipv6[0] },
    { label: 'IPv6 запасной', value: provider.ipv6[1] },
    { label: 'DoH URL', value: provider.dohUrl },
  ];
  if (provider.dotHost) {
    addressRows.push({ label: 'DoT / Частный DNS', value: provider.dotHost });
  }

  return (
    <section id="setup" className="py-10">
      <div className="mb-5 flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h2 className="text-xl font-semibold tracking-tight text-slate-900 dark:text-white">
            Настройка выбранного DNS
          </h2>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
            Готовые адреса и команды для быстрого переключения с возможностью отката.
          </p>
        </div>

        <div className="flex items-center gap-2">
          <label
            htmlFor="setup-provider-select"
            className="text-xs font-medium text-slate-500 dark:text-slate-400 whitespace-nowrap shrink-0"
          >
            Сервер
          </label>
          <select
            id="setup-provider-select"
            value={provider.id}
            onChange={(e) => onSelectProvider(e.target.value)}
            className="min-h-[38px] rounded-lg border border-slate-200 bg-white px-3 py-1.5 text-sm font-medium text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-emerald-500/60 dark:border-white/10 dark:bg-[#121826] dark:text-slate-100"
          >
            {providers.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name} ({p.ipv4[0]})
              </option>
            ))}
          </select>
        </div>
      </div>

      {/* Platform segmented bar */}
      <div className="mb-5 flex items-center gap-1 overflow-x-auto rounded-lg bg-slate-100 p-1 dark:bg-[#121826]">
        {PLATFORMS.map((item) => (
          <button
            key={item.id}
            type="button"
            onClick={() => {
              setPlatform(item.id);
              setShowReset(false);
            }}
            className={`min-h-[36px] rounded-md px-3.5 py-1.5 text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
              platform === item.id
                ? 'bg-white text-slate-900 shadow-sm dark:bg-[#1E293B] dark:text-white'
                : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-200'
            }`}
          >
            {item.label}
          </button>
        ))}
      </div>

      {/* Single elevated container divided by hairline rules (no nested cards) */}
      <div className="grid grid-cols-1 overflow-hidden rounded-xl border border-slate-200 bg-white dark:border-white/[0.08] dark:bg-[#121826] lg:grid-cols-12">
        {/* Left: Copyable Addresses */}
        <div className="border-b border-slate-200 p-6 dark:border-white/[0.08] lg:col-span-5 lg:border-r lg:border-b-0">
          <div>
            <h3 className="text-lg font-semibold text-slate-900 dark:text-white">
              {provider.name}
            </h3>
            <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
              {provider.operator} · {provider.regionHint}
            </p>
            <p className="mt-3 text-sm leading-relaxed text-slate-600 dark:text-slate-300">
              {provider.summary}
            </p>
          </div>

          <dl className="mt-6 divide-y divide-slate-200/70 border-t border-slate-200/70 dark:divide-white/[0.06] dark:border-white/[0.06]">
            {addressRows.map((row) => (
              <div
                key={row.label}
                className="flex items-center justify-between gap-3 py-3"
              >
                <div className="min-w-0">
                  <dt className="text-xs text-slate-500 dark:text-slate-400">{row.label}</dt>
                  <dd className="mt-0.5 truncate font-mono text-xs font-medium tabular-nums text-slate-900 dark:text-slate-100">
                    {row.value}
                  </dd>
                </div>
                <CopyButton text={row.value} iconOnly className="!px-2 !py-1.5" />
              </div>
            ))}
          </dl>
        </div>

        {/* Right: Step-by-step guide + Script */}
        <div className="flex flex-col justify-between gap-6 p-6 lg:col-span-7">
          <div>
            <h3 className="text-lg font-semibold text-slate-900 dark:text-white">
              {guide.title}
            </h3>
            <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
              {guide.subtitle}
            </p>

            <ol className="mt-5 space-y-3 text-sm leading-relaxed text-slate-700 dark:text-slate-300">
              {guide.steps.map((step, index) => (
                <li key={index} className="flex gap-3">
                  <span className="mt-0.5 w-5 shrink-0 font-mono text-xs font-semibold tabular-nums text-emerald-700 dark:text-emerald-400">
                    {String(index + 1).padStart(2, '0')}.
                  </span>
                  <span>{step}</span>
                </li>
              ))}
            </ol>

            {guide.command && (
              <div className="mt-6">
                <div className="mb-2 flex flex-wrap items-center justify-between gap-2">
                  <div className="flex items-center gap-3">
                    <span className="text-xs font-medium text-slate-600 dark:text-slate-300">
                      {showReset && guide.resetLabel
                        ? guide.resetLabel
                        : guide.commandLabel}
                    </span>
                    {guide.resetCommand && (
                      <button
                        type="button"
                        onClick={() => setShowReset((v) => !v)}
                        className="text-xs font-medium text-emerald-700 underline-offset-2 hover:underline dark:text-emerald-400 whitespace-nowrap shrink-0"
                      >
                        {showReset ? 'Показать установку' : 'Показать сброс'}
                      </button>
                    )}
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    {platform === 'ios' && (
                      <button
                        type="button"
                        onClick={() => downloadAppleMobileConfig(provider)}
                        className="inline-flex items-center gap-1.5 rounded-md bg-emerald-600 px-3 py-1.5 text-xs font-semibold text-white transition-colors hover:bg-emerald-500 dark:bg-emerald-500 dark:text-slate-950 dark:hover:bg-emerald-400 whitespace-nowrap shrink-0"
                      >
                        <Download className="h-3.5 w-3.5" />
                        <span>Скачать профиль .mobileconfig</span>
                      </button>
                    )}
                    {!showReset && guide.downloadName && (
                      <button
                        type="button"
                        onClick={() =>
                          downloadTextFile(
                            guide.downloadName!,
                            guide.downloadContent ?? guide.command!
                          )
                        }
                        className="inline-flex items-center gap-1.5 rounded-md bg-emerald-600 px-3 py-1.5 text-xs font-semibold text-white transition-colors hover:bg-emerald-500 dark:bg-emerald-500 dark:text-slate-950 dark:hover:bg-emerald-400 whitespace-nowrap shrink-0"
                      >
                        <Download className="h-3.5 w-3.5" />
                        <span>{guide.downloadLabel ?? 'Скачать файл'}</span>
                      </button>
                    )}
                    {showReset && guide.resetDownloadName && guide.resetDownloadContent && (
                      <button
                        type="button"
                        onClick={() =>
                          downloadTextFile(
                            guide.resetDownloadName!,
                            guide.resetDownloadContent!
                          )
                        }
                        className="inline-flex items-center gap-1.5 rounded-md border border-slate-200 bg-white px-2.5 py-1.5 text-xs font-medium text-slate-700 transition-colors hover:bg-slate-50 dark:border-white/10 dark:bg-white/[0.04] dark:text-slate-200 dark:hover:bg-white/[0.08] whitespace-nowrap shrink-0"
                      >
                        <Download className="h-3.5 w-3.5" />
                        <span>Скачать сброс .bat</span>
                      </button>
                    )}
                    <CopyButton
                      text={
                        showReset && guide.resetCommand
                          ? guide.resetCommand
                          : guide.command
                      }
                      label="Копировать команду"
                    />
                  </div>
                </div>

                <pre className="overflow-x-auto rounded-lg bg-slate-900 p-4 font-mono text-xs leading-relaxed text-slate-100 dark:bg-[#0B0F17]">
                  <code>
                    {showReset && guide.resetCommand
                      ? guide.resetCommand
                      : guide.command}
                  </code>
                </pre>

                {guide.verifyCommand && (
                  <div className="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-slate-200/70 pt-3.5 dark:border-white/[0.06]">
                    <div className="min-w-0">
                      <p className="text-xs text-slate-500 dark:text-slate-400">
                        Проверить, что новый DNS реально применился
                      </p>
                      <code className="mt-0.5 block truncate font-mono text-xs font-medium text-slate-900 dark:text-slate-200">
                        {guide.verifyCommand}
                      </code>
                    </div>
                    <CopyButton text={guide.verifyCommand} label="Копировать" />
                  </div>
                )}
              </div>
            )}
          </div>

          <p className="border-t border-slate-200/70 pt-4 text-xs leading-relaxed text-slate-500 dark:border-white/[0.06] dark:text-slate-400">
            {guide.note}
          </p>
        </div>
      </div>
    </section>
  );
}
