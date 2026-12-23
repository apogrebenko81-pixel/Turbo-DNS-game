import {
  Check,
  Copy,
  Download,
  ExternalLink,
  Gauge,
  Moon,
  Play,
  RotateCcw,
  Square,
  Sun,
} from 'lucide-react';
import { useState } from 'react';
import {
  MOBILE_GAMES,
  downloadAppleMobileConfig,
  type DevicePlatform,
} from '../lib/mobileProfiles';
import { buildPlatformGuide, downloadTextFile } from '../lib/setupScripts';
import type { DnsProvider, DnsResult } from '../types';
import {
  GITHUB_ACTIONS_URL,
  GITHUB_RELEASES_URL,
  PWAInstallButton,
} from './PWAInstallButton';
import { SantaFlyOverlay } from './SantaFlyOverlay';

interface GameLauncherSectionProps {
  providers: DnsProvider[];
  results: Record<string, DnsResult>;
  selectedProviderId: string;
  activeBookmarkId: string | null;
  device: DevicePlatform;
  selectedGameId: string;
  isRunningAll: boolean;
  isQuickTesting: boolean;
  hasResults: boolean;
  completedCount: number;
  currentProviderName: string | null;
  theme: 'dark' | 'light';
  santaTrigger: number;
  onDeviceChange: (device: DevicePlatform) => void;
  onSelectGame: (gameId: string, domain: string) => void;
  onSelectProvider: (providerId: string) => void;
  onToggleBookmark: (providerId: string) => void;
  onQuickTestSelected: () => void;
  onStartAllTests: () => void;
  onStopTest: () => void;
  onToggleTheme: () => void;
}

const FEATURED_IDS = [
  'cloudflare',
  'adguard',
  'google',
  'yandex',
  'quad9',
  'controld',
];

