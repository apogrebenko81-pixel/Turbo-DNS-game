import { Square, Play } from 'lucide-react';

interface HeaderProps {
  isRunning: boolean;
  onStartTest: () => void;
  onStopTest: () => void;
}

export function Header({ isRunning, onStartTest, onStopTest }: HeaderProps) {
  return (
    <header className="sticky top-0 z-30 border-b border-slate-200/80 bg-white/90 pt-[env(safe-area-inset-top)] backdrop-blur-md dark:border-white/[0.08] dark:bg-[#0B0F17]/90">
      <div className="mx-auto flex h-12 max-w-[1160px] items-center justify-between gap-8 px-4 sm:h-14 sm:px-6">
        <a
          href="#top"
          className="text-base font-bold tracking-tight text-slate-900 dark:text-slate-50 sm:text-lg whitespace-nowrap shrink-0"
        >
          PingDNS
        </a>

        <nav className="hidden md:flex items-center gap-7 text-sm font-medium text-slate-600 dark:text-slate-400">
          <a
            href="#launcher"
            className="hover:text-slate-900 dark:hover:text-slate-100 transition-colors whitespace-nowrap shrink-0"
          >
            Быстрый запуск
          </a>
          <a
            href="#servers"
            className="hover:text-slate-900 dark:hover:text-slate-100 transition-colors whitespace-nowrap shrink-0"
          >
            Тест DNS
          </a>
          <a
            href="#setup"
            className="hover:text-slate-900 dark:hover:text-slate-100 transition-colors whitespace-nowrap shrink-0"
          >
            Настройка
          </a>
          <a
            href="#history"
            className="hover:text-slate-900 dark:hover:text-slate-100 transition-colors whitespace-nowrap shrink-0"
          >
            История
          </a>
        </nav>

        <div className="flex items-center shrink-0">
          {isRunning ? (
            <button
              type="button"
              onClick={onStopTest}
              className="inline-flex min-h-[38px] items-center gap-2 rounded-lg border border-rose-500/30 bg-rose-500/10 px-4 py-2 text-xs font-semibold text-rose-700 transition-colors hover:bg-rose-500/20 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-rose-500/60 dark:text-rose-300 whitespace-nowrap shrink-0"
            >
              <Square className="h-3.5 w-3.5 fill-current" />
              <span>Остановить</span>
            </button>
          ) : (
            <button
              type="button"
              onClick={onStartTest}
              className="inline-flex min-h-[38px] items-center gap-2 rounded-lg bg-emerald-600 px-4 py-2 text-xs font-semibold text-white transition-colors hover:bg-emerald-500 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-emerald-500/60 dark:bg-emerald-500 dark:text-slate-950 dark:hover:bg-emerald-400 whitespace-nowrap shrink-0"
            >
              <Play className="h-3.5 w-3.5 fill-current" />
              <span>Запустить тест</span>
            </button>
          )}
        </div>
      </div>
    </header>
  );
}
