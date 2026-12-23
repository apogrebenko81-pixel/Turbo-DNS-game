import { Activity, History, Play, Settings2 } from 'lucide-react';

export type MobileTab = 'play' | 'test' | 'setup' | 'history';

interface MobileBottomNavProps {
  activeTab: MobileTab;
  onSelectTab: (tab: MobileTab) => void;
}

const ITEMS: Array<{
  id: MobileTab;
  label: string;
  href: string;
  icon: typeof Play;
}> = [
  { id: 'play', label: 'Старт', href: '#launcher', icon: Play },
  { id: 'test', label: 'Тест', href: '#servers', icon: Activity },
  { id: 'setup', label: 'Настройка', href: '#setup', icon: Settings2 },
  { id: 'history', label: 'История', href: '#history', icon: History },
];

export function MobileBottomNav({
  activeTab,
  onSelectTab,
}: MobileBottomNavProps) {
  return (
    <nav
      aria-label="Мобильная навигация"
      className="fixed right-0 bottom-0 left-0 z-40 border-t border-slate-200/80 bg-white/95 pb-[env(safe-area-inset-bottom)] backdrop-blur-md dark:border-white/[0.08] dark:bg-[#0B0F17]/95 md:hidden"
    >
      <div className="grid h-14 grid-cols-4 items-center">
        {ITEMS.map((item) => {
          const Icon = item.icon;
          const isActive = activeTab === item.id;
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => {
                onSelectTab(item.id);
                const el = document.querySelector(item.href);
                if (el) {
                  el.scrollIntoView({ behavior: 'smooth', block: 'start' });
                }
              }}
              className={`flex h-full min-h-[44px] flex-col items-center justify-center gap-0.5 text-[10px] font-medium transition-colors ${
                isActive
                  ? 'text-emerald-700 dark:text-emerald-400'
                  : 'text-slate-500 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-200'
              }`}
            >
              <Icon className="h-[19px] w-[19px]" />
              <span>{item.label}</span>
            </button>
          );
        })}
      </div>
    </nav>
  );
}
