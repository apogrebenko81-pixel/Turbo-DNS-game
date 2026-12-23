import { Download } from 'lucide-react';

export const GITHUB_REPO_URL =
  'https://github.com/apogrebenko81-pixel/Turbo-DNS-game';
export const GITHUB_RELEASES_URL = `${GITHUB_REPO_URL}/releases/latest`;
export const GITHUB_ACTIONS_URL = `${GITHUB_REPO_URL}/actions`;

export function PWAInstallButton() {
  return (
    <a
      href={GITHUB_RELEASES_URL}
      target="_blank"
      rel="noopener noreferrer"
      className="inline-flex min-h-[44px] items-center justify-center gap-2 rounded-xl border border-emerald-400/50 bg-emerald-600 px-4 py-2 text-xs font-semibold text-white shadow-sm transition-colors hover:bg-emerald-500 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-emerald-400 whitespace-nowrap shrink-0"
    >
      <Download className="h-4 w-4" />
      <span>Установить с GitHub</span>
    </a>
  );
}
