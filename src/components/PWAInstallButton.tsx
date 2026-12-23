import { Check, Copy, Download, ExternalLink, Smartphone, X } from 'lucide-react';
import { useState } from 'react';
import { usePWAInstall } from '../hooks/usePWAInstall';

type GuideTab = 'android' | 'ios' | 'desktop';

function detectGuideTab(isIOS: boolean): GuideTab {
  if (isIOS) return 'ios';
  if (typeof navigator !== 'undefined' && /android/i.test(navigator.userAgent)) {
    return 'android';
  }
  return 'desktop';
}

export function PWAInstallButton() {
  const { isInstallable, isInstalled, isIOS, install } = usePWAInstall();
  const [showGuide, setShowGuide] = useState(false);
  const [tab, setTab] = useState<GuideTab>(() => detectGuideTab(false));
  const [copiedUrl, setCopiedUrl] = useState(false);

  if (isInstalled) {
    return (
      <span className="inline-flex min-h-[44px] items-center gap-1.5 px-2 text-xs font-medium text-emerald-700 dark:text-emerald-400 whitespace-nowrap shrink-0">
        <Check className="h-4 w-4" />
        <span>Установлено</span>
      </span>
    );
  }

  const isInIframe =
    typeof window !== 'undefined' && window.self !== window.top;
  const currentUrl =
    typeof window !== 'undefined' ? window.location.href : '';

  const handleClick = async () => {
    if (isInstallable) {
      await install();
      return;
    }
    setTab(detectGuideTab(isIOS));
    setShowGuide(true);
  };

  const handleCopyUrl = async () => {
    if (!currentUrl) return;
    try {
      await navigator.clipboard.writeText(currentUrl);
    } catch {
      const textarea = document.createElement('textarea');
      textarea.value = currentUrl;
      textarea.style.position = 'fixed';
      textarea.style.opacity = '0';
      document.body.appendChild(textarea);
      textarea.select();
      document.execCommand('copy');
      document.body.removeChild(textarea);
    }
    setCopiedUrl(true);
    window.setTimeout(() => setCopiedUrl(false), 1800);
  };

  return (
    <>
      <button
        type="button"
        onClick={handleClick}
        className="inline-flex min-h-[44px] items-center justify-center gap-2 rounded-xl border border-emerald-500/40 bg-emerald-500/10 px-4 py-2 text-xs font-semibold text-emerald-700 transition-colors hover:bg-emerald-500/20 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-emerald-500/60 dark:border-emerald-400/40 dark:text-emerald-300 whitespace-nowrap shrink-0"
      >
        <Download className="h-4 w-4" />
        <span>Установить приложение</span>
      </button>

      {showGuide && (
        <div
          className="fixed inset-0 z-50 flex items-end justify-center bg-black/60 p-4 backdrop-blur-sm sm:items-center"
          onClick={() => setShowGuide(false)}
        >
          <div
            className="w-full max-w-md rounded-2xl border border-slate-200 bg-white p-6 shadow-xl dark:border-white/10 dark:bg-[#121826]"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-start justify-between gap-3">
              <div className="flex items-center gap-2.5">
                <Smartphone className="h-5 w-5 text-emerald-600 dark:text-emerald-400" />
                <h3 className="text-base font-semibold text-slate-900 dark:text-white">
                  Установить PingDNS на устройство
                </h3>
              </div>
              <button
                type="button"
                onClick={() => setShowGuide(false)}
                aria-label="Закрыть"
                className="inline-flex h-8 w-8 items-center justify-center rounded-lg text-slate-500 hover:bg-slate-100 dark:text-slate-400 dark:hover:bg-white/[0.08]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            {isInIframe && (
              <div className="mt-4 rounded-xl border border-amber-500/30 bg-amber-500/10 p-3 text-xs leading-relaxed text-amber-800 dark:text-amber-300">
                Сейчас приложение открыто внутри окна предпросмотра — браузер не даёт
                устанавливать отсюда. Сначала откройте его в отдельной вкладке:
                <div className="mt-2.5 flex flex-wrap gap-2">
                  <a
                    href={currentUrl}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="inline-flex min-h-[36px] items-center gap-1.5 rounded-lg bg-amber-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-amber-500"
                  >
                    <ExternalLink className="h-3.5 w-3.5" />
                    <span>Открыть отдельно</span>
                  </a>
                  <button
                    type="button"
                    onClick={handleCopyUrl}
                    className="inline-flex min-h-[36px] items-center gap-1.5 rounded-lg border border-amber-500/40 bg-white/80 px-3 py-1.5 text-xs font-medium text-amber-900 hover:bg-white dark:bg-[#0B0F17]/60 dark:text-amber-200"
                  >
                    {copiedUrl ? (
                      <Check className="h-3.5 w-3.5" />
                    ) : (
                      <Copy className="h-3.5 w-3.5" />
                    )}
                    <span>{copiedUrl ? 'Ссылка скопирована' : 'Копировать ссылку'}</span>
                  </button>
                </div>
              </div>
            )}

            <div className="mt-4 grid grid-cols-3 gap-1 rounded-lg bg-slate-100 p-1 dark:bg-[#0B0F17]">
              {(
                [
                  ['android', 'Android'],
                  ['ios', 'iPhone'],
                  ['desktop', 'ПК'],
                ] as Array<[GuideTab, string]>
              ).map(([id, label]) => (
                <button
                  key={id}
                  type="button"
                  onClick={() => setTab(id)}
                  className={`min-h-[34px] rounded-md text-xs font-medium transition-colors ${
                    tab === id
                      ? 'bg-white text-slate-900 shadow-sm dark:bg-[#1E293B] dark:text-white'
                      : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-200'
                  }`}
                >
                  {label}
                </button>
              ))}
            </div>

            <ol className="mt-4 space-y-2.5 text-sm leading-relaxed text-slate-700 dark:text-slate-300">
              {tab === 'android' && (
                <>
                  <li>1. Откройте ссылку на PingDNS в Google Chrome или Samsung Internet.</li>
                  <li>2. Нажмите меню «⋮» в правом верхнем углу браузера.</li>
                  <li>3. Выберите «Установить приложение» или «Добавить на гл. экран».</li>
                </>
              )}
              {tab === 'ios' && (
                <>
                  <li>1. Откройте ссылку на PingDNS именно в Safari (не во встроенном браузере).</li>
                  <li>2. Нажмите кнопку «Поделиться» (квадрат со стрелкой вверх).</li>
                  <li>3. Выберите «На экран “Домой”» → «Добавить».</li>
                </>
              )}
              {tab === 'desktop' && (
                <>
                  <li>1. Откройте ссылку в отдельной вкладке Chrome или Edge.</li>
                  <li>2. В правой части адресной строки нажмите значок установки (монитор со стрелкой).</li>
                  <li>3. Нажмите «Установить» — PingDNS появится как отдельное окно и ярлык.</li>
                </>
              )}
            </ol>

            <div className="mt-5 flex gap-2">
              {!isInIframe && (
                <button
                  type="button"
                  onClick={handleCopyUrl}
                  className="inline-flex min-h-[44px] flex-1 items-center justify-center gap-1.5 rounded-xl border border-slate-200 bg-slate-50 px-3 text-xs font-semibold text-slate-800 hover:bg-slate-100 dark:border-white/10 dark:bg-white/[0.04] dark:text-slate-200"
                >
                  {copiedUrl ? <Check className="h-4 w-4" /> : <Copy className="h-4 w-4" />}
                  <span>{copiedUrl ? 'Скопировано' : 'Копировать ссылку'}</span>
                </button>
              )}
              <button
                type="button"
                onClick={() => setShowGuide(false)}
                className="min-h-[44px] flex-1 rounded-xl bg-emerald-600 px-4 text-sm font-semibold text-white transition-colors hover:bg-emerald-500 dark:bg-emerald-500 dark:text-slate-950"
              >
                Готово
              </button>
            </div>
          </div>
        </div>
      )}
    </>
  );
}