export function GameLauncherSection({
  providers,
  results,
  selectedProviderId,
  activeBookmarkId,
  device,
  selectedGameId,
  isRunningAll,
  isQuickTesting,
  hasResults,
  completedCount,
  currentProviderName,
  theme,
  santaTrigger,
  onDeviceChange,
  onSelectGame,
  onSelectProvider,
  onToggleBookmark,
  onQuickTestSelected,
  onStartAllTests,
  onStopTest,
  onToggleTheme,
}: GameLauncherSectionProps) {
  const [actionDone, setActionDone] = useState<string | null>(null);
  const [localSantaCount, setLocalSantaCount] = useState<number>(0);
  const [isSantaFlying, setIsSantaFlying] = useState<boolean>(false);
  const combinedSantaTrigger = santaTrigger + localSantaCount;

  const selectedProvider =
    providers.find((p) => p.id === selectedProviderId) ?? providers[0];
  const selectedResult = results[selectedProvider.id];
  const isBookmarked = activeBookmarkId === selectedProvider.id;

  const featuredProviders = FEATURED_IDS.map((id) =>
    providers.find((p) => p.id === id)
  ).filter((p): p is DnsProvider => Boolean(p));

  const effectiveDevice: 'ios' | 'android' | 'windows' =
    device === 'ios' ? 'ios' : device === 'android' ? 'android' : 'windows';

  const progressPct =
    providers.length > 0
      ? Math.round((completedCount / providers.length) * 100)
      : 0;

  const flashAction = (msg: string) => {
    setActionDone(msg);
    window.setTimeout(() => setActionDone(null), 2600);
  };

  const handleCopyText = async (text: string, msg: string) => {
    try {
      await navigator.clipboard.writeText(text);
    } catch {
      const textarea = document.createElement('textarea');
      textarea.value = text;
      textarea.style.position = 'fixed';
      textarea.style.opacity = '0';
      document.body.appendChild(textarea);
      textarea.select();
      document.execCommand('copy');
      document.body.removeChild(textarea);
    }
    flashAction(msg);
  };

  const handlePrimaryActivate = async () => {
    setLocalSantaCount((n) => n + 1);
    if (effectiveDevice === 'ios') {
      downloadAppleMobileConfig(selectedProvider);
      flashAction('Профиль .mobileconfig скачан — откройте Настройки → Профиль загружен');
      return;
    }

    if (effectiveDevice === 'android') {
      const targetValue =
        selectedProvider.dotHost ?? selectedProvider.ipv4[0];
      await handleCopyText(
        targetValue,
        `Скопировано: ${targetValue} — вставьте в «Частный DNS»`
      );
      return;
    }

    const winGuide = buildPlatformGuide(selectedProvider, 'windows');
    if (winGuide.downloadName && winGuide.downloadContent) {
      downloadTextFile(winGuide.downloadName, winGuide.downloadContent);
      flashAction(`Скачан ${winGuide.downloadName} — запустите двойным кликом`);
    }
  };

  const handleResetDownload = () => {
    const winGuide = buildPlatformGuide(selectedProvider, 'windows');
    if (winGuide.resetDownloadName && winGuide.resetDownloadContent) {
      downloadTextFile(winGuide.resetDownloadName, winGuide.resetDownloadContent);
      flashAction('Скачан reset-dns-dhcp.bat для возврата настроек');
    }
  };

  return (
    <section id="launcher" className="pt-5 pb-6 sm:pt-8 sm:pb-8">
      {/* Festive New Year Hero Banner */}
      <div className="relative mb-5 overflow-hidden rounded-2xl border border-slate-200 bg-[#0B1220] dark:border-white/[0.08]">
        <img
          src="/src/assets/images/new_year_hero_banner_1798055708579.jpg"
          alt="Новогодний игровой стол у зимнего окна со снегом"
          referrerPolicy="no-referrer"
          className="h-44 w-full object-cover object-center sm:h-52"
        />
        <div className="absolute inset-0 bg-gradient-to-t from-[#0B0F17]/95 via-[#0B0F17]/60 to-[#0B0F17]/25" />

        <div className="absolute inset-0 flex flex-col justify-between p-4 sm:p-6">
          <div className="flex items-start justify-end gap-2">
            <PWAInstallButton />
            <button
              type="button"
              onClick={onToggleTheme}
              aria-label={
                theme === 'dark'
                  ? 'Включить светлую тему'
                  : 'Включить темную тему'
              }
              className="inline-flex min-h-[44px] min-w-[44px] items-center justify-center rounded-xl border border-white/20 bg-[#0B0F17]/60 text-white backdrop-blur-sm transition-colors hover:bg-[#0B0F17]/80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-emerald-400"
            >
              {theme === 'dark' ? (
                <Sun className="h-[18px] w-[18px]" />
              ) : (
                <Moon className="h-[18px] w-[18px]" />
              )}
            </button>
          </div>

          <div className="flex items-end gap-3.5 sm:gap-4">
            <img
              src="/src/assets/images/new_year_app_icon_1798055709359.jpg"
              alt="Новогодняя иконка PingDNS"
              referrerPolicy="no-referrer"
              className="h-14 w-14 shrink-0 rounded-2xl border border-white/20 object-cover shadow-lg sm:h-16 sm:w-16"
            />
            <div className="min-w-0 space-y-1">
              <h1 className="headline-balance text-[clamp(1.45rem,3vw,2.2rem)] font-bold leading-tight tracking-tight text-white">
                Быстрый DNS для игр
              </h1>
              <p className="max-w-xl text-xs leading-relaxed text-slate-200 sm:text-sm">
                Выберите игру и DNS, проверьте реальный пинг и сразу включите профиль на
                телефоне или ПК.
              </p>
            </div>
          </div>
        </div>
      </div>

      {/* Main Mobile-First Launcher Grid */}
      <div className="grid grid-cols-1 gap-5 lg:grid-cols-12 lg:items-stretch">
        {/* Left: Game + DNS Selector */}
        <div className="flex flex-col gap-5 rounded-2xl border border-slate-200 bg-white p-5 dark:border-white/[0.08] dark:bg-[#121826] sm:p-6 lg:col-span-7">
          {/* Step 1: Game Picker */}
          <div>
            <p className="mb-2.5 text-xs font-medium text-slate-500 dark:text-slate-400">
              1. Выберите игру для замера маршрута
            </p>
            <div className="flex gap-2 overflow-x-auto pb-1">
              {MOBILE_GAMES.map((game) => {
                const isSelected = selectedGameId === game.id;
                return (
                  <button
                    key={game.id}
                    type="button"
                    disabled={isRunningAll}
                    onClick={() => onSelectGame(game.id, game.domain)}
                    className={`min-h-[40px] rounded-xl px-3.5 py-2 text-xs font-medium transition-colors whitespace-nowrap shrink-0 disabled:opacity-60 ${
                      isSelected
                        ? 'bg-slate-900 text-white dark:bg-white dark:text-slate-950'
                        : 'bg-slate-100 text-slate-700 hover:bg-slate-200/80 dark:bg-[#0B0F17] dark:text-slate-300 dark:hover:bg-white/[0.08]'
                    }`}
                  >
                    {game.label}
                  </button>
                );
              })}
            </div>
          </div>

          {/* Step 2: Touch-Friendly DNS Cards */}
          <div>
            <div className="mb-2.5 flex items-center justify-between gap-2">
              <p className="text-xs font-medium text-slate-500 dark:text-slate-400">
                2. Выберите DNS-сервер
              </p>
              {isRunningAll ? (
                <button
                  type="button"
                  onClick={onStopTest}
                  className="inline-flex items-center gap-1.5 text-xs font-semibold text-rose-600 dark:text-rose-400 whitespace-nowrap shrink-0"
                >
                  <Square className="h-3 w-3 fill-current" />
                  <span>Стоп ({progressPct}%)</span>
                </button>
              ) : (
                <button
                  type="button"
                  onClick={onStartAllTests}
                  className="inline-flex items-center gap-1.5 text-xs font-semibold text-emerald-700 hover:text-emerald-600 dark:text-emerald-400 dark:hover:text-emerald-300 whitespace-nowrap shrink-0"
                >
                  {hasResults ? (
                    <RotateCcw className="h-3.5 w-3.5" />
                  ) : (
                    <Play className="h-3.5 w-3.5 fill-current" />
                  )}
                  <span>{hasResults ? 'Перетестировать все' : 'Проверить все 10'}</span>
                </button>
              )}
            </div>

            <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
              {featuredProviders.map((provider) => {
                const res = results[provider.id];
                const isSelected = provider.id === selectedProvider.id;
                const isSaved = provider.id === activeBookmarkId;

                return (
                  <button
                    key={provider.id}
                    type="button"
                    onClick={() => onSelectProvider(provider.id)}
                    className={`flex min-h-[60px] w-full items-center justify-between gap-3 rounded-xl border px-4 py-3 text-left transition-colors active:scale-[0.99] ${
                      isSelected
                        ? 'border-emerald-600 bg-emerald-50/70 dark:border-emerald-400/70 dark:bg-emerald-500/[0.1]'
                        : 'border-slate-200 bg-slate-50/70 hover:border-slate-300 hover:bg-slate-50 dark:border-white/[0.08] dark:bg-[#0B0F17]/70 dark:hover:border-white/[0.16]'
                    }`}
                  >
                    <div className="min-w-0">
                      <div className="flex items-center gap-1.5">
                        <span className="truncate text-sm font-semibold text-slate-900 dark:text-white">
                          {provider.name}
                        </span>
                        {isSaved && (
                          <Check className="h-3.5 w-3.5 shrink-0 text-emerald-600 dark:text-emerald-400" />
                        )}
                      </div>
                      <p className="mt-0.5 truncate font-mono text-[11px] text-slate-500 dark:text-slate-400">
                        {provider.ipv4[0]}
                        {provider.hasAdBlock ? ' · без рекламы' : ''}
                      </p>
                    </div>

                    <span
                      className={`shrink-0 font-mono text-xs font-semibold tabular-nums ${
                        res?.status === 'ok' && res.medianMs !== null
                          ? res.medianMs <= 45
                            ? 'text-emerald-700 dark:text-emerald-400'
                            : res.medianMs <= 95
                              ? 'text-amber-700 dark:text-amber-400'
                              : 'text-rose-700 dark:text-rose-400'
                          : 'text-slate-400 dark:text-slate-500'
                      }`}
                    >
                      {res?.status === 'ok' && res.medianMs !== null
                        ? `${res.medianMs.toFixed(0)} мс`
                        : res?.status === 'testing'
                          ? '…'
                          : res?.status === 'unreachable'
                            ? 'нет'
                            : '—'}
                    </span>
                  </button>
                );
              })}
            </div>
          </div>

          {isRunningAll && (
            <div className="space-y-2 border-t border-slate-200/80 pt-4 dark:border-white/[0.08]">
              <div className="flex items-center justify-between text-xs text-slate-600 dark:text-slate-400">
                <span>Проверка: {currentProviderName ?? '…'}</span>
                <span className="font-mono tabular-nums">
                  {completedCount}/{providers.length}
                </span>
              </div>
              <div className="h-1.5 w-full overflow-hidden rounded-full bg-slate-100 dark:bg-white/[0.08]">
                <div
                  className="h-full rounded-full bg-emerald-600 transition-transform duration-200 dark:bg-emerald-400"
                  style={{
                    transformOrigin: 'left center',
                    transform: `scaleX(${Math.max(progressPct / 100, 0.05)})`,
                  }}
                />
              </div>
            </div>
          )}
        </div>

        {/* Right: Active Device Quick-Launch Panel */}
        <div className="flex flex-col justify-between gap-5 rounded-2xl border border-slate-200 bg-white p-5 dark:border-white/[0.08] dark:bg-[#121826] sm:p-6 lg:col-span-5">
          <div className="space-y-4">
            {/* Device Tabs */}
            <div className="flex items-center justify-between gap-2">
              <p className="text-xs font-medium text-slate-500 dark:text-slate-400">
                3. Запуск на устройстве
              </p>
              <div className="flex items-center gap-1 rounded-lg bg-slate-100 p-1 dark:bg-[#0B0F17]">
                {(
                  [
                    ['ios', 'iPhone'],
                    ['android', 'Android'],
                    ['windows', 'ПК'],
                  ] as Array<[DevicePlatform, string]>
                ).map(([id, label]) => (
                  <button
                    key={id}
                    type="button"
                    onClick={() => onDeviceChange(id)}
                    className={`min-h-[30px] rounded-md px-2.5 py-1 text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
                      effectiveDevice === id
                        ? 'bg-white text-slate-900 shadow-sm dark:bg-[#1E293B] dark:text-white'
                        : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-200'
                    }`}
                  >
                    {label}
                  </button>
                ))}
              </div>
            </div>

            {/* Selected DNS Readout */}
            <div className="flex items-baseline justify-between gap-3 border-b border-slate-200/80 pb-4 dark:border-white/[0.08]">
              <div className="min-w-0">
                <h2 className="truncate text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
                  {selectedProvider.name}
                </h2>
                <p className="mt-1 font-mono text-xs text-slate-500 dark:text-slate-400">
                  {effectiveDevice === 'android' && selectedProvider.dotHost
                    ? selectedProvider.dotHost
                    : `${selectedProvider.ipv4[0]} / ${selectedProvider.ipv4[1]}`}
                </p>
              </div>

              <div className="shrink-0 text-right font-mono tabular-nums">
                {selectedResult?.status === 'ok' &&
                selectedResult.medianMs !== null ? (
                  <>
                    <span className="text-3xl font-semibold text-emerald-700 dark:text-emerald-400">
                      {selectedResult.medianMs.toFixed(0)}
                    </span>
                    <span className="ml-1 text-xs text-slate-500 dark:text-slate-400">
                      мс
                    </span>
                  </>
                ) : (
                  <span className="text-sm text-slate-400 dark:text-slate-500">
                    {isQuickTesting ? 'замер…' : 'не измерен'}
                  </span>
                )}
              </div>
            </div>

            {/* Real Device-Specific Instructions */}
            <p className="text-xs leading-relaxed text-slate-600 dark:text-slate-300">
              {effectiveDevice === 'ios' && (
                <>
                  Safari скачает настоящий профиль Apple (.mobileconfig). Откройте
                  <strong> Настройки → Профиль загружен → Установить</strong> — DNS
                  заработает сразу во всех играх на Wi-Fi и 4G/5G.
                </>
              )}
              {effectiveDevice === 'android' && (
                <>
                  Скопируйте адрес ниже, откройте{' '}
                  <strong>Настройки → Сеть и Интернет → Частный DNS</strong>, выберите
                  «Имя хоста провайдера», вставьте адрес и сохраните — готово для всех игр.
                </>
              )}
              {effectiveDevice === 'windows' && (
                <>
                  Скачайте готовый .bat-файл и запустите двойным кликом (нажмите «Да» в
                  окне администратора). Он сам сменит DNS и очистит кэш перед игрой.
                </>
              )}
            </p>

            {actionDone && (
              <p className="text-xs font-medium text-emerald-700 dark:text-emerald-400">
                {actionDone}
              </p>
            )}
          </div>

          {/* Primary Action Stack (Thumb-friendly >= 48px) */}
          <div className="space-y-2.5">
            <button
              type="button"
              onClick={handlePrimaryActivate}
              className="relative flex min-h-[50px] w-full items-center justify-center gap-2 overflow-hidden rounded-xl bg-emerald-600 px-5 py-3 text-sm font-semibold text-white transition-colors hover:bg-emerald-500 active:scale-[0.99] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-emerald-500/60 dark:bg-emerald-500 dark:text-slate-950 dark:hover:bg-emerald-400"
            >
              <span
                className={`inline-flex items-center justify-center gap-2 transition-opacity duration-200 ${
                  isSantaFlying ? 'opacity-15' : 'opacity-100'
                }`}
              >
                {effectiveDevice === 'android' ? (
                  <Copy className="h-4 w-4" />
                ) : (
                  <Download className="h-4 w-4" />
                )}
                <span>
                  {effectiveDevice === 'ios'
                    ? 'Скачать профиль DNS (.mobileconfig)'
                    : effectiveDevice === 'android'
                      ? 'Скопировать хост Частного DNS'
                      : 'Скачать запуск DNS (.bat)'}
                </span>
              </span>
              <SantaFlyOverlay
                triggerCount={combinedSantaTrigger}
                onActiveChange={setIsSantaFlying}
              />
            </button>

            <div className="grid grid-cols-2 gap-2">
              <button
                type="button"
                disabled={isRunningAll || isQuickTesting}
                onClick={onQuickTestSelected}
                className="inline-flex min-h-[44px] items-center justify-center gap-1.5 rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-xs font-semibold text-slate-800 transition-colors hover:bg-slate-100 disabled:opacity-60 dark:border-white/10 dark:bg-white/[0.04] dark:text-slate-200 dark:hover:bg-white/[0.08]"
              >
                <Gauge className="h-4 w-4" />
                <span>{isQuickTesting ? 'Замер…' : 'Проверить пинг'}</span>
              </button>

              {effectiveDevice === 'windows' ? (
                <button
                  type="button"
                  onClick={handleResetDownload}
                  className="inline-flex min-h-[44px] items-center justify-center gap-1.5 rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-xs font-semibold text-slate-800 transition-colors hover:bg-slate-100 dark:border-white/10 dark:bg-white/[0.04] dark:text-slate-200 dark:hover:bg-white/[0.08]"
                >
                  <RotateCcw className="h-4 w-4" />
                  <span>Сброс (.bat)</span>
                </button>
              ) : (
                <button
                  type="button"
                  onClick={() => onToggleBookmark(selectedProvider.id)}
                  className={`inline-flex min-h-[44px] items-center justify-center gap-1.5 rounded-xl border px-3 py-2 text-xs font-semibold transition-colors ${
                    isBookmarked
                      ? 'border-emerald-600/40 bg-emerald-500/10 text-emerald-700 dark:border-emerald-400/40 dark:text-emerald-300'
                      : 'border-slate-200 bg-slate-50 text-slate-800 hover:bg-slate-100 dark:border-white/10 dark:bg-white/[0.04] dark:text-slate-200 dark:hover:bg-white/[0.08]'
                  }`}
                >
                  <Check className="h-4 w-4" />
                  <span>{isBookmarked ? 'Мой DNS' : 'Я включил'}</span>
                </button>
              )}
            </div>

            {effectiveDevice === 'android' && (
              <div className="flex items-center justify-between gap-2 rounded-xl border border-emerald-500/30 bg-emerald-500/[0.07] px-3.5 py-2.5 text-xs dark:border-emerald-400/25 dark:bg-emerald-500/[0.08]">
                <a
                  href={GITHUB_RELEASES_URL}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex min-h-[32px] items-center gap-1.5 font-semibold text-emerald-700 hover:underline dark:text-emerald-300"
                >
                  <ExternalLink className="h-3.5 w-3.5 shrink-0" />
                  <span>Скачать APK (GitHub)</span>
                </a>
                <a
                  href={GITHUB_ACTIONS_URL}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-[11px] font-medium text-slate-500 hover:text-slate-800 hover:underline dark:text-slate-400 dark:hover:text-slate-200 whitespace-nowrap shrink-0"
                >
                  Сборки Actions →
                </a>
              </div>
            )}

            <p className="text-[11px] leading-snug text-slate-500 dark:text-slate-400">
              {effectiveDevice === 'android'
                ? 'Нажмите «Скачать APK (GitHub)» → выберите PingDNS.apk → Установить (или используйте Частный DNS выше).'
                : 'Браузер не может менять системный DNS сам — поэтому используются официальные профили iOS, Частный DNS Android и .bat для Windows.'}
            </p>
          </div>
        </div>
      </div>
    </section>
  );
}
