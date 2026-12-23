import type { DnsProvider } from '../types';

export type DevicePlatform = 'ios' | 'android' | 'windows' | 'macos' | 'other';

export interface MobileGamePreset {
  id: string;
  label: string;
  domain: string;
  platform: string;
}

export const MOBILE_GAMES: MobileGamePreset[] = [
  { id: 'counterflame', label: 'CounterFlame', domain: 'counterflame.com', platform: 'Телефон' },
  { id: 'pubgm', label: 'PUBG Mobile', domain: 'www.pubgmobile.com', platform: 'Телефон' },
  { id: 'brawl', label: 'Brawl Stars', domain: 'supercell.com', platform: 'Телефон' },
  { id: 'codm', label: 'CoD Mobile', domain: 'www.callofduty.com', platform: 'Телефон' },
  { id: 'mlbb', label: 'Mobile Legends', domain: 'm.mobilelegends.com', platform: 'Телефон' },
  { id: 'genshin', label: 'Genshin Impact', domain: 'genshin.hoyoverse.com', platform: 'Телефон / ПК' },
  { id: 'freefire', label: 'Free Fire', domain: 'ff.garena.com', platform: 'Телефон' },
  { id: 'steam', label: 'CS2 / Steam', domain: 'store.steampowered.com', platform: 'ПК' },
  { id: 'riot', label: 'Valorant / LoL', domain: 'eu.api.riotgames.com', platform: 'ПК' },
];

export function detectDevice(): DevicePlatform {
  if (typeof navigator === 'undefined') return 'windows';
  const ua = navigator.userAgent.toLowerCase();
  if (/iphone|ipad|ipod/.test(ua)) return 'ios';
  if (/android/.test(ua)) return 'android';
  if (/macintosh|mac os x/.test(ua)) return 'macos';
  if (/win/.test(ua)) return 'windows';
  return 'other';
}

function generateUuid(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID().toUpperCase();
  }
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    const v = c === 'x' ? r : (r & 0x3) | 0x8;
    return v.toString(16).toUpperCase();
  });
}

function escapeXml(str: string): string {
  return str
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&apos;');
}

/**
 * Generates a real Apple iOS/iPadOS/macOS DNS-over-HTTPS .mobileconfig profile
 * (com.apple.dnsSettings.managed) that applies system-wide on Wi-Fi and cellular.
 */
export function buildAppleMobileConfig(provider: DnsProvider): string {
  const outerUuid = generateUuid();
  const payloadUuid = generateUuid();
  const safeName = escapeXml(provider.name);
  const safeUrl = escapeXml(provider.dohUrl);
  const serverAddresses = [
    provider.ipv4[0],
    provider.ipv4[1],
    provider.ipv6[0],
    provider.ipv6[1],
  ]
    .map((ip) => `          <string>${escapeXml(ip)}</string>`)
    .join('\n');

  return `<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>PayloadContent</key>
  <array>
    <dict>
      <key>DNSSettings</key>
      <dict>
        <key>DNSProtocol</key>
        <string>HTTPS</string>
        <key>ServerAddresses</key>
        <array>
${serverAddresses}
        </array>
        <key>ServerURL</key>
        <string>${safeUrl}</string>
      </dict>
      <key>PayloadDescription</key>
      <string>Включает зашифрованный DNS ${safeName} (DoH) для всех приложений и игр на Wi-Fi и мобильной сети.</string>
      <key>PayloadDisplayName</key>
      <string>${safeName} DNS</string>
      <key>PayloadIdentifier</key>
      <string>com.pingdns.profile.${escapeXml(provider.id)}</string>
      <key>PayloadType</key>
      <string>com.apple.dnsSettings.managed</string>
      <key>PayloadUUID</key>
      <string>${payloadUuid}</string>
      <key>PayloadVersion</key>
      <integer>1</integer>
      <key>ProhibitDisablement</key>
      <false/>
    </dict>
  </array>
  <key>PayloadDescription</key>
  <string>Профиль PingDNS: быстрый игровой DNS ${safeName} (${escapeXml(provider.ipv4[0])}). Удалить можно в Настройки → Основные → VPN и управление устройством.</string>
  <key>PayloadDisplayName</key>
  <string>PingDNS — ${safeName}</string>
  <key>PayloadIdentifier</key>
  <string>com.pingdns.config.${escapeXml(provider.id)}</string>
  <key>PayloadRemovalDisallowed</key>
  <false/>
  <key>PayloadType</key>
  <string>Configuration</string>
  <key>PayloadUUID</key>
  <string>${outerUuid}</string>
  <key>PayloadVersion</key>
  <integer>1</integer>
</dict>
</plist>
`;
}

export function downloadAppleMobileConfig(provider: DnsProvider): void {
  const xml = buildAppleMobileConfig(provider);
  const blob = new Blob([xml], { type: 'application/x-apple-aspen-config' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = `pingdns-${provider.id}.mobileconfig`;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}
